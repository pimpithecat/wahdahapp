package world.taqwa.app.mushaf

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import world.taqwa.app.di.appContainer

/**
 * Keeps the 83 MB page download moving while the reader is away from the app. The manager lives in
 * [appContainer], so the screen observes the same StateFlow while the worker runs.
 */
class MushafAssetDownloadWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val manager = appContainer.mushafAssetDownloader
        manager.download()
        return if (manager.state.value is MushafAssetsState.Ready) {
            Result.success()
        } else {
            Result.failure()
        }
    }
}
