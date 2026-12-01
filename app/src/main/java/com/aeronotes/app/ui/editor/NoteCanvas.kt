package com.aeronotes.app.ui.editor

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as ComposeStroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aeronotes.app.data.model.DrawingTool
import com.aeronotes.app.data.model.PageContent
import com.aeronotes.app.data.model.PaperTemplate
import com.aeronotes.app.data.model.PinnedAiCard
import com.aeronotes.app.data.model.Stroke
import com.aeronotes.app.data.model.StrokePoint
import com.aeronotes.app.data.repo.PdfStorageManager
import com.aeronotes.app.math.MathFormulaView
import com.aeronotes.app.math.RichMathText
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun NoteCanvas(
    pageId: String,
    pageWidth: Float,
    pageHeight: Float,
    template: PaperTemplate,
    pdfPath: String?,
    pdfPageIndex: Int?,
    pdfManager: PdfStorageManager,
    pageContent: PageContent,
    activeTool: DrawingTool,
    penColorArgb: Long,
    penWidth: Float,
    highlighterColorArgb: Long,
    highlighterWidth: Float,
    palmRejectionEnabled: Boolean,
    activeLassoHighlightRect: RectF?,
    zoom: Float,
    panOffset: Offset,
    onZoomPanChange: (Float, Offset) -> Unit,
    onCommitStroke: (List<StrokePoint>) -> Unit,
    onEraseAt: (StrokePoint) -> Unit,
    onLassoCompleted: (List<StrokePoint>) -> Unit,
    onMovePinnedCard: (String, Float, Float) -> Unit,
    onDeletePinnedCard: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeStrokePoints = remember { mutableStateListOf<StrokePoint>() }
    val activeLassoPoints = remember { mutableStateListOf<StrokePoint>() }
    var isDrawingLive by remember { mutableStateOf(false) }

    var pdfBitmap by remember(pdfPath, pdfPageIndex) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(pdfPath, pdfPageIndex) {
        pdfBitmap = if (!pdfPath.isNullOrBlank() && pdfPageIndex != null) {
            pdfManager.renderPage(pdfPath, pdfPageIndex, targetWidthPx = 1500)
        } else null
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFE2E8F0))
            .clipToBounds()
    ) {
        val density = LocalDensity.current
        val viewportWidthPx = with(density) { maxWidth.toPx() }
        val viewportHeightPx = with(density) { maxHeight.toPx() }

        // Fit page width nicely on initial load or page change
        val baseFitScale = remember(viewportWidthPx, pageWidth) {
            if (viewportWidthPx > 0f && pageWidth > 0f) {
                ((viewportWidthPx - 64f) / pageWidth).coerceIn(0.3f, 1.4f)
            } else 0.7f
        }
        val effectiveScale = baseFitScale * zoom

        fun screenToPage(screen: Offset): StrokePoint {
            val px = (screen.x - panOffset.x) / effectiveScale
            val py = (screen.y - panOffset.y) / effectiveScale
            return StrokePoint(px, py, 0.5f)
        }

        // Center page horizontally on first appearance
        var initializedForViewport by remember(pageId, viewportWidthPx) { mutableStateOf(false) }
        LaunchedEffect(pageId, viewportWidthPx) {
            if (!initializedForViewport && viewportWidthPx > 0f) {
                val initialX = ((viewportWidthPx - pageWidth * baseFitScale) * 0.5f).coerceAtLeast(16f)
                onZoomPanChange(1f, Offset(initialX, 24f))
                initializedForViewport = true
            }
        }

        val latestZoom by rememberUpdatedState(zoom)
        val latestPan by rememberUpdatedState(panOffset)
        val latestBaseFitScale by rememberUpdatedState(baseFitScale)
        val latestActiveTool by rememberUpdatedState(activeTool)
        val latestPalmRejection by rememberUpdatedState(palmRejectionEnabled)
        val latestOnZoomPanChange by rememberUpdatedState(onZoomPanChange)
        val latestOnCommitStroke by rememberUpdatedState(onCommitStroke)
        val latestOnEraseAt by rememberUpdatedState(onEraseAt)
        val latestOnLassoCompleted by rememberUpdatedState(onLassoCompleted)

        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(pageId) {
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = true)
                            val pointerType = firstDown.type

                            val isEraserPointer = pointerType == PointerType.Eraser
                            val isFingerPanOnly = latestPalmRejection && pointerType == PointerType.Touch && !isEraserPointer
                            val toolForGesture = if (isEraserPointer) DrawingTool.ERASER else latestActiveTool

                            var isPanZoomGesture = isFingerPanOnly
                            activeStrokePoints.clear()
                            activeLassoPoints.clear()

                            var currentZoom = latestZoom
                            var currentPan = latestPan

                            fun gestureScreenToPage(screen: Offset, pressure: Float): StrokePoint {
                                val scaleNow = latestBaseFitScale * currentZoom
                                val px = (screen.x - currentPan.x) / scaleNow
                                val py = (screen.y - currentPan.y) / scaleNow
                                return StrokePoint(px, py, pressure.coerceIn(0.15f, 1.0f))
                            }

                            if (!isPanZoomGesture) {
                                val startPt = gestureScreenToPage(firstDown.position, firstDown.pressure)
                                when (toolForGesture) {
                                    DrawingTool.PEN, DrawingTool.HIGHLIGHTER -> {
                                        isDrawingLive = true
                                        activeStrokePoints.add(startPt)
                                    }
                                    DrawingTool.AI_LASSO -> {
                                        isDrawingLive = true
                                        activeLassoPoints.add(startPt)
                                    }
                                    DrawingTool.ERASER -> {
                                        latestOnEraseAt(startPt)
                                    }
                                }
                            }

                            while (true) {
                                val event = awaitPointerEvent()
                                val activePointers = event.changes.filter { it.pressed }

                                if (activePointers.size >= 2) {
                                    // Switch to 2-finger pinch-zoom & pan immediately
                                    if (isDrawingLive) {
                                        activeStrokePoints.clear()
                                        activeLassoPoints.clear()
                                        isDrawingLive = false
                                    }
                                    isPanZoomGesture = true
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = true)

                                    val newZoom = (currentZoom * zoomChange).coerceIn(0.45f, 4.0f)
                                    val actualZoomFactor = newZoom / currentZoom
                                    currentPan = (currentPan - centroid) * actualZoomFactor + centroid + panChange
                                    currentZoom = newZoom
                                    latestOnZoomPanChange(currentZoom, currentPan)
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                } else if (activePointers.size == 1) {
                                    val change = activePointers[0]
                                    if (isPanZoomGesture) {
                                        val delta = change.position - change.previousPosition
                                        if (delta != Offset.Zero) {
                                            currentPan += delta
                                            latestOnZoomPanChange(currentZoom, currentPan)
                                        }
                                        if (change.positionChanged()) change.consume()
                                    } else {
                                        val pt = gestureScreenToPage(change.position, change.pressure)
                                        when (toolForGesture) {
                                            DrawingTool.PEN, DrawingTool.HIGHLIGHTER -> {
                                                val last = activeStrokePoints.lastOrNull()
                                                if (last == null || hypot(pt.x - last.x, pt.y - last.y) >= 1.5f) {
                                                    activeStrokePoints.add(pt)
                                                }
                                                change.consume()
                                            }
                                            DrawingTool.AI_LASSO -> {
                                                val last = activeLassoPoints.lastOrNull()
                                                if (last == null || hypot(pt.x - last.x, pt.y - last.y) >= 4f) {
                                                    activeLassoPoints.add(pt)
                                                }
                                                change.consume()
                                            }
                                            DrawingTool.ERASER -> {
                                                latestOnEraseAt(pt)
                                                change.consume()
                                            }
                                        }
                                    }
                                } else {
                                    break
                                }
                            }

                            if (!isPanZoomGesture) {
                                when (toolForGesture) {
                                    DrawingTool.PEN, DrawingTool.HIGHLIGHTER -> {
                                        if (activeStrokePoints.isNotEmpty()) {
                                            latestOnCommitStroke(activeStrokePoints.toList())
                                        }
                                    }
                                    DrawingTool.AI_LASSO -> {
                                        if (activeLassoPoints.size >= 4) {
                                            latestOnLassoCompleted(activeLassoPoints.toList())
                                        }
                                    }
                                    DrawingTool.ERASER -> Unit
                                }
                            }
                            activeStrokePoints.clear()
                            activeLassoPoints.clear()
                            isDrawingLive = false
                        }
                    }
            ) {
                withTransform({
                    translate(left = panOffset.x, top = panOffset.y)
                    scale(scaleX = effectiveScale, scaleY = effectiveScale, pivot = Offset.Zero)
                }) {
                    // Page drop shadow + crisp white paper sheet
                    drawRect(
                        color = Color(0x220F172A),
                        topLeft = Offset(8f, 10f),
                        size = Size(pageWidth, pageHeight)
                    )
                    drawRect(
                        color = Color.White,
                        topLeft = Offset.Zero,
                        size = Size(pageWidth, pageHeight)
                    )

                    // PDF background or Paper template
                    val bmp = pdfBitmap
                    if (bmp != null && !bmp.isRecycled) {
                        drawImage(
                            image = bmp.asImageBitmap(),
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(pageWidth.roundToInt(), pageHeight.roundToInt())
                        )
                    } else {
                        drawPaperTemplate(template, pageWidth, pageHeight)
                    }

                    // Existing saved strokes
                    for (stroke in pageContent.strokes) {
                        drawVectorStroke(stroke)
                    }

                    // Live stroke being drawn
                    if (activeStrokePoints.isNotEmpty()) {
                        val isHl = activeTool == DrawingTool.HIGHLIGHTER
                        drawVectorStroke(
                            Stroke(
                                id = "live",
                                points = activeStrokePoints,
                                colorArgb = if (isHl) highlighterColorArgb else penColorArgb,
                                strokeWidth = if (isHl) highlighterWidth else penWidth,
                                isHighlighter = isHl
                            )
                        )
                    }

                    // Active AI highlight rectangle while AI panel is open
                    if (activeLassoHighlightRect != null) {
                        drawRect(
                            color = Color(0x1806B6D4),
                            topLeft = Offset(activeLassoHighlightRect.left, activeLassoHighlightRect.top),
                            size = Size(activeLassoHighlightRect.width(), activeLassoHighlightRect.height())
                        )
                        drawRect(
                            color = Color(0xFF06B6D4),
                            topLeft = Offset(activeLassoHighlightRect.left, activeLassoHighlightRect.top),
                            size = Size(activeLassoHighlightRect.width(), activeLassoHighlightRect.height()),
                            style = ComposeStroke(
                                width = 2.5f / effectiveScale.coerceAtLeast(0.4f),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                            )
                        )
                    }

                    // Live AI Lasso Path
                    if (activeLassoPoints.size >= 2) {
                        val lassoPath = Path().apply {
                            moveTo(activeLassoPoints[0].x, activeLassoPoints[0].y)
                            for (i in 1 until activeLassoPoints.size) {
                                lineTo(activeLassoPoints[i].x, activeLassoPoints[i].y)
                            }
                        }
                        drawPath(
                            path = lassoPath,
                            color = Color(0xFF06B6D4),
                            style = ComposeStroke(
                                width = 4f / effectiveScale.coerceAtLeast(0.4f),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                            )
                        )
                    }
                }
            }

            // Pinned AI Answer Cards positioned in page space
            pageContent.pinnedCards.forEach { card ->
                val screenX = panOffset.x + card.x * effectiveScale
                val screenY = panOffset.y + card.y * effectiveScale
                val cardWidthDp = with(density) { (card.width * effectiveScale).toDp() }
                PinnedAiCardOverlay(
                    card = card,
                    cardWidthDp = cardWidthDp.coerceIn(220.dp, 540.dp),
                    offsetX = screenX.roundToInt(),
                    offsetY = screenY.roundToInt(),
                    scale = effectiveScale,
                    onDragDelta = { dxScreen, dyScreen ->
                        onMovePinnedCard(card.id, dxScreen / effectiveScale, dyScreen / effectiveScale)
                    },
                    onDelete = { onDeletePinnedCard(card.id) }
                )
            }
        }
    }
}

@Composable
private fun PinnedAiCardOverlay(
    card: PinnedAiCard,
    cardWidthDp: androidx.compose.ui.unit.Dp,
    offsetX: Int,
    offsetY: Int,
    scale: Float,
    onDragDelta: (Float, Float) -> Unit,
    onDelete: () -> Unit
) {
    var expandedSteps by remember(card.id) { mutableStateOf(false) }
    val latestOnDragDelta by rememberUpdatedState(onDragDelta)

    Card(
        modifier = Modifier
            .offset { IntOffset(offsetX, offsetY) }
            .width(cardWidthDp)
            .pointerInput(card.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.pressed } ?: break
                        val d = ch.position - ch.previousPosition
                        if (d != Offset.Zero) {
                            latestOnDragDelta(d.x, d.y)
                        }
                        ch.consume()
                    }
                }
            },
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC))
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.DragIndicator,
                    contentDescription = "Drag",
                    tint = Color(0xFF64748B),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFF06B6D4),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "AI Solution",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    modifier = Modifier.weight(1f)
                )
                if (card.steps.isNotEmpty()) {
                    IconButton(
                        onClick = { expandedSteps = !expandedSteps },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            if (expandedSteps) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Toggle steps",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Remove pinned card",
                        tint = Color(0xFF64748B),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            if (card.answerLatex.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFDBEAFE),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    MathFormulaView(
                        latex = card.answerLatex,
                        fontSize = (16f * scale.coerceIn(0.75f, 1.3f)).sp,
                        color = Color(0xFF0F172A),
                        modifier = Modifier.padding(10.dp)
                    )
                }
            } else if (card.summary.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                RichMathText(
                    text = card.summary,
                    fontSize = (13f * scale.coerceIn(0.8f, 1.2f)).sp,
                    color = Color(0xFF334155)
                )
            }

            if (expandedSteps && card.steps.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    card.steps.forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. ${step.title}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0F172A)
                        )
                        if (step.explanation.isNotBlank()) {
                            RichMathText(
                                text = step.explanation,
                                fontSize = 12.sp,
                                color = Color(0xFF475569)
                            )
                        }
                        if (step.latex.isNotBlank()) {
                            MathFormulaView(
                                latex = step.latex,
                                fontSize = 14.sp,
                                color = Color(0xFF0F172A)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawPaperTemplate(
    template: PaperTemplate,
    pageWidth: Float,
    pageHeight: Float
) {
    when (template) {
        PaperTemplate.BLANK -> Unit
        PaperTemplate.ENGINEERING_GRAPH -> {
            val minor = 32f
            val major = minor * 5f
            val minorColor = Color(0xFFE2E8F0)
            val majorColor = Color(0xFFCBD5E1)
            var x = 0f
            var col = 0
            while (x <= pageWidth) {
                val isMajor = col % 5 == 0
                drawLine(
                    color = if (isMajor) majorColor else minorColor,
                    start = Offset(x, 0f),
                    end = Offset(x, pageHeight),
                    strokeWidth = if (isMajor) 1.5f else 0.9f
                )
                x += minor
                col++
            }
            var y = 0f
            var row = 0
            while (y <= pageHeight) {
                val isMajor = row % 5 == 0
                drawLine(
                    color = if (isMajor) majorColor else minorColor,
                    start = Offset(0f, y),
                    end = Offset(pageWidth, y),
                    strokeWidth = if (isMajor) 1.5f else 0.9f
                )
                y += minor
                row++
            }
            // Engineering margin line
            drawLine(
                color = Color(0xFFFCA5A5),
                start = Offset(110f, 0f),
                end = Offset(110f, pageHeight),
                strokeWidth = 2f
            )
        }
        PaperTemplate.GRID -> {
            val step = 40f
            val lineColor = Color(0xFFE2E8F0)
            var x = step
            while (x < pageWidth) {
                drawLine(lineColor, Offset(x, 0f), Offset(x, pageHeight), strokeWidth = 1.2f)
                x += step
            }
            var y = step
            while (y < pageHeight) {
                drawLine(lineColor, Offset(0f, y), Offset(pageWidth, y), strokeWidth = 1.2f)
                y += step
            }
        }
        PaperTemplate.DOT -> {
            val step = 40f
            val dotColor = Color(0xFF94A3B8)
            var y = step
            while (y < pageHeight) {
                var x = step
                while (x < pageWidth) {
                    drawCircle(dotColor, radius = 2.1f, center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }
        PaperTemplate.LINED -> {
            val step = 52f
            val lineColor = Color(0xFFCBD5E1)
            var y = 140f
            while (y < pageHeight) {
                drawLine(lineColor, Offset(0f, y), Offset(pageWidth, y), strokeWidth = 1.4f)
                y += step
            }
            drawLine(Color(0xFFFCA5A5), Offset(120f, 0f), Offset(120f, pageHeight), strokeWidth = 2f)
        }
    }
}

private fun DrawScope.drawVectorStroke(stroke: Stroke) {
    if (stroke.points.isEmpty()) return
    val baseColor = Color(stroke.colorArgb)
    val color = if (stroke.isHighlighter) baseColor.copy(alpha = 0.36f) else baseColor

    if (stroke.points.size == 1) {
        val p = stroke.points[0]
        drawCircle(color = color, radius = stroke.strokeWidth * 0.5f, center = Offset(p.x, p.y))
        return
    }

    val path = Path()
    val p0 = stroke.points[0]
    path.moveTo(p0.x, p0.y)
    for (i in 1 until stroke.points.size) {
        val prev = stroke.points[i - 1]
        val curr = stroke.points[i]
        val midX = (prev.x + curr.x) * 0.5f
        val midY = (prev.y + curr.y) * 0.5f
        path.quadraticTo(prev.x, prev.y, midX, midY)
    }
    val last = stroke.points.last()
    path.lineTo(last.x, last.y)

    drawPath(
        path = path,
        color = color,
        style = ComposeStroke(
            width = stroke.strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}
