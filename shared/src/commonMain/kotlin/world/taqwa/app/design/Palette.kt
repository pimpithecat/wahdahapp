package world.taqwa.app.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Wahdah Islamiyah's own palette (design system v3.4): Globe Teal for the primary, Menara Emerald
 * for the secondary, and a canvas that is pure white in light and deep teal-slate in dark. The
 * field names are the app's own — screens read `primary`, `surface`, `textPrimary` — so only the
 * values changed when the brand arrived.
 */
@Immutable
data class TaqwaColors(
    val background: Color,
    val surface: Color,
    val hairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val accent: Color,
    val ring: Color,
)

val LightColors = TaqwaColors(
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    hairline = Color(0xFFE3F3F6),
    textPrimary = Color(0xFF0E2329),
    textSecondary = Color(0xFF4D666E),
    textTertiary = Color(0xFF7F979E),
    primary = Color(0xFF007A87),
    onPrimary = Color(0xFFF2FAFB),
    primaryContainer = Color(0xFFE3F3F6),
    onPrimaryContainer = Color(0xFF004E59),
    secondary = Color(0xFF1D7A5E),
    accent = Color(0xFF007A87),
    ring = Color(0xFF007A87),
)

val DarkColors = TaqwaColors(
    background = Color(0xFF071317),
    surface = Color(0xFF10242B),
    hairline = Color(0xFF183540),
    textPrimary = Color(0xFFEAF4F6),
    textSecondary = Color(0xFF7F9CA3),
    // The spec's muted, held back to 75 % so a third-level line recedes further than the second.
    textTertiary = Color(0xFF7F9CA3).copy(alpha = 0.75f),
    primary = Color(0xFF00AAB9),
    onPrimary = Color(0xFF041014),
    primaryContainer = Color(0xFF004E59),
    onPrimaryContainer = Color(0xFFEAF4F6),
    secondary = Color(0xFF63C2A2),
    accent = Color(0xFF00AAB9),
    ring = Color(0xFF00AAB9),
)

/** Semantic status colours from `tokens.json` §3.6, for the few places a state is not a brand role. */
object StatusColors {
    val successLight = Color(0xFF146C43)
    val successDark = Color(0xFF4FD196)
    val warningLight = Color(0xFF9A5B00)
    val warningDark = Color(0xFFF5B841)
    val dangerLight = Color(0xFFB42318)
    val dangerDark = Color(0xFFF97066)
    val infoLight = Color(0xFF175CD3)
    val infoDark = Color(0xFF6DA8F8)
}

val PreviewWallpaper = Color(0xFF8FA6A8)
