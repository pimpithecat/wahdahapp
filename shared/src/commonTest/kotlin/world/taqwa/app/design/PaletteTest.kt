package world.taqwa.app.design

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class PaletteTest {
    @Test
    fun lightThemeUsesTheWahdahIdentity() {
        assertEquals(Color(0xFF007A87), LightColors.primary)
        assertEquals(Color(0xFFE3F3F6), LightColors.primaryContainer)
        assertEquals(Color(0xFFF2FAFB), LightColors.onPrimary)
        assertEquals(Color(0xFF0E2329), LightColors.textPrimary)
        assertEquals(Color(0xFFFFFFFF), LightColors.background)
        assertEquals(Color(0xFFFFFFFF), LightColors.surface)
    }

    @Test
    fun darkThemeUsesTheDeepTealSlateAndGlobeTeal() {
        assertEquals(Color(0xFF00AAB9), DarkColors.primary)
        assertEquals(Color(0xFF071317), DarkColors.background)
        assertEquals(Color(0xFF10242B), DarkColors.surface)
        assertEquals(Color(0xFFEAF4F6), DarkColors.textPrimary)
    }

    @Test
    fun accentAndPrimaryStayTheSameRole() {
        assertEquals(LightColors.primary, LightColors.accent)
        assertEquals(DarkColors.primary, DarkColors.accent)
        assertEquals(LightColors.primary, LightColors.ring)
        assertEquals(DarkColors.primary, DarkColors.ring)
    }

    @Test
    fun darkIsNotAnInvertedLightMode() {
        assertEquals(Color(0xFF071317), DarkColors.background)
        assertEquals(Color(0xFF10242B), DarkColors.surface)
        assertNotEquals(DarkColors.background, DarkColors.surface)
    }
}
