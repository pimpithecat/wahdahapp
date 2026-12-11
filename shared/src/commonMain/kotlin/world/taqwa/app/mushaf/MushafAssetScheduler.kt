package world.taqwa.app.mushaf

/**
 * Starts the asset download on the platform's own scheduler. Android uses WorkManager: Wi-Fi by
 * default, because the set is about 83 MB to download (about 77 MB once extracted), and
 * [allowMetered] only when the reader has asked for mobile data. A tap on mobile data is answered
 * in the card rather than silently parked. iOS keeps the coroutine fallback until the image Mushaf
 * is wired into the iOS screen.
 */
expect fun enqueueMushafAssetDownload(manager: MushafAssetDownloadManager, allowMetered: Boolean = false)

/** Whether the phone is on a metered connection now, for the download card's quota note. */
expect fun isMeteredNetwork(): Boolean
