package com.aeronotes.app.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiLiveParserTest {

    @Test
    fun buildsSetupMessageWithToolAndModality() {
        val textSetup = GeminiLiveParser.buildSetupMessage(
            modelId = "gemini-3.8-live-extended-thinking",
            systemPrompt = "Solve aerospace math.",
            useAudioModality = false,
            includeSolutionTool = true
        )
        assertTrue(textSetup.contains("\"model\":\"models/gemini-3.8-live-extended-thinking\""))
        assertTrue(textSetup.contains("\"responseModalities\":[\"TEXT\"]"))
        assertTrue(textSetup.contains("\"submit_solution\""))

        val audioSetup = GeminiLiveParser.buildSetupMessage(
            modelId = "gemini-3.8-live",
            systemPrompt = "Solve.",
            useAudioModality = true,
            includeSolutionTool = true
        )
        assertTrue(audioSetup.contains("\"responseModalities\":[\"AUDIO\"]"))
        assertTrue(audioSetup.contains("\"outputAudioTranscription\""))
    }

    @Test
    fun parsesSetupCompleteAndSubmitSolutionToolCall() {
        val setupFrame = GeminiLiveParser.parseServerFrame("""{"setupComplete":{}}""", "gemini-3.8-live")
        assertTrue(setupFrame.isSetupComplete)

        val toolJson = """
            {
              "toolCall": {
                "functionCalls": [
                  {
                    "id": "call-42",
                    "name": "submit_solution",
                    "args": {
                      "recognizedLatex": "\\begin{bmatrix} 2 & 1 \\\\ 0 & 3 \\end{bmatrix}",
                      "answerLatex": "\\begin{bmatrix} 10 & 3 \\\\ 6 & 15 \\end{bmatrix}",
                      "plainSummary": "Computed 2x2 matrix product.",
                      "engineeringNote": "Row-column dot product.",
                      "steps": [
                        {
                          "title": "Row 1",
                          "explanation": "Multiply row 1 by columns 1 and 2.",
                          "latex": "[10, 3]"
                        }
                      ]
                    }
                  }
                ]
              },
              "usageMetadata": {
                "promptTokenCount": 420,
                "responseTokenCount": 180,
                "thoughtsTokenCount": 310,
                "totalTokenCount": 910
              }
            }
        """.trimIndent()

        val frame = GeminiLiveParser.parseServerFrame(toolJson, "gemini-3.8-live-extended-thinking")
        assertEquals("call-42", frame.toolCallId)
        assertNotNull(frame.toolCallSolution)
        assertEquals("Computed 2x2 matrix product.", frame.toolCallSolution?.plainSummary)
        assertEquals(1, frame.toolCallSolution?.steps?.size)
        assertEquals(910L, frame.usage?.totalTokens)
        assertEquals(310L, frame.usage?.thoughtsTokens)
    }

    @Test
    fun parsesBidiGenerateContentLiveModelsAndExcludesTranscribe() {
        val raw = """
            {
              "models": [
                {
                  "name": "models/gemini-3.8-live-extended-thinking",
                  "displayName": "Gemini 3.8 Live Extended Thinking",
                  "supportedGenerationMethods": ["bidiGenerateContent"]
                },
                {
                  "name": "models/gemini-3.5-transcribe-live",
                  "displayName": "Gemini 3.5 Transcribe Live",
                  "supportedGenerationMethods": ["bidiGenerateContent"]
                },
                {
                  "name": "models/gemini-4-custom-live",
                  "displayName": "Gemini 4 Custom Live",
                  "supportedGenerationMethods": ["bidiGenerateContent"]
                }
              ]
            }
        """.trimIndent()

        val res = GeminiResponseParser.parseModelsList(raw)
        assertTrue(res.isSuccess)
        val models = res.getOrThrow()
        assertEquals(2, models.size)
        assertEquals("gemini-3.8-live-extended-thinking", models[0].id)
        assertEquals(GeminiApiProtocol.LIVE_WEBSOCKET, models[0].protocol)
        assertEquals("gemini-4-custom-live", models[1].id)
        assertTrue(models[1].isUnlimitedDaily)
    }
}
