package com.aeronotes.app.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiResponseParserTest {

    @Test
    fun parsesValidGeminiResponseJsonAndUsageMetadata() {
        val raw = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"recognizedLatex\":\"\\\\begin{bmatrix}2&1\\\\0&3\\\\end{bmatrix}\\\\cdot\\\\begin{bmatrix}4&-1\\\\2&5\\\\end{bmatrix}\",\"answerLatex\":\"\\\\begin{bmatrix}10&3\\\\6&15\\\\end{bmatrix}\",\"plainSummary\":\"Multiplied 2x2 matrices.\",\"steps\":[{\"title\":\"Compute entries\",\"explanation\":\"Dot rows with columns\",\"latex\":\"10, 3, 6, 15\"}],\"engineeringNote\":\"Used in 2D rotation transforms.\"}"
                      }
                    ]
                  }
                }
              ],
              "usageMetadata": {
                "promptTokenCount": 512,
                "candidatesTokenCount": 240,
                "thoughtsTokenCount": 180,
                "totalTokenCount": 932
              }
            }
        """.trimIndent()

        val result = GeminiResponseParser.parseApiResponse(raw, "gemini-4-hydrogen")
        assertTrue(result.isSuccess)
        val parsed = result.getOrThrow()
        assertEquals("Multiplied 2x2 matrices.", parsed.plainSummary)
        assertEquals(1, parsed.steps.size)
        assertEquals("Used in 2D rotation transforms.", parsed.engineeringNote)
        assertEquals("gemini-4-hydrogen", parsed.modelId)
        assertNotNull(parsed.usage)
        assertEquals(512L, parsed.usage?.promptTokens)
        assertEquals(240L, parsed.usage?.outputTokens)
        assertEquals(180L, parsed.usage?.thoughtsTokens)
        assertEquals(932L, parsed.usage?.totalTokens)
    }

    @Test
    fun parsesLiveModelsListAndFiltersNonGenerateContent() {
        val raw = """
            {
              "models": [
                {
                  "name": "models/gemini-4-hydrogen",
                  "displayName": "Gemini 4 Hydrogen",
                  "supportedGenerationMethods": ["generateContent", "countTokens"]
                },
                {
                  "name": "models/gemini-4-carbon",
                  "displayName": "Gemini 4 Carbon",
                  "supportedGenerationMethods": ["generateContent"]
                },
                {
                  "name": "models/text-embedding-004",
                  "displayName": "Text Embedding",
                  "supportedGenerationMethods": ["embedContent"]
                }
              ]
            }
        """.trimIndent()

        val result = GeminiResponseParser.parseModelsList(raw)
        assertTrue(result.isSuccess)
        val models = result.getOrThrow()
        assertEquals(2, models.size)
        assertEquals("gemini-4-hydrogen", models[0].id)
        assertEquals(TokenUsageTier.LOW, models[0].tier)
        assertEquals("gemini-4-carbon", models[1].id)
        assertEquals(TokenUsageTier.VERY_HIGH, models[1].tier)
    }

    @Test
    fun stripsMarkdownFencesFromModelJson() {
        val fenced = """
            ```json
            {
              "recognizedLatex": "F = ma",
              "answerLatex": "a = 5\\,\\text{m/s}^2",
              "plainSummary": "Solved for acceleration.",
              "steps": []
            }
            ```
        """.trimIndent()

        val parsed = GeminiResponseParser.parseModelJsonText(fenced)
        assertEquals("F = ma", parsed.recognizedLatex)
        assertEquals("Solved for acceleration.", parsed.plainSummary)
    }

    @Test
    fun fallsBackToPlainSummaryWhenNotJson() {
        val parsed = GeminiResponseParser.parseModelJsonText("The determinant is 6.")
        assertEquals("The determinant is 6.", parsed.plainSummary)
        assertTrue(parsed.steps.isEmpty())
    }
}
