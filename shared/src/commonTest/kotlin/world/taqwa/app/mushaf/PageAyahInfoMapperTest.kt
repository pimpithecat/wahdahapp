package world.taqwa.app.mushaf

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PageAyahInfoMapperTest {

    @Test
    fun glyphsOnOneLineAreUnionIntoOneAyahRectangle() {
        val info = pageAyahInfo(
            13,
            listOf(
                GlyphRow(1, 2, 84, 10f, 20f, 30f, 40f),
                GlyphRow(1, 2, 84, 40f, 15f, 90f, 45f),
                GlyphRow(2, 2, 84, 5f, 60f, 70f, 90f),
                GlyphRow(2, 2, 85, 100f, 60f, 180f, 90f),
            ),
        )
        assertEquals(2, info.ayahBounds.getValue(2 to 84).size)
        assertEquals(Rect(10f, 15f, 90f, 45f), info.ayahBounds.getValue(2 to 84)[0].rect)
        assertEquals(Rect(5f, 60f, 70f, 90f), info.ayahBounds.getValue(2 to 84)[1].rect)
        assertEquals(Rect(100f, 60f, 180f, 90f), info.ayahBounds.getValue(2 to 85).single().rect)
    }

    @Test
    fun pageBoundsCoverEveryGlyph() {
        val info = pageAyahInfo(
            3,
            listOf(
                GlyphRow(1, 2, 6, 10f, 20f, 30f, 40f),
                GlyphRow(2, 2, 6, 5f, 50f, 70f, 90f),
            ),
        )
        assertEquals(Rect(5f, 20f, 70f, 90f), info.pageBounds)
    }

    @Test
    fun anEmptyPageHasNoBounds() {
        val info = pageAyahInfo(1, emptyList())
        assertEquals(Rect.Zero, info.pageBounds)
        assertTrue(info.ayahBounds.isEmpty())
    }
}
