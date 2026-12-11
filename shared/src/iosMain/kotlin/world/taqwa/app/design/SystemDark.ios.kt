package world.taqwa.app.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable

@Composable
actual fun systemInDarkThemeLive(): Boolean = isSystemInDarkTheme()
