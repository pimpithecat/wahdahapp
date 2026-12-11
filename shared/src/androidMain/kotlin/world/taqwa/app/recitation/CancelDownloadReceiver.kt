package world.taqwa.app.recitation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import world.taqwa.app.di.appContainer

/**
 * The download notification's Cancel action. It runs without an Activity, so it writes the same
 * user-cancellation marker the in-app button does before stopping the unique work; without that
 * marker the end-of-surah auto path could immediately enqueue the same surah again.
 */
class CancelDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reciter = intent.getStringExtra(EXTRA_RECITER).orEmpty()
        val surah = intent.getIntExtra(EXTRA_SURAH, 0)
        if (reciter.isEmpty() || surah !in 1..114) return
        val key = DownloadKey(reciter, surah)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                appContainer.settingsRepository.markDownloadCancelled(key.wire)
                appContainer.surahDownloader.cancel(key)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_RECITER = "reciter"
        const val EXTRA_SURAH = "surah"
    }
}
