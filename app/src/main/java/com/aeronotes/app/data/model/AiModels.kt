package com.aeronotes.app.data.model

enum class AiStudyMode(
    val label: String,
    val shortLabel: String,
    val description: String
) {
    SOLVE(
        label = "Solve Step-by-Step",
        shortLabel = "Solve",
        description = "Compute the exact final answer and show clear derivation steps."
    ),
    CHECK_WORK(
        label = "Check My Work",
        shortLabel = "Check",
        description = "Inspect the circled steps, point out any errors, and show the correction."
    ),
    HINT_ONLY(
        label = "Hint Only",
        shortLabel = "Hint",
        description = "Give the next conceptual hint without spoiling the final answer."
    ),
    EXPLAIN_STEPS(
        label = "Explain Concept",
        shortLabel = "Explain",
        description = "Explain the underlying math or aerospace theory behind the circled expression."
    )
}

data class TokenUsage(
    val promptTokens: Long = 0L,
    val outputTokens: Long = 0L,
    val thoughtsTokens: Long = 0L,
    val totalTokens: Long = 0L
) {
    val effectiveTotal: Long
        get() = if (totalTokens > 0L) totalTokens else (promptTokens + outputTokens + thoughtsTokens)
}

data class ModelTokenStats(
    val modelId: String,
    val requestCount: Int = 0,
    val promptTokens: Long = 0L,
    val outputTokens: Long = 0L,
    val thoughtsTokens: Long = 0L,
    val totalTokens: Long = 0L,
    val lastUsedAt: Long = 0L
) {
    fun addUsage(usage: TokenUsage, timestamp: Long = System.currentTimeMillis()): ModelTokenStats =
        copy(
            requestCount = requestCount + 1,
            promptTokens = promptTokens + usage.promptTokens,
            outputTokens = outputTokens + usage.outputTokens,
            thoughtsTokens = thoughtsTokens + usage.thoughtsTokens,
            totalTokens = totalTokens + usage.effectiveTotal,
            lastUsedAt = timestamp
        )
}

data class AiStep(
    val title: String,
    val explanation: String,
    val latex: String = ""
)

data class AiSolveResponse(
    val recognizedLatex: String,
    val answerLatex: String,
    val plainSummary: String,
    val steps: List<AiStep>,
    val engineeringNote: String = "",
    val modelId: String = "",
    val usage: TokenUsage? = null
)

data class AiFollowUpMessage(
    val question: String,
    val answer: AiSolveResponse
)
