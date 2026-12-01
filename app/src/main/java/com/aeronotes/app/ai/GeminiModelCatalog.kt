package com.aeronotes.app.ai

import java.util.Locale

enum class TokenUsageTier(
    val badge: String,
    val detail: String,
    val level: Int
) {
    LOW(
        badge = "Low Tokens",
        detail = "Minimal token usage — fastest & cheapest",
        level = 1
    ),
    MEDIUM(
        badge = "Medium Tokens",
        detail = "Balanced speed, accuracy & token usage",
        level = 2
    ),
    HIGH(
        badge = "High Tokens • Thinking",
        detail = "Uses extra reasoning/thinking tokens",
        level = 3
    ),
    VERY_HIGH(
        badge = "Very High Tokens • Heavy Thinking",
        detail = "Heaviest thinking token consumption",
        level = 4
    )
}

data class GeminiModelOption(
    val id: String,
    val displayName: String,
    val tier: TokenUsageTier,
    val description: String,
    val isRecommended: Boolean = false,
    val isFromLiveApi: Boolean = false
)

object GeminiModelCatalog {
    const val DEFAULT_MODEL_ID = "gemini-4-hydrogen"

    val legacyDeprecatedModels = setOf(
        "gemini-2.0-flash",
        "gemini-2.5-flash",
        "gemini-2.5-pro"
    )

    val curatedModels: List<GeminiModelOption> = listOf(
        GeminiModelOption(
            id = "gemini-3.5-flash-lite",
            displayName = "Gemini 3.5 Flash-Lite",
            tier = TokenUsageTier.LOW,
            description = "Lowest token usage & fastest; great for quick matrix arithmetic and high-volume checks."
        ),
        GeminiModelOption(
            id = "gemini-4-hydrogen",
            displayName = "Gemini 4 Hydrogen",
            tier = TokenUsageTier.LOW,
            description = "Fast everyday Gemini 4 model with free-tier support and strong handwriting vision.",
            isRecommended = true
        ),
        GeminiModelOption(
            id = "gemini-3.8-flash",
            displayName = "Gemini 3.8 Flash",
            tier = TokenUsageTier.MEDIUM,
            description = "Balanced speed and multi-step engineering derivation accuracy."
        ),
        GeminiModelOption(
            id = "gemini-4-argon",
            displayName = "Gemini 4 Argon",
            tier = TokenUsageTier.HIGH,
            description = "Strong math, physics & aerospace reasoning — generates extra thinking tokens."
        ),
        GeminiModelOption(
            id = "gemini-4-neon",
            displayName = "Gemini 4 Neon",
            tier = TokenUsageTier.HIGH,
            description = "Deep frontier analytical reasoning — higher thinking token consumption."
        ),
        GeminiModelOption(
            id = "gemini-4-carbon",
            displayName = "Gemini 4 Carbon",
            tier = TokenUsageTier.VERY_HIGH,
            description = "Top-tier frontier scientific reasoning — highest token usage per solve."
        )
    )

    private val curatedById = curatedModels.associateBy { it.id }

    fun findCurated(modelId: String): GeminiModelOption? = curatedById[modelId.trim()]

    fun inferTierForModel(modelId: String): TokenUsageTier {
        curatedById[modelId.trim()]?.let { return it.tier }
        val lower = modelId.lowercase(Locale.US)
        return when {
            "carbon" in lower || "ultra" in lower -> TokenUsageTier.VERY_HIGH
            "argon" in lower || "neon" in lower || "pro" in lower || "thinking" in lower -> TokenUsageTier.HIGH
            "lite" in lower || "hydrogen" in lower || "nano" in lower -> TokenUsageTier.LOW
            "flash" in lower -> TokenUsageTier.MEDIUM
            else -> TokenUsageTier.MEDIUM
        }
    }

    fun formatTokenCount(count: Long): String = when {
        count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
        count >= 1_000L -> String.format(Locale.US, "%.1fk", count / 1_000.0)
        else -> count.toString()
    }
}
