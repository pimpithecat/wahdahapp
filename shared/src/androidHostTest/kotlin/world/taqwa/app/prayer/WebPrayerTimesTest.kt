package world.taqwa.app.prayer

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import world.taqwa.app.domain.GeoLocation
import world.taqwa.app.domain.Prayer
import world.taqwa.app.domain.PrayerSettings
import world.taqwa.app.domain.WAHDAH_ISLAMIYAH_TIMETABLE
import world.taqwa.app.prayer.engine.PrayerEngine
import world.taqwa.app.prayer.engine.method.IshaRule
import world.taqwa.app.prayer.engine.registry.Registry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class WebPrayerTimesTest {

    private val makassar = GeoLocation(-5.1477, 119.4327, "Asia/Makassar", "Makassar", "ID")
    private val zone = TimeZone.of("Asia/Makassar")
    private val engine = PrayerTimesEngine()

    private fun shown(date: LocalDate, settings: PrayerSettings = PrayerSettings()): List<String> {
        val day = engine.timesFor(makassar, date, settings)
        return listOf(Prayer.FAJR, Prayer.SUNRISE, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)
            .map { prayer ->
                val time = day.time(prayer).toLocalDateTime(zone)
                "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
            }
    }

    private fun assertDay(date: LocalDate, expected: List<String>) =
        assertEquals(expected, shown(date), "web schedule for $date at Makassar")

    @Test
    fun makassarMatchesTheWebDefaultsInJanuary() {
        assertDay(LocalDate(2026, 1, 1), listOf("04:40", "05:54", "12:10", "15:33", "18:21", "19:34"))
    }

    @Test
    fun makassarMatchesTheWebDefaultsAtTheSolstices() {
        assertDay(LocalDate(2026, 6, 21), listOf("04:57", "06:10", "12:09", "15:27", "18:01", "19:14"))
        assertDay(LocalDate(2026, 12, 31), listOf("04:40", "05:53", "12:10", "15:33", "18:20", "19:34"))
    }

    @Test
    fun makassarMatchesTheWebDefaultsInEquinoxAndLeapDay() {
        assertDay(LocalDate(2025, 3, 20), listOf("05:00", "06:07", "12:14", "15:19", "18:15", "19:22"))
        assertDay(LocalDate(2024, 2, 29), listOf("05:01", "06:09", "12:19", "15:21", "18:23", "19:31"))
    }

    @Test
    fun makassarMatchesTheWebDefaultsInSeptemberAndNovember() {
        assertDay(LocalDate(2026, 9, 26), listOf("04:43", "05:50", "11:58", "15:01", "18:00", "19:07"))
        assertDay(LocalDate(2026, 11, 1), listOf("04:28", "05:37", "11:50", "15:03", "17:57", "19:07"))
    }

    @Test
    fun automaticInIndonesiaAndExplicitWahdahAgree() {
        val date = LocalDate(2026, 1, 1)
        val automatic = shown(date, PrayerSettings())
        val explicit = shown(date, PrayerSettings(timetable = WAHDAH_ISLAMIYAH_TIMETABLE))
        assertEquals(automatic, explicit)
        val day = engine.dayFor(makassar, date, PrayerSettings())
        assertEquals(WAHDAH_ISLAMIYAH_TIMETABLE, day.effective.entry.id)
        assertEquals(WAHDAH_ISLAMIYAH_TIMETABLE, day.resolution.entry.id)
        assertEquals(WAHDAH_ISLAMIYAH_TIMETABLE, day.day.methodId)
    }

    @Test
    fun kemenagKeepsItsOwnPublishedMethod() {
        val date = LocalDate(2026, 1, 1)
        val settings = PrayerSettings(timetable = "id.kemenag", timetableConfirmed = true)
        val day = engine.dayFor(makassar, date, settings)
        val engineDay = PrayerEngine.dayTimes(
            PrayerTimesEngine.placeOf(makassar),
            date,
            PrayerTimesEngine.engineSettingsOf(settings),
        )
        assertEquals("id.kemenag", day.effective.entry.id)
        assertEquals(engineDay.day.fajr, day.day.fajr)
        assertEquals(engineDay.day.isha, day.day.isha)
        val method = requireNotNull(Registry.byId("id.kemenag")?.method)
        assertEquals(20.0, method.fajrAngle)
        assertEquals(18.0, (method.isha as IshaRule.Angle).degrees)
        assertNotEquals(engine.timesFor(makassar, date, PrayerSettings()).time(Prayer.FAJR), day.day.fajr)
    }

    @Test
    fun wahdahAndKemenagAreBothOfferedInSettings() {
        val wahdah = requireNotNull(Registry.byId(WAHDAH_ISLAMIYAH_TIMETABLE))
        // Wahdah is the default row, not an "Other method"; its entry stays resolvable by id.
        assertTrue(Registry.otherMethods.none { it.id == WAHDAH_ISLAMIYAH_TIMETABLE })
        assertTrue("id.kemenag" in wahdah.nearby)
        assertTrue("id.muhammadiyah" in wahdah.nearby)
    }
}
