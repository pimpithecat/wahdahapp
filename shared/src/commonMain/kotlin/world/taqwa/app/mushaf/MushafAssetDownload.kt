package world.taqwa.app.mushaf

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.buffer
import okio.openZip
import okio.use

enum class MushafAssetPhase { AYAH_INFO, IMAGES }

/** Everything the download sheet needs to show, and nothing that has to be polled. */
sealed interface MushafAssetsState {
    data object NotStarted : MushafAssetsState

    /**
     * The reader tapped Download on a metered connection and nothing was queued: WorkManager's
     * UNMETERED constraint would otherwise park the work silently, which reads as a dead button.
     * The card turns this into a choice — mobile data now, or wait for Wi-Fi.
     */
    data object NeedsWifi : MushafAssetsState

    /** There is no usable connection at all. Nothing was queued; say so. */
    data object NoConnection : MushafAssetsState

    data class Downloading(
        val phase: MushafAssetPhase,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : MushafAssetsState {
        val fraction: Float? get() = if (totalBytes > 0L) (downloadedBytes.toDouble() / totalBytes).toFloat().coerceIn(0f, 1f) else null
    }

    data class Extracting(
        val phase: MushafAssetPhase,
        val files: Int,
        val totalFiles: Int,
    ) : MushafAssetsState {
        val fraction: Float? get() = if (totalFiles > 0) (files.toFloat() / totalFiles).coerceIn(0f, 1f) else null
    }

    data object Verifying : MushafAssetsState

    data object Ready : MushafAssetsState

    data class Failed(val reason: String) : MushafAssetsState
}

/** Streams one URL to [destination], refusing a response larger than [maxBytes]. Returns false for
 *  a network or HTTP failure, or for a body past the cap. */
fun interface MushafFileDownloader {
    suspend fun download(
        url: String,
        destination: Path,
        maxBytes: Long,
        onProgress: (Long, Long) -> Unit,
    ): Boolean
}

expect fun createMushafFileDownloader(): MushafFileDownloader

/**
 * The Phase 1 on-demand downloader for the 1260-wide Madani set. It downloads the image zip and
 * the coordinate zip, extracts only what the reader needs, verifies the result, and then writes
 * the version marker [MushafAssetRepository] checks.
 *
 * The images zip also contains `databases/ayahinfo_1260.db`; if the separate coordinate zip
 * cannot be downloaded, that copy is used as a fallback rather than failing the whole install.
 */
class MushafAssetDownloadManager(
    private val repository: MushafAssetRepository,
    private val files: FileSystem = FileSystem.SYSTEM,
    private val directory: Path = repository.directory(),
    private val downloader: MushafFileDownloader = createMushafFileDownloader(),
    private val expectedPages: Int = MushafAssetRepository.PAGE_COUNT,
) {
    private val _state = MutableStateFlow<MushafAssetsState>(MushafAssetsState.NotStarted)
    val state: StateFlow<MushafAssetsState> = _state.asStateFlow()

    private val downloadLock = Mutex()

    /** The scheduler refused to queue on mobile data. Surface it instead of leaving a dead tap. */
    fun markNeedsWifi() {
        _state.value = MushafAssetsState.NeedsWifi
    }

    /** The scheduler found no connection. Surface it instead of queueing work that cannot run. */
    fun markNoConnection() {
        _state.value = MushafAssetsState.NoConnection
    }

    suspend fun refresh() {
        // Never overwrite an active transfer: a screen opened while WorkManager is downloading
        // must show the worker's progress, not reset it to "not started".
        val current = _state.value
        if (current is MushafAssetsState.Downloading ||
            current is MushafAssetsState.Extracting ||
            current is MushafAssetsState.Verifying
        ) {
            return
        }
        _state.value = if (withContext(Dispatchers.Default) { repository.isReady() }) {
            MushafAssetsState.Ready
        } else {
            MushafAssetsState.NotStarted
        }
    }

    suspend fun download() {
        downloadLock.withLock {
            if (withContext(Dispatchers.Default) { repository.isReady() }) {
                _state.value = MushafAssetsState.Ready
                return
            }
            try {
                downloadLocked()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                _state.value = MushafAssetsState.Failed(failure.message ?: "Mushaf download failed")
            }
        }
    }

    private suspend fun downloadLocked() = withContext(Dispatchers.Default) {
        files.createDirectories(directory)
        val imagesZip = MushafAssetRepository.imagesZip(directory)
        val ayahZip = MushafAssetRepository.ayahInfoZip(directory)

        if (!downloadOne(IMAGES_URL, imagesZip, MushafAssetPhase.IMAGES, MAX_IMAGES_BYTES)) {
            throw IllegalStateException("Gambar halaman Mushaf gagal diunduh")
        }
        val ayahDownloaded = downloadOne(AYAH_INFO_URL, ayahZip, MushafAssetPhase.AYAH_INFO, MAX_AYAH_BYTES)

        extractImages(imagesZip)
        if (ayahDownloaded) {
            runCatching { extractAyahInfo(ayahZip) }
                .onFailure { extractAyahInfoFromImages(imagesZip, required = true) }
        } else {
            extractAyahInfoFromImages(imagesZip, required = true)
        }

        _state.value = MushafAssetsState.Verifying
        val pages = files.list(directory / MushafAssetRepository.IMAGES_DIR)
            .count { it.name.startsWith("page") && it.name.endsWith(".png") }
        check(files.exists(repository.databasePath())) { "Database koordinat tidak ditemukan setelah ekstraksi" }
        check(pages >= expectedPages) { "Halaman Mushaf tidak lengkap: $pages dari $expectedPages" }

        files.write(repository.versionPath()) { writeUtf8(VERSION) }
        runCatching { files.delete(imagesZip) }
        runCatching { files.delete(ayahZip) }
        _state.value = MushafAssetsState.Ready
    }

    private suspend fun downloadOne(
        url: String,
        destination: Path,
        phase: MushafAssetPhase,
        maxBytes: Long,
    ): Boolean {
        var lastReported = 0L
        _state.value = MushafAssetsState.Downloading(phase, 0, 0)
        val ok = downloader.download(url, destination, maxBytes) { downloaded, total ->
            if (downloaded == total || downloaded - lastReported >= REPORT_STEP_BYTES) {
                lastReported = downloaded
                _state.value = MushafAssetsState.Downloading(phase, downloaded, total)
            }
        }
        if (!ok) {
            runCatching { files.delete(destination) }
        }
        return ok
    }

    private fun extractImages(zipPath: Path) {
        val zip = files.openZip(zipPath)
        val entries = zip.listRecursively("/".toPath())
            .filter { it.name.startsWith("page") && it.name.endsWith(".png") && it.parent?.name == MushafAssetRepository.IMAGES_DIR }
            .toList()
        _state.value = MushafAssetsState.Extracting(MushafAssetPhase.IMAGES, 0, entries.size)
        var done = 0
        for (entry in entries) {
            val target = directory / MushafAssetRepository.IMAGES_DIR / entry.name
            files.createDirectories(target.parent!!)
            zip.source(entry).buffer().use { source ->
                files.sink(target).buffer().use { sink -> source.readAll(sink) }
            }
            done++
            if (done % EXTRACT_REPORT_EVERY == 0 || done == entries.size) {
                _state.value = MushafAssetsState.Extracting(MushafAssetPhase.IMAGES, done, entries.size)
            }
        }
    }

    private fun extractAyahInfo(zipPath: Path) {
        val zip = files.openZip(zipPath)
        val entry = zip.listRecursively("/".toPath())
            .firstOrNull { it.name == MushafAssetRepository.DATABASE_FILE }
            ?: error("Database koordinat tidak ada di dalam ZIP")
        _state.value = MushafAssetsState.Extracting(MushafAssetPhase.AYAH_INFO, 0, 1)
        copyEntry(zip, entry, repository.databasePath())
        _state.value = MushafAssetsState.Extracting(MushafAssetPhase.AYAH_INFO, 1, 1)
    }

    private fun extractAyahInfoFromImages(imagesZipPath: Path, required: Boolean) {
        val zip = files.openZip(imagesZipPath)
        val entry = zip.listRecursively("/".toPath())
            .firstOrNull { it.name == MushafAssetRepository.DATABASE_FILE }
        if (entry == null) {
            if (required) error("Database koordinat tidak ada di dalam ZIP gambar")
            return
        }
        _state.value = MushafAssetsState.Extracting(MushafAssetPhase.AYAH_INFO, 0, 1)
        copyEntry(zip, entry, repository.databasePath())
        _state.value = MushafAssetsState.Extracting(MushafAssetPhase.AYAH_INFO, 1, 1)
    }

    private fun copyEntry(zip: FileSystem, entry: Path, destination: Path) {
        files.createDirectories(destination.parent!!)
        zip.source(entry).buffer().use { source ->
            files.sink(destination).buffer().use { sink -> source.readAll(sink) }
        }
    }

    private companion object {
        const val IMAGES_URL = "https://files.quran.app/hafs/madani/zips/images_1260.zip"
        const val AYAH_INFO_URL = "https://files.quran.app/hafs/madani/databases/ayahinfo/ayahinfo_1260.zip"
        const val VERSION = "8"
        const val REPORT_STEP_BYTES = 256L * 1024L
        const val EXTRACT_REPORT_EVERY = 16

        /**
         * Caps for the two zips, so a wrong or hostile response cannot fill the phone.
         * The image zip is about 81 MB and the coordinate zip about 2 MB; the room above
         * each lets the published set grow without letting it grow without bound.
         */
        const val MAX_IMAGES_BYTES = 120L * 1024L * 1024L
        const val MAX_AYAH_BYTES = 16L * 1024L * 1024L
    }
}
