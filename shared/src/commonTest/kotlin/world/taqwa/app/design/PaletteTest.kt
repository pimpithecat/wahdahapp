package world.taqwa.app.design

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class PaletteTest {
    @Test
    fun lightThemeUsesTheToskaIdentity() {
        assertEquals(Color(0xFF53B5BE), LightColors.primary)
        assertEquals(Color(0xFFD8EFF5), LightColors.primaryContainer)
        assertEquals(Color(0xFFFFFFFF), LightColors.onPrimary)
        assertEquals(Color(0xFF111111), LightColors.textPrimary)
    }

    @Test
    fun darkThemeSoftensTheToskaAndUsesADarkNeutral() {
        assertEquals(Color(0xFF7CCBD2), DarkColors.primary)
        assertEquals(Color(0xFF121212), DarkColors.background)
        assertEquals(Color(0xFFEDEDED), DarkColors.textPrimary)
    }

    @Test
    fun accentAndPrimaryStayTheSameRole() {
        assertEquals(LightColors.primary, LightColors.accent)
        assertEquals(DarkColors.primary, DarkColors.accent)
    }

    @Test
    fun darkIsNotAnInvertedLightMode() {
        assertEquals(Color(0xFF121212), DarkColors.background)
        assertEquals(Color(0xFF1B1F1F), DarkColors.surface)
        assertNotEquals(DarkColors.background, DarkColors.surface)
    }
}
