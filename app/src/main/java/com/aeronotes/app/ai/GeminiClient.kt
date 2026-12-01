package com.aeronotes.app.ai

import com.aeronotes.app.data.model.AiFollowUpMessage
import com.aeronotes.app.data.model.AiSolveResponse
import com.aeronotes.app.data.model.AiStep
import com.aeronotes.app.data.model.AiStudyMode
import com.aeronotes.app.data.model.TokenUsage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

object GeminiResponseParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parseUsageMetadata(root: JsonObject): TokenUsage? {
        val meta = root["usageMetadata"] as? JsonObject ?: return null
        val prompt = meta["promptTokenCount"]?.jsonPrimitive?.longOrNull ?: 0L
        val output = meta["candidatesTokenCount"]?.jsonPrimitive?.longOrNull ?: 0L
        val thoughts = meta["thoughtsTokenCount"]?.jsonPrimitive?.longOrNull ?: 0L
        val total = meta["totalTokenCount"]?.jsonPrimitive?.longOrNull ?: (prompt + output + thoughts)
        return TokenUsage(
            promptTokens = prompt,
            outputTokens = output,
            thoughtsTokens = thoughts,
            totalTokens = total
        )
    }

    fun parseApiResponse(rawBody: String, modelId: String = ""): Result<AiSolveResponse> {
        return try {
            val root = json.parseToJsonElement(rawBody).jsonObject
            val errorObj = root["error"]?.jsonObject
            if (errorObj != null) {
                val msg = errorObj["message"]?.jsonPrimitive?.content ?: "Gemini API error"
                return Result.failure(IllegalStateException(msg))
            }

            val usage = parseUsageMetadata(root)
            val candidates = root["candidates"]?.jsonArray
            val firstCandidate = candidates?.firstOrNull()?.jsonObject
                ?: return Result.failure(IllegalStateException("Empty response from Gemini"))
            val parts = firstCandidate["content"]?.jsonObject?.get("parts")?.jsonArray
            val text = parts?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                ?.joinToString("\n")
                ?.trim()
                ?: return Result.failure(IllegalStateException("No text returned by Gemini"))

            Result.success(parseModelJsonText(text).copy(modelId = modelId, usage = usage))
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun parseModelsList(rawBody: String): Result<List<GeminiModelOption>> {
        return try {
            val root = json.parseToJsonElement(rawBody).jsonObject
            val errorObj = root["error"]?.jsonObject
            if (errorObj != null) {
                val msg = errorObj["message"]?.jsonPrimitive?.content ?: "Failed to list models"
                return Result.failure(IllegalStateException(msg))
            }
            val modelsArr = root["models"] as? JsonArray ?: return Result.success(emptyList())
            val excludedSubstrings = listOf(
                "embedding", "imagen", "veo", "aqa", "tts", "robotics", "learnlm", "transcribe", "translate"
            )

            val parsed = modelsArr.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val rawName = obj["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val id = rawName.removePrefix("models/").trim()
                if (id.isEmpty()) return@mapNotNull null
                val lower = id.lowercase()
                if (excludedSubstrings.any { it in lower }) return@mapNotNull null

                val methods = (obj["supportedGenerationMethods"] as? JsonArray)
                    ?.mapNotNull { it.jsonPrimitive.content }
                    ?: emptyList()
                val supportsRest = "generateContent" in methods
                val supportsLive = "bidiGenerateContent" in methods
                if (!supportsRest && !supportsLive) return@mapNotNull null

                val curated = GeminiModelCatalog.findCurated(id)
                if (curated != null) {
                    curated.copy(isFromLiveApi = true)
                } else {
                    val displayName = obj["displayName"]?.jsonPrimitive?.content?.trim().orEmpty().ifEmpty { id }
                    val desc = obj["description"]?.jsonPrimitive?.content?.trim().orEmpty()
                        .ifEmpty {
                            if (supportsLive && !supportsRest) "Live WebSocket model returned by Gemini API."
                            else "Standard model returned by Gemini API."
                        }
                    val isLiveOnly = supportsLive && !supportsRest
                    GeminiModelOption(
                        id = id,
                        displayName = displayName,
                        tier = GeminiModelCatalog.inferTierForModel(id),
                        bestFor = if (isLiveOnly) "Best for: Live API WebSocket solving" else "Best for: General math & note solving",
                        description = desc,
                        protocol = if (isLiveOnly) GeminiApiProtocol.LIVE_WEBSOCKET else GeminiApiProtocol.REST_GENERATE_CONTENT,
                        isUnlimitedDaily = isLiveOnly,
                        isFromLiveApi = true
                    )
                }
            }
            Result.success(parsed)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun parseModelJsonText(rawText: String): AiSolveResponse {
        val cleaned = stripMarkdownFences(rawText)
        return try {
            val obj = json.parseToJsonElement(cleaned).jsonObject
            val recognized = obj["recognizedLatex"]?.jsonPrimitive?.content ?: ""
            val answer = obj["answerLatex"]?.jsonPrimitive?.content ?: ""
            val summary = obj["plainSummary"]?.jsonPrimitive?.content ?: ""
            val note = obj["engineeringNote"]?.jsonPrimitive?.content ?: ""
            val steps = (obj["steps"] as? JsonArray)?.mapNotNull { el ->
                val s = el as? JsonObject ?: return@mapNotNull null
                AiStep(
                    title = s["title"]?.jsonPrimitive?.content ?: "Step",
                    explanation = s["explanation"]?.jsonPrimitive?.content ?: "",
                    latex = s["latex"]?.jsonPrimitive?.content ?: ""
                )
            } ?: emptyList()

            AiSolveResponse(
                recognizedLatex = recognized,
                answerLatex = answer,
                plainSummary = summary,
                steps = steps,
                engineeringNote = note
            )
        } catch (_: Throwable) {
            AiSolveResponse(
                recognizedLatex = "",
                answerLatex = "",
                plainSummary = cleaned,
                steps = emptyList(),
                engineeringNote = ""
            )
        }
    }

    private fun stripMarkdownFences(text: String): String {
        val t = text.trim()
        if (!t.startsWith("```")) return t
        val firstNewline = t.indexOf('\n')
        val withoutStart = if (firstNewline != -1) t.substring(firstNewline + 1) else t.removePrefix("```")
        return withoutStart.removeSuffix("```").trim()
    }
}

data class ConnectionTestResult(
    val message: String,
    val usage: TokenUsage?
)

class GeminiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val liveClient = GeminiLiveClient(client)

    suspend fun solveRegion(
        apiKey: String,
        model: String,
        imageBase64: String,
        mimeType: String,
        mode: AiStudyMode,
        aerospaceContext: String,
        followUpHistory: List<AiFollowUpMessage> = emptyList(),
        followUpQuestion: String? = null
    ): Result<AiSolveResponse> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is missing."))
        }
        if (GeminiModelCatalog.isLiveApiModel(model)) {
            return@withContext liveClient.solveRegion(
                apiKey = apiKey,
                model = model,
                imageBase64 = imageBase64,
                mimeType = mimeType,
                mode = mode,
                aerospaceContext = aerospaceContext,
                followUpHistory = followUpHistory,
                followUpQuestion = followUpQuestion
            )
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/${model.trim()}:generateContent"

        val contentsArray = buildJsonArray {
            add(buildJsonObject {
                put("role", "user")
                put("parts", buildJsonArray {
                    add(buildJsonObject {
                        put("inline_data", buildJsonObject {
                            put("mime_type", mimeType)
                            put("data", imageBase64)
                        })
                    })
                    add(buildJsonObject {
                        put("text", PromptBuilder.buildUserPrompt(mode, null))
                    })
                })
            })

            for (msg in followUpHistory) {
                add(buildJsonObject {
                    put("role", "model")
                    put("parts", buildJsonArray {
                        add(buildJsonObject {
                            put("text", msg.answer.plainSummary + "\nAnswer: " + msg.answer.answerLatex)
                        })
                    })
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject {
                            put("text", msg.question)
                        })
                    })
                })
            }

            if (!followUpQuestion.isNullOrBlank()) {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject {
                            put("text", PromptBuilder.buildUserPrompt(mode, followUpQuestion))
                        })
                    })
                })
            }
        }

        val payload = buildJsonObject {
            put("system_instruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject {
                        put("text", PromptBuilder.buildSystemInstruction(aerospaceContext))
                    })
                })
            })
            put("contents", contentsArray)
            put("generationConfig", buildJsonObject {
                put("temperature", 0.2)
                put("responseMimeType", "application/json")
                put("responseSchema", buildResponseSchema())
            })
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey.trim())
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val parsedErr = GeminiResponseParser.parseApiResponse(body).exceptionOrNull()?.message
                    return@withContext Result.failure(
                        IllegalStateException(parsedErr ?: "HTTP ${response.code}: ${response.message}")
                    )
                }
                GeminiResponseParser.parseApiResponse(body, model.trim())
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun testConnection(apiKey: String, model: String): Result<ConnectionTestResult> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext Result.failure(IllegalStateException("Enter an API key first."))
        if (GeminiModelCatalog.isLiveApiModel(model)) {
            return@withContext liveClient.testConnection(apiKey, model)
        }
        val modelId = model.trim()
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent"
        val payload = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", "Reply with OK.") })
                    })
                })
            })
        }
        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey.trim())
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val err = GeminiResponseParser.parseApiResponse(body, modelId).exceptionOrNull()?.message
                    return@withContext Result.failure(IllegalStateException(err ?: "HTTP ${response.code}"))
                }
                val usage = runCatching {
                    val root = Json { ignoreUnknownKeys = true; isLenient = true }.parseToJsonElement(body).jsonObject
                    GeminiResponseParser.parseUsageMetadata(root)
                }.getOrNull()
                Result.success(ConnectionTestResult("Connected to $modelId successfully!", usage))
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun listAvailableModels(apiKey: String): Result<List<GeminiModelOption>> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext Result.failure(IllegalStateException("Enter an API key first."))
        val url = "https://generativelanguage.googleapis.com/v1beta/models?pageSize=100"
        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey.trim())
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val err = GeminiResponseParser.parseApiResponse(body).exceptionOrNull()?.message
                    return@withContext Result.failure(IllegalStateException(err ?: "HTTP ${response.code}"))
                }
                GeminiResponseParser.parseModelsList(body)
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun buildResponseSchema(): JsonObject = buildJsonObject {
        put("type", "OBJECT")
        put("properties", buildJsonObject {
            put("recognizedLatex", buildJsonObject { put("type", "STRING") })
            put("answerLatex", buildJsonObject { put("type", "STRING") })
            put("plainSummary", buildJsonObject { put("type", "STRING") })
            put("engineeringNote", buildJsonObject { put("type", "STRING") })
            put("steps", buildJsonObject {
                put("type", "ARRAY")
                put("items", buildJsonObject {
                    put("type", "OBJECT")
                    put("properties", buildJsonObject {
                        put("title", buildJsonObject { put("type", "STRING") })
                        put("explanation", buildJsonObject { put("type", "STRING") })
                        put("latex", buildJsonObject { put("type", "STRING") })
                    })
                    put("required", buildJsonArray {
                        add(kotlinx.serialization.json.JsonPrimitive("title"))
                        add(kotlinx.serialization.json.JsonPrimitive("explanation"))
                    })
                })
            })
        })
        put("required", buildJsonArray {
            add(kotlinx.serialization.json.JsonPrimitive("recognizedLatex"))
            add(kotlinx.serialization.json.JsonPrimitive("answerLatex"))
            add(kotlinx.serialization.json.JsonPrimitive("plainSummary"))
            add(kotlinx.serialization.json.JsonPrimitive("steps"))
        })
    }
}
