package world.taqwa.app.feature.quran

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import world.taqwa.app.design.LocalTaqwaColors
import world.taqwa.app.design.TaqwaText
import world.taqwa.app.design.components.Equaliser
import world.taqwa.app.design.components.LocalReduceMotion
import world.taqwa.app.design.components.drawBook
import world.taqwa.app.design.components.drawSpeaker
import world.taqwa.app.design.contentWidth
import world.taqwa.app.design.mushafFamily
import world.taqwa.app.design.quran
import world.taqwa.app.feature.settings.PushedTopBar
import world.taqwa.app.i18n.isRtlLocale
import world.taqwa.app.resources.Res
import world.taqwa.app.resources.quran_reader_aa
import world.taqwa.app.resources.quran_reader_mushaf
import world.taqwa.app.resources.recitation_a11y_downloading
import world.taqwa.app.resources.recitation_a11y_pause
import world.taqwa.app.resources.recitation_a11y_recitation
import world.taqwa.app.resources.recitation_play
import world.taqwa.app.feature.recitation.HeaderState

/** The 36 dp round icon buttons' size (spec §2.2). */
private val TouchTargetSize = 48.dp
private val IconButtonSize = 36.dp

/**
 * The reader's shared header (spec §2.2): back chevron, title and caption, then the mode-toggle
 * book button and the "Aa" settings button. Used by both [ReaderScreen] (translation mode, this
 * task) and the Mushaf screen (task 8) — [title] and [caption] are already resolved by the
 * caller, since translation mode names the surah while Mushaf mode names the current page's first
 * line's surah, and only the caller knows which.
 *
 * Under an Arabic UI the title is drawn in [mushafFamily] at 20 sp, matching the surah name
 * everywhere else in the app (spec §5.1); otherwise it is [TaqwaText.rowLabel] at extra-bold
 * weight. Callers pick the string to match — [Surah.nameArabic] under Arabic, [Surah.nameLatin]
 * otherwise — since only they know which surah is showing.
 */
@Composable
fun ReaderHeader(
    title: String,
    caption: String,
    mushafSelected: Boolean,
    onBack: () -> Unit,
    onToggleMode: () -> Unit,
    onOpenSheet: () -> Unit,
    /** What recitation is doing for the surah on screen (spec 3a §5.1). */
    recitation: HeaderState = HeaderState.Idle,
    onRecitation: () -> Unit = {},
    /** True after the reader has scrolled down; the bar gives 12 dp back to the page. */
    collapsed: Boolean = false,
) {
    val arabic = isRtlLocale()
    val reduceMotion = LocalReduceMotion.current
    val spec: FiniteAnimationSpec<Dp> = if (reduceMotion) snap() else tween(READER_BAR_MS)
    val barHeight by animateDpAsState(if (collapsed) 44.dp else 56.dp, spec, label = "readerBar")
    val iconSize by animateDpAsState(if (collapsed) 20.dp else 36.dp, spec, label = "readerIcons")
    val touchSize by animateDpAsState(if (collapsed) 44.dp else 48.dp, spec, label = "readerTouch")
    PushedTopBar(
        title = if (caption.isBlank()) title else "$title  ·  $caption",
        onBack = onBack,
        // The Arabic name keeps the mushaf face the rest of the app names surahs in; the Latin
        // title is the design system's 18 sp SemiBold, one line with an ellipsis.
        titleStyle = if (arabic) {
            TaqwaText.quran(20).copy(fontFamily = mushafFamily())
        } else {
            TaqwaText.Latin.rowLabel.copy(fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        },
        barHeight = barHeight,
        compact = collapsed,
    ) {
        Row(Modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HeaderIconButton(
                selected = mushafSelected,
                description = stringResource(Res.string.quran_reader_mushaf),
                onClick = onToggleMode,
                touchSize = touchSize,
                visualSize = iconSize,
            ) { tint -> Canvas(Modifier.size(if (collapsed) 14.dp else 18.dp)) { drawBook(tint) } }
            HeaderIconButton(
                selected = false,
                description = stringResource(Res.string.quran_reader_aa),
                onClick = onOpenSheet,
                touchSize = touchSize,
                visualSize = iconSize,
            ) { tint ->
                Text(
                    "Aa",
                    style = TaqwaText.caption.copy(fontSize = if (collapsed) 11.sp else 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.02).em),
                    color = tint,
                )
            }
            RecitationHeaderButton(recitation, onRecitation, touchSize = touchSize, visualSize = iconSize, compact = collapsed)
        }
    }
}

/** The reader bar's collapse animation; 180 ms, or none when the reader has asked for less motion. */
private const val READER_BAR_MS = 180

/**
 * The third header button (spec 3a §5.1, §12.7): a speaker at rest, the same speaker inside a
 * 2 dp accent progress ring while the surah is arriving, the three-bar equaliser while the voice
 * is going, and an accent-tinted speaker when it is paused.
 *
 * Four states on one 36 dp disc, and only one of them moves. That is the whole design brief for
 * this button: recitation has to be reachable from every Quran screen without ever being the
 * loudest thing on it, so the button says what it is doing in tint and in a single glyph swap,
 * and nothing else on the page animates at all.
 */
@Composable
private fun RecitationHeaderButton(
    state: HeaderState,
    onClick: () -> Unit,
    touchSize: Dp = TouchTargetSize,
    visualSize: Dp = IconButtonSize,
    compact: Boolean = false,
) {
    val colors = LocalTaqwaColors.current
    // What the button says it will do, not what it is showing: a screen reader announcing
    // "Recitation" over a playing surah would leave the one thing a tap does unsaid.
    val description = stringResource(
        when (state) {
            HeaderState.Idle -> Res.string.recitation_a11y_recitation
            is HeaderState.Downloading -> Res.string.recitation_a11y_downloading
            HeaderState.Playing -> Res.string.recitation_a11y_pause
            HeaderState.Paused -> Res.string.recitation_play
        },
    )
    val live = state is HeaderState.Playing || state is HeaderState.Paused
    // Asked of the resolved strings, not of LocalLayoutDirection: the Mushaf forces its own page
    // to RTL whatever the interface language is, and the glyph follows the interface.
    val mirrored = isRtlLocale()
    HeaderIconButton(
        selected = false,
        description = description,
        onClick = onClick,
        ring = (state as? HeaderState.Downloading)?.fraction,
        tint = if (live) colors.accent else colors.textSecondary,
        touchSize = touchSize,
        visualSize = visualSize,
    ) { tint ->
        if (state is HeaderState.Playing) {
            Equaliser(tint, size = if (compact) 14.dp else 17.dp)
        } else {
            Canvas(Modifier.size(if (compact) 14.dp else 18.dp)) { drawSpeaker(tint, pointsForward = !mirrored) }
        }
    }
}

/** One 36 dp round header button (spec §2.2): plain for "Aa", accent-haloed when [selected] (the
 * book button in Mushaf mode). No ripple — the halo itself is the selected state's feedback.
 *
 * [ring] draws a 2 dp accent arc around the disc, from the top, clockwise: a download in flight
 * (spec 3a §5.4), so that a reader who dismissed the download sheet and went on reading can still
 * see the surah arriving. It is an arc rather than a filling disc because the glyph inside has to
 * stay legible while it runs. */
@Composable
private fun HeaderIconButton(
    selected: Boolean,
    description: String,
    onClick: () -> Unit,
    ring: Float? = null,
    tint: Color? = null,
    touchSize: Dp = TouchTargetSize,
    visualSize: Dp = IconButtonSize,
    content: @Composable (tint: Color) -> Unit,
) {
    val colors = LocalTaqwaColors.current
    val resolvedTint = tint ?: if (selected) colors.accent else colors.textSecondary
    // The finger keeps its target while the reader's bar shrinks; only the eye's disc gets smaller.
    Box(
        Modifier
            .size(touchSize)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (ring != null) {
            Canvas(Modifier.size(visualSize)) {
                val stroke = 2.dp.toPx()
                val inset = stroke / 2f
                drawArc(
                    color = colors.hairline,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = colors.accent,
                    startAngle = -90f,
                    sweepAngle = 360f * ring.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(
            Modifier
                .size(visualSize)
                .clip(CircleShape)
                .then(if (selected) Modifier.background(colors.accent.copy(alpha = 0.18f), CircleShape) else Modifier),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            content(resolvedTint)
        }
    }
}

/**
 * Whether the reader's bar has been scrolled away from the top. Collapses after [threshold] of
 * cumulative downward finger movement and comes back after the same amount upward or at the top.
 * The scroll state's own position is only read while a finger is scrolling, so the initial jump
 * to an opening ayah never folds the bar on the first frame.
 */
@Composable
internal fun rememberReaderHeaderCollapsed(listState: LazyListState, threshold: Dp = 24.dp): Boolean {
    val thresholdPx = with(LocalDensity.current) { threshold.roundToPx() }
    var collapsed by remember(listState) { mutableStateOf(false) }
    var lastPosition by remember(listState) { mutableIntStateOf(0) }
    var downward by remember(listState) { mutableIntStateOf(0) }
    var upward by remember(listState) { mutableIntStateOf(0) }
    LaunchedEffect(listState, thresholdPx) {
        snapshotFlow {
            Triple(listState.isScrollInProgress, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }.collect { (scrolling, index, offset) ->
            val position = index * 100_000 + offset
            val delta = position - lastPosition
            lastPosition = position
            if (index == 0 && offset == 0) {
                collapsed = false
                downward = 0
                upward = 0
                return@collect
            }
            if (!scrolling) return@collect
            if (delta > 0) {
                downward += delta
                upward = 0
            } else if (delta < 0) {
                upward -= delta
                downward = 0
            }
            if (!collapsed && downward > thresholdPx) collapsed = true
            if (collapsed && upward > thresholdPx) collapsed = false
        }
    }
    return collapsed
}

/**
 * The Mushaf has no vertical scroll: a page is a screen. Its reading direction is the pager's, so
 * turning forward folds the bar and turning back or returning to the first page restores it. The
 * bar only shrinks to 44 dp, so back/Aa/mushaf/speaker stay reachable even folded.
 */
@Composable
internal fun rememberMushafHeaderCollapsed(pagerState: PagerState): Boolean {
    var collapsed by remember(pagerState) { mutableStateOf(false) }
    var lastPage by remember(pagerState) { mutableIntStateOf(pagerState.currentPage) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress to pagerState.currentPage }.collect { (scrolling, page) ->
            val previous = lastPage
            lastPage = page
            if (page == 0) {
                collapsed = false
            } else if (scrolling) {
                if (page > previous) collapsed = true
                if (page < previous) collapsed = false
            }
        }
    }
    return collapsed
}
