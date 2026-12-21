package com.trackfetch.android.job

import android.content.Context
import com.trackfetch.android.data.HistoryRepository
import com.trackfetch.android.data.OutputRepository
import com.trackfetch.android.data.RunRecord
import com.trackfetch.android.data.SettingsRepository
import com.trackfetch.android.engine.EngineEvent
import com.trackfetch.android.engine.EngineRunResult
import com.trackfetch.android.engine.NativeTools
import com.trackfetch.android.engine.PythonEngine
import com.trackfetch.android.engine.TrackStatus
import com.trackfetch.android.service.DownloadService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

enum class JobPhase { Idle, Preparing, Running, Stopping, Finished }

data class TrackItem(
    val index: Int,
    val artist: String,
    val title: String,
    val status: TrackStatus = TrackStatus.Pending,
    val reason: String? = null,
)

data class DownloadState(
    val phase: JobPhase = JobPhase.Idle,
    val tracks: List<TrackItem> = emptyList(),
    /** Finished tracks (successful, skipped or failed), never the one in flight. */
    val completed: Int = 0,
    val total: Int = 0,
    val message: String? = null,
    val summary: EngineRunResult? = null,
    val log: List<String> = emptyList(),
    val imported: Int = 0,
)

/**
 * Owns the single download run: song parsing, config building, Python events,
 * MediaStore import and history. UI and the foreground service observe [state].
 */
class DownloadController(
    private val context: Context,
    private val engine: PythonEngine,
    private val settings: SettingsRepository,
    private val output: OutputRepository,
    private val history: HistoryRepository,
    private val nativeTools: NativeTools,
    private val scope: CoroutineScope,
) {

    private val _state = MutableStateFlow(DownloadState())
    val state: StateFlow<DownloadState> = _state.asStateFlow()

    private val _lastRun = MutableStateFlow<RunRecord?>(null)
    val lastRun: StateFlow<RunRecord?> = _lastRun.asStateFlow()

    private var job: Job? = null
    private var startedAt = 0L
    @Volatile
    private var stopRequested = false
    private val importedFiles = mutableSetOf<String>()
    private val importMutex = Mutex()

    val isRunning: Boolean
        get() = _state.value.phase in setOf(JobPhase.Preparing, JobPhase.Running, JobPhase.Stopping)

    fun start(songLines: List<String>) {
        if (isRunning) return

        val lines = songLines.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        if (lines.isEmpty()) {
            _state.value = _state.value.copy(message = "Add at least one song as 'Artist - Title'")
            return
        }

        val missing = nativeTools.missing()
        if (missing.isNotEmpty()) {
            _state.value = _state.value.copy(message = "Missing native tools: ${missing.joinToString(", ")}")
            return
        }

        startedAt = System.currentTimeMillis()
        stopRequested = false
        synchronized(importedFiles) { importedFiles.clear() }

        _state.value = DownloadState(phase = JobPhase.Preparing, total = lines.size)

        job = scope.launch {
            try {
                runJob(lines)
            } catch (t: Throwable) {
                fail(t.message ?: t.javaClass.simpleName)
            } finally {
                if (_state.value.phase != JobPhase.Idle) {
                    _state.value = _state.value.copy(phase = JobPhase.Finished)
                }
            }
        }
    }

    fun cancel() {
        if (!isRunning) return
        stopRequested = true
        engine.cancelNow()
        _state.value = _state.value.copy(
            phase = JobPhase.Stopping,
            log = (_state.value.log + "Stopping after the current track…").takeLast(300),
        )
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null, summary = null, log = emptyList())
    }

    fun reportMessage(message: String) {
        _state.value = _state.value.copy(message = message)
    }

    private suspend fun runJob(lines: List<String>) {
        val schema = settings.schema.value
        if (schema == null) {
            fail(settings.loadError.value ?: "Config schema is not loaded")
            return
        }

        val parsedAll = engine.parseSongs(lines).getOrElse {
            fail(it.message ?: "Could not parse the song list")
            return
        }
        // The engine removes duplicate songs before running; mirror that here so
        // track indexes and progress totals stay aligned with emitted events.
        val parsed = parsedAll.distinctBy { it.first to it.second }
        if (parsed.isEmpty()) {
            fail("No valid songs to download")
            return
        }

        val config = settings.buildConfig(schema)
        val validated = engine.validate(config).getOrElse {
            fail(it.message ?: "Invalid configuration")
            return
        }

        if (stopRequested || _state.value.phase == JobPhase.Stopping) {
            val cancelledSummary = EngineRunResult(
                ok = false,
                error = null,
                cancelled = true,
                success = 0,
                skipped = 0,
                failed = 0,
                total = parsed.size,
            )
            _state.value = _state.value.copy(
                tracks = parsed.mapIndexed { index, pair ->
                    TrackItem(index + 1, pair.first, pair.second, TrackStatus.Skipped, "cancelled")
                },
                total = parsed.size,
                summary = cancelledSummary,
                phase = JobPhase.Finished,
            )
            return
        }

        val staging = settings.stagingDir
        staging.mkdirs()
        // Flush audio left over from an interrupted previous run before starting.
        importCompleted()

        _state.value = _state.value.copy(
            tracks = parsed.mapIndexed { index, pair ->
                TrackItem(index + 1, pair.first, pair.second)
            },
            total = parsed.size,
            phase = JobPhase.Running,
        )
        // Start the foreground service only once parsing/validation succeeded.
        // Starting it earlier and stopping it on a fast validation error makes
        // Android throw ForegroundServiceDidNotStartInTimeException.
        DownloadService.start(context)

        val result = engine.run(validated, parsed.map { "${it.first} - ${it.second}" }) { event ->
            handleEvent(event)
        }

        val importFailures = importCompleted()

        val summary = if (result.ok) (_state.value.summary ?: result) else result
        val saveError = importFailures.takeIf { it.isNotEmpty() }?.let { failed ->
            val first = failed.first()
            val suffix = if (failed.size == 1) "" else " (+${failed.size - 1} more)"
            "Could not save ${first.file.name} to the music library: ${first.error}$suffix"
        }
        _state.value = _state.value.copy(
            message = when {
                !result.ok -> result.error ?: "trackfetch failed"
                saveError != null -> saveError
                else -> _state.value.message
            },
            summary = summary,
        )

        val record = RunRecord(
            id = startedAt,
            startedAt = startedAt,
            finishedAt = System.currentTimeMillis(),
            total = summary.total,
            success = summary.success,
            skipped = summary.skipped,
            failed = summary.failed,
            cancelled = summary.cancelled || _state.value.phase == JobPhase.Stopping,
            error = if (result.ok) null else result.error,
            log = _state.value.log.takeLast(300),
            doneFile = File(staging, "done.txt").takeIf { it.isFile }?.absolutePath,
            failedFile = File(staging, "failed.txt").takeIf { it.isFile }?.absolutePath,
        )
        _lastRun.value = record
        history.add(record)
    }

    private fun handleEvent(event: EngineEvent) {
        _state.value = _state.value.reduce(event)
        if (event is EngineEvent.TrackFinished && event.status == TrackStatus.Done) {
            scope.launch { importCompleted() }
        }
    }

    private suspend fun importCompleted(): List<OutputRepository.Imported> = importMutex.withLock {
        val target = output.target(settings.outputTreeUriValue)
        val results = output.importAll(settings.stagingDir, target)
        if (results.isEmpty()) return@withLock emptyList()

        val importedNow = synchronized(importedFiles) {
            results.count { it.ok && importedFiles.add(it.file.name) }
        }
        val failures = results.filterNot { it.ok }
        _state.value = _state.value.copy(
            imported = _state.value.imported + importedNow,
            log = (_state.value.log + failures.map { "Could not save ${it.file.name}: ${it.error}" }).takeLast(300),
        )
        failures
    }

    private fun fail(message: String) {
        _state.value = _state.value.copy(message = message, phase = JobPhase.Finished)
    }
}
