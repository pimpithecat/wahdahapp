package world.taqwa.app.feature.quran

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlin.math.roundToInt

/** One ayah's bounds on a single printed line, in the page image's own pixels. */
data class AyahLineBounds(val line: Int, val rect: Rect)

/** Everything the spike renderer needs for one page, independent of Compose drawing. */
data class PageAyahInfo(
    val page: Int,
    val pageBounds: Rect,
    val ayahBounds: Map<Pair<Int, Int>, List<AyahLineBounds>>,
)

/** Where the page image lands inside the canvas. */
internal data class PageTransform(
    val scale: Float,
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

internal fun pageTransform(
    canvasWidth: Float,
    canvasHeight: Float,
    imageWidth: Int,
    imageHeight: Int,
): PageTransform {
    val scale = min(canvasWidth / imageWidth, canvasHeight / imageHeight)
    val width = imageWidth * scale
    val height = imageHeight * scale
    return PageTransform(
        scale = scale,
        left = (canvasWidth - width) / 2f,
        top = (canvasHeight - height) / 2f,
        width = width,
        height = height,
    )
}

/**
 * The ayah under a page-image coordinate, or the closest ayah on the closest line when the tap
 * lands between glyphs. This is the coordinate-only equivalent of the old wordAtX hit-test, and
 * is deliberately pure so it can be unit-tested without a screen.
 */
internal fun findAyahAt(info: PageAyahInfo, x: Float, y: Float): Pair<Int, Int>? {
    for ((ayah, lines) in info.ayahBounds) {
        for (bounds in lines) {
            if (bounds.rect.contains(Offset(x, y))) return ayah
        }
    }

    var closestLine = Int.MAX_VALUE
    var closestLineDelta = Float.MAX_VALUE
    for (lines in info.ayahBounds.values) {
        for (bounds in lines) {
            val delta = when {
                y < bounds.rect.top -> bounds.rect.top - y
                y > bounds.rect.bottom -> y - bounds.rect.bottom
                else -> 0f
            }
            if (delta < closestLineDelta) {
                closestLineDelta = delta
                closestLine = bounds.line
            }
        }
    }
    if (closestLine == Int.MAX_VALUE) return null

    var closestAyah: Pair<Int, Int>? = null
    var closestXDelta = Float.MAX_VALUE
    for ((ayah, lines) in info.ayahBounds) {
        for (bounds in lines) {
            if (bounds.line != closestLine) continue
            val delta = when {
                x < bounds.rect.left -> bounds.rect.left - x
                x > bounds.rect.right -> x - bounds.rect.right
                else -> 0f
            }
            if (delta < closestXDelta) {
                closestXDelta = delta
                closestAyah = ayah
            }
        }
    }
    return closestAyah
}

/**
 * Phase 0 spike renderer: the printed page image, scaled to fit and centred, with the selected
 * ayah's line rectangles drawn over it. The image is transparent ink, so the theme background
 * shows through; in dark mode the ink is tinted with [textColor].
 */
@Composable
fun MushafImagePageView(
    image: ImageBitmap,
    info: PageAyahInfo,
    highlighted: Pair<Int, Int>?,
    accent: Color,
    textColor: Color,
    dark: Boolean,
    modifier: Modifier = Modifier,
    playing: Pair<Int, Int>? = null,
    focus: Pair<Int, Int>? = null,
    focusAlpha: Float = 0f,
    focusFill: Color = accent,
    focusBorder: Color = accent,
    onTapAyah: (Pair<Int, Int>) -> Unit = {},
    onTapPage: () -> Unit = {},
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(image, info) {
                fun ayahAt(position: androidx.compose.ui.geometry.Offset): Pair<Int, Int>? {
                    val transform = pageTransform(
                        canvasWidth = size.width.toFloat(),
                        canvasHeight = size.height.toFloat(),
                        imageWidth = image.width,
                        imageHeight = image.height,
                    )
                    val pageX = (position.x - transform.left) / transform.scale
                    val pageY = (position.y - transform.top) / transform.scale
                    return findAyahAt(info, pageX, pageY)
                }
                detectTapGestures(
                    // A tap is the bar's toggle and never touches the selection; a held press
                    // selects the ayah and the highlight stays after the finger leaves.
                    onLongPress = { position -> ayahAt(position)?.let(onTapAyah) },
                    onTap = { onTapPage() },
                )
            },
    ) {
        val transform = pageTransform(
            canvasWidth = size.width,
            canvasHeight = size.height,
            imageWidth = image.width,
            imageHeight = image.height,
        )
        drawImage(
            image = image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(image.width, image.height),
            dstOffset = IntOffset(transform.left.roundToInt(), transform.top.roundToInt()),
            dstSize = IntSize(transform.width.roundToInt(), transform.height.roundToInt()),
            filterQuality = FilterQuality.Medium,
            colorFilter = if (dark) ColorFilter.tint(textColor) else null,
        )

        fun drawAyah(ayah: Pair<Int, Int>, fillAlpha: Float, strokeAlpha: Float) {
            info.ayahBounds[ayah]?.forEach { bounds ->
                val rect = Rect(
                    left = transform.left + bounds.rect.left * transform.scale,
                    top = transform.top + bounds.rect.top * transform.scale,
                    right = transform.left + bounds.rect.right * transform.scale,
                    bottom = transform.top + bounds.rect.bottom * transform.scale,
                )
                drawRoundRect(
                    color = accent.copy(alpha = fillAlpha),
                    topLeft = rect.topLeft,
                    size = Size(rect.width, rect.height),
                    cornerRadius = CornerRadius(6.dp.toPx()),
                )
                drawRoundRect(
                    color = accent.copy(alpha = strokeAlpha),
                    topLeft = rect.topLeft,
                    size = Size(rect.width, rect.height),
                    cornerRadius = CornerRadius(6.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }
        highlighted?.let { drawAyah(it, if (dark) 0.22f else 0.16f, 0.55f) }
        playing?.let { drawAyah(it, if (dark) 0.40f else 0.28f, 0.85f) }
        focus?.let { ayah ->
            if (focusAlpha > 0f) {
                info.ayahBounds[ayah]?.forEach { bounds ->
                    val rect = Rect(
                        left = transform.left + bounds.rect.left * transform.scale,
                        top = transform.top + bounds.rect.top * transform.scale,
                        right = transform.left + bounds.rect.right * transform.scale,
                        bottom = transform.top + bounds.rect.bottom * transform.scale,
                    )
                    drawRoundRect(
                        color = focusFill.copy(alpha = 0.25f * focusAlpha),
                        topLeft = rect.topLeft,
                        size = Size(rect.width, rect.height),
                        cornerRadius = CornerRadius(6.dp.toPx()),
                    )
                    drawRoundRect(
                        color = focusBorder.copy(alpha = focusAlpha),
                        topLeft = rect.topLeft,
                        size = Size(rect.width, rect.height),
                        cornerRadius = CornerRadius(6.dp.toPx()),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
            }
        }
    }
}
