package world.taqwa.app.feature.quran

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource
import world.taqwa.app.design.WahdahRadius
import world.taqwa.app.design.LocalTaqwaColors
import world.taqwa.app.design.components.LocalReduceMotion
import world.taqwa.app.design.TaqwaText
import world.taqwa.app.design.components.TaqwaCard
import world.taqwa.app.design.components.TaqwaPrimaryButton
import world.taqwa.app.feature.recitation.BackToAyahPill
import world.taqwa.app.feature.recitation.Follow
import world.taqwa.app.feature.recitation.HeaderState
import world.taqwa.app.feature.recitation.PILL_SETTLE_MS
import world.taqwa.app.feature.recitation.PillGap
import world.taqwa.app.feature.recitation.QuranRecitation
import world.taqwa.app.feature.recitation.rememberFollowing
import world.taqwa.app.i18n.LocalPlatformFormat
import world.taqwa.app.i18n.isRtlLocale
import world.taqwa.app.quran.LineType
import world.taqwa.app.quran.displayName
import world.taqwa.app.mushaf.MushafAssetRepository
import world.taqwa.app.mushaf.MushafAssetsState
import world.taqwa.app.mushaf.isMeteredNetwork
import world.taqwa.app.quran.MushafPage
import world.taqwa.app.quran.ReadingMode
import world.taqwa.app.quran.ReadingSettings
import world.taqwa.app.resources.Res
import world.taqwa.app.resources.mushaf_assets_body_short
import world.taqwa.app.resources.mushaf_assets_download
import world.taqwa.app.resources.mushaf_assets_downloading
import world.taqwa.app.resources.mushaf_assets_failed
import world.taqwa.app.resources.mushaf_assets_no_connection
import world.taqwa.app.resources.mushaf_assets_preparing
import world.taqwa.app.resources.mushaf_assets_quota_note
import world.taqwa.app.resources.mushaf_assets_title
import world.taqwa.app.resources.mushaf_assets_verifying
import world.taqwa.app.resources.quran_action_copied
import world.taqwa.app.resources.quran_juz_page
import world.taqwa.app.resources.quran_mushaf_sheet_title
import world.taqwa.app.resources.recitation_retry
import world.taqwa.app.share.shareText
import world.taqwa.app.design.components.TaqwaBottomSheet

/** The Madinah Mushaf's own page count (spec §2.4) — the pager's whole extent. */
private const val MUSHAF_PAGES = 604

/**
 * Mushaf mode (spec §2.4): the reader header over a pager of the 604 printed pages. The pager is
 * wrapped in a right-to-left layout direction whatever the UI language is, so page N+1 always sits
 * to the left of page N — the next page sits to the left, so a swipe from left to right turns
 * forward, as in the book itself (spec §5.3).
 *
 * [pageLoader] is [MushafViewModel.page] — each composed pager page asks for its own lines rather
 * than the state carrying them, because the pager holds three pages at a time and the view model,
 * not this screen, owns the cache that makes that cheap.
 *
 * [shareTextFor] is [MushafViewModel.shareTextFor] with the caller's own surah name and digits
 * already bound (spec 2b §2.3); it suspends because the tapped ayah's text is not on this screen,
 * so the pill's copy and share run it in [rememberCoroutineScope] and this screen — like the
 * reader — is what touches the clipboard and the platform share sheet.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MushafScreen(
    state: MushafUiState,
    startPage: Int,
    /** The ayah to open already highlighted, as a tap on the page would leave it; null when the
     * page itself is what was asked for. */
    initialHighlight: Pair<Int, Int>? = null,
    /** A one-off arrival highlight, distinct from the selected ayah and its sheet. */
    focusSurah: Int? = null,
    focusAyah: Int? = null,
    /** Opened at the voice, so it follows the recitation at once (Screen.Mushaf.followVoice). */
    followVoice: Boolean = false,
    pageLoader: suspend (Int) -> MushafPage,
    assets: MushafAssetRepository,
    assetsState: MushafAssetsState? = null,
    onDownloadAssets: (Boolean) -> Unit = {},
    onBack: () -> Unit,
    onToggleMode: () -> Unit,
    onChangeSettings: (ReadingSettings) -> Unit,
    onPageShown: (Int) -> Unit,
    onToggleBookmark: (Int, Int) -> Unit,
    shareTextFor: suspend (surah: Int, ayah: Int, forShare: Boolean) -> String?,
    /** The selected ayah's translation, as a Reader opened with that ayah selected. */
    onOpenTranslation: (surah: Int, ayah: Int) -> Unit = { _, _ -> },
    /** The recitation surface (spec 3a §5). */
    recitation: QuranRecitation = QuranRecitation(),
    /** Which printed page an ayah is on, for following the voice across page turns. */
    pageOfAyah: suspend (Int, Int) -> Int = { _, _ -> 0 },
) {
    val colors = LocalTaqwaColors.current
    val arabic = isRtlLocale()
    val format = LocalPlatformFormat.current
    val ready = state as? MushafUiState.Ready
    var showSheet by remember { mutableStateOf(false) }
    // The sheet opening is read-aloud's own cue to ask the phone about its voices again (spec §6):
    // the reader may have just come back from installing one.
    LaunchedEffect(showSheet) { if (showSheet) recitation.onSheetOpened() }
    // The long-pressed ayah, hoisted here so the pill's three actions (spec 2b §2.5) can resolve
    // it. A second press on it clears it; turning the page clears it too (batch 4B's rule).
    var highlighted by remember { mutableStateOf(initialHighlight) }
    // The sheet's copy and share need the ayah's text before a tap, so the selected reference is
    // resolved once and the two rows are hidden until it exists.
    val selectedText by produceState<String?>(null, highlighted) {
        value = highlighted?.let { (surah, ayah) -> runCatching { shareTextFor(surah, ayah, false) }.getOrNull() }
    }
    var copiedNotice by remember { mutableStateOf(false) }
    LaunchedEffect(copiedNotice) {
        if (copiedNotice) {
            delay(1_500)
            copiedNotice = false
        }
    }
    // LocalClipboardManager is deprecated in Compose MP 1.12, and its replacement takes a
    // ClipEntry with no common constructor — see [ReaderScreen]'s own note; the migration is one
    // expect/actual covering both screens, tracked as the clipboard follow-up in slice 2c.
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    // The first ayah of the page on screen: where the header button starts playing from (spec
    // §5.1). Hoisted above the header because the header is drawn before the pager exists, and
    // filled in by the effect below as soon as the settled page's lines have loaded.
    var pageStart by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    // Every ayah printed on that page, filled in with it: a tapped ayah is where the header starts
    // only while it is on the page being read. Null until the page has loaded.
    var pageAyahs by remember { mutableStateOf<Set<Pair<Int, Int>>?>(null) }
    // The "show me the recited ayah" token is the app's and outlives every Mushaf that has
    // answered it (spec §15.5). This one answers a request made while it is open, not the last one
    // made anywhere: remembered before the page loads, so a bump while it loads still counts.
    var answeredJump by remember { mutableStateOf(recitation.jumpToken) }

    // Which printed page the voice is on. Hoisted above the header for the same reason
    // [pageStart] is: the header's state depends on it, and the pager that follows the voice with
    // it is built further down.
    val playing = recitation.playing
    val playingPage by produceState<Int?>(null, playing) {
        val reference = playing
        value = if (reference == null) {
            null
        } else {
            runCatching { pageOfAyah(reference.first, reference.second) }.getOrNull()
        }
    }

    // Spec §5.1: the button has to say what a tap will do, and in the Mushaf a tap starts the
    // ayah *printed on this page*. So the equaliser belongs to the page the recited ayah is on,
    // not to any page at all while something plays — a reader sitting on Al-Faatiha while
    // Al-Kahf recited saw a live equaliser whose tap opened Al-Faatiha's download sheet. The
    // state handed in is the page's own surah's; this is the only place that knows the ayah is
    // here. A page that straddles two surahs is covered by asking about the page and not the
    // surah, which is what the Mushaf's header names.
    val headerState = if (playingPage != null && playingPage == ready?.currentPage) {
        if (recitation.live) HeaderState.Playing else HeaderState.Paused
    } else {
        recitation.header
    }

    val pagerState = rememberPagerState(initialPage = (startPage - 1).coerceIn(0, MUSHAF_PAGES - 1)) {
        MUSHAF_PAGES
    }
    var headerHidden by remember { mutableStateOf(false) }
    var headerInteraction by remember { mutableIntStateOf(0) }
    val reduceMotion = LocalReduceMotion.current
    var arrival by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val arrivalAlpha = remember { Animatable(0f) }
    var answeredArrival by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(focusSurah, focusAyah, ready != null) {
        val focus = if (focusSurah != null && focusAyah != null) focusSurah to focusAyah else null
        if (focus == null || focus == answeredArrival || ready == null) return@LaunchedEffect
        answeredArrival = focus
        // The page image and its ayah bounds arrive a beat after the route does.
        delay(250)
        arrival = focus
        if (reduceMotion) {
            arrivalAlpha.snapTo(1f)
            delay(1_500)
            arrivalAlpha.snapTo(0f)
        } else {
            arrivalAlpha.snapTo(1f)
            delay(1_200)
            arrivalAlpha.animateTo(0f, tween(300))
        }
        arrival = null
    }
    LaunchedEffect(highlighted) {
        if (highlighted != null) {
            arrival = null
            arrivalAlpha.snapTo(0f)
        }
    }
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBarsIgnoringVisibility.getTop(density)
    val restTop = with(density) { statusTop.toDp() } + 8.dp
    val barSpec = if (reduceMotion) snap<androidx.compose.ui.unit.Dp>() else tween<androidx.compose.ui.unit.Dp>(180)
    val waitingForAssets = assetsState != null && assetsState != MushafAssetsState.Ready
    val contentTop by animateDpAsState(if (headerHidden) restTop else 0.dp, barSpec, label = "mushafContentTop")
    LaunchedEffect(headerInteraction, pagerState.currentPage, pagerState.isScrollInProgress, waitingForAssets) {
        if (!waitingForAssets && !pagerState.isScrollInProgress) {
            delay(2000)
            headerHidden = true
        }
    }
    // The download gate is not a page: it must always offer the bar's back button, and there is
    // nothing to read behind it that a tap could uncover.
    LaunchedEffect(waitingForAssets) {
        if (waitingForAssets) headerHidden = false
    }

    // safeDrawing, not systemBars: sideways the navigation bar and the camera cutout sit on the
    // left and right edges. The pager inside pads nothing of its own, so this is the only place
    // the page is inset and there is nothing here to double up with.
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(colors.background).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)).padding(top = contentTop)) {
        AnimatedVisibility(
            visible = !headerHidden,
            enter = if (reduceMotion) androidx.compose.animation.EnterTransition.None else expandVertically(tween(180)),
            exit = if (reduceMotion) androidx.compose.animation.ExitTransition.None else shrinkVertically(tween(180)),
        ) {
        ReaderHeader(
            title = ready?.let { if (arabic) it.surah.nameArabic else it.surah.nameLatin } ?: "",
            caption = ready?.let {
                stringResource(
                    Res.string.quran_juz_page,
                    format.localizedDigits(it.juz),
                    format.localizedDigits(it.currentPage),
                )
            } ?: "",
            mushafSelected = true,
            onBack = onBack,
            onToggleMode = onToggleMode,
            onOpenSheet = { showSheet = true },
            recitation = headerState,
            onRecitation = {
                // The tap does what the icon says, and the icon is [headerState]. Pause or Play for
                // the recitation itself (its ayah is on this page, or the page is its surah's) is
                // answered by the recitation: on a page two surahs share, the page's first ayah is
                // the other surah's, and Pause used to start it.
                val voice = playing
                if (voice != null && (headerState == HeaderState.Playing || headerState == HeaderState.Paused)) {
                    recitation.onHeader(voice.first, voice.second)
                    return@ReaderHeader
                }
                // Otherwise Play starts here: the tapped ayah while it is on the page being read,
                // the ayah the reader is looking at, or else the first ayah printed on the page. A
                // tapped ayah the reader has paged away from would start off screen. Before the page
                // has loaded, the tapped ayah is all there is to go on. An ayah of the surah being
                // recited is played from, not toggled: the icon shows Play for the page's own surah.
                val start = highlighted?.takeIf { pageAyahs?.contains(it) ?: true } ?: pageStart ?: return@ReaderHeader
                if (voice != null && voice.first == start.first) {
                    recitation.onPlayAyah(start.first, start.second)
                } else {
                    recitation.onHeader(start.first, start.second)
                }
            },
        )
        }

        if (ready == null) return@Column

        LaunchedEffect(pagerState) {
            // settledPage, not currentPage: mid-swipe the header must not flicker between two
            // surahs, and the last-read position must only follow a page the reader stopped on.
            snapshotFlow { pagerState.settledPage }.collect { onPageShown(it + 1) }
        }
        LaunchedEffect(pagerState) {
            var firstPage = true
            snapshotFlow { pagerState.settledPage }.collect { index ->
                // A selection belongs to the page it was made on. The first settle is the page
                // the screen opened on, so an initial highlight from the widget stays.
                if (!firstPage) highlighted = null
                firstPage = false
                val text = runCatching { pageLoader(index + 1) }.getOrNull()
                    ?.lines?.filter { it.type == LineType.TEXT }
                pageStart = text?.firstOrNull()?.words?.firstOrNull()?.let { it.surah to it.ayah }
                pageAyahs = text?.flatMapTo(mutableSetOf()) { line -> line.words.map { it.surah to it.ayah } }
            }
        }

        // Following the voice across page turns (spec §5.3), under the same four-second rule the
        // reader's list uses — and the same refusal to move the page when the reciter is more
        // than a page away from where the reader actually is.
        val following = rememberFollowing(armedOnEntry = followVoice)
        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.isScrollInProgress }.collect { following.moved(scrolling = it) }
        }
        // The bar or the media notification asking for the recited ayah (spec §15.5).
        LaunchedEffect(recitation.jumpToken) {
            if (recitation.jumpToken == answeredJump) return@LaunchedEffect
            answeredJump = recitation.jumpToken
            val page = playingPage ?: return@LaunchedEffect
            if (page !in 1..MUSHAF_PAGES) return@LaunchedEffect
            following.rearm()
            following.pill = null
            following.move { pagerState.animateScrollToPage(page - 1) }
        }

        LaunchedEffect(playingPage) {
            val page = playingPage
            if (page == null || page !in 1..MUSHAF_PAGES) {
                following.pill = null
                return@LaunchedEffect
            }
            val away = kotlin.math.abs(page - (pagerState.currentPage + 1))
            when (following.decide(away)) {
                Follow.SCROLL -> {
                    following.pill = null
                    if (away > 0) following.move { pagerState.animateScrollToPage(page - 1) }
                }
                Follow.PILL -> following.pill = playing?.second
                Follow.LEAVE_ALONE -> Unit
            }
        }
        // The same question asked when the *reader* turns pages rather than when the voice does.
        // The effect above only fires as the recitation crosses onto a new page, which on a page
        // the reciter is still working through can be minutes; until then a reader who had swiped
        // several pages away was offered nothing to get back with.
        // Keyed on the ayah, not only on its page: several ayahs share a page, and a pill offering
        // to go back to the ayah the voice was on when the *page* last changed is a pill with the
        // wrong number on it.
        LaunchedEffect(playing, playingPage, pagerState) {
            val page = playingPage ?: return@LaunchedEffect
            snapshotFlow { pagerState.isScrollInProgress }.collectLatest { moving ->
                if (moving) return@collectLatest
                delay(PILL_SETTLE_MS)
                if (kotlin.math.abs(page - (pagerState.currentPage + 1)) > 1) {
                    following.pill = playing?.second
                }
            }
        }
        LaunchedEffect(playingPage, pagerState) {
            snapshotFlow { pagerState.currentPage }.collect { current ->
                if (playingPage == current + 1) following.pill = null
            }
        }

        Box(Modifier.weight(1f).padding(bottom = recitation.barSpace)) {
            val gate = assetsState
            if (gate != null && gate != MushafAssetsState.Ready) {
                val metered = produceState(initialValue = isMeteredNetwork(), gate) { value = isMeteredNetwork() }.value
                MushafAssetsDownloadCard(state = gate, onDownload = onDownloadAssets, metered = metered)
            } else {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        modifier = Modifier.fillMaxSize(),
                    ) { index ->
                        val number = index + 1
                        val page by produceState<MushafPage?>(initialValue = null, number) {
                            value = pageLoader(number)
                        }
                        // Read into a val: `highlighted` is a delegated property, which Kotlin will
                        // not smart-cast, and the pill's actions all need the pair non-null.
                        val selected = highlighted
                        page?.let {
                            MushafPageView(
                                page = it,
                                assets = assets,
                                highlighted = highlighted,
                                focus = arrival,
                                focusAlpha = arrivalAlpha.value,
                                onTapAyah = { surah, ayah ->
                                    // A second press on the same ayah clears it (spec §2.4).
                                    highlighted = if (highlighted == surah to ayah) null else surah to ayah
                                },
                                onTapPage = { headerHidden = !headerHidden; headerInteraction++ },
                                playing = recitation.playing,
                                playingLive = recitation.live,
                                onPlayAyah = { surah, ayah ->
                                    if (recitation.playing == surah to ayah) recitation.onToggle() else recitation.onPlayAyah(surah, ayah)
                                },
                            )
                        }
                    }
                }
                val pill = following.pill
                val target = playingPage
                if (pill != null && target != null) {
                    BackToAyahPill(
                        ayah = pill,
                        onClick = {
                            following.rearm()
                            following.pill = null
                            scope.launch { following.move { pagerState.animateScrollToPage(target - 1) } }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = PillGap),
                    )
                }
            }
            }

        if (showSheet) {
            TaqwaBottomSheet(onDismissRequest = { showSheet = false }) {
                ReadingSheet(
                    settings = ready.settings,
                    translations = ready.translations,
                    previewAyah = ready.previewAyah,
                    // The size slider does not apply to a printed page (spec §2.4): the sheet
                    // shows it disabled with its own note.
                    mushafMode = true,
                    onChange = { newSettings ->
                        if (newSettings.mode == ReadingMode.TRANSLATION) {
                            // The mode toggle's own path already persists the mode and navigates,
                            // exactly as [ReaderScreen] does for the opposite direction.
                            showSheet = false
                            onToggleMode()
                        } else {
                            onChangeSettings(newSettings)
                        }
                    },
                    onDismiss = { showSheet = false },
                    readAloud = recitation.readAloud,
                    onReadAloud = recitation.onReadAloud,
                    onGetVoice = recitation.onGetVoice,
                )
            }
        }
    }

    val selected = highlighted
    val surah = selected?.let { ready?.surahsByNumber?.get(it.first) }
    val sheetTitle = selected?.let { (_, ayah) ->
        surah?.let {
            stringResource(
                Res.string.quran_mushaf_sheet_title,
                it.displayName(arabic),
                format.localizedDigits(ayah),
                format.localizedDigits(ready?.juz ?: 1),
            )
        }
    }
    selected?.let { (surahNumber, ayah) ->
        MushafAyahSheet(
            title = sheetTitle.orEmpty(),
            bookmarked = selected in (ready?.bookmarked ?: emptySet()),
            playing = recitation.live && recitation.playing == selected,
            shareAvailable = selectedText != null,
            translationAvailable = surah != null,
            onPlay = {
                if (recitation.playing == surahNumber to ayah) recitation.onToggle() else recitation.onPlayAyah(surahNumber, ayah)
            },
            onShare = { selected?.let { (s, a) -> scope.launch { shareTextFor(s, a, true)?.let(::shareText) } } },
            onCopy = {
                selectedText?.let {
                    clipboard.setText(AnnotatedString(it))
                    copiedNotice = true
                }
            },
            onBookmark = { onToggleBookmark(surahNumber, ayah) },
            onOpenTranslation = { onOpenTranslation(surahNumber, ayah) },
            onDismiss = { highlighted = null },
        )
    }
    if (copiedNotice) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 96.dp)
                .clip(RoundedCornerShape(WahdahRadius.inner))
                .background(colors.surface)
                .border(1.dp, colors.hairline, RoundedCornerShape(WahdahRadius.inner))
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(
                stringResource(Res.string.quran_action_copied),
                style = TaqwaText.caption,
                color = colors.textSecondary,
            )
        }
    }
    }
}

@Composable
private fun MushafAssetsDownloadCard(state: MushafAssetsState, onDownload: (Boolean) -> Unit, metered: Boolean) {
    val colors = LocalTaqwaColors.current
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.widthIn(max = 420.dp)) {
            TaqwaCard {
                Column(
                    Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        stringResource(Res.string.mushaf_assets_title),
                        style = TaqwaText.screenTitle,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(Res.string.mushaf_assets_body_short),
                        style = TaqwaText.caption.copy(fontSize = 13.sp),
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    when (state) {
                        is MushafAssetsState.Downloading -> {
                            val fraction = state.fraction
                            if (fraction != null) {
                                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                            } else {
                                LinearProgressIndicator(Modifier.fillMaxWidth())
                            }
                            Spacer(Modifier.height(6.dp))
                            val label = stringResource(Res.string.mushaf_assets_downloading)
                            Text(
                                if (fraction == null) label else "$label ${(fraction * 100).roundToInt()}%",
                                style = TaqwaText.caption,
                                color = colors.textSecondary,
                            )
                        }
                        is MushafAssetsState.Extracting -> {
                            val fraction = state.fraction
                            if (fraction != null) {
                                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                            } else {
                                LinearProgressIndicator(Modifier.fillMaxWidth())
                            }
                            Spacer(Modifier.height(6.dp))
                            val label = stringResource(Res.string.mushaf_assets_preparing)
                            Text(
                                if (fraction == null) label else "$label ${(fraction * 100).roundToInt()}%",
                                style = TaqwaText.caption,
                                color = colors.textSecondary,
                            )
                        }
                        MushafAssetsState.Verifying -> {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            Text(
                                stringResource(Res.string.mushaf_assets_verifying),
                                style = TaqwaText.caption,
                                color = colors.textSecondary,
                            )
                        }
                        is MushafAssetsState.Failed -> {
                            Text(
                                stringResource(Res.string.mushaf_assets_failed),
                                style = TaqwaText.caption,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(10.dp))
                            TaqwaPrimaryButton(stringResource(Res.string.recitation_retry), onClick = { onDownload(metered) })
                            if (metered) QuotaNote()
                        }
                        MushafAssetsState.NeedsWifi -> {
                            // One tap on the main button starts on mobile data; the note sits under
                            // it rather than behind a second "use mobile data" step.
                            TaqwaPrimaryButton(stringResource(Res.string.mushaf_assets_download), onClick = { onDownload(true) })
                            QuotaNote()
                        }
                        MushafAssetsState.NoConnection -> {
                            Text(
                                stringResource(Res.string.mushaf_assets_no_connection),
                                style = TaqwaText.caption,
                                color = colors.textSecondary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(10.dp))
                            TaqwaPrimaryButton(stringResource(Res.string.recitation_retry), onClick = { onDownload(false) })
                        }
                        else -> {
                            TaqwaPrimaryButton(stringResource(Res.string.mushaf_assets_download), onClick = { onDownload(metered) })
                            if (metered) QuotaNote()
                        }
                    }
                }
            }
        }
    }
}

/** The quota line under the main button, shown only on a metered connection. */
@Composable
private fun QuotaNote() {
    Spacer(Modifier.height(4.dp))
    Text(
        stringResource(Res.string.mushaf_assets_quota_note),
        style = TaqwaText.caption,
        color = LocalTaqwaColors.current.textSecondary,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
