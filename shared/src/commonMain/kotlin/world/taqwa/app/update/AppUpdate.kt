package world.taqwa.app.update

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import world.taqwa.app.about.AboutLinks
import world.taqwa.app.recitation.httpGet
import world.taqwa.app.settings.SettingsKeys
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

/** The latest release the app knows about, already filtered to one newer than this build. */
data class AppUpdate(
    val versionCode: Int,
    val versionName: String,
    val mandatory: Boolean,
    val notes: String?,
    val url: String,
)

/** Everything the two surfaces read: the offer, what was dismissed, and whether the last check worked. */
data class AppUpdateState(
    val update: AppUpdate? = null,
    val dismissedVersionCode: Int = 0,
    val acknowledgedVersionCode: Int = 0,
    val lastCheckOk: Boolean = true,
) {
    /** The home banner is offered once per version and only while a check is healthy. */
    val bannerVisible: Boolean
        get() = lastCheckOk && update != null && update.versionCode > dismissedVersionCode

    /** The Settings tab's dot waits until the reader has opened Settings or closed the banner. */
    val badgeVisible: Boolean
        get() = lastCheckOk && update != null && update.versionCode > acknowledgedVersionCode
}

/**
 * Checks the public app-version endpoint at most once a day. Only a strictly greater remote
 * versionCode is offered, so an internal rollback cannot advertise a "new" older build. Failures
 * are silent: the last answer stays, and the banner is hidden until a check succeeds again.
 */
class AppUpdateChecker(
    private val store: DataStore<Preferences>,
    private val localVersionCode: Int,
    private val fetch: suspend (String) -> ByteArray? = { httpGet(it) },
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    val state: StateFlow<AppUpdateState> = store.data.map { prefs ->
        val response = prefs[SettingsKeys.UPDATE_JSON]
            ?.let { runCatching { updateJson.decodeFromString<AppUpdateResponse>(it) }.getOrNull() }
        val update = response?.versionCode
            ?.takeIf { it > localVersionCode }
            ?.let { code ->
                AppUpdate(
                    versionCode = code,
                    versionName = response.versionName ?: code.toString(),
                    mandatory = response.wajib,
                    notes = response.catatan,
                    url = response.url?.takeIf(String::isNotBlank)
                        ?: "https://play.google.com/store/apps/details?id=${AboutLinks.PLAY_PACKAGE}",
                )
            }
        AppUpdateState(
            update = update,
            dismissedVersionCode = prefs[SettingsKeys.UPDATE_DISMISSED_VERSION] ?: 0,
            acknowledgedVersionCode = prefs[SettingsKeys.UPDATE_ACKNOWLEDGED_VERSION] ?: 0,
            lastCheckOk = prefs[SettingsKeys.UPDATE_LAST_OK] ?: true,
        )
    }.stateIn(scope, SharingStarted.Eagerly, AppUpdateState())

    /** One background check if the last attempt was over a day ago. */
    suspend fun refreshIfStale() {
        val prefs = store.data.first()
        val last = prefs[SettingsKeys.UPDATE_CHECKED_AT] ?: 0L
        val at = now()
        if (last != 0L && at - last in 0 until INTERVAL_MILLIS) return
        store.edit { it[SettingsKeys.UPDATE_CHECKED_AT] = at }
        repeat(ATTEMPTS) { attempt ->
            val bytes = withTimeoutOrNull(TIMEOUT_MILLIS) {
                runCatching { fetch(UPDATE_URL) }.getOrNull()
            }
            val parsed = bytes?.decodeToString()?.let { runCatching { updateJson.decodeFromString<AppUpdateResponse>(it) }.getOrNull() }
            if (parsed?.versionCode != null) {
                store.edit {
                    it[SettingsKeys.UPDATE_JSON] = updateJson.encodeToString(parsed)
                    it[SettingsKeys.UPDATE_LAST_OK] = true
                }
                return
            }
            if (attempt < ATTEMPTS - 1) delay(BACKOFF_MILLIS)
        }
        store.edit { it[SettingsKeys.UPDATE_LAST_OK] = false }
    }

    suspend fun dismiss(versionCode: Int) {
        store.edit {
            it[SettingsKeys.UPDATE_DISMISSED_VERSION] = versionCode
            it[SettingsKeys.UPDATE_ACKNOWLEDGED_VERSION] = versionCode
        }
    }

    suspend fun acknowledge(versionCode: Int) {
        store.edit { it[SettingsKeys.UPDATE_ACKNOWLEDGED_VERSION] = versionCode }
    }

    private companion object {
        const val UPDATE_URL = "https://db.markazsunnah.com/v1/app/terbaru"
        const val ATTEMPTS = 2
        const val TIMEOUT_MILLIS = 10_000L
        const val BACKOFF_MILLIS = 750L
        val INTERVAL_MILLIS = 24.hours.inWholeMilliseconds
    }
}

@Serializable
private data class AppUpdateResponse(
    val versionCode: Int? = null,
    val versionName: String? = null,
    val minimumVersionCode: Int? = null,
    val wajib: Boolean = false,
    val catatan: String? = null,
    val url: String? = null,
)

private val updateJson = Json { ignoreUnknownKeys = true; isLenient = true }
