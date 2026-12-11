package world.taqwa.app.mushaf

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import world.taqwa.app.settings.appContext

actual fun enqueueMushafAssetDownload(manager: MushafAssetDownloadManager, allowMetered: Boolean) {
    // Ask before queueing. WorkManager's UNMETERED constraint keeps a Wi-Fi-only download off
    // mobile data by leaving it sitting in the queue, and a reader who just tapped "Download now"
    // on mobile data would see nothing happen. Refuse out loud instead: the card turns the state
    // into a choice between using mobile data and waiting for Wi-Fi.
    val connectivity = appContext.getSystemService(ConnectivityManager::class.java)
    val capabilities = connectivity?.let { manager ->
        manager.activeNetwork?.let(manager::getNetworkCapabilities)
    }
    if (capabilities == null ||
        !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    ) {
        manager.markNoConnection()
        return
    }
    if (!allowMetered &&
        !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    ) {
        manager.markNeedsWifi()
        return
    }

    val request = OneTimeWorkRequestBuilder<MushafAssetDownloadWorker>()
        .setConstraints(
            Constraints.Builder()
                // 83 MB to download: Wi-Fi unless the reader chose mobile data in the card.
                .setRequiredNetworkType(if (allowMetered) NetworkType.CONNECTED else NetworkType.UNMETERED)
                .build(),
        )
        .addTag(MushafAssetWork.NAME)
        .build()
    WorkManager.getInstance(appContext)
        // REPLACE, not KEEP: choosing mobile data after tapping Wi-Fi must replace the request
        // that would otherwise wait for a network the phone may never join.
        .enqueueUniqueWork(MushafAssetWork.NAME, ExistingWorkPolicy.REPLACE, request)
}

internal object MushafAssetWork {
    const val NAME = "mushaf-assets-1260"
}

actual fun isMeteredNetwork(): Boolean {
    val connectivity = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
    val capabilities = connectivity.activeNetwork?.let(connectivity::getNetworkCapabilities) ?: return false
    return !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
}
