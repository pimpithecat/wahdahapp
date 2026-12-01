package world.taqwa.app.crash

import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiagnosticLogTest {
    private val fs = FakeFileSystem()
    private val dir = "/data/app".toPath()
    private val log = DiagnosticLog(dir, fs)

    @Test
    fun nothingRecordedReadsAsNull() {
        assertNull(log.read())
    }

    @Test
    fun aFailureIsWrittenWithItsTraceAndSource() {
        log.record(IllegalStateException("the download failed"), source = "SurahDownloader")
        val text = assertNotNull(log.read())
        assertTrue("SurahDownloader" in text)
        assertTrue("IllegalStateException" in text)
        assertTrue("the download failed" in text)
    }

    @Test
    fun entriesAppendRatherThanReplace() {
        log.record(IllegalArgumentException("first"))
        log.record(IllegalStateException("second"))
        val text = assertNotNull(log.read())
        assertTrue("first" in text)
        assertTrue("second" in text)
        assertTrue(text.indexOf("first") < text.indexOf("second"))
    }

    @Test
    fun theFileIsBoundedAndKeepsTheNewestText() {
        repeat(200) { index ->
            log.record(IllegalStateException("failure number $index " + "x".repeat(500)))
        }
        val text = assertNotNull(log.read())
        assertTrue(text.length <= DiagnosticLog.MAX_CHARS, "log grew to ${text.length}")
        assertTrue("failure number 199" in text)
    }

    @Test
    fun clearRemovesTheFile() {
        log.record(IllegalStateException("one"))
        log.clear()
        assertNull(log.read())
    }
}
