package com.aeronotes.app.data

import com.aeronotes.app.data.model.AiStep
import com.aeronotes.app.data.model.PageContent
import com.aeronotes.app.data.model.PageContentSerializer
import com.aeronotes.app.data.model.PinnedAiCard
import com.aeronotes.app.data.model.Stroke
import com.aeronotes.app.data.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageContentSerializerTest {

    @Test
    fun roundTripsStrokesAndPinnedCards() {
        val original = PageContent(
            strokes = listOf(
                Stroke(
                    id = "s1",
                    points = listOf(StrokePoint(10f, 20f, 0.7f), StrokePoint(30f, 45f, 0.85f)),
                    colorArgb = 0xFF0F172AL,
                    strokeWidth = 4.5f,
                    isHighlighter = false
                ),
                Stroke(
                    id = "s2",
                    points = listOf(StrokePoint(50f, 60f, 0.5f)),
                    colorArgb = 0xFFFACC15L,
                    strokeWidth = 24f,
                    isHighlighter = true
                )
            ),
            pinnedCards = listOf(
                PinnedAiCard(
                    id = "c1",
                    x = 120f,
                    y = 240f,
                    width = 460f,
                    recognizedLatex = """\begin{bmatrix} 2 & 1 \\ 0 & 3 \end{bmatrix}""",
                    answerLatex = """\begin{bmatrix} 10 & 3 \\ 6 & 15 \end{bmatrix}""",
                    summary = "Row-by-column dot product.",
                    steps = listOf(
                        AiStep("Row 1, Col 1", "2*4 + 1*2 = 10", "2\\cdot 4 + 1\\cdot 2 = 10")
                    ),
                    modeName = "SOLVE"
                )
            )
        )

        val encoded = PageContentSerializer.encode(original)
        val decoded = PageContentSerializer.decode(encoded)

        assertEquals(2, decoded.strokes.size)
        assertEquals("s1", decoded.strokes[0].id)
        assertEquals(2, decoded.strokes[0].points.size)
        assertEquals(0.85f, decoded.strokes[0].points[1].pressure, 0.001f)
        assertTrue(decoded.strokes[1].isHighlighter)

        assertEquals(1, decoded.pinnedCards.size)
        assertEquals("c1", decoded.pinnedCards[0].id)
        assertEquals(1, decoded.pinnedCards[0].steps.size)
        assertEquals("Row 1, Col 1", decoded.pinnedCards[0].steps[0].title)
    }

    @Test
    fun malformedJsonReturnsEmptyContent() {
        val decoded = PageContentSerializer.decode("{not valid json")
        assertTrue(decoded.strokes.isEmpty())
        assertTrue(decoded.pinnedCards.isEmpty())
    }
}
