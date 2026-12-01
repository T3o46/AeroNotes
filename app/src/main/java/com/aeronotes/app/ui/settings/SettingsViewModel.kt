package com.aeronotes.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aeronotes.app.ai.GeminiClient
import com.aeronotes.app.ai.GeminiModelOption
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
    val liveModels: List<GeminiModelOption> = emptyList(),
    val isLoadingModels: Boolean = false,
    val modelsFetchMessage: String? = null,
    val updateState: UpdateUiState = UpdateUiState.Idle
)

class SettingsViewModel(
    private val prefs: UserPreferencesRepository,
    private val geminiClient: GeminiClient,
    val appUpdater: AppUpdater
) : ViewModel() {

    private val isTesting = MutableStateFlow(false)
    private val testResult = MutableStateFlow<Pair<Boolean, String>?>(null)
    private val liveModels = MutableStateFlow<List<GeminiModelOption>>(emptyList())
    private val isLoadingModels = MutableStateFlow(false)
    private val modelsFetchMessage = MutableStateFlow<String?>(null)
    private val updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)

    private data class ModelsState(
        val live: List<GeminiModelOption>,
        val loading: Boolean,
        val msg: String?
    )

    private val modelsStateFlow = combine(
        liveModels,
        isLoadingModels,
        modelsFetchMessage
    ) { live, loading, msg -> ModelsState(live, loading, msg) }

    val uiState: StateFlow<SettingsUiState> = combine(
        prefs.settings,
        isTesting,
        testResult,
        modelsStateFlow,
        updateState
    ) { settings, testing, res, modState, upd ->
        SettingsUiState(
            settings = settings,
            isTestingConnection = testing,
            connectionTestResult = res?.second,
            connectionTestSuccess = res?.first,
            liveModels = modState.live,
            isLoadingModels = modState.loading,
            modelsFetchMessage = modState.msg,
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
            result.onSuccess { res ->
                prefs.recordTokenUsage(model, res.usage)
                testResult.value = true to res.message
            }.onFailure { err ->
                testResult.value = false to (err.message ?: "Connection failed")
            }
            isTesting.value = false
        }
    }

    fun fetchLiveModels(apiKey: String) {
        viewModelScope.launch {
            isLoadingModels.value = true
            modelsFetchMessage.value = null
            prefs.updateApiKey(apiKey)
            val result = geminiClient.listAvailableModels(apiKey)
            result.onSuccess { models ->
                liveModels.value = models
                modelsFetchMessage.value = "Loaded ${models.size} live models from Gemini API."
            }.onFailure { err ->
                modelsFetchMessage.value = err.message ?: "Could not fetch live models."
            }
            isLoadingModels.value = false
        }
    }

    fun resetTokenUsage(modelId: String? = null) {
        viewModelScope.launch {
            prefs.resetTokenUsage(modelId)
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
