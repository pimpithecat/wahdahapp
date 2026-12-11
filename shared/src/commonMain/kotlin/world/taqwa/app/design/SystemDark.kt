package world.taqwa.app.design

import androidx.compose.runtime.Composable

/**
 * The system's dark setting, observed live. On Android it reads `LocalConfiguration.uiMode`, which
 * the platform updates in place even when the Activity handles `uiMode` as a configuration change
 * (as this app does, so switching the system theme never recreates it and tab/scroll state stays);
 * on iOS it is Compose's own system-theme observation.
 */
@Composable
expect fun systemInDarkThemeLive(): Boolean
