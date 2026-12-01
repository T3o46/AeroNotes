package com.aeronotes.app.math

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MathFormulaView(
    latex: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 18.sp,
    color: Color = Color(0xFF0F172A)
) {
    val node = remember(latex) { LatexParser.parse(latex) }
    Box(
        modifier = modifier.horizontalScroll(rememberScrollState())
    ) {
        MathNodeView(
            node = node,
            fontSize = fontSize,
            color = color
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RichMathText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 15.sp,
    color: Color = Color(0xFF1E293B)
) {
    val segments = remember(text) { LatexParser.parseMixedContent(text) }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val inlineBuffer = mutableListOf<RichMathSegment>()

        @Composable
        fun FlushInlineRow(items: List<RichMathSegment>) {
            if (items.isEmpty()) return
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.Center
            ) {
                items.forEach { seg ->
                    when (seg) {
                        is RichMathSegment.Prose -> {
                            seg.text.split(Regex("(?<=\\s)|(?=\\s)")).filter { it.isNotEmpty() }.forEach { word ->
                                Text(
                                    text = word,
                                    fontSize = fontSize,
                                    color = color,
                                    lineHeight = fontSize * 1.4f
                                )
                            }
                        }
                        is RichMathSegment.InlineMath -> {
                            MathNodeView(
                                node = seg.node,
                                fontSize = fontSize,
                                color = color,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )
                        }
                        is RichMathSegment.DisplayMath -> Unit
                    }
                }
            }
        }

        for (seg in segments) {
            if (seg is RichMathSegment.DisplayMath) {
                FlushInlineRow(inlineBuffer.toList())
                inlineBuffer.clear()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    MathNodeView(
                        node = seg.node,
                        fontSize = fontSize * 1.1f,
                        color = color
                    )
                }
            } else {
                inlineBuffer.add(seg)
            }
        }
        FlushInlineRow(inlineBuffer)
    }
}

@Composable
internal fun MathNodeView(
    node: MathNode,
    fontSize: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    forceBold: Boolean = false,
    forceRoman: Boolean = false
) {
    when (node) {
        is MathNode.Row -> {
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically
            ) {
                node.children.forEach { child ->
                    MathNodeView(
                        node = child,
                        fontSize = fontSize,
                        color = color,
                        forceBold = forceBold,
                        forceRoman = forceRoman
                    )
                }
            }
        }
        is MathNode.Text -> {
            val isItalic = node.italic && !forceRoman
            Text(
                text = node.value,
                fontSize = fontSize,
                color = color,
                fontFamily = if (isItalic) FontFamily.Serif else FontFamily.SansSerif,
                fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                fontWeight = if (node.bold || forceBold) FontWeight.Bold else FontWeight.Normal,
                modifier = modifier
            )
        }
        is MathNode.Space -> {
            Spacer(modifier = modifier.width((fontSize.value * node.emWidth).dp))
        }
        is MathNode.Styled -> {
            MathNodeView(
                node = node.content,
                fontSize = fontSize,
                color = color,
                modifier = modifier,
                forceBold = forceBold || node.style == TextStyleKind.BOLD,
                forceRoman = forceRoman || node.style == TextStyleKind.ROMAN
            )
        }
        is MathNode.Fraction -> {
            val subSize = (fontSize.value * 0.84f).sp
            Column(
                modifier = modifier
                    .width(IntrinsicSize.Max)
                    .padding(horizontal = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MathNodeView(
                    node = node.numerator,
                    fontSize = subSize,
                    color = color,
                    forceBold = forceBold,
                    forceRoman = forceRoman
                )
                HorizontalDivider(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    thickness = 1.4.dp,
                    color = color
                )
                MathNodeView(
                    node = node.denominator,
                    fontSize = subSize,
                    color = color,
                    forceBold = forceBold,
                    forceRoman = forceRoman
                )
            }
        }
        is MathNode.Sqrt -> {
            Row(
                modifier = modifier.height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (node.index != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Top)
                            .padding(end = 1.dp)
                    ) {
                        MathNodeView(
                            node = node.index,
                            fontSize = (fontSize.value * 0.65f).sp,
                            color = color
                        )
                    }
                }
                Canvas(
                    modifier = Modifier
                        .width(12.dp)
                        .fillMaxHeight()
                ) {
                    val strokePx = 1.6.dp.toPx()
                    val path = Path().apply {
                        moveTo(0f, size.height * 0.58f)
                        lineTo(size.width * 0.35f, size.height * 0.92f)
                        lineTo(size.width * 0.95f, strokePx)
                        lineTo(size.width, strokePx)
                    }
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                Column(modifier = Modifier.padding(end = 2.dp)) {
                    Canvas(modifier = Modifier.fillMaxWidth().height(2.dp)) {
                        drawLine(
                            color = color,
                            start = Offset(0f, 1.dp.toPx()),
                            end = Offset(size.width, 1.dp.toPx()),
                            strokeWidth = 1.6.dp.toPx()
                        )
                    }
                    MathNodeView(
                        node = node.radicand,
                        fontSize = fontSize,
                        color = color,
                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp),
                        forceBold = forceBold,
                        forceRoman = forceRoman
                    )
                }
            }
        }
        is MathNode.Script -> {
            val scriptSize = (fontSize.value * 0.7f).sp
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MathNodeView(
                    node = node.base,
                    fontSize = fontSize,
                    color = color,
                    forceBold = forceBold,
                    forceRoman = forceRoman
                )
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.Start
                ) {
                    if (node.sup != null) {
                        MathNodeView(
                            node = node.sup,
                            fontSize = scriptSize,
                            color = color,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    } else {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    if (node.sub != null) {
                        MathNodeView(
                            node = node.sub,
                            fontSize = scriptSize,
                            color = color,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    } else {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
        is MathNode.Accent -> {
            Column(
                modifier = modifier,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val accentText = when (node.kind) {
                    AccentKind.VEC -> "→"
                    AccentKind.HAT -> "^"
                    AccentKind.BAR -> "—"
                    AccentKind.DOT -> "˙"
                    AccentKind.DDOT -> "¨"
                }
                Text(
                    text = accentText,
                    fontSize = (fontSize.value * 0.65f).sp,
                    color = color,
                    lineHeight = (fontSize.value * 0.65f).sp
                )
                MathNodeView(
                    node = node.base,
                    fontSize = fontSize,
                    color = color,
                    forceBold = forceBold,
                    forceRoman = forceRoman
                )
            }
        }
        is MathNode.Delimited -> {
            Row(
                modifier = modifier.height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (node.left.isNotEmpty()) {
                    Text(text = node.left, fontSize = fontSize * 1.15f, color = color)
                }
                MathNodeView(
                    node = node.content,
                    fontSize = fontSize,
                    color = color,
                    forceBold = forceBold,
                    forceRoman = forceRoman
                )
                if (node.right.isNotEmpty()) {
                    Text(text = node.right, fontSize = fontSize * 1.15f, color = color)
                }
            }
        }
        is MathNode.Matrix -> {
            MatrixView(
                matrix = node,
                fontSize = fontSize,
                color = color,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun MatrixView(
    matrix: MathNode.Matrix,
    fontSize: TextUnit,
    color: Color,
    modifier: Modifier = Modifier
) {
    val colCount = matrix.rows.maxOfOrNull { it.size } ?: 0
    if (colCount == 0) return

    Row(
        modifier = modifier
            .height(IntrinsicSize.Min)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (matrix.delimiter != MatrixDelimiter.NONE) {
            MatrixBracketCanvas(
                delimiter = matrix.delimiter,
                isLeft = true,
                color = color
            )
        }

        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            for (c in 0 until colCount) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (r in matrix.rows.indices) {
                        val cell = matrix.rows[r].getOrNull(c) ?: MathNode.Text("")
                        MathNodeView(
                            node = cell,
                            fontSize = fontSize,
                            color = color
                        )
                    }
                }
            }
        }

        if (matrix.delimiter != MatrixDelimiter.NONE) {
            MatrixBracketCanvas(
                delimiter = matrix.delimiter,
                isLeft = false,
                color = color
            )
        }
    }
}

@Composable
private fun MatrixBracketCanvas(
    delimiter: MatrixDelimiter,
    isLeft: Boolean,
    color: Color
) {
    Canvas(
        modifier = Modifier
            .width(10.dp)
            .fillMaxHeight()
    ) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val inset = 2.dp.toPx()

        when (delimiter) {
            MatrixDelimiter.BRACKET -> {
                val path = Path().apply {
                    if (isLeft) {
                        moveTo(w - inset, inset)
                        lineTo(inset, inset)
                        lineTo(inset, h - inset)
                        lineTo(w - inset, h - inset)
                    } else {
                        moveTo(inset, inset)
                        lineTo(w - inset, inset)
                        lineTo(w - inset, h - inset)
                        lineTo(inset, h - inset)
                    }
                }
                drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            MatrixDelimiter.PAREN -> {
                val path = Path().apply {
                    if (isLeft) {
                        moveTo(w - inset, inset)
                        quadraticTo(0f, h * 0.5f, w - inset, h - inset)
                    } else {
                        moveTo(inset, inset)
                        quadraticTo(w, h * 0.5f, inset, h - inset)
                    }
                }
                drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
            }
            MatrixDelimiter.VBAR -> {
                val x = w * 0.5f
                drawLine(color, Offset(x, inset), Offset(x, h - inset), strokeWidth = stroke)
            }
            MatrixDelimiter.DOUBLE_VBAR -> {
                drawLine(color, Offset(w * 0.3f, inset), Offset(w * 0.3f, h - inset), strokeWidth = stroke)
                drawLine(color, Offset(w * 0.7f, inset), Offset(w * 0.7f, h - inset), strokeWidth = stroke)
            }
            MatrixDelimiter.BRACE -> {
                val path = Path().apply {
                    if (isLeft) {
                        moveTo(w - inset, inset)
                        quadraticTo(w * 0.4f, inset, w * 0.4f, h * 0.42f)
                        lineTo(inset, h * 0.5f)
                        lineTo(w * 0.4f, h * 0.58f)
                        quadraticTo(w * 0.4f, h - inset, w - inset, h - inset)
                    } else {
                        moveTo(inset, inset)
                        quadraticTo(w * 0.6f, inset, w * 0.6f, h * 0.42f)
                        lineTo(w - inset, h * 0.5f)
                        lineTo(w * 0.6f, h * 0.58f)
                        quadraticTo(w * 0.6f, h - inset, inset, h - inset)
                    }
                }
                drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            MatrixDelimiter.NONE -> Unit
        }
    }
}
