package com.aeronotes.app

import android.app.Application
import com.aeronotes.app.ai.GeminiClient
import com.aeronotes.app.data.db.AeroNotesDatabase
import com.aeronotes.app.data.prefs.UserPreferencesRepository
import com.aeronotes.app.data.repo.NotesRepository
import com.aeronotes.app.data.repo.PdfStorageManager
import com.aeronotes.app.updater.AppUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val database: AeroNotesDatabase = AeroNotesDatabase.create(application)
    val pdfStorageManager: PdfStorageManager = PdfStorageManager(application)
    val notesRepository: NotesRepository = NotesRepository(database, pdfStorageManager)
    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(application)
    val geminiClient: GeminiClient = GeminiClient()
    val appUpdater: AppUpdater = AppUpdater(application)
}

class AeroNotesApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            container.notesRepository.ensureSeeded()
        }
    }
}
