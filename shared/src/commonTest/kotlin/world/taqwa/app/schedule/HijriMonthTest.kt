package world.taqwa.app.schedule

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import world.taqwa.app.hijri.TabularHijriCalendar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HijriMonthTest {

    @Test
    fun aSpanIsOneWholeHijriMonth() {
        val span = HijriMonth.spanFor(LocalDate(2026, 9, 6))
        assertTrue(span.days in 29..30, "days ${span.days}")
        val first = TabularHijriCalendar.fromGregorian(span.firstGregorian)
        assertEquals(1, first.day)
        assertEquals(span.month, first.month)
        assertEquals(span.year, first.year)
        val lastGregorian = span.firstGregorian.plus(span.days - 1, DateTimeUnit.DAY)
        val last = TabularHijriCalendar.fromGregorian(lastGregorian)
        assertEquals(span.days, last.day)
        val next = TabularHijriCalendar.fromGregorian(lastGregorian.plus(1, DateTimeUnit.DAY))
        assertEquals(1, next.day)
    }

    @Test
    fun monthOffsetMovesToTheNextAndPreviousWholeMonth() {
        val reference = LocalDate(2026, 9, 6)
        val current = HijriMonth.spanFor(reference)
        val next = HijriMonth.spanFor(reference, monthOffset = 1)
        val previous = HijriMonth.spanFor(reference, monthOffset = -1)
        assertEquals(current.firstGregorian.plus(current.days, DateTimeUnit.DAY), next.firstGregorian)
        assertEquals(previous.days, (current.firstGregorian.toEpochDays() - previous.firstGregorian.toEpochDays()).toInt())
    }

    @Test
    fun theHijriOffsetShiftsTheGregorianRangeWithoutChangingTheMonth() {
        val reference = LocalDate(2026, 9, 10)
        val plain = HijriMonth.spanFor(reference)
        val shifted = HijriMonth.spanFor(reference, hijriOffsetDays = 1)
        assertEquals(plain.month, shifted.month)
        assertEquals(plain.year, shifted.year)
        assertEquals(plain.firstGregorian.plus(-1, DateTimeUnit.DAY), shifted.firstGregorian)
        assertEquals(plain.days, shifted.days)
    }
}
