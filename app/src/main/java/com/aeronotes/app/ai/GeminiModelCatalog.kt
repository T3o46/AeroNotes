package com.aeronotes.app.ai

import java.util.Locale

enum class GeminiApiProtocol {
    REST_GENERATE_CONTENT,
    LIVE_WEBSOCKET
}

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
    val bestFor: String,
    val description: String,
    val protocol: GeminiApiProtocol = GeminiApiProtocol.REST_GENERATE_CONTENT,
    val isUnlimitedDaily: Boolean = false,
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
        // Live API WebSocket models (Unlimited RPD / 65K TPM)
        GeminiModelOption(
            id = "gemini-3.8-live-extended-thinking",
            displayName = "Gemini 3.8 Live Extended Thinking",
            tier = TokenUsageTier.HIGH,
            bestFor = "Best for: Unlimited daily deep aerospace & matrix derivations (65K TPM)",
            description = "Live WebSocket model with extended thinking and unlimited daily requests.",
            protocol = GeminiApiProtocol.LIVE_WEBSOCKET,
            isUnlimitedDaily = true
        ),
        GeminiModelOption(
            id = "gemini-3.8-live",
            displayName = "Gemini 3.8 Live",
            tier = TokenUsageTier.MEDIUM,
            bestFor = "Best for: Unlimited daily homework solving & handwriting vision (65K TPM)",
            description = "Fast Live WebSocket multimodal model with unlimited daily requests.",
            protocol = GeminiApiProtocol.LIVE_WEBSOCKET,
            isUnlimitedDaily = true
        ),
        GeminiModelOption(
            id = "gemini-3.1-flash-live-preview",
            displayName = "Gemini 3.1 Flash Live",
            tier = TokenUsageTier.LOW,
            bestFor = "Best for: Unlimited daily quick solves & practice drills (65K TPM)",
            description = "Lightest Live WebSocket model for rapid everyday problem checks.",
            protocol = GeminiApiProtocol.LIVE_WEBSOCKET,
            isUnlimitedDaily = true
        ),

        // Standard REST API models (Strict JSON LaTeX)
        GeminiModelOption(
            id = "gemini-3.5-flash-lite",
            displayName = "Gemini 3.5 Flash-Lite",
            tier = TokenUsageTier.LOW,
            bestFor = "Best for: Quick matrix arithmetic & saving tokens",
            description = "Lowest token usage & fastest REST model."
        ),
        GeminiModelOption(
            id = "gemini-4-hydrogen",
            displayName = "Gemini 4 Hydrogen",
            tier = TokenUsageTier.LOW,
            bestFor = "Best for: Everyday homework, clean handwriting OCR & fast answers",
            description = "Fast Gemini 4 workhorse with strict LaTeX output and free-tier support.",
            isRecommended = true
        ),
        GeminiModelOption(
            id = "gemini-3.8-flash",
            displayName = "Gemini 3.8 Flash",
            tier = TokenUsageTier.MEDIUM,
            bestFor = "Best for: Multi-step ODEs, aerodynamics & PDF problem sheets",
            description = "Balanced speed and multi-step engineering derivation accuracy."
        ),
        GeminiModelOption(
            id = "gemini-4-argon",
            displayName = "Gemini 4 Argon",
            tier = TokenUsageTier.HIGH,
            bestFor = "Best for: Hard orbital mechanics, fluids & rigorous proofs",
            description = "Thinking model tuned for math, physics, and engineering."
        ),
        GeminiModelOption(
            id = "gemini-4-neon",
            displayName = "Gemini 4 Neon",
            tier = TokenUsageTier.HIGH,
            bestFor = "Best for: Complex multi-part exam problems & checking long work",
            description = "Frontier analytical reasoning with higher thinking token use."
        ),
        GeminiModelOption(
            id = "gemini-4-carbon",
            displayName = "Gemini 4 Carbon",
            tier = TokenUsageTier.VERY_HIGH,
            bestFor = "Best for: Toughest research/thesis derivations (heaviest tokens)",
            description = "Top-tier frontier scientific reasoning — highest token consumption."
        )
    )

    private val curatedById = curatedModels.associateBy { it.id }

    fun findCurated(modelId: String): GeminiModelOption? = curatedById[modelId.trim()]

    fun isLiveApiModel(modelId: String): Boolean {
        val clean = modelId.trim()
        curatedById[clean]?.let { return it.protocol == GeminiApiProtocol.LIVE_WEBSOCKET }
        val lower = clean.lowercase(Locale.US)
        return "-live" in lower || "native-audio" in lower
    }

    fun inferTierForModel(modelId: String): TokenUsageTier {
        curatedById[modelId.trim()]?.let { return it.tier }
        val lower = modelId.lowercase(Locale.US)
        return when {
            "carbon" in lower || "ultra" in lower -> TokenUsageTier.VERY_HIGH
            "extended-thinking" in lower || "argon" in lower || "neon" in lower || "pro" in lower || "thinking" in lower -> TokenUsageTier.HIGH
            "lite" in lower || "hydrogen" in lower || "nano" in lower -> TokenUsageTier.LOW
            "flash" in lower || "live" in lower -> TokenUsageTier.MEDIUM
            else -> TokenUsageTier.MEDIUM
        }
    }

    fun formatTokenCount(count: Long): String = when {
        count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
        count >= 1_000L -> String.format(Locale.US, "%.1fk", count / 1_000.0)
        else -> count.toString()
    }
}
