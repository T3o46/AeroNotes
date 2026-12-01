package com.aeronotes.app.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aeronotes.app.data.db.CourseFolderEntity
import com.aeronotes.app.data.db.NotebookWithCount
import com.aeronotes.app.data.model.PaperTemplate
import com.aeronotes.app.data.prefs.UserPreferencesRepository
import com.aeronotes.app.data.repo.NotesRepository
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

data class LibraryUiState(
    val folders: List<CourseFolderEntity> = emptyList(),
    val notebooks: List<NotebookWithCount> = emptyList(),
    val selectedFolderId: String? = null,
    val searchQuery: String = "",
    val hasApiKey: Boolean = false,
    val isImportingPdf: Boolean = false,
    val errorMessage: String? = null,
    val availableUpdate: ReleaseInfo? = null,
    val isDownloadingUpdate: Boolean = false,
    val updateDownloadProgress: Float? = null,
    val readyApkFile: File? = null,
    val updateError: String? = null
)

class LibraryViewModel(
    private val repo: NotesRepository,
    prefs: UserPreferencesRepository,
    val appUpdater: AppUpdater
) : ViewModel() {

    private val selectedFolderId = MutableStateFlow<String?>(null)
    private val searchQuery = MutableStateFlow("")
    private val isImportingPdf = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)

    private val availableUpdate = MutableStateFlow<ReleaseInfo?>(null)
    private val isDownloadingUpdate = MutableStateFlow(false)
    private val updateDownloadProgress = MutableStateFlow<Float?>(null)
    private val readyApkFile = MutableStateFlow<File?>(null)
    private val updateError = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            val res = appUpdater.checkForUpdate()
            if (res is UpdateCheckResult.UpdateAvailable) {
                availableUpdate.value = res.release
            }
        }
    }

    private data class UpdateBannerState(
        val release: ReleaseInfo?,
        val downloading: Boolean,
        val progress: Float?,
        val readyFile: File?,
        val error: String?
    )

    private val updateBannerFlow = combine(
        availableUpdate,
        isDownloadingUpdate,
        updateDownloadProgress,
        readyApkFile,
        updateError
    ) { rel, dl, prog, file, err ->
        UpdateBannerState(rel, dl, prog, file, err)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        repo.observeFolders(),
        repo.observeNotebooks(),
        selectedFolderId,
        searchQuery,
        prefs.settings
    ) { folders, notebooks, folderId, query, settings ->
        val filtered = notebooks.filter { nb ->
            val matchesFolder = folderId == null || nb.folderId == folderId
            val matchesQuery = query.isBlank() || nb.title.contains(query.trim(), ignoreCase = true)
            matchesFolder && matchesQuery
        }
        LibraryUiState(
            folders = folders,
            notebooks = filtered,
            selectedFolderId = folderId,
            searchQuery = query,
            hasApiKey = settings.geminiApiKey.isNotBlank()
        )
    }.combine(isImportingPdf) { state, importing ->
        state.copy(isImportingPdf = importing)
    }.combine(errorMessage) { state, err ->
        state.copy(errorMessage = err)
    }.combine(updateBannerFlow) { state, upd ->
        state.copy(
            availableUpdate = upd.release,
            isDownloadingUpdate = upd.downloading,
            updateDownloadProgress = upd.progress,
            readyApkFile = upd.readyFile,
            updateError = upd.error
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun selectFolder(folderId: String?) {
        selectedFolderId.value = folderId
    }

    fun updateSearch(query: String) {
        searchQuery.value = query
    }

    fun createFolder(name: String, colorHex: Long) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repo.createFolder(name, colorHex)
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            if (selectedFolderId.value == folderId) selectedFolderId.value = null
            repo.deleteFolder(folderId)
        }
    }

    fun createNotebook(
        title: String,
        folderId: String?,
        template: PaperTemplate,
        coverColorHex: Long,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val nb = repo.createNotebook(title, folderId, template, coverColorHex)
            onCreated(nb.id)
        }
    }

    fun importPdf(
        uri: Uri,
        displayTitle: String,
        folderId: String?,
        onImported: (String) -> Unit
    ) {
        viewModelScope.launch {
            isImportingPdf.value = true
            errorMessage.value = null
            try {
                val nb = repo.importPdfAsNotebook(uri, displayTitle, folderId)
                onImported(nb.id)
            } catch (t: Throwable) {
                errorMessage.value = t.message ?: "Failed to import PDF"
            } finally {
                isImportingPdf.value = false
            }
        }
    }

    fun renameNotebook(notebookId: String, newTitle: String) {
        viewModelScope.launch { repo.renameNotebook(notebookId, newTitle) }
    }

    fun moveNotebook(notebookId: String, folderId: String?) {
        viewModelScope.launch { repo.moveNotebook(notebookId, folderId) }
    }

    fun deleteNotebook(notebookId: String) {
        viewModelScope.launch { repo.deleteNotebook(notebookId) }
    }

    fun clearError() {
        errorMessage.value = null
    }

    fun dismissUpdateBanner() {
        availableUpdate.value = null
    }

    fun downloadAvailableUpdate(onReady: (File) -> Unit) {
        val existing = readyApkFile.value
        if (existing != null && existing.exists()) {
            onReady(existing)
            return
        }
        val rel = availableUpdate.value ?: return
        viewModelScope.launch {
            isDownloadingUpdate.value = true
            updateDownloadProgress.value = null
            updateError.value = null
            val res = appUpdater.downloadApk(rel) { downloaded, total ->
                if (total > 0) {
                    updateDownloadProgress.value = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                }
            }
            isDownloadingUpdate.value = false
            res.onSuccess { file ->
                readyApkFile.value = file
                onReady(file)
            }.onFailure { err ->
                updateError.value = err.message ?: "Update download failed"
            }
        }
    }

    companion object {
        fun factory(
            repo: NotesRepository,
            prefs: UserPreferencesRepository,
            appUpdater: AppUpdater
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                LibraryViewModel(repo, prefs, appUpdater) as T
        }
    }
}
