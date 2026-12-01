package com.aeronotes.app.ai

import com.aeronotes.app.data.model.ModelTokenStats
import com.aeronotes.app.data.model.TokenUsage
import com.aeronotes.app.data.prefs.TokenStatsSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TokenTrackingTest {

    @Test
    fun modelTokenStatsAccumulatesPromptOutputAndThoughts() {
        val initial = ModelTokenStats(modelId = "gemini-4-neon")
        val afterOne = initial.addUsage(
            TokenUsage(promptTokens = 400, outputTokens = 150, thoughtsTokens = 650, totalTokens = 1200),
            timestamp = 1000L
        )
        val afterTwo = afterOne.addUsage(
            TokenUsage(promptTokens = 200, outputTokens = 100, thoughtsTokens = 300, totalTokens = 600),
            timestamp = 2000L
        )

        assertEquals(2, afterTwo.requestCount)
        assertEquals(600L, afterTwo.promptTokens)
        assertEquals(250L, afterTwo.outputTokens)
        assertEquals(950L, afterTwo.thoughtsTokens)
        assertEquals(1800L, afterTwo.totalTokens)
        assertEquals(2000L, afterTwo.lastUsedAt)
    }

    @Test
    fun tokenStatsSerializerRoundTripsMap() {
        val map = mapOf(
            "gemini-4-hydrogen" to ModelTokenStats(
                modelId = "gemini-4-hydrogen",
                requestCount = 4,
                promptTokens = 1200,
                outputTokens = 500,
                thoughtsTokens = 0,
                totalTokens = 1700,
                lastUsedAt = 123456L
            ),
            "gemini-4-carbon" to ModelTokenStats(
                modelId = "gemini-4-carbon",
                requestCount = 2,
                promptTokens = 900,
                outputTokens = 400,
                thoughtsTokens = 3100,
                totalTokens = 4400,
                lastUsedAt = 234567L
            )
        )

        val encoded = TokenStatsSerializer.encode(map)
        val decoded = TokenStatsSerializer.decode(encoded)

        assertEquals(2, decoded.size)
        assertEquals(1700L, decoded["gemini-4-hydrogen"]?.totalTokens)
        assertEquals(3100L, decoded["gemini-4-carbon"]?.thoughtsTokens)
        assertEquals(2, decoded["gemini-4-carbon"]?.requestCount)
    }

    @Test
    fun infersTiersAndFormatsTokenCounts() {
        assertEquals(TokenUsageTier.LOW, GeminiModelCatalog.inferTierForModel("gemini-3.5-flash-lite"))
        assertEquals(TokenUsageTier.LOW, GeminiModelCatalog.inferTierForModel("gemini-4-hydrogen"))
        assertEquals(TokenUsageTier.MEDIUM, GeminiModelCatalog.inferTierForModel("gemini-3.8-flash"))
        assertEquals(TokenUsageTier.HIGH, GeminiModelCatalog.inferTierForModel("gemini-4-neon"))
        assertEquals(TokenUsageTier.VERY_HIGH, GeminiModelCatalog.inferTierForModel("gemini-4-carbon"))

        assertEquals("845", GeminiModelCatalog.formatTokenCount(845))
        assertEquals("12.4k", GeminiModelCatalog.formatTokenCount(12400))
        assertEquals("1.5M", GeminiModelCatalog.formatTokenCount(1_500_000))
        assertTrue(TokenStatsSerializer.decode("invalid").isEmpty())
    }
}
