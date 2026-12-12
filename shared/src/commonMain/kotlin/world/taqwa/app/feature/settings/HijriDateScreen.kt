package world.taqwa.app.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import world.taqwa.app.design.WahdahRadius
import world.taqwa.app.design.LocalTaqwaColors
import world.taqwa.app.design.TaqwaText
import world.taqwa.app.design.WahdahSpace
import world.taqwa.app.design.components.TaqwaCard
import world.taqwa.app.design.components.drawExternalLink
import world.taqwa.app.domain.HijriMode
import world.taqwa.app.hijri.HijriDate
import world.taqwa.app.hijri.HijriSource
import world.taqwa.app.hijri.hijriToday
import world.taqwa.app.hijri.HijriFormatter
import world.taqwa.app.hijri.HijriMonthCache
import world.taqwa.app.hijri.HijriRefreshStatus
import world.taqwa.app.i18n.LocalPlatformFormat
import world.taqwa.app.i18n.PlatformFormat
import world.taqwa.app.i18n.UiLanguage
import world.taqwa.app.resources.Res
import world.taqwa.app.resources.hijri_belum_cache
import world.taqwa.app.resources.hijri_clock_behind
import world.taqwa.app.resources.hijri_date_title
import world.taqwa.app.resources.hijri_hisab_note
import world.taqwa.app.resources.hijri_last_updated
import world.taqwa.app.resources.hijri_mode_hisab
import world.taqwa.app.resources.hijri_mode_rukyat
import world.taqwa.app.resources.hijri_mode_rukyat_a11y
import world.taqwa.app.resources.hijri_mode_rukyat_short
import world.taqwa.app.resources.hijri_never_updated
import world.taqwa.app.resources.hijri_refresh_failed
import world.taqwa.app.resources.hijri_refresh_now
import world.taqwa.app.resources.hijri_refreshing
import world.taqwa.app.resources.hijri_sk_detail
import world.taqwa.app.resources.hijri_sk_method_unknown
import world.taqwa.app.resources.hijri_sk_prefix
import world.taqwa.app.resources.hijri_source_arithmetic
import world.taqwa.app.resources.hijri_source_khgt
import world.taqwa.app.resources.hijri_source_khgt_body
import world.taqwa.app.resources.hijri_source_khgt_link
import world.taqwa.app.resources.hijri_source_label
import world.taqwa.app.resources.hijri_today_label
import world.taqwa.app.resources.hijri_view_pdf
import world.taqwa.app.resources.hijri_waiting_next

/**
 * Settings › Prayer times › Hijri date. The one row on the root says which source is used and
 * what today is; choosing the source and reading the SK belong here, where the decree, its PDF
 * and the refresh button have room without turning the root into a second screen.
 */
@Composable
internal fun HijriDateScreen(
    mode: HijriMode,
    cache: HijriMonthCache?,
    today: LocalDate,
    afterMaghrib: Boolean,
    khgtDate: HijriDate?,
    status: HijriRefreshStatus,
    onMode: (HijriMode) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalTaqwaColors.current
    val format = LocalPlatformFormat.current
    val todayHijri = hijriToday(mode, today, afterMaghrib, cache, khgtDate)
    val displayed = todayHijri.date
    SettingsScaffold(stringResource(Res.string.hijri_date_title), onBack) {
        Column(Modifier.padding(horizontal = SettingsGutter)) {
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(Res.string.hijri_today_label),
                style = TaqwaText.caption.copy(fontSize = 13.sp),
                color = colors.textTertiary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                HijriFormatter.format(displayed, format),
                style = TaqwaText.screenTitle,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                gregorianWithWeekday(today, format),
                style = TaqwaText.caption,
                color = colors.textSecondary,
            )
        }
        Spacer(Modifier.height(WahdahSpace.sectionGap))
        SegmentedControl(
            options = listOf(
                HijriMode.RUKYAT to stringResource(Res.string.hijri_mode_rukyat),
                HijriMode.HISAB to stringResource(Res.string.hijri_mode_hisab),
            ),
            selected = mode,
            onSelect = onMode,
            descriptions = mapOf(
                HijriMode.RUKYAT to stringResource(Res.string.hijri_mode_rukyat_a11y),
            ),
        )
        Spacer(Modifier.height(WahdahSpace.sectionGap))
        if (mode == HijriMode.RUKYAT) {
            if (cache == null) {
                SettingsNote(stringResource(Res.string.hijri_belum_cache))
            } else {
                SourceCard(cache)
            }
            Spacer(Modifier.height(16.dp))
            RefreshLine(cache, status, onRefresh)
            if (todayHijri.needsRefresh) {
                Spacer(Modifier.height(6.dp))
                SettingsNote(stringResource(Res.string.hijri_clock_behind))
            }
            if (todayHijri.waitingForNextMonth) {
                Spacer(Modifier.height(10.dp))
                val next = todayHijri.nextMonthNumber ?: 1
                Box(
                    Modifier
                        .padding(horizontal = SettingsGutter)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(WahdahRadius.inner))
                        .background(colors.primaryContainer)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Text(
                        stringResource(
                            Res.string.hijri_waiting_next,
                            HijriFormatter.monthName(next, UiLanguage.of(format.languageTag())),
                        ),
                        style = TaqwaText.caption,
                        color = colors.onPrimaryContainer,
                    )
                }
            }
        } else {
            if (todayHijri.source == HijriSource.KHGT) KhgtSource()
            else SettingsNote(stringResource(Res.string.hijri_source_arithmetic))
        }
    }
}

@Composable
private fun SourceCard(cache: HijriMonthCache) {
    val colors = LocalTaqwaColors.current
    val format = LocalPlatformFormat.current
    val uriHandler = LocalUriHandler.current
    val forward = LocalLayoutDirection.current == LayoutDirection.Ltr
    SourceCardFrame {
        Text(
            stringResource(Res.string.hijri_source_label),
            style = TaqwaText.sectionLabel,
            color = colors.textTertiary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(Res.string.hijri_sk_prefix, cache.skNumber ?: "—"),
            style = TaqwaText.rowLabel,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            stringResource(
                Res.string.hijri_sk_detail,
                skDateLabel(cache.skDate, format),
                methodLabel(cache.metode),
            ),
            style = TaqwaText.caption,
            color = colors.textSecondary,
        )
        cache.pdfUrl?.let { url ->
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier
                    .defaultMinSize(minHeight = 44.dp)
                    .clickable { runCatching { uriHandler.openUri(url) } },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(Res.string.hijri_view_pdf),
                    style = TaqwaText.caption,
                    color = colors.accent,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(6.dp))
                Canvas(Modifier.size(16.dp)) { drawExternalLink(colors.textTertiary, forward) }
            }
        }
    }
}

@Composable
private fun KhgtSource() {
    val colors = LocalTaqwaColors.current
    val uriHandler = LocalUriHandler.current
    val forward = LocalLayoutDirection.current == LayoutDirection.Ltr
    SourceCardFrame {
        Text(
            stringResource(Res.string.hijri_source_label),
            style = TaqwaText.sectionLabel,
            color = colors.textTertiary,
        )
        Spacer(Modifier.height(6.dp))
        Text("KHGT", style = TaqwaText.rowLabel, color = colors.textPrimary)
        Spacer(Modifier.height(2.dp))
        Text(
            stringResource(Res.string.hijri_source_khgt_body),
            style = TaqwaText.caption.copy(fontSize = 13.sp),
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier
                .defaultMinSize(minHeight = 44.dp)
                .clickable { runCatching { uriHandler.openUri("https://khgt.muhammadiyah.or.id") } },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(Res.string.hijri_source_khgt_link),
                style = TaqwaText.caption.copy(fontWeight = FontWeight.SemiBold),
                color = colors.accent,
            )
            Spacer(Modifier.width(6.dp))
            Canvas(Modifier.size(16.dp)) { drawExternalLink(colors.textTertiary, forward) }
        }
    }
}

@Composable
private fun SourceCardFrame(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    TaqwaCard(Modifier.padding(horizontal = SettingsGutter)) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun RefreshLine(
    cache: HijriMonthCache?,
    status: HijriRefreshStatus,
    onRefresh: () -> Unit,
) {
    val colors = LocalTaqwaColors.current
    val format = LocalPlatformFormat.current
    Column(Modifier.padding(horizontal = SettingsGutter)) {
        Text(
            if (cache == null) {
                stringResource(Res.string.hijri_never_updated)
            } else {
                stringResource(Res.string.hijri_last_updated, fetchedLabel(cache, format))
            },
            style = TaqwaText.caption.copy(fontSize = 13.sp),
            color = colors.textTertiary,
        )
        Row(
            Modifier
                .defaultMinSize(minHeight = 44.dp)
                .clip(RoundedCornerShape(WahdahRadius.inner))
                .clickable(enabled = status != HijriRefreshStatus.LOADING, onClick = onRefresh)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(
                    if (status == HijriRefreshStatus.LOADING) {
                        Res.string.hijri_refreshing
                    } else {
                        Res.string.hijri_refresh_now
                    },
                ),
                style = TaqwaText.caption,
                color = if (status == HijriRefreshStatus.LOADING) colors.textTertiary else colors.accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (status == HijriRefreshStatus.FAILED) {
            Text(
                stringResource(Res.string.hijri_refresh_failed),
                style = TaqwaText.caption,
                color = colors.textSecondary,
            )
        }
    }
}

/** The root's value: source and date, e.g. "Rukyat · 2 Rajab 1448". */
@Composable
internal fun hijriRowValue(
    mode: HijriMode,
    cache: HijriMonthCache?,
    today: LocalDate,
    afterMaghrib: Boolean = false,
    khgtDate: HijriDate? = null,
): String {
    val modeLabel = stringResource(
        if (mode == HijriMode.RUKYAT) Res.string.hijri_mode_rukyat_short else Res.string.hijri_mode_hisab,
    )
    val date = HijriFormatter.format(
        hijriToday(mode, today, afterMaghrib, cache, khgtDate).date,
        LocalPlatformFormat.current,
    )
    return "$modeLabel · $date"
}

/** Rukyat's local day from the SK, with its edge marks; Hisab and no-cache are arithmetic. */
/** The one shared answer; kept as a small wrapper for existing callers and tests. */
internal fun hijriDateFor(
    mode: HijriMode,
    cache: HijriMonthCache?,
    today: LocalDate,
    afterMaghrib: Boolean = false,
    khgtDate: HijriDate? = null,
) = hijriToday(mode, today, afterMaghrib, cache, khgtDate).date

@Composable
private fun methodLabel(method: String?): String =
    method?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.hijri_sk_method_unknown)

/** "10 Dec 2026" from the API, in the reader's own month names and digits. */
private fun skDateLabel(raw: String?, format: PlatformFormat): String {
    val match = raw?.let {
        Regex("""(\d{1,2})\s+([A-Za-z]+)\s+(\d{4})""").find(it)
    } ?: return raw ?: "—"
    val day = match.groupValues[1].toIntOrNull() ?: return raw ?: "—"
    val month = monthNumber(match.groupValues[2]) ?: return raw ?: "—"
    val year = match.groupValues[3].toIntOrNull() ?: return raw ?: "—"
    return format.longDate(LocalDate(year, month, day))
}

private fun monthNumber(name: String): Int? {
    val key = name.take(3).lowercase()
    return ENGLISH_MONTHS.indexOfFirst { it == key }.takeIf { it >= 0 }?.plus(1)
}

private val ENGLISH_MONTHS = listOf(
    "jan", "feb", "mar", "apr", "may", "jun",
    "jul", "aug", "sep", "oct", "nov", "dec",
)

private fun fetchedLabel(cache: HijriMonthCache, format: PlatformFormat): String {
    val local = cache.fetchedAt.toLocalDateTime(TimeZone.currentSystemDefault())
    return format.longDate(local.date) + " " + format.clockTime(local.hour, local.minute)
}

/** "Senin, 11 Desember 2026" — the long date with the weekday the screen's design asks for. */
private fun gregorianWithWeekday(date: LocalDate, format: PlatformFormat): String {
    val language = UiLanguage.of(format.languageTag())
    return weekdayName(date.dayOfWeek, language) + ", " + format.longDate(date)
}

private fun weekdayName(day: DayOfWeek, language: UiLanguage): String {
    val index = when (day) {
        DayOfWeek.MONDAY -> 0
        DayOfWeek.TUESDAY -> 1
        DayOfWeek.WEDNESDAY -> 2
        DayOfWeek.THURSDAY -> 3
        DayOfWeek.FRIDAY -> 4
        DayOfWeek.SATURDAY -> 5
        DayOfWeek.SUNDAY -> 6
    }
    return WEEKDAYS[language]?.get(index) ?: WEEKDAYS.getValue(UiLanguage.ENGLISH)[index]
}

private val WEEKDAYS = mapOf(
    UiLanguage.ENGLISH to listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"),
    UiLanguage.INDONESIAN to listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu"),
    UiLanguage.ARABIC to listOf("الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد"),
    UiLanguage.BENGALI to listOf("সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার", "রবিবার"),
    UiLanguage.TURKISH to listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar"),
    UiLanguage.FRENCH to listOf("lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche"),
    UiLanguage.URDU to listOf("پیر", "منگل", "بدھ", "جمعرات", "جمعہ", "ہفتہ", "اتوار"),
)
