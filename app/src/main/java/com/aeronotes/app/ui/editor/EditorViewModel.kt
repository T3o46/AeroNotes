package com.aeronotes.app.ui.editor

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aeronotes.app.ai.CanvasRegionCapturer
import com.aeronotes.app.ai.CaptureResult
import com.aeronotes.app.ai.GeminiClient
import com.aeronotes.app.data.db.NotePageEntity
import com.aeronotes.app.data.db.NotebookEntity
import com.aeronotes.app.data.model.AiFollowUpMessage
import com.aeronotes.app.data.model.AiSolveResponse
import com.aeronotes.app.data.model.AiStudyMode
import com.aeronotes.app.data.model.DrawingTool
import com.aeronotes.app.data.model.PageContent
import com.aeronotes.app.data.model.PageContentSerializer
import com.aeronotes.app.data.model.PaperTemplate
import com.aeronotes.app.data.model.PinnedAiCard
import com.aeronotes.app.data.model.Stroke
import com.aeronotes.app.data.model.StrokePoint
import com.aeronotes.app.data.prefs.UserPreferencesRepository
import com.aeronotes.app.data.prefs.UserSettings
import com.aeronotes.app.data.repo.NotesRepository
import com.aeronotes.app.data.repo.PdfStorageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs
import kotlin.math.hypot

sealed interface AiPanelState {
    data object Hidden : AiPanelState
    data class MissingApiKey(val cropBitmap: Bitmap) : AiPanelState
    data class Loading(val cropBitmap: Bitmap, val mode: AiStudyMode) : AiPanelState
    data class Error(val cropBitmap: Bitmap, val mode: AiStudyMode, val message: String) : AiPanelState
    data class Success(
        val cropBitmap: Bitmap,
        val mode: AiStudyMode,
        val response: AiSolveResponse,
        val followUps: List<AiFollowUpMessage> = emptyList(),
        val isSendingFollowUp: Boolean = false
    ) : AiPanelState
}

data class EditorUiState(
    val notebook: NotebookEntity? = null,
    val pages: List<NotePageEntity> = emptyList(),
    val currentPageIndex: Int = 0,
    val pageContent: PageContent = PageContent(),
    val activeTool: DrawingTool = DrawingTool.PEN,
    val penColorArgb: Long = 0xFF0F172AL,
    val penWidth: Float = 4.5f,
    val highlighterColorArgb: Long = 0xFFFACC15L,
    val highlighterWidth: Float = 26f,
    val palmRejectionEnabled: Boolean = true,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val aiPanel: AiPanelState = AiPanelState.Hidden,
    val activeLassoHighlightRect: RectF? = null,
    val snackbarMessage: String? = null
) {
    val currentPage: NotePageEntity? get() = pages.getOrNull(currentPageIndex)
}

class EditorViewModel(
    private val notebookId: String,
    private val repo: NotesRepository,
    private val pdfManager: PdfStorageManager,
    private val prefs: UserPreferencesRepository,
    private val geminiClient: GeminiClient
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var userSettings = UserSettings()
    private var loadedPageId: String? = null
    private var pendingPageIdToSelect: String? = null
    private var isAddingPage = false
    private val undoStack = ArrayDeque<PageContent>()
    private val redoStack = ArrayDeque<PageContent>()
    private var saveJob: Job? = null
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastCapture: CaptureResult? = null
    private var aiJob: Job? = null

    init {
        viewModelScope.launch {
            prefs.settings.collectLatest { settings ->
                val firstLoad = userSettings.geminiApiKey.isEmpty() && settings.geminiApiKey.isNotEmpty()
                userSettings = settings
                _uiState.update { it.copy(palmRejectionEnabled = settings.palmRejectionEnabled) }
                if (firstLoad && _uiState.value.aiPanel is AiPanelState.MissingApiKey && lastCapture != null) {
                    runAiOnLastCapture(settings.defaultStudyMode)
                }
            }
        }
        viewModelScope.launch {
            repo.observeNotebook(notebookId).collectLatest { nb ->
                _uiState.update { it.copy(notebook = nb) }
            }
        }
        viewModelScope.launch {
            repo.observePages(notebookId).collectLatest { pages ->
                if (pages.isEmpty()) {
                    loadedPageId = null
                    _uiState.update { it.copy(pages = emptyList(), currentPageIndex = 0) }
                    return@collectLatest
                }

                val pendingId = pendingPageIdToSelect
                val safeIdx = when {
                    pendingId != null -> {
                        val found = pages.indexOfFirst { it.id == pendingId }
                        if (found >= 0) {
                            pendingPageIdToSelect = null
                            found
                        } else {
                            _uiState.value.currentPageIndex.coerceIn(0, pages.lastIndex)
                        }
                    }
                    loadedPageId != null -> {
                        val found = pages.indexOfFirst { it.id == loadedPageId }
                        if (found >= 0) found
                        else _uiState.value.currentPageIndex.coerceIn(0, pages.lastIndex)
                    }
                    else -> _uiState.value.currentPageIndex.coerceIn(0, pages.lastIndex)
                }

                val targetPage = pages[safeIdx]
                val shouldLoadContent = targetPage.id != loadedPageId
                if (shouldLoadContent) {
                    loadedPageId = targetPage.id
                    undoStack.clear()
                    redoStack.clear()
                    _uiState.update {
                        it.copy(
                            pages = pages,
                            currentPageIndex = safeIdx,
                            pageContent = PageContentSerializer.decode(targetPage.contentJson),
                            canUndo = false,
                            canRedo = false
                        )
                    }
                } else {
                    _uiState.update { it.copy(pages = pages, currentPageIndex = safeIdx) }
                }
            }
        }
    }

    fun selectTool(tool: DrawingTool) {
        _uiState.update { it.copy(activeTool = tool) }
    }

    fun setPenColor(argb: Long) {
        _uiState.update { it.copy(penColorArgb = argb, activeTool = DrawingTool.PEN) }
    }

    fun setPenWidth(width: Float) {
        _uiState.update { it.copy(penWidth = width) }
    }

    fun setHighlighterColor(argb: Long) {
        _uiState.update { it.copy(highlighterColorArgb = argb, activeTool = DrawingTool.HIGHLIGHTER) }
    }

    fun setHighlighterWidth(width: Float) {
        _uiState.update { it.copy(highlighterWidth = width) }
    }

    fun togglePalmRejection() {
        val next = !_uiState.value.palmRejectionEnabled
        _uiState.update { it.copy(palmRejectionEnabled = next) }
        viewModelScope.launch { prefs.updatePalmRejection(next) }
    }

    fun previousPage() {
        switchPage(_uiState.value.currentPageIndex - 1)
    }

    fun nextPage() {
        switchPage(_uiState.value.currentPageIndex + 1)
    }

    fun switchPage(index: Int) {
        val pages = _uiState.value.pages
        if (index !in pages.indices || index == _uiState.value.currentPageIndex) return
        val target = pages[index]
        viewModelScope.launch {
            saveCurrentPageNow()
            loadedPageId = target.id
            undoStack.clear()
            redoStack.clear()
            _uiState.update {
                it.copy(
                    currentPageIndex = index,
                    pageContent = PageContentSerializer.decode(target.contentJson),
                    canUndo = false,
                    canRedo = false,
                    aiPanel = AiPanelState.Hidden,
                    activeLassoHighlightRect = null
                )
            }
        }
    }

    fun addPage() {
        if (isAddingPage) return
        isAddingPage = true
        val currentTemplate = _uiState.value.currentPage?.let { PaperTemplate.fromName(it.template) }
            ?: PaperTemplate.ENGINEERING_GRAPH
        viewModelScope.launch {
            try {
                saveCurrentPageNow()
                val newPage = repo.addBlankPage(notebookId, currentTemplate)
                pendingPageIdToSelect = newPage.id
                val updatedPages = repo.getPages(notebookId)
                val targetIdx = updatedPages.indexOfFirst { it.id == newPage.id }
                    .takeIf { it >= 0 }
                    ?: updatedPages.lastIndex.coerceAtLeast(0)
                loadedPageId = newPage.id
                undoStack.clear()
                redoStack.clear()
                _uiState.update {
                    it.copy(
                        pages = updatedPages,
                        currentPageIndex = targetIdx,
                        pageContent = PageContent(),
                        canUndo = false,
                        canRedo = false,
                        aiPanel = AiPanelState.Hidden,
                        activeLassoHighlightRect = null,
                        snackbarMessage = "Added Page ${targetIdx + 1}"
                    )
                }
            } finally {
                isAddingPage = false
            }
        }
    }

    fun deleteCurrentPage() {
        val page = _uiState.value.currentPage ?: return
        if (_uiState.value.pages.size <= 1) {
            showSnackbar("Cannot delete the only page in the notebook.")
            return
        }
        viewModelScope.launch {
            saveJob?.cancel()
            loadedPageId = null
            repo.deletePage(notebookId, page.id)
        }
    }

    fun setPageTemplate(template: PaperTemplate) {
        val page = _uiState.value.currentPage ?: return
        viewModelScope.launch {
            repo.updatePageTemplate(notebookId, page.id, template)
        }
    }

    fun commitStroke(points: List<StrokePoint>) {
        if (points.isEmpty()) return
        val state = _uiState.value
        val isHighlighter = state.activeTool == DrawingTool.HIGHLIGHTER
        val newStroke = Stroke(
            id = UUID.randomUUID().toString(),
            points = points,
            colorArgb = if (isHighlighter) state.highlighterColorArgb else state.penColorArgb,
            strokeWidth = if (isHighlighter) state.highlighterWidth else state.penWidth,
            isHighlighter = isHighlighter
        )
        pushUndoAndUpdate { content ->
            content.copy(strokes = content.strokes + newStroke)
        }
    }

    fun eraseAt(point: StrokePoint, radius: Float = 24f) {
        val currentStrokes = _uiState.value.pageContent.strokes
        val remaining = currentStrokes.filterNot { stroke ->
            strokeNearPoint(stroke, point, radius + stroke.strokeWidth * 0.5f)
        }
        if (remaining.size != currentStrokes.size) {
            pushUndoAndUpdate { content -> content.copy(strokes = remaining) }
        }
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_uiState.value.pageContent)
        _uiState.update {
            it.copy(
                pageContent = prev,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        scheduleSave()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_uiState.value.pageContent)
        _uiState.update {
            it.copy(
                pageContent = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        scheduleSave()
    }

    fun onLassoCompleted(lassoPoints: List<StrokePoint>) {
        val page = _uiState.value.currentPage ?: return
        val notebook = _uiState.value.notebook
        if (lassoPoints.size < 6) {
            showSnackbar("Draw a larger circle around the equation or matrix.")
            return
        }

        viewModelScope.launch {
            val capture = CanvasRegionCapturer.captureLassoRegion(
                lassoPoints = lassoPoints,
                strokes = _uiState.value.pageContent.strokes,
                pageWidth = page.widthPx,
                pageHeight = page.heightPx,
                pdfPath = notebook?.pdfFilePath,
                pdfPageIndex = page.pdfPageIndex,
                pdfManager = pdfManager
            )
            if (capture == null) {
                showSnackbar("Circle a larger region to ask AeroNotes AI.")
                return@launch
            }
            lastCapture = capture
            _uiState.update { it.copy(activeLassoHighlightRect = capture.cropRectPage) }

            if (userSettings.geminiApiKey.isBlank()) {
                _uiState.update { it.copy(aiPanel = AiPanelState.MissingApiKey(capture.bitmap)) }
                return@launch
            }

            runAiOnLastCapture(userSettings.defaultStudyMode)
        }
    }

    fun switchAiMode(mode: AiStudyMode) {
        if (lastCapture == null) return
        if (userSettings.geminiApiKey.isBlank()) {
            _uiState.update { it.copy(aiPanel = AiPanelState.MissingApiKey(lastCapture!!.bitmap)) }
            return
        }
        runAiOnLastCapture(mode)
    }

    fun retryLastAi() {
        val mode = when (val panel = _uiState.value.aiPanel) {
            is AiPanelState.Error -> panel.mode
            is AiPanelState.Success -> panel.mode
            is AiPanelState.Loading -> panel.mode
            else -> userSettings.defaultStudyMode
        }
        runAiOnLastCapture(mode)
    }

    fun askFollowUp(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return
        val capture = lastCapture ?: return
        val current = _uiState.value.aiPanel as? AiPanelState.Success ?: return

        _uiState.update {
            it.copy(aiPanel = current.copy(isSendingFollowUp = true))
        }

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            val result = geminiClient.solveRegion(
                apiKey = userSettings.geminiApiKey,
                model = userSettings.geminiModel,
                imageBase64 = capture.base64Image,
                mimeType = capture.mimeType,
                mode = current.mode,
                aerospaceContext = userSettings.aerospaceContext,
                followUpHistory = current.followUps + AiFollowUpMessage("Initial request", current.response),
                followUpQuestion = trimmed
            )
            result.onSuccess { reply ->
                prefs.recordTokenUsage(userSettings.geminiModel, reply.usage)
                _uiState.update {
                    it.copy(
                        aiPanel = current.copy(
                            followUps = current.followUps + AiFollowUpMessage(trimmed, reply),
                            isSendingFollowUp = false
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        aiPanel = current.copy(isSendingFollowUp = false),
                        snackbarMessage = err.message ?: "Follow-up failed"
                    )
                }
            }
        }
    }

    fun insertAnswerOntoCanvas() {
        val panel = _uiState.value.aiPanel as? AiPanelState.Success ?: return
        val page = _uiState.value.currentPage ?: return
        val crop = lastCapture?.cropRectPage

        val cardWidth = 460f
        val targetX = if (crop != null) {
            if (crop.right + 30f + cardWidth <= page.widthPx) crop.right + 28f
            else (crop.left).coerceIn(32f, (page.widthPx - cardWidth - 32f).coerceAtLeast(32f))
        } else 80f

        val targetY = if (crop != null) {
            if (crop.right + 30f + cardWidth <= page.widthPx) crop.top.coerceIn(32f, page.heightPx - 240f)
            else (crop.bottom + 24f).coerceIn(32f, page.heightPx - 240f)
        } else 120f

        val pinned = PinnedAiCard(
            id = UUID.randomUUID().toString(),
            x = targetX,
            y = targetY,
            width = cardWidth,
            recognizedLatex = panel.response.recognizedLatex,
            answerLatex = panel.response.answerLatex,
            summary = panel.response.plainSummary,
            steps = panel.response.steps,
            modeName = panel.mode.name
        )

        pushUndoAndUpdate { content ->
            content.copy(pinnedCards = content.pinnedCards + pinned)
        }
        showSnackbar("Pinned AI answer onto page")
    }

    fun movePinnedCard(cardId: String, dxPage: Float, dyPage: Float) {
        val page = _uiState.value.currentPage ?: return
        _uiState.update { state ->
            val updated = state.pageContent.pinnedCards.map { card ->
                if (card.id == cardId) {
                    card.copy(
                        x = (card.x + dxPage).coerceIn(16f, (page.widthPx - card.width - 16f).coerceAtLeast(16f)),
                        y = (card.y + dyPage).coerceIn(16f, (page.heightPx - 160f).coerceAtLeast(16f))
                    )
                } else card
            }
            state.copy(pageContent = state.pageContent.copy(pinnedCards = updated))
        }
        scheduleSave()
    }

    fun deletePinnedCard(cardId: String) {
        pushUndoAndUpdate { content ->
            content.copy(pinnedCards = content.pinnedCards.filterNot { it.id == cardId })
        }
    }

    fun dismissAiPanel() {
        aiJob?.cancel()
        _uiState.update {
            it.copy(
                aiPanel = AiPanelState.Hidden,
                activeLassoHighlightRect = null
            )
        }
    }

    fun showSnackbar(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun runAiOnLastCapture(mode: AiStudyMode) {
        val capture = lastCapture ?: return
        aiJob?.cancel()
        _uiState.update {
            it.copy(aiPanel = AiPanelState.Loading(capture.bitmap, mode))
        }
        aiJob = viewModelScope.launch {
            val res = geminiClient.solveRegion(
                apiKey = userSettings.geminiApiKey,
                model = userSettings.geminiModel,
                imageBase64 = capture.base64Image,
                mimeType = capture.mimeType,
                mode = mode,
                aerospaceContext = userSettings.aerospaceContext
            )
            res.onSuccess { solved ->
                prefs.recordTokenUsage(userSettings.geminiModel, solved.usage)
                _uiState.update {
                    it.copy(aiPanel = AiPanelState.Success(capture.bitmap, mode, solved))
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        aiPanel = AiPanelState.Error(
                            cropBitmap = capture.bitmap,
                            mode = mode,
                            message = err.message ?: "Failed to contact Gemini API."
                        )
                    )
                }
            }
        }
    }

    private fun pushUndoAndUpdate(transform: (PageContent) -> PageContent) {
        val current = _uiState.value.pageContent
        val next = transform(current)
        undoStack.addLast(current)
        if (undoStack.size > 50) undoStack.removeFirst()
        redoStack.clear()
        _uiState.update {
            it.copy(
                pageContent = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
        scheduleSave()
    }

    private fun scheduleSave() {
        val pageId = loadedPageId ?: return
        val content = _uiState.value.pageContent
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(400)
            repo.savePageContent(notebookId, pageId, content)
        }
    }

    private suspend fun saveCurrentPageNow() {
        val pageId = loadedPageId ?: return
        val content = _uiState.value.pageContent
        saveJob?.cancel()
        repo.savePageContent(notebookId, pageId, content)
    }

    fun flushSaveImmediate() {
        val pageId = loadedPageId ?: return
        val content = _uiState.value.pageContent
        saveJob?.cancel()
        persistScope.launch {
            repo.savePageContent(notebookId, pageId, content)
        }
    }

    private fun strokeNearPoint(stroke: Stroke, pt: StrokePoint, threshold: Float): Boolean {
        if (stroke.points.isEmpty()) return false
        for (p in stroke.points) {
            if (abs(p.x - pt.x) <= threshold && abs(p.y - pt.y) <= threshold) {
                if (hypot(p.x - pt.x, p.y - pt.y) <= threshold) return true
            }
        }
        return false
    }

    override fun onCleared() {
        flushSaveImmediate()
        super.onCleared()
    }

    companion object {
        fun factory(
            notebookId: String,
            repo: NotesRepository,
            pdfManager: PdfStorageManager,
            prefs: UserPreferencesRepository,
            geminiClient: GeminiClient
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                EditorViewModel(notebookId, repo, pdfManager, prefs, geminiClient) as T
        }
    }
}
