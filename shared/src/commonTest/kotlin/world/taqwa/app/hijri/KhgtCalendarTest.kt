package world.taqwa.app.hijri

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import okio.Path.Companion.toPath
import kotlin.random.Random
import kotlin.random.nextULong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days

private fun freshStore(name: String) = run {
    val path = "/tmp/taqwa-khgt-$name-${Random.nextULong()}.preferences_pb".toPath()
    PreferenceDataStoreFactory.createWithPath { path }
}

private fun month(number: Int, name: String, start: LocalDate, length: Int) =
    """{"bulan":$number,"nama_bulan":"$name","jumlah_hari":$length,"tanggal_mulai":"$start","status":null}"""

private val yearJson = """
    {"mode":"khgt","tahun":1448,"jumlah_bulan":12,"jumlah_hari":355,
     "bulan":[${month(7, "Rajab", LocalDate(2026, 12, 10), 30)},
              ${month(8, "Sya'ban", LocalDate(2027, 1, 9), 29)}]}
""".trimIndent()

private fun dateJson(date: String, year: Int) =
    """{"tanggal":"$date","hijri":{"year":$year,"month":7,"nama_bulan":"Rajab","hari":2},"sumber":"KHGT","mode":"khgt"}"""

class KhgtCalendarTest {
    @Test
    fun theMonthTableMapsCivilDatesAndHandlesTwentyNineAndThirtyDays() {
        val table = parseKhgtYear(yearJson, 1L)!!
        assertEquals(HijriDate(1448, 7, 1), table.days["2026-12-10"])
        assertEquals(HijriDate(1448, 7, 2), table.days["2026-12-11"])
        assertEquals(HijriDate(1448, 7, 3), table.days["2026-12-12"])
        assertEquals(HijriDate(1448, 7, 30), table.days["2027-01-08"])
        assertEquals(HijriDate(1448, 8, 1), table.days["2027-01-09"])
        assertEquals(HijriDate(1448, 8, 29), table.days["2027-02-06"])
    }

    @Test
    fun theDateEndpointSuppliesTheYearAndAMissingFieldIsAValidFailure() {
        assertEquals(1448, parseKhgtDateYear(dateJson("2026-12-11", 1448)))
        assertNull(parseKhgtDateYear("""{"tanggal":"2026-12-11"}"""))
        assertNull(parseKhgtYear("""{"mode":"khgt","tahun":1448}""", 1L))
    }

    @Test
    fun aFetchedTableMapsTheDayAndRefreshesAfterThirtyDays() = runTest {
        var now = 1_000L
        var calls = 0
        val calendar = KhgtCalendar(
            store = freshStore("ttl"),
            fetch = { url ->
                calls++
                if ("tanggal=" in url) dateJson("2026-12-11", 1448).encodeToByteArray()
                else yearJson.encodeToByteArray()
            },
            now = { now },
            scope = backgroundScope,
        )
        calendar.ensureSuspend(LocalDate(2026, 12, 11))
        assertEquals(HijriDate(1448, 7, 2), calendar.dayFor(LocalDate(2026, 12, 11)))
        assertEquals(2, calls)

        now += 31.days.inWholeMilliseconds
        calendar.ensureSuspend(LocalDate(2026, 12, 11))
        assertEquals(3, calls)
    }

    @Test
    fun aFailedFetchLeavesTheFallbackToTheCaller() = runTest {
        val calendar = KhgtCalendar(
            store = freshStore("offline"),
            fetch = { null },
            now = { 1_000L },
            scope = backgroundScope,
        )
        calendar.ensureSuspend(LocalDate(2026, 12, 11))
        assertNull(calendar.dayFor(LocalDate(2026, 12, 11)))
    }

    @Test
    fun aNewHijriYearRequestsTheNextTable() = runTest {
        val urls = mutableListOf<String>()
        val calendar = KhgtCalendar(
            store = freshStore("year-change"),
            fetch = { url ->
                urls += url
                if ("tanggal=" in url) {
                    val year = if ("2027-" in url) 1449 else 1448
                    dateJson(url.substringAfter("tanggal="), year).encodeToByteArray()
                } else {
                    yearJson.encodeToByteArray()
                }
            },
            now = { 1_000L },
            scope = backgroundScope,
        )
        calendar.ensureSuspend(LocalDate(2026, 12, 11))
        calendar.ensureSuspend(LocalDate(2027, 12, 11))
        assertEquals(true, urls.any { "tahun=1448" in it })
        assertEquals(true, urls.any { "tahun=1449" in it })
    }

    @Test
    fun theMaghribShiftIsAppliedByTheCallerUsingTheNextCivilDate() {
        val table = parseKhgtYear(yearJson, 1L)!!
        val civilAfterMaghrib = LocalDate(2026, 12, 11).plus(1, DateTimeUnit.DAY)
        assertEquals(HijriDate(1448, 7, 3), table.days[civilAfterMaghrib.toString()])
    }
}
