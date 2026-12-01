package world.taqwa.app.mushaf

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import world.taqwa.app.feature.quran.PageAyahInfo
import world.taqwa.app.mushaf.db.AyahInfoDatabase

/**
 * Reads the downloaded page images and the `ayahinfo` database from app-private storage. Nothing
 * here touches the network: [MushafAssetDownloadManager] is what puts the files there.
 *
 * The image cache is deliberately small. A 1260-wide page is 1260 × 2038 ALPHA_8, about 2.6 MB
 * decoded, so five pages cover the pager's current page and its two neighbours in each direction
 * without holding the whole Mushaf in memory.
 */
class MushafAssetRepository(
    private val files: FileSystem = FileSystem.SYSTEM,
    private val directory: Path = mushafFilesDirectory(),
    private val decodeImage: (ByteArray) -> ImageBitmap? = ::decodeMushafPageImage,
    private val openDatabase: (String) -> app.cash.sqldelight.db.SqlDriver = ::createAyahInfoDriver,
) {
    private val imageCache = mutableMapOf<Int, ImageBitmap>()
    private val infoCache = mutableMapOf<Int, PageAyahInfo>()
    private val imageLock = Mutex()
    private val infoLock = Mutex()
    private val databaseLock = Mutex()
    private var database: AyahInfoDatabase? = null
    private var driver: app.cash.sqldelight.db.SqlDriver? = null

    fun directory(): Path = directory

    fun imagePath(page: Int): Path = directory / IMAGES_DIR / pageFileName(page)

    fun databasePath(): Path = directory / DATABASE_FILE

    fun versionPath(): Path = directory / VERSION_FILE

    /** True when the marker, the coordinate database, and the first page are all on disk. */
    suspend fun isReady(): Boolean = withContext(Dispatchers.Default) {
        files.exists(versionPath()) &&
            files.exists(databasePath()) &&
            files.exists(imagePath(1))
    }

    /**
     * Bytes the downloaded set takes on this phone, for the Settings row. Walks the directory
     * rather than trusting a stored number: a failed extraction leaves zips and partial pages.
     */
    suspend fun sizeOnDisk(): Long = withContext(Dispatchers.Default) {
        if (!files.exists(directory)) return@withContext 0L
        var total = 0L
        files.listRecursively(directory).forEach { path ->
            val metadata = files.metadataOrNull(path) ?: return@forEach
            if (metadata.isRegularFile) total += metadata.size ?: 0L
        }
        total
    }

    /**
     * Removes the whole downloaded set, including the version marker, so the next Mushaf visit
     * offers the download again. The coordinate database is closed first: deleting an open
     * SQLite file leaves the handle pointing at nothing on some Android versions.
     */
    suspend fun deleteAll() {
        close()
        withContext(Dispatchers.Default) {
            files.deleteRecursively(directory, mustExist = false)
        }
        imageLock.withLock { imageCache.clear() }
        infoLock.withLock { infoCache.clear() }
    }

    /** The page image, decoded once and then served from the small LRU. Null when absent. */
    suspend fun pageImage(page: Int): ImageBitmap? {
        if (page !in 1..PAGE_COUNT) return null
        imageLock.withLock {
            imageCache.remove(page)?.also { imageCache[page] = it }
        }?.let { return it }
        val path = imagePath(page)
        if (!withContext(Dispatchers.Default) { files.exists(path) }) return null
        val bytes = withContext(Dispatchers.Default) { files.read(path) { readByteArray() } }
        val decoded = decodeImage(bytes) ?: return null
        imageLock.withLock {
            if (imageCache.size >= IMAGE_CACHE_SIZE) imageCache.remove(imageCache.keys.first())
            imageCache[page] = decoded
        }
        return decoded
    }

    /** The ayah bounds for one page, read from `ayahinfo_1260.db`. */
    suspend fun pageCoordinates(page: Int): PageAyahInfo {
        require(page in 1..PAGE_COUNT) { "page out of range: $page" }
        infoLock.withLock {
            infoCache.remove(page)?.also { infoCache[page] = it }
        }?.let { return it }
        val loaded = withContext(Dispatchers.Default) {
            val rows = database().ayahInfoQueries.pageGlyphs(page.toLong()).executeAsList().map {
                GlyphRow(
                    line = it.line_number.toInt(),
                    surah = it.sura_number.toInt(),
                    ayah = it.ayah_number.toInt(),
                    minX = it.min_x.toFloat(),
                    minY = it.min_y.toFloat(),
                    maxX = it.max_x.toFloat(),
                    maxY = it.max_y.toFloat(),
                )
            }
            pageAyahInfo(page, rows)
        }
        infoLock.withLock {
            if (infoCache.size >= INFO_CACHE_SIZE) infoCache.remove(infoCache.keys.first())
            infoCache[page] = loaded
        }
        return loaded
    }

    /** Closes the coordinate database. Safe to call more than once. */
    suspend fun close() {
        databaseLock.withLock {
            database = null
            driver?.close()
            driver = null
        }
    }

    private suspend fun database(): AyahInfoDatabase = databaseLock.withLock {
        database ?: run {
            val path = databasePath()
            require(files.exists(path)) { "AyahInfo database is missing: $path" }
            val opened = openDatabase(path.toString())
            driver = opened
            AyahInfoDatabase(opened).also { database = it }
        }
    }

    companion object {
        const val WIDTH = 1260
        const val IMAGES_DIR = "width_1260"
        const val DATABASE_FILE = "ayahinfo_1260.db"
        const val VERSION_FILE = ".v8"
        const val PAGE_COUNT = 604
        private const val IMAGE_CACHE_SIZE = 5
        private const val INFO_CACHE_SIZE = 10

        fun pageFileName(page: Int): String = "page${page.toString().padStart(3, '0')}.png"

        fun imagesZip(directory: Path): Path = directory / "images_1260.zip"

        fun ayahInfoZip(directory: Path): Path = directory / "ayahinfo_1260.zip"
    }
}
