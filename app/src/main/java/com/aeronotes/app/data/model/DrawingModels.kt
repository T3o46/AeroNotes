package com.aeronotes.app.data.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

enum class DrawingTool {
    PEN,
    HIGHLIGHTER,
    ERASER,
    AI_LASSO,
    HAND
}

enum class PaperTemplate(val displayName: String) {
    ENGINEERING_GRAPH("Eng. Graph"),
    GRID("Grid"),
    DOT("Dot Grid"),
    LINED("Lined"),
    BLANK("Blank");

    companion object {
        fun fromName(name: String): PaperTemplate =
            entries.firstOrNull { it.name == name } ?: ENGINEERING_GRAPH
    }
}

data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 0.5f
)

data class Stroke(
    val id: String,
    val points: List<StrokePoint>,
    val colorArgb: Long,
    val strokeWidth: Float,
    val isHighlighter: Boolean = false
)

data class PinnedAiCard(
    val id: String,
    val x: Float,
    val y: Float,
    val width: Float = 460f,
    val recognizedLatex: String,
    val answerLatex: String,
    val summary: String,
    val steps: List<AiStep> = emptyList(),
    val modeName: String = AiStudyMode.SOLVE.name
)

data class PageContent(
    val strokes: List<Stroke> = emptyList(),
    val pinnedCards: List<PinnedAiCard> = emptyList()
)

object PageContentSerializer {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun encode(content: PageContent): String {
        val root = buildJsonObject {
            put("strokes", buildJsonArray {
                for (stroke in content.strokes) {
                    add(buildJsonObject {
                        put("id", stroke.id)
                        put("colorArgb", stroke.colorArgb)
                        put("strokeWidth", stroke.strokeWidth)
                        put("isHighlighter", stroke.isHighlighter)
                        put("points", buildJsonArray {
                            for (pt in stroke.points) {
                                add(buildJsonArray {
                                    add(JsonPrimitive(pt.x))
                                    add(JsonPrimitive(pt.y))
                                    add(JsonPrimitive(pt.pressure))
                                })
                            }
                        })
                    })
                }
            })
            put("pinnedCards", buildJsonArray {
                for (card in content.pinnedCards) {
                    add(buildJsonObject {
                        put("id", card.id)
                        put("x", card.x)
                        put("y", card.y)
                        put("width", card.width)
                        put("recognizedLatex", card.recognizedLatex)
                        put("answerLatex", card.answerLatex)
                        put("summary", card.summary)
                        put("modeName", card.modeName)
                        put("steps", buildJsonArray {
                            for (step in card.steps) {
                                add(buildJsonObject {
                                    put("title", step.title)
                                    put("explanation", step.explanation)
                                    put("latex", step.latex)
                                })
                            }
                        })
                    })
                }
            })
        }
        return root.toString()
    }

    fun decode(raw: String): PageContent {
        if (raw.isBlank()) return PageContent()
        return try {
            val root = json.parseToJsonElement(raw).jsonObject
            val strokes = root["strokes"]?.jsonArray?.mapNotNull { el ->
                parseStroke(el.jsonObject)
            } ?: emptyList()

            val pinnedCards = root["pinnedCards"]?.jsonArray?.mapNotNull { el ->
                parsePinnedCard(el.jsonObject)
            } ?: emptyList()

            PageContent(strokes = strokes, pinnedCards = pinnedCards)
        } catch (_: Throwable) {
            PageContent()
        }
    }

    private fun parseStroke(obj: JsonObject): Stroke? {
        val id = obj["id"]?.jsonPrimitive?.content ?: return null
        val colorArgb = obj["colorArgb"]?.jsonPrimitive?.longOrNull ?: 0xFF0F172AL
        val strokeWidth = obj["strokeWidth"]?.jsonPrimitive?.floatOrNull ?: 4f
        val isHighlighter = obj["isHighlighter"]?.jsonPrimitive?.booleanOrNull ?: false
        val pointsArray = obj["points"] as? JsonArray ?: return null
        val points = pointsArray.mapNotNull { ptEl ->
            when (ptEl) {
                is JsonArray -> {
                    val x = ptEl.getOrNull(0)?.jsonPrimitive?.floatOrNull ?: return@mapNotNull null
                    val y = ptEl.getOrNull(1)?.jsonPrimitive?.floatOrNull ?: return@mapNotNull null
                    val p = ptEl.getOrNull(2)?.jsonPrimitive?.floatOrNull ?: 0.5f
                    StrokePoint(x, y, p)
                }
                is JsonObject -> {
                    val x = ptEl["x"]?.jsonPrimitive?.floatOrNull ?: return@mapNotNull null
                    val y = ptEl["y"]?.jsonPrimitive?.floatOrNull ?: return@mapNotNull null
                    val p = ptEl["pressure"]?.jsonPrimitive?.floatOrNull ?: 0.5f
                    StrokePoint(x, y, p)
                }
                else -> null
            }
        }
        return Stroke(
            id = id,
            points = points,
            colorArgb = colorArgb,
            strokeWidth = strokeWidth,
            isHighlighter = isHighlighter
        )
    }

    private fun parsePinnedCard(obj: JsonObject): PinnedAiCard? {
        val id = obj["id"]?.jsonPrimitive?.content ?: return null
        val x = obj["x"]?.jsonPrimitive?.floatOrNull ?: 80f
        val y = obj["y"]?.jsonPrimitive?.floatOrNull ?: 80f
        val width = obj["width"]?.jsonPrimitive?.floatOrNull ?: 460f
        val recognizedLatex = obj["recognizedLatex"]?.jsonPrimitive?.content ?: ""
        val answerLatex = obj["answerLatex"]?.jsonPrimitive?.content ?: ""
        val summary = obj["summary"]?.jsonPrimitive?.content ?: ""
        val modeName = obj["modeName"]?.jsonPrimitive?.content ?: AiStudyMode.SOLVE.name
        val steps = (obj["steps"] as? JsonArray)?.mapNotNull { stepEl ->
            val sObj = stepEl as? JsonObject ?: return@mapNotNull null
            AiStep(
                title = sObj["title"]?.jsonPrimitive?.content ?: "",
                explanation = sObj["explanation"]?.jsonPrimitive?.content ?: "",
                latex = sObj["latex"]?.jsonPrimitive?.content ?: ""
            )
        } ?: emptyList()

        return PinnedAiCard(
            id = id,
            x = x,
            y = y,
            width = width,
            recognizedLatex = recognizedLatex,
            answerLatex = answerLatex,
            summary = summary,
            steps = steps,
            modeName = modeName
        )
    }
}
