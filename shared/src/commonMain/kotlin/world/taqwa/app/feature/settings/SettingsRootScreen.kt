package world.taqwa.app.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.stringResource
import world.taqwa.app.about.AboutLinks
import world.taqwa.app.crash.ReportMail
import world.taqwa.app.crash.crashLogStore
import world.taqwa.app.crash.deviceInfoOrUnknown
import world.taqwa.app.crash.diagnosticLog
import world.taqwa.app.crash.notificationDiagnosticsOrNone
import world.taqwa.app.crash.versionLabel
import world.taqwa.app.update.AppUpdate
import world.taqwa.app.design.LocalTaqwaColors
import world.taqwa.app.notifications.canOpenAppLanguageSettings
import world.taqwa.app.notifications.openAppLanguageSettings
import world.taqwa.app.design.TaqwaText
import world.taqwa.app.design.WahdahSpace
import world.taqwa.app.design.contentWidth
import world.taqwa.app.design.components.CardDivider
import world.taqwa.app.design.components.MaterialSymbols
import world.taqwa.app.design.components.TaqwaCard
import world.taqwa.app.design.components.TaqwaRow
import world.taqwa.app.design.components.drawChevron
import world.taqwa.app.design.components.drawExternalLink
import world.taqwa.app.design.components.drawMaterialSymbol
import world.taqwa.app.design.components.drawShare
import world.taqwa.app.domain.NotificationSettings
import world.taqwa.app.domain.ObligatoryPrayers
import world.taqwa.app.domain.PrayerSound
import world.taqwa.app.feature.recitation.dataSize
import world.taqwa.app.i18n.LocalPlatformFormat
import world.taqwa.app.i18n.uiLanguage
import world.taqwa.app.resources.Res
import world.taqwa.app.resources.crash_mail_no_report
import world.taqwa.app.resources.mushaf_assets_downloading
import world.taqwa.app.resources.recitation_cancel
import world.taqwa.app.resources.recitation_downloads_delete
import world.taqwa.app.resources.settings_about
import world.taqwa.app.resources.update_available
import world.taqwa.app.resources.update_version_available
import world.taqwa.app.resources.settings_appearance
import world.taqwa.app.resources.settings_attribution
import world.taqwa.app.resources.settings_crash_copy
import world.taqwa.app.resources.settings_crash_copy_done
import world.taqwa.app.resources.settings_crash_delete
import world.taqwa.app.resources.settings_crash_delete_body
import world.taqwa.app.resources.settings_diagnostics_copy
import world.taqwa.app.resources.settings_group_about
import world.taqwa.app.resources.settings_group_app
import world.taqwa.app.resources.settings_group_prayer
import world.taqwa.app.resources.settings_group_quran
import world.taqwa.app.resources.settings_help
import world.taqwa.app.resources.settings_mushaf
import world.taqwa.app.resources.settings_mushaf_delete_body
import world.taqwa.app.resources.settings_mushaf_delete_title
import world.taqwa.app.resources.settings_mushaf_not_downloaded
import world.taqwa.app.resources.settings_recitation
import world.taqwa.app.resources.settings_reset
import world.taqwa.app.resources.settings_reset_body
import world.taqwa.app.resources.settings_send_feedback
import world.taqwa.app.resources.settings_language
import world.taqwa.app.resources.settings_location
import world.taqwa.app.resources.settings_not_set
import world.taqwa.app.resources.settings_notifications
import world.taqwa.app.resources.settings_notifications_off
import world.taqwa.app.resources.settings_notifications_on_count
import world.taqwa.app.resources.settings_prayer_times
import world.taqwa.app.resources.settings_share
import world.taqwa.app.resources.settings_share_message
import world.taqwa.app.resources.settings_title
import world.taqwa.app.resources.language_name
import world.taqwa.app.share.shareText
import world.taqwa.app.widget.isIosPlatform
import world.taqwa.app.resources.nav_a11y_back

/** The horizontal inset every settings screen shares with the Prayer screen's cards. */
internal val SettingsGutter = 24.dp

/**
 * A pushed screen's top app bar: 56 dp, one line, chevron and title centred together on the same
 * line, on the page's surface with a 1.5 dp hairline at its foot (DESIGN.md §5). It is fixed above
 * the scrolling body, so the chevron and the title stay put as the page moves.
 *
 * The vertical inset is `statusBarsIgnoringVisibility`, not `statusBars`: opening a share sheet can
 * hide the status bar for a moment, and a bar that collapsed to 56 dp minus its inset would jump
 * under the notch and back again. The surface colour runs behind the status bar, so the two read
 * as one surface.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PushedTopBar(
    title: String,
    onBack: () -> Unit,
    titleStyle: TextStyle = TaqwaText.Latin.rowLabel.copy(fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
    /** The visible bar's height; the reader animates this to 44 dp on a downward scroll. */
    barHeight: Dp = 56.dp,
    /** Shrinks the chevron glyph when the reader's bar is compact. */
    compact: Boolean = false,
    /** The reader's second line: "Juz 1 · Halaman 1". Settings screens pass none. */
    subtitle: String? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = LocalTaqwaColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .windowInsetsPadding(
                WindowInsets.statusBarsIgnoringVisibility.only(WindowInsetsSides.Top),
            ),
    ) {
        // A fixed slot, so a shrinking bar never moves the page under it. The surface is painted
        // only as tall as the bar; the 12 dp the reader gives back is page background.
        Box(Modifier.fillMaxWidth().height(57.5.dp).background(colors.background)) {
            Column(Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
                Row(
                    Modifier.contentWidth().height(barHeight),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BackChevron(
                        onBack,
                        topPadding = 0.dp,
                        iconSize = if (compact) 20.dp else 24.dp,
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = 4.dp, end = 12.dp),
                    ) {
                        Text(
                            title,
                            style = titleStyle,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (subtitle != null) {
                            Text(
                                subtitle,
                                style = TaqwaText.caption.copy(fontSize = 11.sp),
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    trailing()
                }
                Box(Modifier.fillMaxWidth().height(1.5.dp).background(colors.hairline))
            }
        }
    }
}

/**
 * Back chevron, large title, scrolling body. Every settings screen is this shape, so it lives in
 * one place rather than being re-typed seven times with drifting paddings.
 *
 * [onBack] is null on the settings root, which is a tab root: there is nowhere above it, so it
 * keeps the tab-root layout — a short spacer in place of the bar, then the large screen title. A
 * pushed screen gets [PushedTopBar] instead.
 */
@Composable
internal fun SettingsScaffold(
    title: String,
    onBack: (() -> Unit)?,
    /** Given, the screen scrolls with it, so a row it anchors stays put; see [ScrollAnchor]. */
    anchor: ScrollAnchor? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalTaqwaColors.current
    if (onBack == null) {
        Column(
            Modifier
                .fillMaxSize()
                .background(colors.background)
                // safeDrawing, not systemBars: held sideways the navigation bar and the camera cutout
                // move to the edges, and only safeDrawing reports those horizontal insets.
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .then(anchor?.scroller ?: Modifier)
                .verticalScroll(anchor?.scroll ?: rememberScrollState()),
        ) {
            // The scroller stays full-bleed so the background reaches both edges; only the column of
            // chrome and cards inside it is capped, chevron and title included — a title pinned to
            // the far left of a 900 dp landscape screen would sit half a hand away from its cards.
            Column(Modifier.contentWidth()) {
                // With the title's own 4 dp on top, this puts the title `TabRootTitleTop` below the
                // status bar, level with the Prayer and Quran titles — the tabs the user switches
                // between.
                Spacer(Modifier.height(20.dp))
                Text(
                    title,
                    style = TaqwaText.screenTitle,
                    color = colors.textPrimary,
                    // Headings, so TalkBack's heading navigation and the VoiceOver rotor can jump from
                    // section to section instead of walking every row (audit sr-headings).
                    modifier = Modifier
                        .padding(start = SettingsGutter, end = SettingsGutter, top = 4.dp)
                        .semantics { heading() },
                )
                Spacer(Modifier.height(20.dp))
                content()
                Spacer(Modifier.height(40.dp))
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().background(colors.background)) {
        PushedTopBar(title, onBack)
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                // The bar already accounts for the status bar; horizontal and bottom insets are
                // still the scroller's, for landscape and the gesture area.
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                )
                .then(anchor?.scroller ?: Modifier)
                .verticalScroll(anchor?.scroll ?: rememberScrollState()),
        ) {
            Column(Modifier.contentWidth()) {
                Spacer(Modifier.height(WahdahSpace.barGap))
                content()
                Spacer(Modifier.height(40.dp))
            }
        }
    }
}

/**
 * The way back on every pushed screen. A Material Symbols Rounded `arrow_back` in a 44 dp target,
 * with 8 dp of air above and before it — except in [PushedTopBar], which centres the 44 dp target
 * in its own 56 dp row and so asks for no top padding.
 */
@Composable
internal fun BackChevron(onBack: () -> Unit, topPadding: Dp = 8.dp, iconSize: Dp = 24.dp) {
    val colors = LocalTaqwaColors.current
    val back = stringResource(Res.string.nav_a11y_back)
    // The arrow is mirrored by hand, as the drawn chevron was: under Arabic "back" is to the
    // right, and an arrow still pointing left would send the eye the wrong way.
    val pointsLeft = LocalLayoutDirection.current == LayoutDirection.Ltr
    Box(
        Modifier
            .padding(start = 8.dp, top = topPadding)
            .size(44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onBack)
            // A drawn chevron has no words of its own, and it is the first thing a screen reader
            // meets on every pushed screen: "Back", not "Unlabelled".
            .semantics { contentDescription = back },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(iconSize)) {
            drawMaterialSymbol(MaterialSymbols.ARROW_BACK, colors.textPrimary, mirror = !pointsLeft)
        }
    }
}

@Composable
internal fun SectionLabel(text: String, gutter: Dp = SettingsGutter) {
    Text(
        text,
        style = TaqwaText.sectionLabel,
        color = LocalTaqwaColors.current.textTertiary,
        modifier = Modifier.padding(start = gutter + 4.dp, bottom = 8.dp).semantics { heading() },
    )
}

/** Body copy beneath a card — privacy notes, rule explanations, live previews. */
@Composable
internal fun SettingsNote(text: String, gutter: Dp = SettingsGutter) {
    Text(
        text,
        style = TaqwaText.caption,
        color = LocalTaqwaColors.current.textSecondary,
        modifier = Modifier.padding(horizontal = gutter + 4.dp),
    )
}

@Composable
internal fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    TaqwaCard(modifier.padding(horizontal = SettingsGutter), content = content)
}

/**
 * A row that leaves the app: the external-link glyph in the trailing slot says so before the tap.
 * About's links and the root's Rate row share it, so a row that opens a browser or a store looks
 * the same wherever it sits.
 */
@Composable
internal fun LinkRow(label: String, value: String?, forward: Boolean, onClick: () -> Unit) {
    val tint = LocalTaqwaColors.current.textTertiary
    TaqwaRow(
        label,
        value = value,
        onClick = onClick,
        trailing = { Canvas(Modifier.size(16.dp)) { drawExternalLink(tint, forward) } },
    )
}

@Composable
private fun GroupGap() = Spacer(Modifier.fillMaxWidth().height(WahdahSpace.sectionGap))

@Composable
fun SettingsRootScreen(
    cityName: String?,
    methodName: String,
    themeName: String,
    notificationSettings: NotificationSettings,
    onOpenLocation: () -> Unit,
    onOpenPrayerTimes: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenAttribution: () -> Unit,
    /** The voice the reader listens in, for the Recitation row's value; blank until the
     * catalogue has loaded, which is a frame. */
    reciterName: String,
    onOpenRecitation: () -> Unit,
    /** Bytes the image Mushaf takes on this phone; null until the directory walk finishes. */
    mushafBytes: Long? = null,
    /** A Mushaf download, extraction or verification is in flight: it must not be deleted. */
    mushafBusy: Boolean = false,
    onDeleteMushaf: () -> Unit = {},
    update: AppUpdate? = null,
    onOpenUpdate: (AppUpdate) -> Unit = {},
    onResetSettings: () -> Unit,
) {
    // "Off" once the master toggle is off; otherwise how many of the five obligatory prayers
    // still carry a sound, so the row means something before the screen behind it is even open.
    val format = LocalPlatformFormat.current
    val notificationValue = if (!notificationSettings.enabled) {
        stringResource(Res.string.settings_notifications_off)
    } else {
        val on = ObligatoryPrayers.count { notificationSettings.soundFor(it) != PrayerSound.SILENT }
        stringResource(Res.string.settings_notifications_on_count, format.localizedDigits(on))
    }
    // The Rate and Share rows read what they need from the composition and the platform: nothing
    // about them is state the caller holds, so nothing is passed in for them.
    val colors = LocalTaqwaColors.current
    val shareLine = stringResource(Res.string.settings_share_message)
    val languageCode = uiLanguage().code
    var confirmDeleteMushaf by remember { mutableStateOf(false) }

    SettingsScaffold(stringResource(Res.string.settings_title), onBack = null) {
        SectionLabel(stringResource(Res.string.settings_group_prayer))
        SettingsCard {
            TaqwaRow(
                stringResource(Res.string.settings_location),
                value = cityName ?: stringResource(Res.string.settings_not_set),
                onClick = onOpenLocation,
            )
            CardDivider()
            TaqwaRow(
                stringResource(Res.string.settings_prayer_times),
                value = methodName,
                onClick = onOpenPrayerTimes,
            )
            CardDivider()
            TaqwaRow(
                stringResource(Res.string.settings_notifications),
                value = notificationValue,
                onClick = onOpenNotifications,
            )
        }

        GroupGap()
        // Quran sits between Prayer and App: it is a section about content, like Prayer above it,
        // and not about the app itself. One row today; the reading settings that would join it
        // live in the reader's own sheet, where they are next to the text they change.
        SectionLabel(stringResource(Res.string.settings_group_quran))
        SettingsCard {
            TaqwaRow(
                stringResource(Res.string.settings_recitation),
                value = reciterName,
                onClick = onOpenRecitation,
            )
            CardDivider()
            // The image Mushaf is the one download with no other way out: it sat in app-private
            // storage with an uninstall as the only deletion. The row states its size, so a tester
            // short of room can see what it costs before removing it.
            TaqwaRow(
                stringResource(Res.string.settings_mushaf),
                value = when {
                    mushafBusy -> stringResource(Res.string.mushaf_assets_downloading)
                    mushafBytes == null -> null
                    mushafBytes == 0L -> stringResource(Res.string.settings_mushaf_not_downloaded)
                    else -> dataSize(mushafBytes)
                },
                onClick = if (!mushafBusy && (mushafBytes ?: 0L) > 0L) {
                    { confirmDeleteMushaf = true }
                } else {
                    null
                },
            )
        }

        GroupGap()
        SectionLabel(stringResource(Res.string.settings_group_app))
        SettingsCard {
            TaqwaRow(
                stringResource(Res.string.settings_appearance),
                value = themeName,
                onClick = onOpenAppearance,
            )
            CardDivider()
            // The language is the device's, not a setting of ours — `language_name` is each
            // translation naming itself. Where the system has a per-app language page (Android
            // 13 and later, iOS) the row opens it, so a reader on an English phone can put
            // Taqwa in Urdu without knowing where that page lives; older Android only states it.
            TaqwaRow(
                stringResource(Res.string.settings_language),
                value = stringResource(Res.string.language_name),
                onClick = if (canOpenAppLanguageSettings()) ({ openAppLanguageSettings() }) else null,
            )
        }

        GroupGap()
        SettingsHelpSection(onResetSettings = onResetSettings)

        GroupGap()
        SectionLabel(stringResource(Res.string.settings_group_about))
        SettingsCard {
            update?.let {
                UpdateAvailableRow(it) { onOpenUpdate(it) }
                CardDivider()
            }
            TaqwaRow(
                stringResource(Res.string.settings_about),
                value = remember { versionLabel() },
                onClick = onOpenAbout,
            )
            CardDivider()
            TaqwaRow(stringResource(Res.string.settings_attribution), onClick = onOpenAttribution)
            // Sharing is a row the reader comes to, never a prompt that comes to the reader.
            CardDivider()
            // The share glyph is a tray with an arrow rising out of it, the same in both reading
            // directions, so unlike the link glyph it is not mirrored.
            TaqwaRow(
                stringResource(Res.string.settings_share),
                onClick = { shareText(AboutLinks.shareMessage(shareLine, languageCode, isIosPlatform)) },
                trailing = { Canvas(Modifier.size(16.dp)) { drawShare(colors.textTertiary) } },
            )
        }
    }

    if (confirmDeleteMushaf) {
        val size = dataSize(mushafBytes ?: 0L)
        ConfirmSheet(
            title = stringResource(Res.string.settings_mushaf_delete_title),
            body = stringResource(Res.string.settings_mushaf_delete_body, size),
            safe = stringResource(Res.string.recitation_downloads_delete),
            other = stringResource(Res.string.recitation_cancel),
            onSafe = {
                confirmDeleteMushaf = false
                onDeleteMushaf()
            },
            onOther = { confirmDeleteMushaf = false },
            onDismiss = { confirmDeleteMushaf = false },
        )
    }
}

/** The one update offer in Settings: brandSoft row, version in the brand colour, chevron. */
@Composable
private fun UpdateAvailableRow(update: AppUpdate, onClick: () -> Unit) {
    val colors = LocalTaqwaColors.current
    val forward = LocalLayoutDirection.current == LayoutDirection.Ltr
    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.primaryContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.update_available), style = TaqwaText.rowLabel, color = colors.textPrimary)
            Text(
                stringResource(Res.string.update_version_available, update.versionName),
                style = TaqwaText.caption,
                color = colors.accent,
            )
        }
        Canvas(Modifier.size(14.dp)) { drawChevron(colors.textTertiary, pointsForward = forward) }
    }
}

/**
 * The rows a tester needs while the app is in closed testing: write to support, copy the report a
 * crash saved (the fallback when the phone has no mail app), delete that report, and start again
 * from the beginning. The report is read once, because the two crash rows only exist while there
 * is one; [onResetSettings] clears the preferences file itself.
 */
@Composable
private fun SettingsHelpSection(onResetSettings: () -> Unit) {
    val noReportLine = stringResource(Res.string.crash_mail_no_report)
    val uriHandler = LocalUriHandler.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var report by remember { mutableStateOf(crashLogStore.read()) }
    var diagnostics by remember { mutableStateOf(diagnosticLog.read()) }
    var copied by remember { mutableStateOf(false) }
    var diagnosticsCopied by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    SectionLabel(stringResource(Res.string.settings_help))
    SettingsCard {
        TaqwaRow(
            stringResource(Res.string.settings_send_feedback),
            onClick = {
                val info = deviceInfoOrUnknown()
                val body = ReportMail.body(info, report, noReportLine, notificationDiagnosticsOrNone()) +
                    // The failures the app survived are the half a tester cannot describe; a
                    // short tail keeps the mailto body inside what mail apps accept.
                    (diagnostics?.let { "\n\n--- diagnostics ---\n" + it.takeLast(900) } ?: "")
                runCatching {
                    uriHandler.openUri(
                        ReportMail.mailto(
                            AboutLinks.SUPPORT_EMAIL,
                            ReportMail.subject(info),
                            body,
                        ),
                    )
                }
            },
        )
        val saved = report
        if (saved != null) {
            CardDivider()
            TaqwaRow(
                stringResource(Res.string.settings_crash_copy),
                value = if (copied) stringResource(Res.string.settings_crash_copy_done) else null,
                onClick = {
                    clipboard.setText(AnnotatedString(saved.text))
                    copied = true
                },
            )
            CardDivider()
            TaqwaRow(
                stringResource(Res.string.settings_crash_delete),
                onClick = { confirmDelete = true },
            )
        }
        val savedDiagnostics = diagnostics
        if (savedDiagnostics != null) {
            CardDivider()
            TaqwaRow(
                stringResource(Res.string.settings_diagnostics_copy),
                value = if (diagnosticsCopied) stringResource(Res.string.settings_crash_copy_done) else null,
                onClick = {
                    clipboard.setText(AnnotatedString(savedDiagnostics))
                    diagnosticsCopied = true
                },
            )
        }
        CardDivider()
        TaqwaRow(stringResource(Res.string.settings_reset), onClick = { confirmReset = true })
    }

    if (confirmDelete) {
        ConfirmSheet(
            title = stringResource(Res.string.settings_crash_delete),
            body = stringResource(Res.string.settings_crash_delete_body),
            safe = stringResource(Res.string.settings_crash_delete),
            other = stringResource(Res.string.recitation_cancel),
            onSafe = {
                crashLogStore.clear()
                report = null
                copied = false
                confirmDelete = false
            },
            onOther = { confirmDelete = false },
            onDismiss = { confirmDelete = false },
        )
    }
    if (confirmReset) {
        ConfirmSheet(
            title = stringResource(Res.string.settings_reset),
            body = stringResource(Res.string.settings_reset_body),
            safe = stringResource(Res.string.settings_reset),
            other = stringResource(Res.string.recitation_cancel),
            onSafe = {
                confirmReset = false
                onResetSettings()
            },
            onOther = { confirmReset = false },
            onDismiss = { confirmReset = false },
        )
    }
}
