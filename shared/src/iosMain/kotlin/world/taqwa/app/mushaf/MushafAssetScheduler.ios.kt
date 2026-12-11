package world.taqwa.app.mushaf

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

actual fun enqueueMushafAssetDownload(manager: MushafAssetDownloadManager, allowMetered: Boolean) {
    // iOS keeps the in-process fallback for Phase 2; moving this onto the recitation downloader's
    // background NSURLSession is the next iOS slice.
    scope.launch { manager.download() }
}

actual fun isMeteredNetwork(): Boolean = false
