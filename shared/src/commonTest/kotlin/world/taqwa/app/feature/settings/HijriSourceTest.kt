package world.taqwa.app.feature.settings

import kotlinx.datetime.LocalDate
import world.taqwa.app.domain.HijriMode
import world.taqwa.app.hijri.HijriDate
import world.taqwa.app.hijri.TabularHijriCalendar
import kotlin.test.Test
import kotlin.test.assertEquals

class HijriSourceTest {
    @Test
    fun hisabUsesTheKhgtDayAndFallsBackToTheArithmeticCalendar() {
        val today = LocalDate(2026, 12, 11)
        val khgt = HijriDate(1448, 7, 2)
        assertEquals(khgt, hijriDateFor(HijriMode.HISAB, null, today, afterMaghrib = false, khgtDate = khgt))
        assertEquals(
            TabularHijriCalendar.fromGregorian(today),
            hijriDateFor(HijriMode.HISAB, null, today, afterMaghrib = false, khgtDate = null),
        )
    }

    @Test
    fun rukyatNeverFallsBackToTheKhgtTable() {
        val today = LocalDate(2026, 12, 11)
        val khgt = HijriDate(1448, 7, 2)
        assertEquals(
            TabularHijriCalendar.fromGregorian(today),
            hijriDateFor(HijriMode.RUKYAT, null, today, afterMaghrib = false, khgtDate = khgt),
        )
    }
}
