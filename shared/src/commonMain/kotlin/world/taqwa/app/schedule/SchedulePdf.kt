package world.taqwa.app.schedule

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import world.taqwa.app.domain.GeoLocation
import world.taqwa.app.domain.PrayerSettings
import world.taqwa.app.hijri.TabularHijriCalendar

data class HijriMonthSpan(
    val year: Int,
    val month: Int,
    val firstGregorian: LocalDate,
    val days: Int,
)

object HijriMonth {
    fun spanFor(referenceDate: LocalDate, hijriOffsetDays: Int = 0, monthOffset: Int = 0): HijriMonthSpan {
        var span = rawSpanContaining(referenceDate.plus(hijriOffsetDays, DateTimeUnit.DAY))
        if (monthOffset > 0) repeat(monthOffset) { span = rawSpanContaining(span.endExclusive) }
        if (monthOffset < 0) repeat(-monthOffset) { span = rawSpanContaining(span.start.minus(1, DateTimeUnit.DAY)) }
        val hijri = TabularHijriCalendar.fromGregorian(span.start)
        return HijriMonthSpan(
            year = hijri.year,
            month = hijri.month,
            firstGregorian = span.start.minus(hijriOffsetDays, DateTimeUnit.DAY),
            days = (span.endExclusive.toEpochDays() - span.start.toEpochDays()).toInt(),
        )
    }

    fun gregorianRangeText(span: HijriMonthSpan): String {
        val first = span.firstGregorian
        val last = first.plus(span.days - 1, DateTimeUnit.DAY)
        val firstMonth = indonesianMonthName(first.month.number)
        val lastMonth = indonesianMonthName(last.month.number)
        return when {
            first.year == last.year && first.month == last.month -> "$firstMonth ${first.year}"
            first.year == last.year -> "$firstMonth – $lastMonth ${first.year}"
            else -> "$firstMonth ${first.year} – $lastMonth ${last.year}"
        }
    }

    private data class RawSpan(val start: LocalDate, val endExclusive: LocalDate)

    private fun rawSpanContaining(date: LocalDate): RawSpan {
        val hijri = TabularHijriCalendar.fromGregorian(date)
        val start = date.minus(hijri.day - 1, DateTimeUnit.DAY)
        var end = start.plus(1, DateTimeUnit.DAY)
        while (TabularHijriCalendar.fromGregorian(end).day != 1) end = end.plus(1, DateTimeUnit.DAY)
        return RawSpan(start, end)
    }
}

data class SchedulePdfRequest(
    val location: GeoLocation,
    val cityName: String,
    val referenceDate: LocalDate,
    val settings: PrayerSettings,
    val monthOffset: Int = 0,
)

expect object SchedulePdfExporter {
    val isSupported: Boolean

    /**
     * Writes the month's schedule to Downloads and opens it. Returns true when a file was written;
     * the platform shows its own message either way, so a caller cannot crash the coroutine by
     * calling this on a full disk or a phone with no PDF reader.
     */
    suspend fun export(request: SchedulePdfRequest): Boolean
}

internal fun indonesianDayName(date: LocalDate): String = when (date.dayOfWeek) {
    kotlinx.datetime.DayOfWeek.MONDAY -> "Senin"
    kotlinx.datetime.DayOfWeek.TUESDAY -> "Selasa"
    kotlinx.datetime.DayOfWeek.WEDNESDAY -> "Rabu"
    kotlinx.datetime.DayOfWeek.THURSDAY -> "Kamis"
    kotlinx.datetime.DayOfWeek.FRIDAY -> "Jumat"
    kotlinx.datetime.DayOfWeek.SATURDAY -> "Sabtu"
    kotlinx.datetime.DayOfWeek.SUNDAY -> "Minggu"
}

internal fun indonesianShortDayName(date: LocalDate): String = when (date.dayOfWeek) {
    kotlinx.datetime.DayOfWeek.MONDAY -> "Sen"
    kotlinx.datetime.DayOfWeek.TUESDAY -> "Sel"
    kotlinx.datetime.DayOfWeek.WEDNESDAY -> "Rab"
    kotlinx.datetime.DayOfWeek.THURSDAY -> "Kam"
    kotlinx.datetime.DayOfWeek.FRIDAY -> "Jum"
    kotlinx.datetime.DayOfWeek.SATURDAY -> "Sab"
    kotlinx.datetime.DayOfWeek.SUNDAY -> "Min"
}

internal fun indonesianMonthName(month: Int): String = when (month) {
    1 -> "Januari"
    2 -> "Februari"
    3 -> "Maret"
    4 -> "April"
    5 -> "Mei"
    6 -> "Juni"
    7 -> "Juli"
    8 -> "Agustus"
    9 -> "September"
    10 -> "Oktober"
    11 -> "November"
    12 -> "Desember"
    else -> ""
}
