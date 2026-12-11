package world.taqwa.app.feature.quran

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import world.taqwa.app.design.WahdahRadius
import world.taqwa.app.design.LocalTaqwaColors
import world.taqwa.app.design.TaqwaText
import world.taqwa.app.design.components.LocalReduceMotion
import world.taqwa.app.design.components.drawBook
import world.taqwa.app.design.components.drawBookmark
import world.taqwa.app.design.components.drawCopy
import world.taqwa.app.design.components.drawPause
import world.taqwa.app.design.components.drawShare
import world.taqwa.app.design.components.drawSpeaker
import world.taqwa.app.nav.SystemBackHandler
import world.taqwa.app.resources.Res
import world.taqwa.app.resources.quran_action_bookmark
import world.taqwa.app.resources.quran_action_bookmarked
import world.taqwa.app.resources.quran_action_copy
import world.taqwa.app.resources.quran_action_open_translation
import world.taqwa.app.resources.quran_action_pause
import world.taqwa.app.resources.quran_action_share
import world.taqwa.app.resources.recitation_play

/**
 * The Mushaf's selected-ayah sheet: a scrim over the page and a panel that carries the reference
 * and the five actions the rest of the app already owns. It replaces the inline reference pill in
 * the printed-page mode only; the reader's per-ayah card keeps [AyahActions].
 *
 * Every way out — the scrim, a downward drag, system Back, or any action — calls [onDismiss], and
 * the screen's one state (the selected ayah) is what both the highlight and this sheet follow, so
 * none of them can leave a highlight with no way to clear it.
 */
@Composable
fun MushafAyahSheet(
    title: String,
    bookmarked: Boolean,
    playing: Boolean,
    shareAvailable: Boolean,
    translationAvailable: Boolean,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onBookmark: () -> Unit,
    onOpenTranslation: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalTaqwaColors.current
    val reduceMotion = LocalReduceMotion.current
    SystemBackHandler(enabled = true, onBack = onDismiss)
    // Start invisible for one frame so the 200 ms entrance actually plays; AnimatedVisibility
    // initialised visible would arrive at its final state without animating.
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = shown,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(200)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(colors.textPrimary.copy(alpha = 0.4f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }
        AnimatedVisibility(
            visible = shown,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = if (reduceMotion) EnterTransition.None else slideInVertically(tween(200)) { it },
        ) {
            val density = LocalDensity.current
            val dismissAt = with(density) { 72.dp.toPx() }
            var drag by remember { mutableFloatStateOf(0f) }
            Column(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationY = drag }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, amount ->
                                if (amount > 0f) drag = (drag + amount).coerceAtLeast(0f)
                            },
                            onDragEnd = {
                                if (drag > dismissAt) onDismiss() else drag = 0f
                            },
                            onDragCancel = { drag = 0f },
                        )
                    }
                    .clip(RoundedCornerShape(topStart = WahdahRadius.sheet, topEnd = WahdahRadius.sheet))
                    .background(colors.surface)
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(width = 32.dp, height = 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.hairline),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    title,
                    style = TaqwaText.rowLabel.copy(fontSize = 15.sp),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                SheetActionRow(
                    SheetAction(
                        label = stringResource(if (playing) Res.string.quran_action_pause else Res.string.recitation_play),
                        tint = colors.accent,
                        glyph = { scope, tint -> if (playing) scope.drawPause(tint) else scope.drawSpeaker(tint) },
                        onClick = onPlay,
                    ),
                ) { onDismiss(); onPlay() }
                if (shareAvailable) {
                    SheetDivider()
                    SheetActionRow(
                        SheetAction(
                            label = stringResource(Res.string.quran_action_share),
                            tint = colors.textSecondary,
                            glyph = { scope, tint -> scope.drawShare(tint) },
                            onClick = onShare,
                        ),
                    ) { onDismiss(); onShare() }
                    SheetDivider()
                    SheetActionRow(
                        SheetAction(
                            label = stringResource(Res.string.quran_action_copy),
                            tint = colors.textSecondary,
                            glyph = { scope, tint -> scope.drawCopy(tint) },
                            onClick = onCopy,
                        ),
                    ) { onDismiss(); onCopy() }
                }
                SheetDivider()
                SheetActionRow(
                    SheetAction(
                        label = stringResource(
                            if (bookmarked) Res.string.quran_action_bookmarked else Res.string.quran_action_bookmark,
                        ),
                        tint = colors.textSecondary,
                        glyph = { scope, tint -> scope.drawBookmark(tint, filled = bookmarked) },
                        onClick = onBookmark,
                    ),
                ) { onDismiss(); onBookmark() }
                if (translationAvailable) {
                    SheetDivider()
                    SheetActionRow(
                        SheetAction(
                            label = stringResource(Res.string.quran_action_open_translation),
                            tint = colors.textSecondary,
                            glyph = { scope, tint -> scope.drawBook(tint) },
                            onClick = onOpenTranslation,
                        ),
                    ) { onDismiss(); onOpenTranslation() }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

private data class SheetAction(
    val label: String,
    val tint: Color,
    val glyph: (DrawScope, Color) -> Unit,
    val onClick: () -> Unit,
)

@Composable
private fun SheetDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(LocalTaqwaColors.current.hairline),
    )
}

@Composable
private fun SheetActionRow(action: SheetAction, onClick: () -> Unit) {
    val colors = LocalTaqwaColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(22.dp)) { action.glyph(this, action.tint) }
        Spacer(Modifier.width(16.dp))
        Text(
            action.label,
            style = TaqwaText.rowLabel.copy(fontSize = 15.sp),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
