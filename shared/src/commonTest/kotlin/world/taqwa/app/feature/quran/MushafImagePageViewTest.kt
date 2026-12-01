package world.taqwa.app.feature.quran

import androidx.compose.ui.geometry.Rect
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MushafImagePageViewTest {

    private val page = PageAyahInfo(
        page = 13,
        pageBounds = Rect(0f, 0f, 1260f, 2038f),
        ayahBounds = mapOf(
            (2 to 84) to listOf(AyahLineBounds(1, Rect(100f, 100f, 200f, 150f))),
            (2 to 85) to listOf(
                AyahLineBounds(2, Rect(100f, 200f, 200f, 250f)),
                AyahLineBounds(3, Rect(300f, 200f, 400f, 250f)),
            ),
        ),
    )

    @Test
    fun anExactTapInsideAnAyahReturnsIt() {
        assertEquals(2 to 84, findAyahAt(page, 150f, 120f))
        assertEquals(2 to 85, findAyahAt(page, 350f, 220f))
    }

    @Test
    fun aTapBetweenLinesFallsBackToTheClosestLine() {
        // 20 px below ayah 84 and 40 px above ayah 85: the first line wins.
        assertEquals(2 to 84, findAyahAt(page, 150f, 170f))
    }

    @Test
    fun aTapBetweenTwoAyahsOnOneLineFallsBackToTheClosestX() {
        // y is inside line 2; x 260 is 60 from the first ayah and 40 from the second.
        assertEquals(2 to 85, findAyahAt(page, 260f, 220f))
    }

    @Test
    fun aTapInThePageMarginsStillFindsTheClosestAyah() {
        assertEquals(2 to 84, findAyahAt(page, 10f, 10f))
    }

    @Test
    fun aPageWithNoBoundsFindsNothing() {
        assertNull(findAyahAt(PageAyahInfo(13, Rect.Zero, emptyMap()), 0f, 0f))
    }

    @Test
    fun thePageIsScaledToFitAndCentred() {
        val transform = pageTransform(
            canvasWidth = 600f,
            canvasHeight = 1000f,
            imageWidth = 1260,
            imageHeight = 2038,
        )
        assertTrue(abs(transform.scale - 600f / 1260f).let { it < 1e-4f })
        assertEquals(0f, transform.left)
        assertTrue(transform.top > 0f)
        assertEquals(600f, transform.width)
    }
}
