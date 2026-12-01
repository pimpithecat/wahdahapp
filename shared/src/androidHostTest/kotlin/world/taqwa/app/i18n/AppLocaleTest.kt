package world.taqwa.app.i18n

import kotlin.test.Test
import kotlin.test.assertEquals

class AppLocaleTest {
    @Test
    fun freshInstallsFallBackToIndonesian() {
        assertEquals("id", AppLocale.DEFAULT_LANGUAGE_TAG)
        assertEquals("id", AppLocale.defaultLocale.language)
    }
}
