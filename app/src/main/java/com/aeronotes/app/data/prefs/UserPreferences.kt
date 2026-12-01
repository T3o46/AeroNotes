package com.aeronotes.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aeronotes.app.data.model.AiStudyMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "aeronotes_settings")

data class UserSettings(
    val geminiApiKey: String = "",
    val geminiModel: String = "gemini-2.5-flash",
    val defaultStudyMode: AiStudyMode = AiStudyMode.SOLVE,
    val palmRejectionEnabled: Boolean = true,
    val aerospaceContext: String = "Aerospace engineering undergraduate; prefer SI units, explicit matrix dimensions, and clear physical assumptions."
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val DEFAULT_STUDY_MODE = stringPreferencesKey("default_study_mode")
        val PALM_REJECTION = booleanPreferencesKey("palm_rejection_enabled")
        val AEROSPACE_CONTEXT = stringPreferencesKey("aerospace_context")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val modeName = prefs[Keys.DEFAULT_STUDY_MODE] ?: AiStudyMode.SOLVE.name
        val mode = AiStudyMode.entries.firstOrNull { it.name == modeName } ?: AiStudyMode.SOLVE
        UserSettings(
            geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: "",
            geminiModel = prefs[Keys.GEMINI_MODEL] ?: "gemini-2.5-flash",
            defaultStudyMode = mode,
            palmRejectionEnabled = prefs[Keys.PALM_REJECTION] ?: true,
            aerospaceContext = prefs[Keys.AEROSPACE_CONTEXT]
                ?: "Aerospace engineering undergraduate; prefer SI units, explicit matrix dimensions, and clear physical assumptions."
        )
    }

    suspend fun updateApiKey(key: String) {
        context.dataStore.edit { it[Keys.GEMINI_API_KEY] = key.trim() }
    }

    suspend fun updateModel(model: String) {
        context.dataStore.edit { it[Keys.GEMINI_MODEL] = model.trim().ifEmpty { "gemini-2.5-flash" } }
    }

    suspend fun updateDefaultStudyMode(mode: AiStudyMode) {
        context.dataStore.edit { it[Keys.DEFAULT_STUDY_MODE] = mode.name }
    }

    suspend fun updatePalmRejection(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PALM_REJECTION] = enabled }
    }

    suspend fun updateAerospaceContext(text: String) {
        context.dataStore.edit { it[Keys.AEROSPACE_CONTEXT] = text }
    }
}
