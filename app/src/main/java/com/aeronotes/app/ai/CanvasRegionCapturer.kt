package com.aeronotes.app.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.Base64
import com.aeronotes.app.data.model.Stroke
import com.aeronotes.app.data.model.StrokePoint
import com.aeronotes.app.data.repo.PdfStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class CaptureResult(
    val bitmap: Bitmap,
    val cropRectPage: RectF,
    val base64Image: String,
    val mimeType: String
)

object CanvasRegionCapturer {

    suspend fun captureLassoRegion(
        lassoPoints: List<StrokePoint>,
        strokes: List<Stroke>,
        pageWidth: Float,
        pageHeight: Float,
        pdfPath: String?,
        pdfPageIndex: Int?,
        pdfManager: PdfStorageManager
    ): CaptureResult? = withContext(Dispatchers.Default) {
        if (lassoPoints.size < 3) return@withContext null

        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (pt in lassoPoints) {
            minX = min(minX, pt.x)
            minY = min(minY, pt.y)
            maxX = max(maxX, pt.x)
            maxY = max(maxY, pt.y)
        }

        val pad = 36f
        val cropRect = RectF(
            (minX - pad).coerceIn(0f, pageWidth),
            (minY - pad).coerceIn(0f, pageHeight),
            (maxX + pad).coerceIn(0f, pageWidth),
            (maxY + pad).coerceIn(0f, pageHeight)
        )
        if (cropRect.width() < 24f || cropRect.height() < 24f) return@withContext null

        val longest = max(cropRect.width(), cropRect.height())
        val scale = when {
            longest < 480f -> (480f / longest).coerceAtMost(3.0f)
            longest > 1280f -> 1280f / longest
            else -> 1.0f
        }

        val outW = (cropRect.width() * scale).roundToInt().coerceIn(64, 1400)
        val outH = (cropRect.height() * scale).roundToInt().coerceIn(64, 1400)

        val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        if (!pdfPath.isNullOrBlank() && pdfPageIndex != null) {
            val pdfBmp = pdfManager.renderCrop(
                pdfPath = pdfPath,
                pageIndex = pdfPageIndex,
                pageWidth = pageWidth,
                pageHeight = pageHeight,
                cropRectPageSpace = cropRect,
                outputWidthPx = outW,
                outputHeightPx = outH
            )
            if (pdfBmp != null) {
                canvas.drawBitmap(pdfBmp, 0f, 0f, null)
                pdfBmp.recycle()
            }
        }

        canvas.save()
        canvas.scale(scale, scale)
        canvas.translate(-cropRect.left, -cropRect.top)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        for (stroke in strokes) {
            if (stroke.points.isEmpty()) continue
            if (!strokeIntersects(stroke, cropRect)) continue

            strokePaint.color = stroke.colorArgb.toInt()
            strokePaint.alpha = if (stroke.isHighlighter) 95 else 255
            strokePaint.strokeWidth = stroke.strokeWidth

            if (stroke.points.size == 1) {
                val p = stroke.points[0]
                canvas.drawPoint(p.x, p.y, strokePaint)
            } else {
                val path = Path()
                val p0 = stroke.points[0]
                path.moveTo(p0.x, p0.y)
                for (i in 1 until stroke.points.size) {
                    val prev = stroke.points[i - 1]
                    val curr = stroke.points[i]
                    val midX = (prev.x + curr.x) * 0.5f
                    val midY = (prev.y + curr.y) * 0.5f
                    path.quadTo(prev.x, prev.y, midX, midY)
                }
                val last = stroke.points.last()
                path.lineTo(last.x, last.y)
                canvas.drawPath(path, strokePaint)
            }
        }

        // Dim slightly outside the closed lasso polygon so Gemini focuses on the circled problem
        val lassoPath = Path().apply {
            moveTo(lassoPoints[0].x, lassoPoints[0].y)
            for (i in 1 until lassoPoints.size) {
                lineTo(lassoPoints[i].x, lassoPoints[i].y)
            }
            close()
        }
        val maskPath = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRect(cropRect, Path.Direction.CW)
            addPath(lassoPath)
        }
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 255, 255, 255)
            style = Paint.Style.FILL
        }
        canvas.drawPath(maskPath, maskPaint)

        val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 6, 182, 212)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f / scale
            pathEffect = DashPathEffect(floatArrayOf(10f / scale, 8f / scale), 0f)
        }
        canvas.drawPath(lassoPath, outlinePaint)
        canvas.restore()

        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
        var bytes = baos.toByteArray()
        var mime = "image/png"
        if (bytes.size > 900_000) {
            baos.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, baos)
            bytes = baos.toByteArray()
            mime = "image/jpeg"
        }

        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        CaptureResult(
            bitmap = bitmap,
            cropRectPage = cropRect,
            base64Image = b64,
            mimeType = mime
        )
    }

    private fun strokeIntersects(stroke: Stroke, rect: RectF): Boolean {
        val margin = stroke.strokeWidth + 8f
        for (pt in stroke.points) {
            if (pt.x >= rect.left - margin && pt.x <= rect.right + margin &&
                pt.y >= rect.top - margin && pt.y <= rect.bottom + margin
            ) {
                return true
            }
        }
        return false
    }
}
