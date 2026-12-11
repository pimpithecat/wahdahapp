package world.taqwa.app.i18n

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Corners come from [world.taqwa.app.design.WahdahRadius], never from a new literal: the old
 * scatter of 18/14/12/16/19 dp made a one-row card rounder than a three-row one for the same
 * component. A deliberate exception is listed here with the reason, so a future literal in the
 * same file still fails unless it is added on purpose.
 */
class RadiusTokenTest {
    private val base = File("src/commonMain/kotlin/world/taqwa/app")
    private val roots = listOf("design", "feature")

    private val exceptions = mapOf(
        // Progress bars and drag handles: a 2 dp pill is a line, not a surface corner.
        "design/components/TaqwaBottomSheet.kt" to setOf("2"),
        "feature/quran/MushafAyahSheet.kt" to setOf("2"),
        "feature/adhkar/AdhkarScreen.kt" to setOf("2"),
        "feature/quran/QuranRootScreen.kt" to setOf("2"),
        // The segmented control keeps its existing pill-like shape by design (spec 1a).
        "feature/settings/PrayerTimesSettingsScreen.kt" to setOf("18", "14"),
    )

    @Test
    fun everyRoundedCornerShapeComesFromWahdahRadius() {
        val literal = Regex("""RoundedCornerShape\s*\(\s*(\d+(?:\.\d+)?)\.dp""")
        val offenders = mutableListOf<String>()
        roots.forEach { root ->
            File(base, root).walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .forEach { file ->
                    val rel = file.relativeTo(base).invariantSeparatorsPath
                    val allowed = exceptions[rel].orEmpty()
                    file.readLines().forEachIndexed { index, line ->
                        literal.findAll(line).forEach { match ->
                            if (match.groupValues[1] !in allowed) {
                                offenders += "$rel:${index + 1}: ${line.trim()}"
                            }
                        }
                    }
                }
        }
        assertEquals(emptyList(), offenders, "Use WahdahRadius instead of a literal corner radius")
    }
}
