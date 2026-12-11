package world.taqwa.app.feature.quran

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import world.taqwa.app.design.LocalTaqwaColors
import world.taqwa.app.design.LocalTaqwaDark
import world.taqwa.app.design.TaqwaText
import world.taqwa.app.i18n.LocalPlatformFormat
import world.taqwa.app.i18n.isRtlLocale
import world.taqwa.app.mushaf.MushafAssetRepository
import world.taqwa.app.quran.MushafPage
import world.taqwa.app.quran.QuranText
import world.taqwa.app.resources.Res
import world.taqwa.app.resources.quran_a11y_page_n
import world.taqwa.app.resources.quran_a11y_selected
import world.taqwa.app.resources.quran_ayah_n
import world.taqwa.app.resources.recitation_a11y_pause
import world.taqwa.app.resources.recitation_play
import kotlin.math.roundToInt

private data class MushafRenderedPage(val image: ImageBitmap, val info: PageAyahInfo)

/**
 * The production Mushaf page: the printed Madinah page image with the ayah-info overlay and the
 * page number beneath it. Text comes from the image; the original Uthmani words stay in
 * `quran.db` for copy, share and search. The selected ayah's actions live in [MushafAyahSheet],
 * which the screen overlays once a press selects an ayah.
 */
@Composable
fun MushafPageView(
    page: MushafPage,
    assets: MushafAssetRepository,
    highlighted: Pair<Int, Int>?,
    focus: Pair<Int, Int>? = null,
    focusAlpha: Float = 0f,
    onTapAyah: (Int, Int) -> Unit,
    onTapPage: () -> Unit = {},
    playing: Pair<Int, Int>? = null,
    playingLive: Boolean = false,
    onPlayAyah: (Int, Int) -> Unit = { _, _ -> },
) {
    val colors = LocalTaqwaColors.current
    val dark = LocalTaqwaDark.current
    val format = LocalPlatformFormat.current
    val loaded by produceState<MushafRenderedPage?>(null, page.number, assets) {
        val image = assets.pageImage(page.number)
        val info = if (image == null) null else runCatching { assets.pageCoordinates(page.number) }.getOrNull()
        value = if (image != null && info != null) MushafRenderedPage(image, info) else null
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val data = loaded
            if (data == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else {
                MushafImagePageView(
                    image = data.image,
                    info = data.info,
                    highlighted = highlighted,
                    playing = playing,
                    focus = focus,
                    focusAlpha = focusAlpha,
                    focusFill = colors.primaryContainer,
                    focusBorder = colors.accent.copy(alpha = 0.55f),
                    accent = colors.accent,
                    textColor = colors.textPrimary,
                    dark = dark,
                    onTapAyah = { onTapAyah(it.first, it.second) },
                    onTapPage = onTapPage,
                )
                AyahSemanticsOverlay(
                    info = data.info,
                    image = data.image,
                    highlighted = highlighted,
                    playing = playing,
                    playingLive = playingLive,
                    onTapAyah = onTapAyah,
                    onPlayAyah = onPlayAyah,
                )
            }
        }
        val pageLabel = stringResource(Res.string.quran_a11y_page_n, format.localizedDigits(page.number))
        Text(
            QuranText.arabicIndic(page.number),
            style = TaqwaText.caption,
            color = colors.textSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 8.dp)
                .clearAndSetSemantics { contentDescription = pageLabel },
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * The screen-reader stops the old text renderer got from its word runs, now placed over the first
 * line of each ayah's printed bounds. The boxes carry semantics only, so ordinary taps still reach
 * the canvas beneath them.
 */
@Composable
private fun AyahSemanticsOverlay(
    info: PageAyahInfo,
    image: ImageBitmap,
    highlighted: Pair<Int, Int>?,
    playing: Pair<Int, Int>?,
    playingLive: Boolean,
    onTapAyah: (Int, Int) -> Unit,
    onPlayAyah: (Int, Int) -> Unit,
) {
    val format = LocalPlatformFormat.current
    val playLabel = stringResource(Res.string.recitation_play)
    val pauseLabel = stringResource(Res.string.recitation_a11y_pause)
    val selectedLabel = stringResource(Res.string.quran_a11y_selected)
    val ayahs = info.ayahBounds.keys.toList()

    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            ayahs.forEachIndexed { order, ayah ->
                val label = stringResource(Res.string.quran_ayah_n, format.localizedDigits(ayah.second))
                val action = if (playingLive && playing == ayah) pauseLabel else playLabel
                val state = if (highlighted == ayah) selectedLabel else null
                Box(
                    Modifier.semantics {
                        contentDescription = label
                        if (state != null) stateDescription = state
                        traversalIndex = order.toFloat()
                        onClick {
                            onTapAyah(ayah.first, ayah.second)
                            true
                        }
                        customActions = listOf(
                            CustomAccessibilityAction(action) {
                                onPlayAyah(ayah.first, ayah.second)
                                true
                            },
                        )
                    },
                )
            }
        },
    ) { measurables, constraints ->
        val transform = pageTransform(
            canvasWidth = constraints.maxWidth.toFloat(),
            canvasHeight = constraints.maxHeight.toFloat(),
            imageWidth = image.width,
            imageHeight = image.height,
        )
        val placeables = measurables.mapIndexed { index, measurable ->
            val rect = info.ayahBounds.getValue(ayahs[index]).first().rect
            measurable.measure(
                Constraints.fixed(
                    width = ((rect.right - rect.left) * transform.scale).roundToInt().coerceAtLeast(1),
                    height = ((rect.bottom - rect.top) * transform.scale).roundToInt().coerceAtLeast(1),
                ),
            )
        }
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeables.forEachIndexed { index, placeable ->
                val rect = info.ayahBounds.getValue(ayahs[index]).first().rect
                placeable.place(
                    x = (transform.left + rect.left * transform.scale).roundToInt(),
                    y = (transform.top + rect.top * transform.scale).roundToInt(),
                )
            }
        }
    }
}
