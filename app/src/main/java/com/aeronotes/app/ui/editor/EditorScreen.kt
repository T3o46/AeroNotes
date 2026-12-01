package com.aeronotes.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aeronotes.app.data.model.PaperTemplate
import com.aeronotes.app.data.repo.PdfStorageManager

@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    pdfManager: PdfStorageManager,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showPageRail by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.flushSaveImmediate() }
    }

    val currentPage = state.currentPage
    val currentTemplate = currentPage?.let { PaperTemplate.fromName(it.template) } ?: PaperTemplate.ENGINEERING_GRAPH

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            EditorToolbar(
                notebookTitle = state.notebook?.title ?: "Notebook",
                activeTool = state.activeTool,
                penColorArgb = state.penColorArgb,
                penWidth = state.penWidth,
                highlighterColorArgb = state.highlighterColorArgb,
                highlighterWidth = state.highlighterWidth,
                palmRejectionEnabled = state.palmRejectionEnabled,
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                currentPageIndex = state.currentPageIndex,
                pageCount = state.pages.size.coerceAtLeast(1),
                currentTemplate = currentTemplate,
                isPdfNotebook = state.notebook?.pdfFilePath != null,
                zoom = zoom,
                onBack = {
                    viewModel.flushSaveImmediate()
                    onBack()
                },
                onTogglePageRail = { showPageRail = !showPageRail },
                onSelectTool = viewModel::selectTool,
                onSelectPenColor = viewModel::setPenColor,
                onChangePenWidth = viewModel::setPenWidth,
                onSelectHighlighterColor = viewModel::setHighlighterColor,
                onChangeHighlighterWidth = viewModel::setHighlighterWidth,
                onTogglePalmRejection = viewModel::togglePalmRejection,
                onSelectTemplate = viewModel::setPageTemplate,
                onUndo = viewModel::undo,
                onRedo = viewModel::redo,
                onPreviousPage = viewModel::previousPage,
                onNextPage = viewModel::nextPage,
                onAddPage = viewModel::addPage,
                onResetZoom = {
                    zoom = 1f
                    panOffset = Offset(32f, 24f)
                },
                onOpenSettings = onOpenSettings
            )
        }
    ) { padding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (showPageRail) {
                Surface(
                    modifier = Modifier
                        .width(170.dp)
                        .fillMaxHeight(),
                    tonalElevation = 2.dp
                ) {
                    Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                        Text(
                            "Pages (${state.pages.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(state.pages, key = { _, p -> p.id }) { idx, page ->
                                val isSel = idx == state.currentPageIndex
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSel) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .border(
                                            width = if (isSel) 2.dp else 0.dp,
                                            color = if (isSel) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { viewModel.switchPage(idx) }
                                        .padding(horizontal = 10.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Page ${idx + 1}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isSel && state.pages.size > 1) {
                                        IconButton(
                                            onClick = viewModel::deleteCurrentPage,
                                            modifier = Modifier.size(22.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Delete page",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = viewModel::addPage,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Page")
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.fillMaxHeight().width(1.dp))
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                if (currentPage != null) {
                    NoteCanvas(
                        pageId = currentPage.id,
                        pageWidth = currentPage.widthPx,
                        pageHeight = currentPage.heightPx,
                        template = currentTemplate,
                        pdfPath = state.notebook?.pdfFilePath,
                        pdfPageIndex = currentPage.pdfPageIndex,
                        pdfManager = pdfManager,
                        pageContent = state.pageContent,
                        activeTool = state.activeTool,
                        penColorArgb = state.penColorArgb,
                        penWidth = state.penWidth,
                        highlighterColorArgb = state.highlighterColorArgb,
                        highlighterWidth = state.highlighterWidth,
                        palmRejectionEnabled = state.palmRejectionEnabled,
                        activeLassoHighlightRect = state.activeLassoHighlightRect,
                        zoom = zoom,
                        panOffset = panOffset,
                        onZoomPanChange = { z, p ->
                            zoom = z
                            panOffset = p
                        },
                        onCommitStroke = viewModel::commitStroke,
                        onEraseAt = viewModel::eraseAt,
                        onLassoCompleted = viewModel::onLassoCompleted,
                        onMovePinnedCard = viewModel::movePinnedCard,
                        onDeletePinnedCard = viewModel::deletePinnedCard
                    )
                }

                AiResultFloatingCard(
                    state = state.aiPanel,
                    onSwitchMode = viewModel::switchAiMode,
                    onRetry = viewModel::retryLastAi,
                    onOpenSettings = onOpenSettings,
                    onAskFollowUp = viewModel::askFollowUp,
                    onInsertOntoCanvas = viewModel::insertAnswerOntoCanvas,
                    onCopyLatex = { viewModel.showSnackbar("Copied LaTeX to clipboard") },
                    onDismiss = viewModel::dismissAiPanel,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                )
            }
        }
    }
}
