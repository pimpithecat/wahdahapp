package world.taqwa.app.mushaf

import androidx.compose.ui.graphics.ImageBitmap

/** Decodes one transparent page PNG into an [ImageBitmap], or null when the bytes are not one. */
expect fun decodeMushafPageImage(bytes: ByteArray): ImageBitmap?
