package world.taqwa.app.mushaf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

actual fun decodeMushafPageImage(bytes: ByteArray): ImageBitmap? {
    // The pages are black ink on a transparent background. ALPHA_8 is four times smaller than
    // ARGB_8888 and is exactly the channel the image uses; the fallback is only for a CDN page
    // that unexpectedly arrives with colour.
    val alpha = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ALPHA_8 }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, alpha)?.let { return it.asImageBitmap() }
    val argb = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, argb)?.asImageBitmap()
}
