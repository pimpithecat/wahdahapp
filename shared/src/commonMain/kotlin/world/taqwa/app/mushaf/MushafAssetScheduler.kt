package world.taqwa.app.mushaf

/**
 * Starts the asset download on the platform's own scheduler. Android uses WorkManager: Wi-Fi by
 * default, because the set is about 83 MB, and [allowMetered] only when the reader has asked for
 * mobile data. iOS keeps the coroutine fallback until the image Mushaf is wired into the iOS screen.
 */
expect fun enqueueMushafAssetDownload(manager: MushafAssetDownloadManager, allowMetered: Boolean = false)
