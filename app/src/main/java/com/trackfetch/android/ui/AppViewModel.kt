package com.trackfetch.android.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.trackfetch.android.AppContainer
import com.trackfetch.android.TrackFetchApplication
import com.trackfetch.android.data.RunRecord
import com.trackfetch.android.data.SettingsRepository
import com.trackfetch.android.engine.ToolReport
import com.trackfetch.android.engine.YtDlpInfo
import com.trackfetch.android.engine.YtDlpUpdater
import com.trackfetch.android.job.DownloadController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val container: AppContainer = (application as TrackFetchApplication).container

    val boot: StateFlow<AppContainer.BootState> = container.boot
    val settings: SettingsRepository = container.settings
    val downloads: DownloadController = container.downloads
    val downloadState = container.downloads.state
    val history: StateFlow<List<RunRecord>> = container.history.runs
    val lastRun: StateFlow<RunRecord?> = container.downloads.lastRun

    private val _songText = MutableStateFlow("")
    val songText: StateFlow<String> = _songText.asStateFlow()

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _settingsMessage = MutableStateFlow<String?>(null)
    val settingsMessage: StateFlow<String?> = _settingsMessage.asStateFlow()

    private val _tools = MutableStateFlow<ToolReport?>(null)
    val tools: StateFlow<ToolReport?> = _tools.asStateFlow()

    private val _ytdlp = MutableStateFlow<YtDlpInfo?>(null)
    val ytdlp: StateFlow<YtDlpInfo?> = _ytdlp.asStateFlow()

    private val _aboutBusy = MutableStateFlow(false)
    val aboutBusy: StateFlow<Boolean> = _aboutBusy.asStateFlow()

    private val _aboutMessage = MutableStateFlow<String?>(null)
    val aboutMessage: StateFlow<String?> = _aboutMessage.asStateFlow()

    fun updateSongText(text: String) {
        _songText.value = text
    }

    fun appendSongs(text: String) {
        _songText.value = if (_songText.value.isBlank()) text else _songText.value.trimEnd() + "\n" + text
    }

    fun startDownload() {
        downloads.start(_songText.value.lines())
    }

    fun cancelDownload() = downloads.cancel()

    fun dismissMessage() {
        downloads.clearMessage()
        _settingsMessage.value = null
        _aboutMessage.value = null
    }

    fun saveSettings(values: Map<String, String>) {
        viewModelScope.launch {
            _saving.value = true
            settings.save(values)
                .onSuccess { _settingsMessage.value = "Settings saved" }
                .onFailure { _settingsMessage.value = it.message ?: "Settings rejected by trackfetch" }
            _saving.value = false
        }
    }

    fun resetSettings() {
        settings.resetToDefaults()
        _settingsMessage.value = "Defaults restored (not saved yet)"
    }

    fun clearHistory() {
        viewModelScope.launch { container.history.clear() }
    }

    fun setOutputFolder(uri: String?) {
        settings.setOutputTreeUri(uri)
    }

    fun refreshAbout() {
        viewModelScope.launch {
            _aboutBusy.value = true
            _tools.value = container.engine.toolStatus().getOrNull()
            _ytdlp.value = container.engine.ytdlpStatus().getOrNull()
            _aboutBusy.value = false
        }
    }

    fun updateYtdlp() {
        viewModelScope.launch {
            _aboutBusy.value = true
            when (val outcome = container.ytdlp.update()) {
                is YtDlpUpdater.Outcome.AlreadyCurrent ->
                    _aboutMessage.value = "yt-dlp ${outcome.version} is already current"
                is YtDlpUpdater.Outcome.Updated -> {
                    val activated = withContext(Dispatchers.IO) {
                        container.engine.activateYtdlpUpdate(container.ytdlp.installRoot.absolutePath)
                    }
                    _aboutMessage.value = if (activated.isSuccess) {
                        "yt-dlp updated to ${outcome.version}"
                    } else {
                        "Update installed but could not be activated: ${activated.exceptionOrNull()?.message}. Bundled yt-dlp is used."
                    }
                }
                is YtDlpUpdater.Outcome.Failed ->
                    _aboutMessage.value = "Update failed: ${outcome.message}. Bundled yt-dlp is used."
            }
            _ytdlp.value = container.engine.ytdlpStatus().getOrNull()
            _aboutBusy.value = false
        }
    }

    val runtimeCodeUpdatesEnabled: Boolean get() = container.ytdlp.enabled
}
