package com.aeronotes.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "course_folders")
data class CourseFolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: Long,
    val createdAt: Long
)

@Entity(
    tableName = "notebooks",
    foreignKeys = [
        ForeignKey(
            entity = CourseFolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folderId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("folderId")]
)
data class NotebookEntity(
    @PrimaryKey val id: String,
    val folderId: String?,
    val title: String,
    val coverColorHex: Long,
    val defaultTemplate: String,
    val pdfFilePath: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "note_pages",
    foreignKeys = [
        ForeignKey(
            entity = NotebookEntity::class,
            parentColumns = ["id"],
            childColumns = ["notebookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("notebookId")]
)
data class NotePageEntity(
    @PrimaryKey val id: String,
    val notebookId: String,
    val pageIndex: Int,
    val template: String,
    val pdfPageIndex: Int?,
    val widthPx: Float,
    val heightPx: Float,
    val contentJson: String,
    val updatedAt: Long
)
