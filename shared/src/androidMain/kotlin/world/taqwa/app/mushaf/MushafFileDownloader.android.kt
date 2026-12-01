package world.taqwa.app.mushaf

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.buffer

actual fun createMushafFileDownloader(): MushafFileDownloader = object : MushafFileDownloader {
    override suspend fun download(
        url: String,
        destination: Path,
        maxBytes: Long,
        onProgress: (Long, Long) -> Unit,
    ): Boolean = withContext(Dispatchers.IO) {
        val files = FileSystem.SYSTEM
        val part = destination.parent!! / (destination.name + ".part")
        files.createDirectories(part.parent!!)
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MILLIS
                readTimeout = READ_TIMEOUT_MILLIS
                requestMethod = "GET"
                instanceFollowRedirects = true
            }
            if (connection.responseCode !in 200..299) {
                connection.disconnect()
                runCatching { files.delete(part) }
                return@withContext false
            }
            val total = connection.contentLengthLong
            if (total > maxBytes) {
                // A body that says it is past the cap is refused before a byte is written.
                connection.disconnect()
                runCatching { files.delete(part) }
                return@withContext false
            }
            var written = 0L
            onProgress(0L, total)
            connection.inputStream.use { input ->
                files.sink(part).buffer().use { sink ->
                    val buffer = ByteArray(BUFFER_BYTES)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        sink.write(buffer, 0, read)
                        written += read
                        if (written > maxBytes) {
                            // A body that lied about its size is stopped as soon as it passes it.
                            runCatching { files.delete(part) }
                            return@withContext false
                        }
                        onProgress(written, total)
                    }
                }
            }
            if (written <= 0L) {
                runCatching { files.delete(part) }
                return@withContext false
            }
            if (files.exists(destination)) files.delete(destination)
            files.atomicMove(part, destination)
            true
        } catch (failure: IOException) {
            runCatching { files.delete(part) }
            false
        } catch (failure: Exception) {
            runCatching { files.delete(part) }
            false
        } finally {
            connection?.disconnect()
        }
    }
}

private const val CONNECT_TIMEOUT_MILLIS = 20_000
private const val READ_TIMEOUT_MILLIS = 60_000
private const val BUFFER_BYTES = 64 * 1024
