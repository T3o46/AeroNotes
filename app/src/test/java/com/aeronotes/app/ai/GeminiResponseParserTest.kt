package com.aeronotes.app.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiResponseParserTest {

    @Test
    fun parsesValidGeminiResponseJson() {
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
              ]
            }
        """.trimIndent()

        val result = GeminiResponseParser.parseApiResponse(raw)
        assertTrue(result.isSuccess)
        val parsed = result.getOrThrow()
        assertEquals("Multiplied 2x2 matrices.", parsed.plainSummary)
        assertEquals(1, parsed.steps.size)
        assertEquals("Used in 2D rotation transforms.", parsed.engineeringNote)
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
