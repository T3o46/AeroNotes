package com.aeronotes.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CourseFolderEntity::class,
        NotebookEntity::class,
        NotePageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AeroNotesDatabase : RoomDatabase() {
    abstract fun courseFolderDao(): CourseFolderDao
    abstract fun notebookDao(): NotebookDao
    abstract fun notePageDao(): NotePageDao

    companion object {
        fun create(context: Context): AeroNotesDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AeroNotesDatabase::class.java,
                "aeronotes.db"
            ).build()
    }
}
