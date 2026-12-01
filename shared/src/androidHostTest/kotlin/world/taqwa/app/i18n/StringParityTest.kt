package world.taqwa.app.i18n

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every locale carries every key. Compose resources falls back to English for a missing key, so
 * a gap is invisible in the app until a reader in that language meets an English line; this test
 * makes the gap fail here instead. Run from the `shared` module, where Gradle sets the test's
 * working directory.
 */
class StringParityTest {
    private val root = File("src/commonMain/composeResources")
    private val english by lazy { keys(root.resolve("values/strings.xml")) }
    private val locales = listOf("ar", "bn", "fr", "id", "in", "tr", "ur")

    @Test
    fun everyLocaleHasTheSameKeysAsEnglish() {
        assertTrue(root.isDirectory, "Expected to run from the shared module: ${root.absolutePath}")
        for (locale in locales) {
            val file = root.resolve("values-$locale/strings.xml")
            assertTrue(file.isFile, "Missing $file")
            val keys = keys(file)
            assertEquals(emptySet(), english - keys, "$locale is missing keys: ${english - keys}")
            assertEquals(emptySet(), keys - english, "$locale has keys English does not: ${keys - english}")
        }
    }

    @Test
    fun noLocaleDefinesTheSameKeyTwice() {
        for (locale in listOf("") + locales.map { "-$it" }) {
            val file = root.resolve("values$locale/strings.xml")
            val all = Regex("""<string\s+name="([^"]+)"""").findAll(file.readText()).map { it.groupValues[1] }.toList()
            val duplicates = all.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
            assertEquals(emptySet(), duplicates, "${file.name} defines these twice: $duplicates")
        }
    }

    private fun keys(file: File): Set<String> =
        Regex("""<string\s+name="([^"]+)"""").findAll(file.readText()).map { it.groupValues[1] }.toSet()
}
