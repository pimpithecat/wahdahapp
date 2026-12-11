package world.taqwa.app.recitation

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import world.taqwa.app.di.appContainer

/**
 * The download notification's Cancel action. A single surah stops that unique work; a row of an
 * "Download the whole Quran" batch stops the whole reciter's chain and marks every remaining work
 * as a user cancellation, so the auto-next path cannot immediately put one back in the queue.
 */
class CancelDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reciter = intent.getStringExtra(EXTRA_RECITER).orEmpty()
        val surah = intent.getIntExtra(EXTRA_SURAH, 0)
        if (reciter.isEmpty() || surah !in 1..114) return
        val batch = intent.getBooleanExtra(EXTRA_BATCH, false)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val current = DownloadKey(reciter, surah)
                val keys = if (batch) {
                    runCatching {
                        WorkManager.getInstance(context)
                            .getWorkInfosByTag(RecitationWork.reciterTag(reciter))
                            .get()
                            .mapNotNull { RecitationWork.snapshotOf(it)?.key }
                    }.getOrDefault(emptyList()).ifEmpty { listOf(current) }
                } else {
                    listOf(current)
                }
                keys.forEach { appContainer.settingsRepository.markDownloadCancelled(it.wire) }
                if (batch) {
                    appContainer.surahDownloader.cancelReciter(reciter)
                } else {
                    appContainer.surahDownloader.cancel(current)
                }
                // WorkManager removes its own foreground notification when the last work stops;
                // this makes the disappearance immediate when the batch was the only work.
                context.getSystemService(NotificationManager::class.java)
                    ?.cancel(SurahDownloadWorker.NOTIFICATION_ID)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_RECITER = "reciter"
        const val EXTRA_SURAH = "surah"
        const val EXTRA_BATCH = "batch"
    }
}
