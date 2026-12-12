package world.taqwa.app.update

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import kotlin.random.Random
import kotlin.random.nextULong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun freshStore(name: String) = run {
    val path = "/tmp/taqwa-update-$name-${Random.nextULong()}.preferences_pb".toPath()
    PreferenceDataStoreFactory.createWithPath { path }
}

private fun response(code: Int, url: String? = null) = """
    {"versionCode":$code,"versionName":"1.3.19","minimumVersionCode":43,"wajib":false,
     "catatan":"note","url":${url?.let { "\"$it\"" } ?: "null"}}
""".trimIndent()

class AppUpdateCheckerTest {
    private fun checker(
        name: String,
        fetch: suspend (String) -> ByteArray?,
        now: () -> Long = { 1_000L },
        scope: CoroutineScope,
    ) = AppUpdateChecker(freshStore(name), localVersionCode = 57, fetch = fetch, now = now, scope = scope)

    @Test
    fun aGreaterRemoteVersionIsOffered() = runTest {
        val c = checker("greater", { response(58).encodeToByteArray() }, scope = backgroundScope)
        c.refreshIfStale()
        val state = c.state.first { it.update != null }
        assertEquals(58, state.update?.versionCode)
        assertTrue(state.bannerVisible)
        assertTrue(state.badgeVisible)
    }

    @Test
    fun anOlderOrEqualRemoteVersionIsNeverOffered() = runTest {
        val older = checker("older", { response(51).encodeToByteArray() }, scope = backgroundScope)
        older.refreshIfStale()
        assertNull(older.state.first { it.lastCheckOk }.update)

        val equal = checker("equal", { response(57).encodeToByteArray() }, scope = backgroundScope)
        equal.refreshIfStale()
        assertNull(equal.state.first { it.lastCheckOk }.update)
    }

    @Test
    fun aFailedCheckIsSilentAndHidesTheOffer() = runTest {
        val c = checker("offline", { null }, scope = backgroundScope)
        c.refreshIfStale()
        val state = c.state.first { !it.lastCheckOk }
        assertNull(state.update)
        assertFalse(state.bannerVisible)
    }

    @Test
    fun theCheckRunsAtMostOnceADay() = runTest {
        var now = 1_000L
        var calls = 0
        val c = checker("gate", { calls++; response(58).encodeToByteArray() }, now = { now }, scope = backgroundScope)
        c.refreshIfStale()
        assertEquals(1, calls)
        now += 60L * 60L * 1000L
        c.refreshIfStale()
        assertEquals(1, calls)
        now += 25L * 60L * 60L * 1000L
        c.refreshIfStale()
        assertEquals(2, calls)
    }

    @Test
    fun dismissingHidesTheBannerAndBadgeButKeepsTheOffer() = runTest {
        val c = checker("dismiss", { response(58).encodeToByteArray() }, scope = backgroundScope)
        c.refreshIfStale()
        val shown = c.state.first { it.update != null }
        c.dismiss(shown.update!!.versionCode)
        val dismissed = c.state.first { it.dismissedVersionCode == 58 }
        assertNotNull(dismissed.update)
        assertFalse(dismissed.bannerVisible)
        assertFalse(dismissed.badgeVisible)
    }

    @Test
    fun aMissingUrlFallsBackToThePlayStoreListing() = runTest {
        val c = checker("fallback", { response(58).encodeToByteArray() }, scope = backgroundScope)
        c.refreshIfStale()
        val update = c.state.first { it.update != null }.update!!
        assertTrue(update.url.endsWith("id=com.wahdahapp.id"))
    }
}
