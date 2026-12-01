package world.taqwa.app.mushaf

import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.buffer
import okio.use

class MushafAssetDownloadManagerTest {

    private fun zip(entries: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test
    fun downloadsExtractsVerifiesAndMarksReady() = runTest {
        val root = Files.createTempDirectory("mushaf-download-test").toString().toPath()
        val files = FileSystem.SYSTEM
        try {
            val images = zip(
                mapOf(
                    "width_1260/page001.png" to byteArrayOf(1, 2, 3),
                    "databases/ayahinfo_1260.db" to byteArrayOf(9, 9),
                    "width_1260/.v8" to byteArrayOf(),
                ),
            )
            val ayahInfo = zip(mapOf("ayahinfo_1260.db" to byteArrayOf(4, 5, 6)))
            val downloader = MushafFileDownloader { url, destination, _, onProgress ->
                val bytes = when {
                    url.endsWith("images_1260.zip") -> images
                    url.endsWith("ayahinfo_1260.zip") -> ayahInfo
                    else -> return@MushafFileDownloader false
                }
                onProgress(0, bytes.size.toLong())
                files.sink(destination).buffer().use { it.write(bytes) }
                onProgress(bytes.size.toLong(), bytes.size.toLong())
                true
            }
            val repository = MushafAssetRepository(
                files = files,
                directory = root,
                decodeImage = { null },
                openDatabase = { error("the download test does not open the database") },
            )
            val manager = MushafAssetDownloadManager(
                repository = repository,
                files = files,
                directory = root,
                downloader = downloader,
                expectedPages = 1,
            )

            manager.refresh()
            assertTrue(manager.state.value is MushafAssetsState.NotStarted)

            manager.download()
            assertEquals(MushafAssetsState.Ready, manager.state.value)
            assertTrue(files.exists(root / MushafAssetRepository.IMAGES_DIR / "page001.png"))
            assertTrue(files.exists(root / MushafAssetRepository.DATABASE_FILE))
            assertTrue(files.exists(root / MushafAssetRepository.VERSION_FILE))
            assertTrue(repository.isReady())
        } finally {
            runCatching { files.deleteRecursively(root) }
        }
    }

    @Test
    fun aFailedDownloadLeavesTheAssetsNotReady() = runTest {
        val root = Files.createTempDirectory("mushaf-download-fail").toString().toPath()
        val files = FileSystem.SYSTEM
        try {
            val repository = MushafAssetRepository(
                files = files,
                directory = root,
                decodeImage = { null },
                openDatabase = { error("not used") },
            )
            val manager = MushafAssetDownloadManager(
                repository = repository,
                files = files,
                directory = root,
                downloader = MushafFileDownloader { _, _, _, _ -> false },
                expectedPages = 1,
            )
            manager.download()
            assertTrue(manager.state.value is MushafAssetsState.Failed)
            assertTrue(!repository.isReady())
        } finally {
            runCatching { files.deleteRecursively(root) }
        }
    }

    @Test
    fun aRefusedNetworkIsAnsweredInTheStateInsteadOfSilence() {
        val root = Files.createTempDirectory("mushaf-state").toString().toPath()
        val files = FileSystem.SYSTEM
        try {
            val manager = MushafAssetDownloadManager(
                repository = MushafAssetRepository(
                    files = files,
                    directory = root,
                    decodeImage = { null },
                    openDatabase = { error("not used") },
                ),
                files = files,
                directory = root,
                downloader = MushafFileDownloader { _, _, _, _ -> false },
            )
            // The scheduler on Android calls these instead of queueing work that cannot run.
            manager.markNeedsWifi()
            assertEquals(MushafAssetsState.NeedsWifi, manager.state.value)
            manager.markNoConnection()
            assertEquals(MushafAssetsState.NoConnection, manager.state.value)
        } finally {
            runCatching { files.deleteRecursively(root) }
        }
    }
}
