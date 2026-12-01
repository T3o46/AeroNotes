package com.aeronotes.app.ai

import com.aeronotes.app.data.model.AiFollowUpMessage
import com.aeronotes.app.data.model.AiSolveResponse
import com.aeronotes.app.data.model.AiStep
import com.aeronotes.app.data.model.AiStudyMode
import com.aeronotes.app.data.model.TokenUsage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString

data class LiveServerFrame(
    val isSetupComplete: Boolean = false,
    val isTurnComplete: Boolean = false,
    val toolCallSolution: AiSolveResponse? = null,
    val toolCallId: String? = null,
    val textChunk: String = "",
    val transcriptChunk: String = "",
    val usage: TokenUsage? = null
)

object GeminiLiveParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun buildSetupMessage(
        modelId: String,
        systemPrompt: String,
        useAudioModality: Boolean,
        includeSolutionTool: Boolean
    ): String {
        val fullSystem = if (includeSolutionTool) {
            "$systemPrompt\n\nIMPORTANT: Call the `submit_solution` tool with your structured LaTeX answer and steps."
        } else {
            systemPrompt
        }

        val root = buildJsonObject {
            put("setup", buildJsonObject {
                put("model", "models/${modelId.trim()}")
                put("generationConfig", buildJsonObject {
                    put("temperature", 0.2)
                    put("responseModalities", buildJsonArray {
                        add(JsonPrimitive(if (useAudioModality) "AUDIO" else "TEXT"))
                    })
                })
                if (useAudioModality) {
                    put("outputAudioTranscription", buildJsonObject {})
                }
                put("systemInstruction", buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject {
                            put("text", fullSystem)
                        })
                    })
                })
                if (includeSolutionTool) {
                    put("tools", buildJsonArray {
                        add(buildJsonObject {
                            put("functionDeclarations", buildJsonArray {
                                add(buildJsonObject {
                                    put("name", "submit_solution")
                                    put(
                                        "description",
                                        "Submit the structured LaTeX solution for the circled study problem."
                                    )
                                    put("parameters", buildJsonObject {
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
                                                        add(JsonPrimitive("title"))
                                                        add(JsonPrimitive("explanation"))
                                                    })
                                                })
                                            })
                                        })
                                        put("required", buildJsonArray {
                                            add(JsonPrimitive("recognizedLatex"))
                                            add(JsonPrimitive("answerLatex"))
                                            add(JsonPrimitive("plainSummary"))
                                            add(JsonPrimitive("steps"))
                                        })
                                    })
                                })
                            })
                        })
                    })
                }
            })
        }
        return root.toString()
    }

    fun buildClientContentMessage(
        imageBase64: String,
        mimeType: String,
        prompt: String,
        followUpHistory: List<AiFollowUpMessage> = emptyList(),
        followUpQuestion: String? = null
    ): String {
        val turns = buildJsonArray {
            add(buildJsonObject {
                put("role", "user")
                put("parts", buildJsonArray {
                    add(buildJsonObject {
                        put("inlineData", buildJsonObject {
                            put("mimeType", mimeType)
                            put("data", imageBase64)
                        })
                    })
                    add(buildJsonObject {
                        put("text", prompt)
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
                            put("text", followUpQuestion)
                        })
                    })
                })
            }
        }

        val root = buildJsonObject {
            put("clientContent", buildJsonObject {
                put("turns", turns)
                put("turnComplete", true)
            })
        }
        return root.toString()
    }

    fun buildToolAckMessage(callId: String): String {
        val root = buildJsonObject {
            put("toolResponse", buildJsonObject {
                put("functionResponses", buildJsonArray {
                    add(buildJsonObject {
                        put("id", callId)
                        put("name", "submit_solution")
                        put("response", buildJsonObject {
                            put("status", "ok")
                        })
                    })
                })
            })
        }
        return root.toString()
    }

    fun parseServerFrame(rawJson: String, modelId: String): LiveServerFrame {
        return try {
            val root = json.parseToJsonElement(rawJson).jsonObject
            val isSetupComplete = root.containsKey("setupComplete")

            val usage = parseLiveUsage(root["usageMetadata"] as? JsonObject)

            var toolSolution: AiSolveResponse? = null
            var toolCallId: String? = null
            val toolCallObj = root["toolCall"] as? JsonObject
            val functionCalls = toolCallObj?.get("functionCalls") as? JsonArray
            if (functionCalls != null) {
                for (fcEl in functionCalls) {
                    val fc = fcEl as? JsonObject ?: continue
                    val name = fc["name"]?.jsonPrimitive?.content ?: ""
                    if (name == "submit_solution") {
                        toolCallId = fc["id"]?.jsonPrimitive?.content
                        val args = fc["args"] as? JsonObject
                        if (args != null) {
                            toolSolution = parseArgsToSolveResponse(args, modelId, usage)
                            break
                        }
                    }
                }
            }

            val serverContent = root["serverContent"] as? JsonObject
            val isTurnComplete = serverContent?.get("turnComplete")?.jsonPrimitive?.booleanOrNull == true

            val textParts = (serverContent?.get("modelTurn") as? JsonObject)
                ?.get("parts") as? JsonArray
            val textChunk = textParts?.mapNotNull { partEl ->
                (partEl as? JsonObject)?.get("text")?.jsonPrimitive?.content
            }?.joinToString("") ?: ""

            val transcriptChunk = (serverContent?.get("outputTranscription") as? JsonObject)
                ?.get("text")?.jsonPrimitive?.content ?: ""

            LiveServerFrame(
                isSetupComplete = isSetupComplete,
                isTurnComplete = isTurnComplete,
                toolCallSolution = toolSolution,
                toolCallId = toolCallId,
                textChunk = textChunk,
                transcriptChunk = transcriptChunk,
                usage = usage
            )
        } catch (_: Throwable) {
            LiveServerFrame()
        }
    }

    private fun parseLiveUsage(meta: JsonObject?): TokenUsage? {
        if (meta == null) return null
        val prompt = meta["promptTokenCount"]?.jsonPrimitive?.longOrNull ?: 0L
        val output = meta["candidatesTokenCount"]?.jsonPrimitive?.longOrNull
            ?: meta["responseTokenCount"]?.jsonPrimitive?.longOrNull
            ?: 0L
        val thoughts = meta["thoughtsTokenCount"]?.jsonPrimitive?.longOrNull ?: 0L
        val total = meta["totalTokenCount"]?.jsonPrimitive?.longOrNull ?: (prompt + output + thoughts)
        return TokenUsage(
            promptTokens = prompt,
            outputTokens = output,
            thoughtsTokens = thoughts,
            totalTokens = total
        )
    }

    private fun parseArgsToSolveResponse(
        args: JsonObject,
        modelId: String,
        usage: TokenUsage?
    ): AiSolveResponse {
        val recognized = args["recognizedLatex"]?.jsonPrimitive?.content ?: ""
        val answer = args["answerLatex"]?.jsonPrimitive?.content ?: ""
        val summary = args["plainSummary"]?.jsonPrimitive?.content ?: ""
        val note = args["engineeringNote"]?.jsonPrimitive?.content ?: ""
        val steps = (args["steps"] as? JsonArray)?.mapNotNull { el ->
            val s = el as? JsonObject ?: return@mapNotNull null
            AiStep(
                title = s["title"]?.jsonPrimitive?.content ?: "Step",
                explanation = s["explanation"]?.jsonPrimitive?.content ?: "",
                latex = s["latex"]?.jsonPrimitive?.content ?: ""
            )
        } ?: emptyList()

        return AiSolveResponse(
            recognizedLatex = recognized,
            answerLatex = answer,
            plainSummary = summary,
            steps = steps,
            engineeringNote = note,
            modelId = modelId,
            usage = usage
        )
    }
}

class GeminiLiveClient(private val client: OkHttpClient) {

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
        val firstAttempt = runLiveSolve(
            apiKey = apiKey,
            modelId = model.trim(),
            imageBase64 = imageBase64,
            mimeType = mimeType,
            mode = mode,
            aerospaceContext = aerospaceContext,
            followUpHistory = followUpHistory,
            followUpQuestion = followUpQuestion,
            useAudioModality = false
        )
        val errMsg = firstAttempt.exceptionOrNull()?.message.orEmpty()
        if (firstAttempt.isFailure && shouldRetryWithAudioModality(errMsg)) {
            return@withContext runLiveSolve(
                apiKey = apiKey,
                modelId = model.trim(),
                imageBase64 = imageBase64,
                mimeType = mimeType,
                mode = mode,
                aerospaceContext = aerospaceContext,
                followUpHistory = followUpHistory,
                followUpQuestion = followUpQuestion,
                useAudioModality = true
            )
        }
        firstAttempt
    }

    suspend fun testConnection(apiKey: String, model: String): Result<ConnectionTestResult> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Enter an API key first."))
        }
        val cleanModel = model.trim()
        val first = runLivePing(apiKey, cleanModel, useAudioModality = false)
        val errMsg = first.exceptionOrNull()?.message.orEmpty()
        if (first.isFailure && shouldRetryWithAudioModality(errMsg)) {
            return@withContext runLivePing(apiKey, cleanModel, useAudioModality = true)
        }
        first
    }

    private fun shouldRetryWithAudioModality(message: String): Boolean {
        val lower = message.lowercase()
        return "modality" in lower || "modalities" in lower || "audio" in lower || "1007" in lower
    }

    private suspend fun runLivePing(
        apiKey: String,
        modelId: String,
        useAudioModality: Boolean
    ): Result<ConnectionTestResult> {
        val deferred = CompletableDeferred<Result<ConnectionTestResult>>()
        val url =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=${apiKey.trim()}"
        val request = Request.Builder().url(url).build()

        val ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val setup = GeminiLiveParser.buildSetupMessage(
                    modelId = modelId,
                    systemPrompt = "You are a helpful assistant.",
                    useAudioModality = useAudioModality,
                    includeSolutionTool = false
                )
                webSocket.send(setup)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                onMessage(webSocket, bytes.utf8())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val frame = GeminiLiveParser.parseServerFrame(text, modelId)
                if (frame.isSetupComplete) {
                    if (!deferred.isCompleted) {
                        deferred.complete(
                            Result.success(
                                ConnectionTestResult(
                                    message = "Connected to $modelId (Live API WebSocket) successfully!",
                                    usage = frame.usage
                                )
                            )
                        )
                    }
                    webSocket.close(1000, "done")
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                if (!deferred.isCompleted) {
                    deferred.complete(
                        Result.failure(IllegalStateException("Live API closed ($code): $reason"))
                    )
                }
                webSocket.close(1000, null)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!deferred.isCompleted) {
                    deferred.complete(
                        Result.failure(
                            IllegalStateException(t.message ?: "Live API WebSocket error")
                        )
                    )
                }
            }
        })

        return try {
            withTimeout(20_000L) { deferred.await() }
        } catch (t: Throwable) {
            ws.cancel()
            Result.failure(t)
        }
    }

    private suspend fun runLiveSolve(
        apiKey: String,
        modelId: String,
        imageBase64: String,
        mimeType: String,
        mode: AiStudyMode,
        aerospaceContext: String,
        followUpHistory: List<AiFollowUpMessage>,
        followUpQuestion: String?,
        useAudioModality: Boolean
    ): Result<AiSolveResponse> {
        val deferred = CompletableDeferred<Result<AiSolveResponse>>()
        val url =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=${apiKey.trim()}"
        val request = Request.Builder().url(url).build()

        val textBuffer = StringBuilder()
        val transcriptBuffer = StringBuilder()
        var latestUsage: TokenUsage? = null
        var capturedToolSolution: AiSolveResponse? = null

        val ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val setup = GeminiLiveParser.buildSetupMessage(
                    modelId = modelId,
                    systemPrompt = PromptBuilder.buildSystemInstruction(aerospaceContext),
                    useAudioModality = useAudioModality,
                    includeSolutionTool = true
                )
                webSocket.send(setup)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                onMessage(webSocket, bytes.utf8())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val frame = GeminiLiveParser.parseServerFrame(text, modelId)
                if (frame.usage != null) latestUsage = frame.usage
                if (frame.textChunk.isNotEmpty()) textBuffer.append(frame.textChunk)
                if (frame.transcriptChunk.isNotEmpty()) transcriptBuffer.append(frame.transcriptChunk)

                if (frame.isSetupComplete) {
                    val prompt = PromptBuilder.buildUserPrompt(mode, null)
                    val contentMsg = GeminiLiveParser.buildClientContentMessage(
                        imageBase64 = imageBase64,
                        mimeType = mimeType,
                        prompt = prompt,
                        followUpHistory = followUpHistory,
                        followUpQuestion = followUpQuestion?.let { PromptBuilder.buildUserPrompt(mode, it) }
                    )
                    webSocket.send(contentMsg)
                    return
                }

                if (frame.toolCallSolution != null) {
                    val withUsage = frame.toolCallSolution.copy(
                        modelId = modelId,
                        usage = latestUsage ?: frame.toolCallSolution.usage
                    )
                    capturedToolSolution = withUsage
                    frame.toolCallId?.let { id ->
                        webSocket.send(GeminiLiveParser.buildToolAckMessage(id))
                    }
                    if (!deferred.isCompleted) {
                        deferred.complete(Result.success(withUsage))
                    }
                    webSocket.close(1000, "done")
                    return
                }

                if (frame.isTurnComplete) {
                    val toolSol = capturedToolSolution
                    if (toolSol != null) {
                        if (!deferred.isCompleted) deferred.complete(Result.success(toolSol))
                    } else {
                        val rawText = textBuffer.toString().ifBlank { transcriptBuffer.toString() }.trim()
                        if (rawText.isNotEmpty()) {
                            val parsed = GeminiResponseParser.parseModelJsonText(rawText).copy(
                                modelId = modelId,
                                usage = latestUsage
                            )
                            if (!deferred.isCompleted) deferred.complete(Result.success(parsed))
                        } else {
                            if (!deferred.isCompleted) {
                                deferred.complete(Result.failure(IllegalStateException("Live API returned an empty turn.")))
                            }
                        }
                    }
                    webSocket.close(1000, "done")
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                if (!deferred.isCompleted) {
                    val toolSol = capturedToolSolution
                    if (toolSol != null) {
                        deferred.complete(Result.success(toolSol))
                    } else {
                        deferred.complete(
                            Result.failure(IllegalStateException("Live API closed ($code): $reason"))
                        )
                    }
                }
                webSocket.close(1000, null)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!deferred.isCompleted) {
                    deferred.complete(
                        Result.failure(IllegalStateException(t.message ?: "Live API WebSocket error"))
                    )
                }
            }
        })

        return try {
            withTimeout(65_000L) { deferred.await() }
        } catch (t: Throwable) {
            ws.cancel()
            Result.failure(t)
        }
    }
}
