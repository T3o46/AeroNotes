package com.aeronotes.app.math

enum class MatrixDelimiter {
    BRACKET,
    PAREN,
    VBAR,
    DOUBLE_VBAR,
    BRACE,
    NONE
}

enum class AccentKind {
    VEC,
    HAT,
    BAR,
    DOT,
    DDOT
}

enum class TextStyleKind {
    BOLD,
    ROMAN,
    CALLIGRAPHIC
}

sealed interface MathNode {
    data class Row(val children: List<MathNode>) : MathNode
    data class Text(
        val value: String,
        val italic: Boolean = false,
        val bold: Boolean = false
    ) : MathNode

    data class Fraction(val numerator: MathNode, val denominator: MathNode) : MathNode
    data class Sqrt(val radicand: MathNode, val index: MathNode? = null) : MathNode
    data class Script(val base: MathNode, val sub: MathNode?, val sup: MathNode?) : MathNode
    data class Matrix(
        val rows: List<List<MathNode>>,
        val delimiter: MatrixDelimiter = MatrixDelimiter.BRACKET
    ) : MathNode

    data class Accent(val base: MathNode, val kind: AccentKind) : MathNode
    data class Styled(val content: MathNode, val style: TextStyleKind) : MathNode
    data class Delimited(val left: String, val content: MathNode, val right: String) : MathNode
    data class Space(val emWidth: Float = 0.25f) : MathNode
}

sealed interface RichMathSegment {
    data class Prose(val text: String) : RichMathSegment
    data class InlineMath(val node: MathNode) : RichMathSegment
    data class DisplayMath(val node: MathNode) : RichMathSegment
}
