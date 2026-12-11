package world.taqwa.app.hijri

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import world.taqwa.app.recitation.httpGet
import world.taqwa.app.settings.SettingsKeys
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/** The Sharia Board's monthly decision, exactly as the public API spells it. */
@Serializable
data class AwalBulanResponse(
    @SerialName("hari_ini") val today: String? = null,
    @SerialName("bulan_berjalan") val currentMonth: AwalBulanMonth? = null,
    /** Optional: the SK may also decide the next month. Only its start/name are read. */
    @SerialName("bulan_berikutnya") val nextMonth: AwalBulanMonth? = null,
    val peringatan: String? = null,
)

@Serializable
data class AwalBulanMonth(
    val hijri: String? = null,
    @SerialName("hijri_tahun") val hijriYear: Int? = null,
    @SerialName("hijri_bulan") val hijriMonth: Int? = null,
    @SerialName("hijri_bulan_nama") val hijriMonthName: String? = null,
    @SerialName("tanggal_masehi") val gregorianDate: String? = null,
    val hari: String? = null,
    @SerialName("hari_ke") val dayOfMonth: Int? = null,
    val metode: String? = null,
    val dasar: String? = null,
    @SerialName("nomor_sk") val skNumber: String? = null,
    @SerialName("tanggal_sk") val skDate: String? = null,
    @SerialName("panjang_bulan_lalu") val previousMonthLength: Int? = null,
    @SerialName("sumber_panjang") val lengthSource: String? = null,
    @SerialName("pdf_url") val pdfUrl: String? = null,
    val slug: String? = null,
)

/** A parsed response plus the moment it was taken, which is what the settings block prints. */
data class HijriMonthCache(
    val today: LocalDate,
    val hijriDate: HijriDate,
    val monthStart: LocalDate,
    val monthName: String?,
    /** `hari_ke`: the day of the month the SK's data starts from. */
    val dayOfMonth: Int,
    val metode: String?,
    val skNumber: String?,
    val skDate: String?,
    val pdfUrl: String?,
    val warning: String?,
    /** The optional next month's first civil date and identity, when the SK carries it. */
    val nextMonthStart: LocalDate? = null,
    val nextMonthYear: Int? = null,
    val nextMonthNumber: Int? = null,
    val nextMonthName: String? = null,
    val fetchedAtMillis: Long,
) {
    /**
     * The Hijri day at [date], computed from the SK's own first-of-month date rather than from
     * the response's `hari_ke`. The server counts `hari_ke` when it answers, so a cache read the
     * next morning would otherwise be a day stale until the 24-hour refresh.
     *
     * A device clock before [monthStart] shows day 1 with [HijriDay.needsRefresh]; a month past
     * 30 shows day 30 and waits for the next SK instead of inventing day 31.
     */
    fun dayAt(date: LocalDate, afterMaghrib: Boolean = false): HijriDay {
        val raw = (date.toEpochDays() - monthStart.toEpochDays()).toInt() + 1 + if (afterMaghrib) 1 else 0
        val length = nextMonthStart?.let { (it.toEpochDays() - monthStart.toEpochDays()).toInt() }
        val next = if (length != null && raw > length && nextMonthYear != null && nextMonthNumber != null) {
            HijriDate(nextMonthYear, nextMonthNumber, 1)
        } else {
            null
        }
        val day = next?.day ?: raw.coerceIn(1, 30)
        return HijriDay(
            date = next ?: HijriDate(hijriDate.year, hijriDate.month, day),
            rawDay = raw,
            needsRefresh = raw < 1,
            waitingForNextMonth = next == null && (warning != null || raw > 30),
        )
    }

    /** The clamped date alone, for callers that do not draw the refresh or waiting marks. */
    fun hijriDateAt(date: LocalDate, afterMaghrib: Boolean = false): HijriDate =
        dayAt(date, afterMaghrib).date

    val fetchedAt: Instant get() = Instant.fromEpochMilliseconds(fetchedAtMillis)
}

/** One local day's answer: the clamped date and what the screen should say about its edges. */
data class HijriDay(
    val date: HijriDate,
    /** The uncapped difference from the SK's first day; tests and logs can compare it to `hari_ke`. */
    val rawDay: Int,
    val needsRefresh: Boolean,
    val waitingForNextMonth: Boolean,
)

enum class HijriRefreshStatus { IDLE, LOADING, FAILED }

/**
 * The one URL the app uses for the Hijri month. The server's default is UTC, which would put
 * `hari_ke` a day behind for a device past local midnight but before 08:00 UTC, so the request
 * carries the device's IANA zone and nothing else — no date, no location, no identifier.
 */
const val AWAL_BULAN_URL = "https://db.markazsunnah.com/v1/awal-bulan/terkini"

/** The request URL for [zoneId]; an unknown zone is a 400 from the API and therefore a failed attempt. */
internal fun awalBulanUrl(zoneId: String): String = "$AWAL_BULAN_URL?zona=${encodeZoneId(zoneId)}"

private fun encodeZoneId(zoneId: String): String = buildString {
    zoneId.forEach { c ->
        if (c.isLetterOrDigit() || c == '-' || c == '_' || c == '.') {
            append(c)
        } else {
            append('%')
            append("0123456789ABCDEF"[c.code shr 4])
            append("0123456789ABCDEF"[c.code and 0x0F])
        }
    }
}

/**
 * Fetches and caches the Sharia Board's current month. At most one attempt per 24 hours on app
 * start; a manual "Perbarui sekarang" bypasses the gate but still records its own attempt. The
 * request is a bare GET — no parameters, no device data — and a failed attempt leaves the last
 * cache in place. Two attempts at most, ten seconds each, with a short backoff.
 */
class HijriRefresher(
    private val store: DataStore<Preferences>,
    private val fetch: suspend (String) -> ByteArray? = { httpGet(it) },
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val zoneId: () -> String = { TimeZone.currentSystemDefault().id },
) {
    private val inFlight = Mutex()
    private val _status = MutableStateFlow(HijriRefreshStatus.IDLE)
    val status: StateFlow<HijriRefreshStatus> = _status.asStateFlow()

    /** The named cache, parsed from the last successful response; null before any success. */
    val cache = store.data.map { prefs ->
        val json = prefs[SettingsKeys.HIJRI_API_JSON] ?: return@map null
        val fetchedAt = prefs[SettingsKeys.HIJRI_API_FETCHED_AT] ?: return@map null
        hijriCacheFrom(json, fetchedAt)
    }

    /** One background attempt if the last one was over a day ago. */
    suspend fun refreshIfStale() {
        inFlight.withLock {
            val last = store.data.first()[SettingsKeys.HIJRI_API_ATTEMPTED_AT] ?: 0L
            val at = now()
            // A zero timestamp means "never tried"; on a device whose clock is at the epoch the
            // subtraction would otherwise look like a fresh attempt forever.
            if (last != 0L && at - last in 0 until INTERVAL_MILLIS) return
            attempt(at)
        }
    }

    /** "Perbarui sekarang": bypasses the day gate, records the attempt, and reports its state. */
    suspend fun forceRefresh() {
        inFlight.withLock {
            _status.value = HijriRefreshStatus.LOADING
            val at = now()
            store.edit { it[SettingsKeys.HIJRI_API_ATTEMPTED_AT] = at }
            val ok = fetchAndStore(recordAttempt = false)
            _status.value = if (ok) HijriRefreshStatus.IDLE else HijriRefreshStatus.FAILED
        }
    }

    private suspend fun attempt(at: Long) {
        store.edit { it[SettingsKeys.HIJRI_API_ATTEMPTED_AT] = at }
        fetchAndStore(recordAttempt = false)
    }

    private suspend fun fetchAndStore(recordAttempt: Boolean): Boolean {
        repeat(ATTEMPTS) { attemptIndex ->
            val bytes = try {
                withTimeoutOrNull(TIMEOUT_MILLIS) { fetch(awalBulanUrl(zoneId())) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                null
            }
            if (bytes != null) {
                val json = bytes.decodeToString()
                if (runCatching { parse(json) }.getOrNull() != null) {
                    val at = now()
                    store.edit {
                        it[SettingsKeys.HIJRI_API_JSON] = json
                        it[SettingsKeys.HIJRI_API_FETCHED_AT] = at
                    }
                    return true
                }
            }
            if (attemptIndex < ATTEMPTS - 1) delay(BACKOFF_MILLIS)
        }
        return false
    }

    private companion object {
        const val ATTEMPTS = 2
        const val TIMEOUT_MILLIS = 10_000L
        const val BACKOFF_MILLIS = 750L
        val INTERVAL_MILLIS = 24.hours.inWholeMilliseconds
    }
}

private val awalBulanJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

internal fun parseAwalBulan(bytes: ByteArray): AwalBulanResponse? =
    runCatching { awalBulanJson.decodeFromString<AwalBulanResponse>(bytes.decodeToString()) }.getOrNull()

internal fun parseAwalBulan(json: String): AwalBulanResponse? =
    runCatching { awalBulanJson.decodeFromString<AwalBulanResponse>(json) }.getOrNull()

private fun parse(json: String): AwalBulanResponse? = parseAwalBulan(json)

/** The stored JSON as the screen reads it; null when the body no longer parses. */
internal fun hijriCacheFrom(json: String, fetchedAt: Long): HijriMonthCache? =
    runCatching { parse(json)?.toCache(fetchedAt) }.getOrNull()

private fun AwalBulanResponse.toCache(fetchedAt: Long): HijriMonthCache? {
    val month = currentMonth ?: return null
    val year = month.hijriYear ?: return null
    val monthNumber = month.hijriMonth ?: return null
    val day = month.dayOfMonth ?: return null
    val today = today?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    val start = month.gregorianDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today
    return HijriMonthCache(
        today = today,
        hijriDate = HijriDate(year, monthNumber, day),
        monthStart = start,
        monthName = month.hijriMonthName,
        dayOfMonth = day,
        metode = month.metode,
        skNumber = month.skNumber,
        skDate = month.skDate,
        pdfUrl = month.pdfUrl,
        warning = peringatan,
        nextMonthStart = nextMonth?.gregorianDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        nextMonthYear = nextMonth?.hijriYear,
        nextMonthNumber = nextMonth?.hijriMonth,
        nextMonthName = nextMonth?.hijriMonthName,
        fetchedAtMillis = fetchedAt,
    )
}
