package world.taqwa.app.notifications

import androidx.compose.runtime.Composable

/**
 * "From your phone" is not offered on iOS yet: the file would also need trimming to iOS's
 * 30-second notification cap. The sheet hides the section and the setting keeps a bundled voice.
 */
actual val customAdhanSupported: Boolean = false

actual fun currentCustomAdhan(): CustomAdhanInfo? = null

actual fun removeCustomAdhan() = Unit

@Composable
actual fun rememberCustomAdhanPicker(onPicked: (CustomAdhanInfo?) -> Unit): () -> Unit = {}
