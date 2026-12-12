package world.taqwa.app.hijri

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import okio.Path.Companion.toPath
import world.taqwa.app.settings.SettingsKeys
import kotlin.random.Random
import kotlin.random.nextULong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun freshStore(name: String) = run {
    val path = "/tmp/taqwa-hijri-$name-${Random.nextULong()}.preferences_pb".toPath()
    PreferenceDataStoreFactory.createWithPath { path }
}

private fun response(metode: String?, hariKe: Int = 2, peringatan: String? = null) = """
    {"hari_ini":"2026-12-11",
     "bulan_berjalan":{"hijri":"1448-07","hijri_tahun":1448,"hijri_bulan":7,
       "hijri_bulan_nama":"Rajab","tanggal_masehi":"2026-12-10","hari":"Kamis",
       "hari_ke":$hariKe,"metode":${metode?.let { "\"$it\"" } ?: "null"},
       "dasar":"surat menyebut rukyatulhilal","nomor_sk":"D.127/QR/DSY-WI/07/1448",
       "tanggal_sk":"10 Dec 2026","panjang_bulan_lalu":29,"sumber_panjang":"hitung",
       "pdf_url":"https://dewansyariah.com/uploads/x.pdf","slug":"penetapan-awal-rajab-1448-h"},
     "peringatan":${peringatan?.let { "\"$it\"" } ?: "null"}}
""".trimIndent()

class AwalBulanTest {
    @Test
    fun parsingKeepsTheMethodOrSaysTheSkDoesNotNameOne() {
        assertEquals("rukyat", parseAwalBulan(response("rukyat"))?.currentMonth?.metode)
        assertEquals("hisab", parseAwalBulan(response("hisab"))?.currentMonth?.metode)
        assertNull(parseAwalBulan(response(null))?.currentMonth?.metode)
    }

    @Test
    fun theCacheCarriesEveryStoredFieldAndDerivesTheDayFromTheApisToday() {
        val cache = assertNotNull(hijriCacheFrom(response("rukyat"), fetchedAt = 1_000L))
        assertEquals(1448, cache.hijriDate.year)
        assertEquals(7, cache.hijriDate.month)
        assertEquals(2, cache.hijriDate.day)
        assertEquals(2, cache.dayOfMonth)
        assertEquals("D.127/QR/DSY-WI/07/1448", cache.skNumber)
        assertEquals("10 Dec 2026", cache.skDate)
        assertEquals("rukyat", cache.metode)
        assertEquals("https://dewansyariah.com/uploads/x.pdf", cache.pdfUrl)
        assertEquals(1_000L, cache.fetchedAtMillis)
        assertEquals(2, cache.dayAt(LocalDate(2026, 12, 11)).date.day)
    }

    @Test
    fun theDisplayedDayFollowsTheLocalDateNotTheResponsesHariKe() {
        // The API answered on 11 December with hari_ke=31, but the SK's own first day is the
        // 10th: the cache must say 2, and the stale server number must never reach the screen.
        val cache = assertNotNull(hijriCacheFrom(response("rukyat", hariKe = 31), 1L))
        assertEquals(LocalDate(2026, 12, 10), cache.monthStart)
        val onTheEleventh = cache.dayAt(LocalDate(2026, 12, 11))
        assertEquals(2, onTheEleventh.date.day)
        assertEquals(2, onTheEleventh.rawDay)
        assertFalse(onTheEleventh.waitingForNextMonth)
    }

    @Test
    fun advancingTheDeviceClockOneDayAdvancesTheDateWithoutANetworkCall() {
        val cache = assertNotNull(hijriCacheFrom(response("rukyat"), 1L))
        assertEquals(1, cache.dayAt(LocalDate(2026, 12, 10)).date.day)
        assertEquals(2, cache.dayAt(LocalDate(2026, 12, 11)).date.day)
        assertEquals(3, cache.dayAt(LocalDate(2026, 12, 12)).date.day)
    }

    @Test
    fun pastDayThirtyTheDateClampsToThirtyAndWaitsForTheNextSk() {
        val cache = assertNotNull(hijriCacheFrom(response("rukyat"), 1L))
        val day = cache.dayAt(LocalDate(2027, 1, 9)) // 31 days after 10 December
        assertEquals(31, day.rawDay)
        assertEquals(30, day.date.day)
        assertTrue(day.waitingForNextMonth)
    }

    @Test
    fun aClockBehindTheCacheShowsDayOneAndAsksForARefresh() {
        val cache = assertNotNull(hijriCacheFrom(response("rukyat"), 1L))
        val day = cache.dayAt(LocalDate(2026, 12, 9))
        assertEquals(0, day.rawDay)
        assertEquals(1, day.date.day)
        assertTrue(day.needsRefresh)
        assertFalse(day.waitingForNextMonth)
    }

    @Test
    fun aWarningWaitsEvenWhenTheComputedDayIsInRange() {
        val cache = assertNotNull(hijriCacheFrom(response("rukyat", peringatan = "menunggu"), 1L))
        assertTrue(cache.dayAt(LocalDate(2026, 12, 11)).waitingForNextMonth)
    }

    @Test
    fun maghribAdvancesTheDayByOneAcrossTheExampleTable() {
        val cache = assertNotNull(hijriCacheFrom(response("rukyat"), 1L))
        // SK 1 Rajab = Thursday 10 December 2026; Maghrib is at 18:10 in the example.
        fun day(date: LocalDate, afterMaghrib: Boolean) = cache.dayAt(date, afterMaghrib).date.day
        assertEquals(1, day(LocalDate(2026, 12, 9), afterMaghrib = true))  // Wed 23:00
        assertEquals(1, day(LocalDate(2026, 12, 10), afterMaghrib = false)) // Thu 17:00
        assertEquals(2, day(LocalDate(2026, 12, 10), afterMaghrib = true))  // Thu 18:10, at Maghrib
        assertEquals(2, day(LocalDate(2026, 12, 11), afterMaghrib = false)) // Fri 12:00
        assertEquals(3, day(LocalDate(2026, 12, 11), afterMaghrib = true))  // Fri 22:00
        assertEquals(3, day(LocalDate(2026, 12, 12), afterMaghrib = false)) // Sat 12:00
        assertEquals(4, day(LocalDate(2026, 12, 12), afterMaghrib = true))  // Sat 19:00
    }

    @Test
    fun bothModesTurnAtMaghrib() {
        val cache = assertNotNull(hijriCacheFrom(response("rukyat"), 1L))
        fun rukyat(date: LocalDate, afterMaghrib: Boolean) = cache.dayAt(date, afterMaghrib).date.day
        fun hisab(date: LocalDate, afterMaghrib: Boolean) =
            TabularHijriCalendar.fromGregorian(date, afterMaghrib).day

        // 11 December before Maghrib: Rukyat 2 Rajab; the Kuwaiti tabular calendar is one day
        // behind the SK and says 1 Rajab. The brief's "Hisab 2" assumes a different calendar;
        // this project's Hisab source is the tabular Kuwaiti one and is not changed here.
        assertEquals(2, rukyat(LocalDate(2026, 12, 11), afterMaghrib = false))
        assertEquals(1, hisab(LocalDate(2026, 12, 11), afterMaghrib = false))
        assertEquals(3, rukyat(LocalDate(2026, 12, 11), afterMaghrib = true))
        assertEquals(2, hisab(LocalDate(2026, 12, 11), afterMaghrib = true))

        assertEquals(1, rukyat(LocalDate(2026, 12, 10), afterMaghrib = false))
        assertEquals(29, hisab(LocalDate(2026, 12, 10), afterMaghrib = false))
        assertEquals(2, rukyat(LocalDate(2026, 12, 10), afterMaghrib = true))
        assertEquals(1, hisab(LocalDate(2026, 12, 10), afterMaghrib = true))
    }

    @Test
    fun hisabAtMaghribIsTheTabularDateOfTheNextCivilDay() {
        var date = LocalDate(2026, 1, 1)
        repeat(400) {
            val before = TabularHijriCalendar.fromGregorian(date)
            val after = TabularHijriCalendar.fromGregorian(date, afterMaghrib = true)
            assertEquals(TabularHijriCalendar.fromGregorian(date.plus(1, DateTimeUnit.DAY)), after)
            if (before.day == 30) {
                assertEquals(1, after.day)
                assertEquals(before.month % 12 + 1, after.month)
                return
            }
            date = date.plus(1, DateTimeUnit.DAY)
        }
        error("No 30-day tabular month found in the window")
    }

    @Test
    fun noMaghribMeansNoShiftForHisabToo() {
        val date = LocalDate(2026, 12, 11)
        assertEquals(
            TabularHijriCalendar.fromGregorian(date),
            TabularHijriCalendar.fromGregorian(date, afterMaghrib = false),
        )
    }

    @Test
    fun noMaghribMeansNoShift() {
        val cache = assertNotNull(hijriCacheFrom(response("rukyat"), 1L))
        val day = cache.dayAt(LocalDate(2026, 12, 10), afterMaghrib = false)
        assertEquals(1, day.date.day)
        assertEquals(1, day.rawDay)
    }

    @Test
    fun theLastEveningWithoutANextMonthShowsThirtyAndWaits() {
        val cache = assertNotNull(hijriCacheFrom(response("rukyat"), 1L))
        val day = cache.dayAt(LocalDate(2027, 1, 8), afterMaghrib = true) // raw 31
        assertEquals(31, day.rawDay)
        assertEquals(30, day.date.day)
        assertTrue(day.waitingForNextMonth)
    }

    @Test
    fun aProvidedNextMonthRollsOverToItsFirstDay() {
        val json = """
            {"hari_ini":"2026-12-11",
             "bulan_berjalan":{"hijri_tahun":1448,"hijri_bulan":7,"hijri_bulan_nama":"Rajab",
               "tanggal_masehi":"2026-12-10","hari_ke":2,"metode":"rukyat",
               "nomor_sk":"D.127/QR/DSY-WI/07/1448","tanggal_sk":"10 Dec 2026"},
             "bulan_berikutnya":{"hijri_tahun":1448,"hijri_bulan":8,"hijri_bulan_nama":"Sya'ban",
               "tanggal_masehi":"2027-01-09"},
             "peringatan":null}
        """.trimIndent()
        val cache = assertNotNull(hijriCacheFrom(json, 1L))
        val day = cache.dayAt(LocalDate(2027, 1, 8), afterMaghrib = true)
        assertEquals(1, day.date.day)
        assertEquals(8, day.date.month)
        assertEquals(31, day.rawDay)
        assertFalse(day.waitingForNextMonth)
    }

    @Test
    fun theRequestCarriesTheDeviceZoneAndNoDateOrIdentity() = runTest {
        val store = freshStore("zone")
        var requested: String? = null
        val refresher = HijriRefresher(
            store = store,
            fetch = { requested = it; response("rukyat").encodeToByteArray() },
            now = { 1_000L },
            zoneId = { "Asia/Makassar" },
        )
        refresher.forceRefresh()
        assertEquals(
            "https://db.markazsunnah.com/v1/awal-bulan/terkini?zona=Asia%2FMakassar",
            requested,
        )
        assertFalse(requested!!.contains("hari_ini"))
        assertNotNull(refresher.cache.first())
    }

    @Test
    fun unknownFieldsAndAMissingNextMonthDoNotBreakParsing() {
        val json = """
            {"hari_ini":"2026-12-11","bulan_berikutnya":null,"tambahan":{"x":1},
             "bulan_berjalan":{"hijri":"1448-07","hijri_tahun":1448,"hijri_bulan":7,
               "hijri_bulan_nama":"Rajab","tanggal_masehi":"2026-12-10","hari_ke":2,
               "metode":null,"nomor_sk":"D.127/QR/DSY-WI/07/1448",
               "tanggal_sk":"10 Dec 2026","pdf_url":null,"field_baru":"nilai"},
             "peringatan":null}
        """.trimIndent()
        val cache = assertNotNull(hijriCacheFrom(json, 1L))
        assertNull(cache.metode)
        assertNull(cache.pdfUrl)
        assertEquals(2, cache.dayOfMonth)
    }

    @Test
    fun oneAttemptADayAndAFailureStillRecordsItsAttempt() = runTest {
        val store = freshStore("gate")
        var now = 1_000L
        var calls = 0
        val refresher = HijriRefresher(
            store = store,
            fetch = { calls++; null },
            now = { now },
        )
        refresher.refreshIfStale()
        // One refresh, at most two requests: the backoff retry is inside the same attempt.
        assertEquals(2, calls)
        now = 1_000L + 60L * 60L * 1000L
        refresher.refreshIfStale()
        assertEquals(2, calls, "an hour later is not a new day")
        now = 1_000L + 25L * 60L * 60L * 1000L
        refresher.refreshIfStale()
        assertEquals(4, calls, "the failed attempt expires after a day")
    }

    @Test
    fun offlineKeepsTheLastCache() = runTest {
        val store = freshStore("offline")
        var online = true
        val refresher = HijriRefresher(
            store = store,
            fetch = { if (online) response("rukyat").encodeToByteArray() else null },
            now = { 1_000L },
        )
        refresher.forceRefresh()
        val cached = assertNotNull(refresher.cache.first())
        assertEquals("rukyat", cached.metode)

        online = false
        val offline = HijriRefresher(store = store, fetch = { null }, now = { 2_000L })
        offline.forceRefresh()
        assertEquals(cached.hijriDate, assertNotNull(offline.cache.first()).hijriDate)
    }

    @Test
    fun anInvalidBodyNeverReplacesTheCache() = runTest {
        val store = freshStore("invalid")
        var good = true
        val refresher = HijriRefresher(
            store = store,
            fetch = { if (good) response("hisab").encodeToByteArray() else "not json".encodeToByteArray() },
            now = { 1_000L },
        )
        refresher.forceRefresh()
        assertEquals("hisab", assertNotNull(refresher.cache.first()).metode)
        good = false
        refresher.forceRefresh()
        assertEquals("hisab", assertNotNull(refresher.cache.first()).metode)
    }

    @Test
    fun forceRefreshBypassesTheDayGateAndRecordsTheAttempt() = runTest {
        val store = freshStore("force")
        var now = 1_000L
        var calls = 0
        val refresher = HijriRefresher(
            store = store,
            fetch = { calls++; response("rukyat").encodeToByteArray() },
            now = { now },
        )
        refresher.refreshIfStale()
        assertEquals(1, calls)
        now = 2_000L
        refresher.refreshIfStale()
        assertEquals(1, calls)
        refresher.forceRefresh()
        assertEquals(2, calls)
        assertEquals(2_000L, store.data.first()[SettingsKeys.HIJRI_API_ATTEMPTED_AT])
    }

    @Test
    fun aResponseWithoutTheFieldsTheScreenNeedsIsNotCached() = runTest {
        val store = freshStore("partial")
        val refresher = HijriRefresher(
            store = store,
            fetch = { """{"hari_ini":"2026-12-11","bulan_berjalan":null}""".encodeToByteArray() },
            now = { 1_000L },
        )
        refresher.forceRefresh()
        assertNull(refresher.cache.first())
    }
}
