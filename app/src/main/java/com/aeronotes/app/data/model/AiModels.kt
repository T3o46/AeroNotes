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
    val engineeringNote: String = ""
)

data class AiFollowUpMessage(
    val question: String,
    val answer: AiSolveResponse
)
