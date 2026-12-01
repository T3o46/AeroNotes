package com.aeronotes.app.math

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LatexParserTest {

    @Test
    fun parsesMatrixMultiplicationWithBrackets() {
        val node = LatexParser.parse(
            """\begin{bmatrix} 2 & 1 \\ 0 & 3 \end{bmatrix} \cdot \begin{bmatrix} 4 & -1 \\ 2 & 5 \end{bmatrix} = \begin{bmatrix} 10 & 3 \\ 6 & 15 \end{bmatrix}"""
        )
        assertTrue(node is MathNode.Row)
        val row = node as MathNode.Row
        val matrices = row.children.filterIsInstance<MathNode.Matrix>()
        assertEquals(3, matrices.size)
        assertEquals(MatrixDelimiter.BRACKET, matrices[0].delimiter)
        assertEquals(2, matrices[0].rows.size)
        assertEquals(2, matrices[0].rows[0].size)
    }

    @Test
    fun parsesNestedFractionsAndSqrt() {
        val node = LatexParser.parse("""\frac{\sqrt{v^2 + 2gh}}{2\rho}""")
        assertTrue(node is MathNode.Fraction)
        val frac = node as MathNode.Fraction
        assertTrue(frac.numerator is MathNode.Sqrt)
    }

    @Test
    fun parsesSubscriptsSuperscriptsAndGreekSymbols() {
        val node = LatexParser.parse("""C_{L,\alpha} + \Delta \theta^2""")
        assertTrue(node is MathNode.Row)
        val row = node as MathNode.Row
        assertTrue(row.children.first() is MathNode.Script)
        val firstScript = row.children.first() as MathNode.Script
        assertTrue(firstScript.sub != null)
    }

    @Test
    fun parsesMixedProseInlineAndDisplayMath() {
        val segments = LatexParser.parseMixedContent(
            "Using lift equation \$L = \\frac{1}{2} \\rho v^2 S C_L\$, we get:\n\$\$C_L = 0.85\$\$"
        )
        assertEquals(4, segments.size)
        assertTrue(segments[0] is RichMathSegment.Prose)
        assertTrue(segments[1] is RichMathSegment.InlineMath)
        assertTrue(segments[2] is RichMathSegment.Prose)
        assertTrue(segments[3] is RichMathSegment.DisplayMath)
    }

    @Test
    fun handlesMalformedLatexGracefully() {
        val node = LatexParser.parse("""\frac{\begin{bmatrix} 1 & 2""")
        assertTrue(node is MathNode.Fraction || node is MathNode.Text || node is MathNode.Row)
    }
}
