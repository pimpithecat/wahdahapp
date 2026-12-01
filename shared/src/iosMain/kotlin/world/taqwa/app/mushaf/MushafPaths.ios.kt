package world.taqwa.app.mushaf

import kotlinx.cinterop.ExperimentalForeignApi
import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask

@OptIn(ExperimentalForeignApi::class)
actual fun mushafFilesDirectory(): Path {
    val manager = NSFileManager.defaultManager
    val url = manager.URLForDirectory(
        directory = NSApplicationSupportDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    ) ?: error("Could not resolve Application Support")
    val path = "${url.path ?: error("Application Support has no path")}/mushaf"
    manager.createDirectoryAtPath(path, withIntermediateDirectories = true, attributes = null, error = null)
    // Re-downloadable page data has no business in an iCloud backup.
    platform.Foundation.NSURL.fileURLWithPath(path)
        .setResourceValue(true, forKey = NSURLIsExcludedFromBackupKey, error = null)
    return path.toPath()
}
