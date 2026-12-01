package world.taqwa.app.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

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
    hairline = Color(0xFFDDEBED),
    textPrimary = Color(0xFF111111),
    textSecondary = Color(0xFF5C6B6E),
    textTertiary = Color(0xFF98A6A8),
    primary = Color(0xFF53B5BE),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8EFF5),
    onPrimaryContainer = Color(0xFF0F3A3F),
    secondary = Color(0xFF3E9B56),
    accent = Color(0xFF53B5BE),
    ring = Color(0xFF75C3B2),
)

val DarkColors = TaqwaColors(
    background = Color(0xFF121212),
    surface = Color(0xFF1B1F1F),
    hairline = Color(0xFF2C3536),
    textPrimary = Color(0xFFEDEDED),
    textSecondary = Color(0xFFA7B4B6),
    textTertiary = Color(0xFF6F7D7F),
    primary = Color(0xFF7CCBD2),
    onPrimary = Color(0xFF062B2F),
    primaryContainer = Color(0xFF1E3A3D),
    onPrimaryContainer = Color(0xFFD8EFF5),
    secondary = Color(0xFF9AD6C7),
    accent = Color(0xFF7CCBD2),
    ring = Color(0xFF7FC59A),
)

val PreviewWallpaper = Color(0xFF8FA6A8)
