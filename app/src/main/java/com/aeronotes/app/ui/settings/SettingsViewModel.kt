package com.aeronotes.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aeronotes.app.ai.GeminiClient
import com.aeronotes.app.data.model.AiStudyMode
import com.aeronotes.app.data.prefs.UserPreferencesRepository
import com.aeronotes.app.data.prefs.UserSettings
import com.aeronotes.app.updater.AppUpdater
import com.aeronotes.app.updater.ReleaseInfo
import com.aeronotes.app.updater.UpdateCheckResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val latestVersion: String) : UpdateUiState
    data object NoReleases : UpdateUiState
    data class Available(val release: ReleaseInfo) : UpdateUiState
    data class Downloading(
        val release: ReleaseInfo,
        val progressFraction: Float?,
        val downloadedMb: Float,
        val totalMb: Float?
    ) : UpdateUiState
    data class ReadyToInstall(val release: ReleaseInfo, val apkFile: File) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val isTestingConnection: Boolean = false,
    val connectionTestResult: String? = null,
    val connectionTestSuccess: Boolean? = null,
    val updateState: UpdateUiState = UpdateUiState.Idle
)

class SettingsViewModel(
    private val prefs: UserPreferencesRepository,
    private val geminiClient: GeminiClient,
    val appUpdater: AppUpdater
) : ViewModel() {

    private val isTesting = MutableStateFlow(false)
    private val testResult = MutableStateFlow<Pair<Boolean, String>?>(null)
    private val updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)

    val uiState: StateFlow<SettingsUiState> = combine(
        prefs.settings,
        isTesting,
        testResult,
        updateState
    ) { settings, testing, res, upd ->
        SettingsUiState(
            settings = settings,
            isTestingConnection = testing,
            connectionTestResult = res?.second,
            connectionTestSuccess = res?.first,
            updateState = upd
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun saveApiKey(key: String) {
        viewModelScope.launch {
            prefs.updateApiKey(key)
            testResult.value = null
        }
    }

    fun saveModel(model: String) {
        viewModelScope.launch {
            prefs.updateModel(model)
            testResult.value = null
        }
    }

    fun saveDefaultStudyMode(mode: AiStudyMode) {
        viewModelScope.launch { prefs.updateDefaultStudyMode(mode) }
    }

    fun savePalmRejection(enabled: Boolean) {
        viewModelScope.launch { prefs.updatePalmRejection(enabled) }
    }

    fun saveAerospaceContext(text: String) {
        viewModelScope.launch { prefs.updateAerospaceContext(text) }
    }

    fun testConnection(apiKey: String, model: String) {
        viewModelScope.launch {
            isTesting.value = true
            testResult.value = null
            prefs.updateApiKey(apiKey)
            prefs.updateModel(model)
            val result = geminiClient.testConnection(apiKey, model)
            result.onSuccess { msg ->
                testResult.value = true to msg
            }.onFailure { err ->
                testResult.value = false to (err.message ?: "Connection failed")
            }
            isTesting.value = false
        }
    }

    fun checkForUpdates() {
        viewModelScope.launch {
            updateState.value = UpdateUiState.Checking
            when (val res = appUpdater.checkForUpdate()) {
                is UpdateCheckResult.UpToDate ->
                    updateState.value = UpdateUiState.UpToDate(res.latestVersion)
                is UpdateCheckResult.NoReleasesYet ->
                    updateState.value = UpdateUiState.NoReleases
                is UpdateCheckResult.UpdateAvailable ->
                    updateState.value = UpdateUiState.Available(res.release)
                is UpdateCheckResult.Error ->
                    updateState.value = UpdateUiState.Error(res.message)
            }
        }
    }

    fun downloadAndInstallUpdate(onInstallReady: (File) -> Unit) {
        val release = when (val cur = updateState.value) {
            is UpdateUiState.Available -> cur.release
            is UpdateUiState.ReadyToInstall -> {
                onInstallReady(cur.apkFile)
                return
            }
            else -> return
        }
        viewModelScope.launch {
            updateState.value = UpdateUiState.Downloading(release, null, 0f, null)
            val result = appUpdater.downloadApk(release) { downloaded, total ->
                val dlMb = downloaded / (1024f * 1024f)
                val totMb = if (total > 0) total / (1024f * 1024f) else null
                val frac = if (total > 0) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
                updateState.value = UpdateUiState.Downloading(release, frac, dlMb, totMb)
            }
            result.onSuccess { file ->
                updateState.value = UpdateUiState.ReadyToInstall(release, file)
                onInstallReady(file)
            }.onFailure { err ->
                updateState.value = UpdateUiState.Error(err.message ?: "Download failed")
            }
        }
    }

    companion object {
        fun factory(
            prefs: UserPreferencesRepository,
            geminiClient: GeminiClient,
            appUpdater: AppUpdater
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SettingsViewModel(prefs, geminiClient, appUpdater) as T
        }
    }
}
