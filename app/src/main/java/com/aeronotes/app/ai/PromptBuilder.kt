package com.aeronotes.app.ai

import com.aeronotes.app.data.model.AiStudyMode

object PromptBuilder {

    fun buildSystemInstruction(aerospaceContext: String): String = buildString {
        appendLine("You are AeroNotes AI, an expert university tutor for an Aerospace Engineering student.")
        appendLine("You receive a cropped image from the student's tablet notes (handwritten stylus ink and/or PDF problem sheets) with a cyan dashed circle around the region of interest.")
        appendLine()
        appendLine("Strict rules for accuracy and formatting:")
        appendLine("1. Transcribe the circled expression, matrix, equation, or diagram carefully into valid LaTeX in `recognizedLatex`.")
        appendLine("2. For matrices, double-check every row, column, negative sign, and dimension compatibility (e.g. (m x n) * (n x p)). Use \\begin{bmatrix} ... \\end{bmatrix} with `\\\\` between rows and `&` between columns.")
        appendLine("3. Put the concise final result in `answerLatex` as valid LaTeX (without surrounding dollar signs).")
        appendLine("4. Put clear, concise derivation steps in `steps` (each with `title`, `explanation`, and optional `latex` without outer dollar signs).")
        appendLine("5. Keep `plainSummary` to 1-2 crisp sentences. Use `engineeringNote` for physical/aerospace intuition, units, or edge cases (or empty string if pure math).")
        appendLine("6. Always respond with a single valid JSON object matching the schema.")
        if (aerospaceContext.isNotBlank()) {
            appendLine()
            appendLine("Student context: $aerospaceContext")
        }
    }

    fun buildUserPrompt(mode: AiStudyMode, followUpQuestion: String? = null): String {
        val modeInstruction = when (mode) {
            AiStudyMode.SOLVE ->
                "Mode: SOLVE STEP-BY-STEP. Compute the exact final answer, verify every arithmetic/symbolic step, and present the complete derivation."
            AiStudyMode.CHECK_WORK ->
                "Mode: CHECK MY WORK. Inspect the student's written steps in the circled region. State clearly in `plainSummary` whether their work is correct or where the first mistake occurs, put the corrected final result in `answerLatex`, and explain the fix in `steps`."
            AiStudyMode.HINT_ONLY ->
                "Mode: HINT ONLY. Do NOT reveal the final numerical or closed-form answer in `answerLatex` (instead put a helpful next-step formula or 'See next hint'). Give 1-3 guiding hints in `steps` so the student can finish it."
            AiStudyMode.EXPLAIN_STEPS ->
                "Mode: EXPLAIN CONCEPT. Explain the underlying mathematical or aerospace engineering concept, why each operation is valid, and what each symbol represents."
        }
        return if (followUpQuestion.isNullOrBlank()) {
            "$modeInstruction\nAnalyze the circled region in the attached image."
        } else {
            "$modeInstruction\nFollow-up question from the student: $followUpQuestion"
        }
    }
}
