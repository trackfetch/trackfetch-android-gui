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
    val current: Int = 0,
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
        synchronized(importedFiles) { importedFiles.clear() }

        _state.value = DownloadState(phase = JobPhase.Preparing, total = lines.size)
        DownloadService.start(context)

        job = scope.launch {
            try {
                runJob(lines)
            } catch (t: Throwable) {
                fail(t.message ?: t.javaClass.simpleName)
            } finally {
                if (_state.value.phase != JobPhase.Idle) {
                    _state.value = _state.value.copy(phase = JobPhase.Finished)
                }
                DownloadService.stop(context)
            }
        }
    }

    fun cancel() {
        if (!isRunning) return
        engine.cancelNow()
        _state.value = _state.value.copy(
            phase = JobPhase.Stopping,
            log = (_state.value.log + "Stopping after the current track…").takeLast(300),
        )
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null, summary = null, log = emptyList())
    }

    private suspend fun runJob(lines: List<String>) {
        val schema = settings.schema.value
        if (schema == null) {
            fail(settings.loadError.value ?: "Config schema is not loaded")
            return
        }

        val parsed = engine.parseSongs(lines).getOrElse {
            fail(it.message ?: "Could not parse the song list")
            return
        }

        val config = settings.buildConfig(schema)
        val validated = engine.validate(config).getOrElse {
            fail(it.message ?: "Invalid configuration")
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

        val result = engine.run(validated, parsed.map { "${it.first} - ${it.second}" }) { event ->
            handleEvent(event)
        }

        importCompleted()

        val summary = if (result.ok) (_state.value.summary ?: result) else result
        _state.value = _state.value.copy(
            message = if (!result.ok) result.error ?: "trackfetch failed" else _state.value.message,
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
        when (event) {
            is EngineEvent.Started -> {
                _state.value = _state.value.copy(
                    phase = JobPhase.Running,
                    total = event.total,
                    log = (_state.value.log + "Started: ${event.total} song(s)").takeLast(300),
                )
            }

            is EngineEvent.TrackStarted -> {
                _state.value = _state.value.copy(
                    current = event.index,
                    tracks = updateTrack(event.index) { it.copy(status = TrackStatus.Running, reason = null) },
                )
            }

            is EngineEvent.TrackFinished -> {
                _state.value = _state.value.copy(
                    current = event.index,
                    tracks = updateTrack(event.index) {
                        it.copy(status = event.status, reason = event.reason)
                    },
                    log = (_state.value.log + buildString {
                        append("[${event.index}/${event.total}] ")
                        append(event.artist).append(" - ").append(event.title).append(": ")
                        append(event.status.name.lowercase())
                        if (!event.reason.isNullOrBlank()) append(" (").append(event.reason).append(')')
                    }).takeLast(300),
                )
                if (event.status == TrackStatus.Done) {
                    scope.launch { importCompleted() }
                }
            }

            is EngineEvent.Finished -> {
                _state.value = _state.value.copy(
                    summary = EngineRunResult(
                        ok = true,
                        error = null,
                        cancelled = event.cancelled,
                        success = event.success,
                        skipped = event.skipped,
                        failed = event.failed,
                        total = event.total,
                    ),
                    log = (_state.value.log + buildString {
                        append("Finished: ")
                        append(event.success).append(" ok, ")
                        append(event.skipped).append(" skipped, ")
                        append(event.failed).append(" failed")
                        if (event.cancelled) append(" (cancelled)")
                    }).takeLast(300),
                )
            }
        }
    }

    private fun updateTrack(index: Int, transform: (TrackItem) -> TrackItem): List<TrackItem> =
        _state.value.tracks.map { if (it.index == index) transform(it) else it }

    private suspend fun importCompleted() = importMutex.withLock {
        val target = output.target(settings.outputTreeUri)
        val results = output.importAll(settings.stagingDir, target)
        if (results.isEmpty()) return@withLock

        val importedNow = synchronized(importedFiles) {
            results.count { it.ok && importedFiles.add(it.file.name) }
        }
        val failures = results.filterNot { it.ok }
        _state.value = _state.value.copy(
            imported = _state.value.imported + importedNow,
            log = (_state.value.log + failures.map { "Could not save ${it.file.name}: ${it.error}" }).takeLast(300),
        )
    }

    private fun fail(message: String) {
        _state.value = _state.value.copy(message = message, phase = JobPhase.Finished)
        DownloadService.stop(context)
    }
}
