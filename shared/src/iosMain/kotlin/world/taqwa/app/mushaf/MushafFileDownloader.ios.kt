package world.taqwa.app.mushaf

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.suspendCancellableCoroutine
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.buffer
import okio.use
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSURLSessionDownloadDelegateProtocol
import platform.Foundation.NSURLSessionDownloadTask
import platform.Foundation.NSURLSessionTask
import platform.darwin.NSObject
import kotlin.coroutines.resume

/**
 * `NSURLSessionDownloadTask` streams straight to iOS's temporary file, so the 80 MB image zip is
 * never held in memory. The delegate copies that file into app storage before returning, because
 * Foundation removes the temporary file as soon as `didFinishDownloadingToURL` returns.
 */
@OptIn(ExperimentalForeignApi::class)
actual fun createMushafFileDownloader(): MushafFileDownloader = object : MushafFileDownloader {
    override suspend fun download(
        url: String,
        destination: Path,
        maxBytes: Long,
        onProgress: (Long, Long) -> Unit,
    ): Boolean = suspendCancellableCoroutine { continuation ->
        val target = NSURL.URLWithString(url)
        if (target == null) {
            continuation.resume(false)
            return@suspendCancellableCoroutine
        }
        val files = FileSystem.SYSTEM
        val part = destination.parent!! / (destination.name + ".part")
        files.createDirectories(part.parent!!)
        val delegate = object : NSObject(), NSURLSessionDownloadDelegateProtocol {
            override fun URLSession(
                session: NSURLSession,
                downloadTask: NSURLSessionDownloadTask,
                didWriteData: Long,
                totalBytesWritten: Long,
                totalBytesExpectedToWrite: Long,
            ) {
                if (totalBytesWritten > maxBytes) {
                    downloadTask.cancel()
                    if (continuation.isActive) continuation.resume(false)
                    session.finishTasksAndInvalidate()
                    return
                }
                onProgress(totalBytesWritten, totalBytesExpectedToWrite)
            }

            override fun URLSession(
                session: NSURLSession,
                downloadTask: NSURLSessionDownloadTask,
                didFinishDownloadingToURL: NSURL,
            ) {
                val status = (downloadTask.response as? NSHTTPURLResponse)?.statusCode?.toInt() ?: 0
                if (status !in 200..299) {
                    if (continuation.isActive) continuation.resume(false)
                    session.finishTasksAndInvalidate()
                    return
                }
                val temporary = didFinishDownloadingToURL.path?.toPath()
                val copied = temporary != null && runCatching {
                    files.source(temporary).buffer().use { source ->
                        files.sink(part).buffer().use { sink -> source.readAll(sink) }
                    }
                    if (files.exists(destination)) files.delete(destination)
                    files.atomicMove(part, destination)
                }.isSuccess
                if (continuation.isActive) continuation.resume(copied)
                session.finishTasksAndInvalidate()
            }

            override fun URLSession(
                session: NSURLSession,
                task: NSURLSessionTask,
                didCompleteWithError: platform.Foundation.NSError?,
            ) {
                if (didCompleteWithError != null && continuation.isActive) continuation.resume(false)
            }
        }
        val configuration = NSURLSessionConfiguration.defaultSessionConfiguration
        val session = NSURLSession.sessionWithConfiguration(
            configuration = configuration,
            delegate = delegate,
            delegateQueue = NSOperationQueue(),
        )
        val task = session.downloadTaskWithURL(target)
        continuation.invokeOnCancellation {
            task.cancel()
            session.invalidateAndCancel()
        }
        task.resume()
    }
}
