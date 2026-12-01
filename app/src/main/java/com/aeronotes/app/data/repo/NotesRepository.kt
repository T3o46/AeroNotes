package com.aeronotes.app.data.repo

import android.net.Uri
import com.aeronotes.app.data.db.AeroNotesDatabase
import com.aeronotes.app.data.db.CourseFolderEntity
import com.aeronotes.app.data.db.NotePageEntity
import com.aeronotes.app.data.db.NotebookEntity
import com.aeronotes.app.data.db.NotebookWithCount
import com.aeronotes.app.data.model.PageContent
import com.aeronotes.app.data.model.PageContentSerializer
import com.aeronotes.app.data.model.PaperTemplate
import com.aeronotes.app.data.model.Stroke
import com.aeronotes.app.data.model.StrokePoint
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class NotesRepository(
    private val db: AeroNotesDatabase,
    private val pdfManager: PdfStorageManager
) {
    private val folderDao = db.courseFolderDao()
    private val notebookDao = db.notebookDao()
    private val pageDao = db.notePageDao()

    fun observeFolders(): Flow<List<CourseFolderEntity>> = folderDao.observeAll()

    fun observeNotebooks(): Flow<List<NotebookWithCount>> = notebookDao.observeAllWithPageCount()

    fun observeNotebook(notebookId: String): Flow<NotebookEntity?> = notebookDao.observeById(notebookId)

    fun observePages(notebookId: String): Flow<List<NotePageEntity>> = pageDao.observeForNotebook(notebookId)

    suspend fun getPages(notebookId: String): List<NotePageEntity> = pageDao.getForNotebook(notebookId)

    suspend fun getNotebook(notebookId: String): NotebookEntity? = notebookDao.getById(notebookId)

    suspend fun createFolder(name: String, colorHex: Long): CourseFolderEntity {
        val folder = CourseFolderEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            colorHex = colorHex,
            createdAt = System.currentTimeMillis()
        )
        folderDao.insert(folder)
        return folder
    }

    suspend fun deleteFolder(folderId: String) {
        folderDao.deleteById(folderId)
    }

    suspend fun createNotebook(
        title: String,
        folderId: String?,
        template: PaperTemplate,
        coverColorHex: Long
    ): NotebookEntity {
        val now = System.currentTimeMillis()
        val notebookId = UUID.randomUUID().toString()
        val notebook = NotebookEntity(
            id = notebookId,
            folderId = folderId,
            title = title.trim().ifEmpty { "Untitled Notebook" },
            coverColorHex = coverColorHex,
            defaultTemplate = template.name,
            pdfFilePath = null,
            createdAt = now,
            updatedAt = now
        )
        notebookDao.insert(notebook)
        val firstPage = NotePageEntity(
            id = UUID.randomUUID().toString(),
            notebookId = notebookId,
            pageIndex = 0,
            template = template.name,
            pdfPageIndex = null,
            widthPx = DEFAULT_PAGE_WIDTH,
            heightPx = DEFAULT_PAGE_HEIGHT,
            contentJson = "",
            updatedAt = now
        )
        pageDao.insert(firstPage)
        return notebook
    }

    suspend fun importPdfAsNotebook(
        uri: Uri,
        displayTitle: String,
        folderId: String?
    ): NotebookEntity {
        val pdfPath = pdfManager.copyPdfToInternalStorage(uri)
        val metas = pdfManager.readPageDimensions(pdfPath)
        val now = System.currentTimeMillis()
        val notebookId = UUID.randomUUID().toString()
        val notebook = NotebookEntity(
            id = notebookId,
            folderId = folderId,
            title = displayTitle.removeSuffix(".pdf").trim().ifEmpty { "Imported PDF" },
            coverColorHex = 0xFF2563EBL,
            defaultTemplate = PaperTemplate.BLANK.name,
            pdfFilePath = pdfPath,
            createdAt = now,
            updatedAt = now
        )
        notebookDao.insert(notebook)

        val pages = if (metas.isEmpty()) {
            listOf(
                NotePageEntity(
                    id = UUID.randomUUID().toString(),
                    notebookId = notebookId,
                    pageIndex = 0,
                    template = PaperTemplate.BLANK.name,
                    pdfPageIndex = 0,
                    widthPx = DEFAULT_PAGE_WIDTH,
                    heightPx = DEFAULT_PAGE_HEIGHT,
                    contentJson = "",
                    updatedAt = now
                )
            )
        } else {
            metas.mapIndexed { idx, meta ->
                val aspect = meta.heightPts.toFloat() / meta.widthPts.coerceAtLeast(1).toFloat()
                NotePageEntity(
                    id = UUID.randomUUID().toString(),
                    notebookId = notebookId,
                    pageIndex = idx,
                    template = PaperTemplate.BLANK.name,
                    pdfPageIndex = idx,
                    widthPx = DEFAULT_PAGE_WIDTH,
                    heightPx = (DEFAULT_PAGE_WIDTH * aspect).coerceIn(800f, 3600f),
                    contentJson = "",
                    updatedAt = now
                )
            }
        }
        pageDao.insertAll(pages)
        return notebook
    }

    suspend fun renameNotebook(notebookId: String, newTitle: String) {
        notebookDao.rename(notebookId, newTitle.trim().ifEmpty { "Untitled" }, System.currentTimeMillis())
    }

    suspend fun moveNotebook(notebookId: String, folderId: String?) {
        notebookDao.moveToFolder(notebookId, folderId, System.currentTimeMillis())
    }

    suspend fun deleteNotebook(notebookId: String) {
        val nb = notebookDao.getById(notebookId)
        notebookDao.deleteById(notebookId)
        pdfManager.deletePdf(nb?.pdfFilePath)
    }

    suspend fun addBlankPage(notebookId: String, template: PaperTemplate): NotePageEntity {
        val existing = pageDao.getForNotebook(notebookId)
        val now = System.currentTimeMillis()
        val page = NotePageEntity(
            id = UUID.randomUUID().toString(),
            notebookId = notebookId,
            pageIndex = existing.size,
            template = template.name,
            pdfPageIndex = null,
            widthPx = DEFAULT_PAGE_WIDTH,
            heightPx = DEFAULT_PAGE_HEIGHT,
            contentJson = "",
            updatedAt = now
        )
        pageDao.insert(page)
        notebookDao.touch(notebookId, now)
        return page
    }

    suspend fun deletePage(notebookId: String, pageId: String) {
        val existing = pageDao.getForNotebook(notebookId)
        if (existing.size <= 1) return
        pageDao.deleteById(pageId)
        val remaining = pageDao.getForNotebook(notebookId)
        remaining.forEachIndexed { idx, p ->
            if (p.pageIndex != idx) {
                pageDao.updatePageIndex(p.id, idx)
            }
        }
        notebookDao.touch(notebookId, System.currentTimeMillis())
    }

    suspend fun savePageContent(notebookId: String, pageId: String, content: PageContent) {
        val now = System.currentTimeMillis()
        pageDao.updateContent(pageId, PageContentSerializer.encode(content), now)
        notebookDao.touch(notebookId, now)
    }

    suspend fun updatePageTemplate(notebookId: String, pageId: String, template: PaperTemplate) {
        val now = System.currentTimeMillis()
        pageDao.updateTemplate(pageId, template.name, now)
        notebookDao.touch(notebookId, now)
    }

    suspend fun ensureSeeded() {
        if (folderDao.count() > 0 || notebookDao.count() > 0) return
        val now = System.currentTimeMillis()
        val folders = listOf(
            CourseFolderEntity("folder-aero", "Aerodynamics", 0xFF2563EBL, now),
            CourseFolderEntity("folder-orbital", "Orbital Mechanics", 0xFF06B6D4L, now + 1),
            CourseFolderEntity("folder-flight", "Flight Dynamics & Control", 0xFF8B5CF6L, now + 2),
            CourseFolderEntity("folder-linalg", "Structures & Linear Algebra", 0xFF10B981L, now + 3),
            CourseFolderEntity("folder-prop", "Propulsion & Thermo", 0xFFF59E0BL, now + 4)
        )
        folderDao.insertAll(folders)

        val sampleNotebookId = "nb-welcome-matrix"
        val sampleNotebook = NotebookEntity(
            id = sampleNotebookId,
            folderId = "folder-linalg",
            title = "Matrix & Linear Algebra Practice",
            coverColorHex = 0xFF10B981L,
            defaultTemplate = PaperTemplate.ENGINEERING_GRAPH.name,
            pdfFilePath = null,
            createdAt = now,
            updatedAt = now
        )
        notebookDao.insert(sampleNotebook)

        val sampleContent = PageContent(strokes = buildSampleMatrixMultiplicationStrokes())
        val samplePage = NotePageEntity(
            id = "page-welcome-1",
            notebookId = sampleNotebookId,
            pageIndex = 0,
            template = PaperTemplate.ENGINEERING_GRAPH.name,
            pdfPageIndex = null,
            widthPx = DEFAULT_PAGE_WIDTH,
            heightPx = DEFAULT_PAGE_HEIGHT,
            contentJson = PageContentSerializer.encode(sampleContent),
            updatedAt = now
        )
        pageDao.insert(samplePage)
    }

    private fun buildSampleMatrixMultiplicationStrokes(): List<Stroke> {
        val ink = 0xFF0F172AL
        val w = 4.5f
        fun seg(vararg pts: Pair<Float, Float>): Stroke = Stroke(
            id = UUID.randomUUID().toString(),
            points = pts.map { StrokePoint(it.first, it.second, 0.6f) },
            colorArgb = ink,
            strokeWidth = w
        )

        val strokes = mutableListOf<Stroke>()

        // Left matrix: [ 2  1 ; 0  3 ] around x = 220..440, y = 260..420
        // Left bracket [
        strokes += seg(235f to 250f, 215f to 250f, 215f to 430f, 235f to 430f)
        // Right bracket ]
        strokes += seg(420f to 250f, 440f to 250f, 440f to 430f, 420f to 430f)
        // '2' at (270, 290)
        strokes += seg(255f to 285f, 272f to 272f, 290f to 285f, 286f to 302f, 255f to 322f, 292f to 322f)
        // '1' at (375, 290)
        strokes += seg(368f to 284f, 378f to 272f, 378f to 322f)
        // '0' at (272, 385)
        strokes += seg(272f to 360f, 256f to 372f, 256f to 398f, 272f to 410f, 288f to 398f, 288f to 372f, 272f to 360f)
        // '3' at (375, 385)
        strokes += seg(360f to 366f, 380f to 362f, 392f to 374f, 374f to 386f, 393f to 398f, 378f to 412f, 360f to 406f)

        // Dot operator '·' at (495, 340)
        strokes += seg(492f to 338f, 498f to 338f, 495f to 342f, 492f to 338f)

        // Right matrix: [ 4  -1 ; 2  5 ] around x = 550..790, y = 260..420
        // Left bracket [
        strokes += seg(565f to 250f, 545f to 250f, 545f to 430f, 565f to 430f)
        // Right bracket ]
        strokes += seg(770f to 250f, 790f to 250f, 790f to 430f, 770f to 430f)
        // '4' at (600, 295)
        strokes += seg(612f to 274f, 586f to 306f, 622f to 306f)
        strokes += seg(612f to 274f, 612f to 324f)
        // '-' and '1' at (715, 295)
        strokes += seg(686f to 300f, 710f to 300f)
        strokes += seg(726f to 284f, 736f to 274f, 736f to 324f)
        // '2' at (600, 385)
        strokes += seg(586f to 372f, 604f to 360f, 620f to 372f, 616f to 388f, 586f to 410f, 622f to 410f)
        // '5' at (720, 385)
        strokes += seg(738f to 362f, 710f to 362f, 708f to 384f, 728f to 384f, 738f to 396f, 728f to 410f, 706f to 406f)

        // '=' at (840, 340)
        strokes += seg(830f to 332f, 868f to 332f)
        strokes += seg(830f to 348f, 868f to 348f)

        // '?' at (910, 340)
        strokes += seg(900f to 316f, 916f to 304f, 930f to 316f, 916f to 334f, 916f to 348f)
        strokes += seg(915f to 364f, 917f to 364f)

        return strokes
    }

    companion object {
        const val DEFAULT_PAGE_WIDTH = 1600f
        const val DEFAULT_PAGE_HEIGHT = 2200f
    }
}
