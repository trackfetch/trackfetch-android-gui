package com.trackfetch.android

import android.content.Context
import com.trackfetch.android.data.HistoryRepository
import com.trackfetch.android.data.OutputRepository
import com.trackfetch.android.data.SecretStore
import com.trackfetch.android.data.SettingsRepository
import com.trackfetch.android.engine.PythonEngine
import com.trackfetch.android.engine.NativeTools
import com.trackfetch.android.engine.YtDlpUpdater
import com.trackfetch.android.job.DownloadController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Process-wide singletons wired once in [TrackFetchApplication]. */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val engine = PythonEngine()
    val nativeTools = NativeTools(appContext)
    val secrets = SecretStore(appContext)
    private val prefs = appContext.getSharedPreferences("trackfetch", Context.MODE_PRIVATE)
    val settings = SettingsRepository(appContext, engine, secrets, prefs)
    val output = OutputRepository(appContext)
    val history = HistoryRepository(appContext)
    val ytdlp = YtDlpUpdater(appContext)

    val downloads = DownloadController(
        appContext,
        engine,
        settings,
        output,
        history,
        nativeTools,
        scope,
    )

    sealed interface BootState {
        data object Loading : BootState
        data object Ready : BootState
        data class Error(val message: String) : BootState
    }

    private val _boot = MutableStateFlow<BootState>(BootState.Loading)
    val boot: StateFlow<BootState> = _boot.asStateFlow()

    fun bootstrap() {
        scope.launch {
            try {
                nativeTools.prepareShims()
                engine.initialize(nativeTools.environment()).onFailure {
                    _boot.value = BootState.Error("Python runtime failed: ${it.message}")
                    return@launch
                }

                settings.load()
                history.load()

                activateInstalledYtdlp()

                val schemaError = settings.loadError.value
                if (settings.schema.value == null) {
                    _boot.value = BootState.Error(schemaError ?: "Could not read the trackfetch config schema")
                    return@launch
                }

                _boot.value = BootState.Ready

                // Non-blocking bundled-code update attempt at startup.
                if (ytdlp.enabled) {
                    when (val outcome = ytdlp.update()) {
                        is YtDlpUpdater.Outcome.Updated -> activateInstalledYtdlp()
                        else -> Unit
                    }
                }
            } catch (t: Throwable) {
                _boot.value = BootState.Error(t.message ?: t.javaClass.simpleName)
            }
        }
    }

    suspend fun activateInstalledYtdlp() {
        if (!ytdlp.enabled || !ytdlp.hasInstalledCopy()) return
        val result = engine.activateYtdlpUpdate(ytdlp.installRoot.absolutePath)
        if (result.isFailure) {
            ytdlp.discardInstalledCopy()
        }
    }
}
