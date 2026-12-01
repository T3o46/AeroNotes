package com.aeronotes.app.data.repo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.roundToInt

data class PdfPageMeta(
    val widthPts: Int,
    val heightPts: Int
)

class PdfStorageManager(private val context: Context) {

    private val renderMutex = Mutex()

    private val bitmapCache = object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private fun pdfDir(): File = File(context.filesDir, "pdfs").apply { mkdirs() }

    suspend fun copyPdfToInternalStorage(uri: Uri): String = withContext(Dispatchers.IO) {
        val destFile = File(pdfDir(), "${UUID.randomUUID()}.pdf")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        } ?: error("Unable to open selected PDF.")
        destFile.absolutePath
    }

    suspend fun readPageDimensions(pdfPath: String): List<PdfPageMeta> = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            val file = File(pdfPath)
            if (!file.exists()) return@withLock emptyList()
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val list = ArrayList<PdfPageMeta>(renderer.pageCount)
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            list.add(PdfPageMeta(page.width.coerceAtLeast(1), page.height.coerceAtLeast(1)))
                        }
                    }
                    list
                }
            }
        }
    }

    suspend fun renderPage(
        pdfPath: String,
        pageIndex: Int,
        targetWidthPx: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        val cacheKey = "$pdfPath#$pageIndex#$targetWidthPx"
        bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return@withContext it }

        renderMutex.withLock {
            bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return@withLock it }
            val file = File(pdfPath)
            if (!file.exists()) return@withLock null
            try {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (pageIndex !in 0 until renderer.pageCount) return@withLock null
                        renderer.openPage(pageIndex).use { page ->
                            val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                            val w = targetWidthPx.coerceIn(200, 2200)
                            val h = (w * aspect).roundToInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmapCache.put(cacheKey, bmp)
                            bmp
                        }
                    }
                }
            } catch (_: Throwable) {
                null
            }
        }
    }

    suspend fun renderCrop(
        pdfPath: String,
        pageIndex: Int,
        pageWidth: Float,
        pageHeight: Float,
        cropRectPageSpace: RectF,
        outputWidthPx: Int,
        outputHeightPx: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            val file = File(pdfPath)
            if (!file.exists()) return@withLock null
            try {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (pageIndex !in 0 until renderer.pageCount) return@withLock null
                        renderer.openPage(pageIndex).use { page ->
                            val outW = outputWidthPx.coerceAtLeast(1)
                            val outH = outputHeightPx.coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)

                            val scaleX = outW / cropRectPageSpace.width().coerceAtLeast(1f)
                            val scaleY = outH / cropRectPageSpace.height().coerceAtLeast(1f)
                            val pdfToPageX = pageWidth / page.width.coerceAtLeast(1).toFloat()
                            val pdfToPageY = pageHeight / page.height.coerceAtLeast(1).toFloat()

                            val matrix = Matrix().apply {
                                postScale(pdfToPageX * scaleX, pdfToPageY * scaleY)
                                postTranslate(-cropRectPageSpace.left * scaleX, -cropRectPageSpace.top * scaleY)
                            }
                            page.render(bmp, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    }
                }
            } catch (_: Throwable) {
                null
            }
        }
    }

    fun deletePdf(pdfPath: String?) {
        if (pdfPath.isNullOrBlank()) return
        runCatching { File(pdfPath).delete() }
    }
}
