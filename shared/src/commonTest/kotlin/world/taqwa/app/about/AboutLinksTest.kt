package world.taqwa.app.about

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The links, one place; a typo here is a dead row on the About screen or the Settings root on both
 * platforms. A store link that names the wrong id opens someone else's listing, or none.
 */
class AboutLinksTest {

    private val all = listOf(AboutLinks.PRIVACY_POLICY, AboutLinks.SOURCE, AboutLinks.LICENCE)

    @Test
    fun everyLinkIsHttpsToTheTaqwaOwner() {
        for (link in all) assertTrue(link.startsWith("https://github.com/MohamedAbulgasem/"), link)
    }

    @Test
    fun theWebsiteIsTheOfficialWahdahAppSite() {
        assertEquals("https://salat.markazsunnah.com/", AboutLinks.website("en"))
        assertEquals("https://salat.markazsunnah.com/", AboutLinks.website("ar"))
    }

    @Test
    fun thePolicyLinkPointsAtThePolicyFile() {
        assertTrue(AboutLinks.PRIVACY_POLICY.endsWith("/PRIVACY.md"))
    }

    @Test
    fun theLicenceLinkPointsAtTheLicenceFile() {
        assertTrue(AboutLinks.LICENCE.endsWith("/LICENSE"))
    }

    @Test
    fun everyLanguageUsesTheSameOfficialSite() {
        assertEquals("https://salat.markazsunnah.com/", AboutLinks.website("fr"))
        assertEquals("https://salat.markazsunnah.com/", AboutLinks.website("ur"))
        assertEquals("https://salat.markazsunnah.com/", AboutLinks.website("en"))
    }


    @Test
    fun thePolicyOpensOnTheOfficialSite() {
        assertEquals("https://salat.markazsunnah.com/privacy/", AboutLinks.privacyPolicy("en"))
        assertEquals("https://salat.markazsunnah.com/privacy/", AboutLinks.privacyPolicy("ur"))
        assertEquals("https://salat.markazsunnah.com/privacy/", AboutLinks.privacyPolicy("tr"))
    }

    @Test
    fun rateOnIosOpensTheAppStoreListingAtItsReviewPage() {
        assertEquals(
            listOf("https://apps.apple.com/app/id6814975544?action=write-review"),
            AboutLinks.rateLinks(isIos = true),
        )
    }

    @Test
    fun rateOnAndroidTriesThePlayStoreAppBeforeTheWebListing() {
        assertEquals(
            listOf(
                "market://details?id=com.wahdahapp.id",
                "https://play.google.com/store/apps/details?id=com.wahdahapp.id",
            ),
            AboutLinks.rateLinks(isIos = false),
        )
    }

    @Test
    fun theRateRowNamesEachPlatformsOwnStore() {
        assertEquals("App Store", AboutLinks.storeName(isIos = true))
        assertEquals("Google Play", AboutLinks.storeName(isIos = false))
    }

    @Test
    fun aSharedLineEndsAtThePlayStoreListingAndNeverTheSite() {
        val line = "WahdahApp: prayer times, the Quran and the Qibla."
        val message = AboutLinks.shareMessage(line, "id")
        assertTrue(message.endsWith("\nhttps://play.google.com/store/apps/details?id=com.wahdahapp.id"))
        assertTrue("salat.markazsunnah.com" !in message)
        assertEquals(2, message.lines().size)
        assertEquals(line, message.lines().first())
    }

    @Test
    fun anIosShareEndsAtTheAppStoreListingWithoutTheReviewAction() {
        val message = AboutLinks.shareMessage("x", "id", isIos = true)
        assertTrue(message.endsWith("\nhttps://apps.apple.com/app/id6814975544"))
        assertTrue("action=write-review" !in message)
    }
}
