package world.taqwa.app.hijri

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import world.taqwa.app.recitation.httpGet
import world.taqwa.app.settings.SettingsKeys
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/**
 * Hisab's official KHGT calendar, read from the app's own `/v1/hijri/khgt` endpoint.
 *
 * The endpoint is asked for today's Hijri year once, then for that year's month table (and the
 * next year if the civil date or tomorrow falls outside it). Dates are then computed locally from
 * `tanggal_mulai` + `jumlah_hari`; no request is made per displayed date. The table is cached in
 * DataStore for 30 days, and a failure is silent so the caller can fall back to the arithmetic
 * calendar.
 */
class KhgtCalendar(
    private val store: DataStore<Preferences>,
    private val fetch: suspend (String) -> ByteArray? = { httpGet(it) },
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val _days = MutableStateFlow<Map<LocalDate, HijriDate>>(emptyMap())
    val days: StateFlow<Map<LocalDate, HijriDate>> = _days.asStateFlow()

    private val mutex = Mutex()
    private val years = mutableMapOf<Int, KhgtYear>()
    private var loaded = false
    private var lastDateAttempt = 0L
    private val lastYearAttempt = mutableMapOf<Int, Long>()
    private val inFlight = mutableSetOf<Int>()

    init {
        scope.launch { mutex.withLock { load() } }
    }

    fun dayFor(date: LocalDate): HijriDate? = _days.value[date]

    fun ensure(date: LocalDate) {
        scope.launch { ensureSuspend(date) }
    }

    internal suspend fun ensureSuspend(date: LocalDate) {
        mutex.withLock {
            load()
            val cachedYear = yearFor(date)
            if (cachedYear != null && !stale(cachedYear) && yearFor(date.plus(1, DateTimeUnit.DAY)) != null) {
                return
            }
            val year = cachedYear?.year ?: fetchDateYear(date) ?: return
            if (cachedYear == null || stale(cachedYear) || yearFor(date) == null) fetchYear(year)
            if (yearFor(date.plus(1, DateTimeUnit.DAY)) == null) fetchYear(year + 1)
        }
    }

    private fun yearFor(date: LocalDate): KhgtYear? =
        years.values.firstOrNull { it.days.containsKey(date.toString()) }

    private fun stale(year: KhgtYear): Boolean =
        now() - year.fetchedAtMillis > CACHE_TTL.inWholeMilliseconds

    private suspend fun fetchDateYear(date: LocalDate): Int? {
        if (lastDateAttempt != 0L && now() - lastDateAttempt < RETRY_GATE.inWholeMilliseconds) return null
        lastDateAttempt = now()
        val bytes = fetchWithRetry(dateUrl(date)) ?: return null
        val year = parseKhgtDateYear(bytes.decodeToString())
        // A successful date lookup must not gate a later, different date; only failures wait.
        if (year != null) lastDateAttempt = 0L
        return year
    }

    private suspend fun fetchYear(year: Int) {
        if (!inFlight.add(year)) return
        try {
            val last = lastYearAttempt[year]
            if (last != null && now() - last < RETRY_GATE.inWholeMilliseconds) return
            lastYearAttempt[year] = now()
            val bytes = fetchWithRetry(yearUrl(year)) ?: return
            val table = parseKhgtYear(bytes.decodeToString(), now()) ?: return
            years[year] = table
            rebuild()
            persist()
        } finally {
            inFlight.remove(year)
        }
    }

    private suspend fun fetchWithRetry(url: String): ByteArray? {
        repeat(ATTEMPTS) {
            val bytes = withTimeoutOrNull(TIMEOUT_MILLIS) {
                runCatching { fetch(url) }.getOrNull()
            }
            if (bytes != null) return bytes
        }
        return null
    }

    private fun rebuild() {
        _days.value = buildMap {
            years.values.forEach { year ->
                year.days.forEach { (date, day) ->
                    runCatching { LocalDate.parse(date) }.getOrNull()?.let { put(it, day) }
                }
            }
        }
    }

    private suspend fun load() {
        if (loaded) return
        loaded = true
        val json = runCatching { store.data.first()[SettingsKeys.KHGT_CACHE_JSON] }.getOrNull() ?: return
        val file = runCatching { khgtJson.decodeFromString<KhgtCacheFile>(json) }.getOrNull() ?: return
        file.years.forEach { (key, value) -> key.toIntOrNull()?.let { years[it] = value } }
        rebuild()
    }

    private suspend fun persist() {
        val file = KhgtCacheFile(years.mapKeys { it.key.toString() })
        runCatching { store.edit { it[SettingsKeys.KHGT_CACHE_JSON] = khgtJson.encodeToString(file) } }
    }

    private fun dateUrl(date: LocalDate) =
        "https://db.markazsunnah.com/v1/hijri/khgt?tanggal=$date"

    private fun yearUrl(year: Int) =
        "https://db.markazsunnah.com/v1/hijri/khgt?tahun=$year"

    private companion object {
        const val ATTEMPTS = 2
        const val TIMEOUT_MILLIS = 10_000L
        val CACHE_TTL = 30.days
        val RETRY_GATE = 1.hours
    }
}

@Serializable
internal data class KhgtCacheFile(val years: Map<String, KhgtYear> = emptyMap())

@Serializable
internal data class KhgtYear(
    val year: Int,
    val fetchedAtMillis: Long,
    val days: Map<String, HijriDate> = emptyMap(),
)

@Serializable
private data class KhgtDateResponse(
    val tanggal: String? = null,
    val hijri: KhgtHijri? = null,
)

@Serializable
private data class KhgtHijri(
    val year: Int? = null,
    val month: Int? = null,
    @SerialName("nama_bulan") val monthName: String? = null,
    val hari: Int? = null,
)

@Serializable
private data class KhgtYearResponse(
    val mode: String? = null,
    val tahun: Int? = null,
    val bulan: List<KhgtMonth>? = null,
)

@Serializable
private data class KhgtMonth(
    val bulan: Int? = null,
    @SerialName("nama_bulan") val monthName: String? = null,
    @SerialName("jumlah_hari") val days: Int? = null,
    @SerialName("tanggal_mulai") val start: String? = null,
    val status: String? = null,
)

private val khgtJson = Json { ignoreUnknownKeys = true; isLenient = true }

internal fun parseKhgtDateYear(json: String): Int? =
    runCatching { khgtJson.decodeFromString<KhgtDateResponse>(json) }.getOrNull()?.hijri?.year

internal fun parseKhgtYear(json: String, fetchedAtMillis: Long): KhgtYear? {
    val response = runCatching { khgtJson.decodeFromString<KhgtYearResponse>(json) }.getOrNull() ?: return null
    val year = response.tahun ?: return null
    val months = response.bulan ?: return null
    val days = buildMap {
        months.forEach { month ->
            val number = month.bulan ?: return@forEach
            val length = month.days ?: return@forEach
            val start = month.start?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return@forEach
            if (number !in 1..12 || length !in 1..30) return@forEach
            for (index in 0 until length) {
                val date = start.plus(index, DateTimeUnit.DAY)
                put(date.toString(), HijriDate(year, number, index + 1))
            }
        }
    }
    return if (days.isEmpty()) null else KhgtYear(year, fetchedAtMillis, days)
}
