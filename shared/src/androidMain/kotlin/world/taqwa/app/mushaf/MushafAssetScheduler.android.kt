package world.taqwa.app.mushaf

import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import world.taqwa.app.settings.appContext

actual fun enqueueMushafAssetDownload(manager: MushafAssetDownloadManager, allowMetered: Boolean) {
    val request = OneTimeWorkRequestBuilder<MushafAssetDownloadWorker>()
        .setConstraints(
            Constraints.Builder()
                // 83 MB: Wi-Fi unless the reader chose mobile data in the download card.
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
