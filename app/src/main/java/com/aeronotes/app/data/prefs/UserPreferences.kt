package com.aeronotes.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aeronotes.app.ai.GeminiModelCatalog
import com.aeronotes.app.data.model.AiStudyMode
import com.aeronotes.app.data.model.ModelTokenStats
import com.aeronotes.app.data.model.TokenUsage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

private val Context.dataStore by preferencesDataStore(name = "aeronotes_settings")

data class UserSettings(
    val geminiApiKey: String = "",
    val geminiModel: String = GeminiModelCatalog.DEFAULT_MODEL_ID,
    val defaultStudyMode: AiStudyMode = AiStudyMode.SOLVE,
    val palmRejectionEnabled: Boolean = true,
    val aerospaceContext: String = "Aerospace engineering undergraduate; prefer SI units, explicit matrix dimensions, and clear physical assumptions.",
    val tokenUsageByModel: Map<String, ModelTokenStats> = emptyMap()
)

object TokenStatsSerializer {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun encode(statsMap: Map<String, ModelTokenStats>): String {
        val root = buildJsonObject {
            for ((modelId, stats) in statsMap) {
                put(modelId, buildJsonObject {
                    put("requestCount", stats.requestCount)
                    put("promptTokens", stats.promptTokens)
                    put("outputTokens", stats.outputTokens)
                    put("thoughtsTokens", stats.thoughtsTokens)
                    put("totalTokens", stats.totalTokens)
                    put("lastUsedAt", stats.lastUsedAt)
                })
            }
        }
        return root.toString()
    }

    fun decode(raw: String?): Map<String, ModelTokenStats> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val root = json.parseToJsonElement(raw).jsonObject
            val result = linkedMapOf<String, ModelTokenStats>()
            for ((modelId, el) in root) {
                val obj = el as? JsonObject ?: continue
                result[modelId] = ModelTokenStats(
                    modelId = modelId,
                    requestCount = obj["requestCount"]?.jsonPrimitive?.intOrNull ?: 0,
                    promptTokens = obj["promptTokens"]?.jsonPrimitive?.longOrNull ?: 0L,
                    outputTokens = obj["outputTokens"]?.jsonPrimitive?.longOrNull ?: 0L,
                    thoughtsTokens = obj["thoughtsTokens"]?.jsonPrimitive?.longOrNull ?: 0L,
                    totalTokens = obj["totalTokens"]?.jsonPrimitive?.longOrNull ?: 0L,
                    lastUsedAt = obj["lastUsedAt"]?.jsonPrimitive?.longOrNull ?: 0L
                )
            }
            result
        } catch (_: Throwable) {
            emptyMap()
        }
    }
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val DEFAULT_STUDY_MODE = stringPreferencesKey("default_study_mode")
        val PALM_REJECTION = booleanPreferencesKey("palm_rejection_enabled")
        val AEROSPACE_CONTEXT = stringPreferencesKey("aerospace_context")
        val MODEL_TOKEN_USAGE = stringPreferencesKey("model_token_usage_json")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val modeName = prefs[Keys.DEFAULT_STUDY_MODE] ?: AiStudyMode.SOLVE.name
        val mode = AiStudyMode.entries.firstOrNull { it.name == modeName } ?: AiStudyMode.SOLVE
        UserSettings(
            geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: "",
            geminiModel = prefs[Keys.GEMINI_MODEL] ?: GeminiModelCatalog.DEFAULT_MODEL_ID,
            defaultStudyMode = mode,
            palmRejectionEnabled = prefs[Keys.PALM_REJECTION] ?: true,
            aerospaceContext = prefs[Keys.AEROSPACE_CONTEXT]
                ?: "Aerospace engineering undergraduate; prefer SI units, explicit matrix dimensions, and clear physical assumptions.",
            tokenUsageByModel = TokenStatsSerializer.decode(prefs[Keys.MODEL_TOKEN_USAGE])
        )
    }

    suspend fun updateApiKey(key: String) {
        context.dataStore.edit { it[Keys.GEMINI_API_KEY] = key.trim() }
    }

    suspend fun updateModel(model: String) {
        context.dataStore.edit {
            it[Keys.GEMINI_MODEL] = model.trim().ifEmpty { GeminiModelCatalog.DEFAULT_MODEL_ID }
        }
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

    suspend fun recordTokenUsage(modelId: String, usage: TokenUsage?) {
        if (usage == null || usage.effectiveTotal <= 0L) return
        val cleanModel = modelId.trim().ifEmpty { GeminiModelCatalog.DEFAULT_MODEL_ID }
        context.dataStore.edit { prefs ->
            val current = TokenStatsSerializer.decode(prefs[Keys.MODEL_TOKEN_USAGE]).toMutableMap()
            val existing = current[cleanModel] ?: ModelTokenStats(modelId = cleanModel)
            current[cleanModel] = existing.addUsage(usage)
            prefs[Keys.MODEL_TOKEN_USAGE] = TokenStatsSerializer.encode(current)
        }
    }

    suspend fun resetTokenUsage(modelId: String? = null) {
        context.dataStore.edit { prefs ->
            if (modelId == null) {
                prefs.remove(Keys.MODEL_TOKEN_USAGE)
            } else {
                val current = TokenStatsSerializer.decode(prefs[Keys.MODEL_TOKEN_USAGE]).toMutableMap()
                current.remove(modelId)
                prefs[Keys.MODEL_TOKEN_USAGE] = TokenStatsSerializer.encode(current)
            }
        }
    }
}
