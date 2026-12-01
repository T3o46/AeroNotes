package com.aeronotes.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class NotebookWithCount(
    val id: String,
    val folderId: String?,
    val title: String,
    val coverColorHex: Long,
    val defaultTemplate: String,
    val pdfFilePath: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val pageCount: Int
)

@Dao
interface CourseFolderDao {
    @Query("SELECT * FROM course_folders ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<CourseFolderEntity>>

    @Query("SELECT COUNT(*) FROM course_folders")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(folder: CourseFolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(folders: List<CourseFolderEntity>)

    @Query("DELETE FROM course_folders WHERE id = :folderId")
    suspend fun deleteById(folderId: String)
}

@Dao
interface NotebookDao {
    @Query(
        """
        SELECT n.*, COUNT(p.id) AS pageCount
        FROM notebooks n
        LEFT JOIN note_pages p ON n.id = p.notebookId
        GROUP BY n.id
        ORDER BY n.updatedAt DESC
        """
    )
    fun observeAllWithPageCount(): Flow<List<NotebookWithCount>>

    @Query("SELECT * FROM notebooks WHERE id = :notebookId")
    fun observeById(notebookId: String): Flow<NotebookEntity?>

    @Query("SELECT * FROM notebooks WHERE id = :notebookId")
    suspend fun getById(notebookId: String): NotebookEntity?

    @Query("SELECT COUNT(*) FROM notebooks")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(notebook: NotebookEntity)

    @Update
    suspend fun update(notebook: NotebookEntity)

    @Query("UPDATE notebooks SET title = :title, updatedAt = :updatedAt WHERE id = :notebookId")
    suspend fun rename(notebookId: String, title: String, updatedAt: Long)

    @Query("UPDATE notebooks SET folderId = :folderId, updatedAt = :updatedAt WHERE id = :notebookId")
    suspend fun moveToFolder(notebookId: String, folderId: String?, updatedAt: Long)

    @Query("UPDATE notebooks SET updatedAt = :updatedAt WHERE id = :notebookId")
    suspend fun touch(notebookId: String, updatedAt: Long)

    @Query("DELETE FROM notebooks WHERE id = :notebookId")
    suspend fun deleteById(notebookId: String)
}

@Dao
interface NotePageDao {
    @Query("SELECT * FROM note_pages WHERE notebookId = :notebookId ORDER BY pageIndex ASC")
    fun observeForNotebook(notebookId: String): Flow<List<NotePageEntity>>

    @Query("SELECT * FROM note_pages WHERE notebookId = :notebookId ORDER BY pageIndex ASC")
    suspend fun getForNotebook(notebookId: String): List<NotePageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(page: NotePageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(pages: List<NotePageEntity>)

    @Query("UPDATE note_pages SET contentJson = :contentJson, updatedAt = :updatedAt WHERE id = :pageId")
    suspend fun updateContent(pageId: String, contentJson: String, updatedAt: Long)

    @Query("UPDATE note_pages SET template = :template, updatedAt = :updatedAt WHERE id = :pageId")
    suspend fun updateTemplate(pageId: String, template: String, updatedAt: Long)

    @Query("UPDATE note_pages SET pageIndex = :pageIndex WHERE id = :pageId")
    suspend fun updatePageIndex(pageId: String, pageIndex: Int)

    @Query("DELETE FROM note_pages WHERE id = :pageId")
    suspend fun deleteById(pageId: String)
}
