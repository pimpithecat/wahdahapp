package world.taqwa.app.design

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The system night setting as last delivered to the app. The Application keeps it current from
 * every configuration change (`TaqwaApplication`), so the theme repaints without the Activity
 * being recreated — which it is not, because the manifest handles `uiMode` itself. Reading
 * `LocalConfiguration` alone was not enough: with `uiMode` in `configChanges`, Compose's local
 * stayed at the value the composition started with until a full restart.
 */
private var systemNight by mutableStateOf(false)

fun updateSystemNight(isNight: Boolean) {
    systemNight = isNight
}

@Composable
actual fun systemInDarkThemeLive(): Boolean = systemNight

/** Reads the night mask of a configuration, for the Application's initial value and callbacks. */
fun Configuration.isNightMode(): Boolean =
    uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
