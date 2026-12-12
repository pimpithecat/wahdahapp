package world.taqwa.app.hijri

import kotlinx.datetime.LocalDate
import world.taqwa.app.domain.HijriMode

/** Which calendar produced the date the UI is showing. */
enum class HijriSource { SK, KHGT, ARITHMETIC }

/**
 * The one answer both the Prayer header and the Hijri settings screen use. Rukyat reads only the
 * SK cache; Hisab reads the KHGT table and falls back to the arithmetic calendar. The caller
 * supplies the already-resolved KHGT day for the effective civil date, so this function never
 * performs a lookup of its own and cannot disagree between screens.
 */
data class HijriToday(
    val date: HijriDate,
    val source: HijriSource,
    val needsRefresh: Boolean = false,
    val waitingForNextMonth: Boolean = false,
    /** The month the banner should name, 1..12, when [waitingForNextMonth]. */
    val nextMonthNumber: Int? = null,
)

fun hijriToday(
    mode: HijriMode,
    civilDate: LocalDate,
    afterMaghrib: Boolean,
    skCache: HijriMonthCache?,
    khgtDay: HijriDate?,
): HijriToday {
    val skDay = if (mode == HijriMode.RUKYAT) skCache?.dayAt(civilDate, afterMaghrib) else null
    val date = when {
        skDay != null -> skDay.date
        mode == HijriMode.HISAB && khgtDay != null -> khgtDay
        else -> TabularHijriCalendar.fromGregorian(civilDate, afterMaghrib)
    }
    val source = when {
        skDay != null -> HijriSource.SK
        mode == HijriMode.HISAB && khgtDay != null -> HijriSource.KHGT
        else -> HijriSource.ARITHMETIC
    }
    return HijriToday(
        date = date,
        source = source,
        needsRefresh = skDay?.needsRefresh == true,
        waitingForNextMonth = skDay?.waitingForNextMonth == true,
        nextMonthNumber = skCache?.takeIf { skDay?.waitingForNextMonth == true }
            ?.let { it.hijriDate.month % 12 + 1 },
    )
}
