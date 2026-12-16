package dev.nesyou.scopai.downloads

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dev.nesyou.scopai.MainActivity
import dev.nesyou.scopai.di.AndroidApplicationComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.milliseconds

class ModelDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_NOTIFICATION_CLICKED) return
        val ids = intent.getLongArrayExtra(DownloadManager.EXTRA_NOTIFICATION_CLICK_DOWNLOAD_IDS) ?: return
        if (ids.none { it >= 0 }) return
        val component = AndroidApplicationComponent.from(context)
        val downloadIds = ids.toSet()
        val pending = goAsync()
        val owner = SupervisorJob()
        CoroutineScope(owner + component.appDispatchers.io).launch {
            try {
                withTimeout(8_000.milliseconds) {
                    // Open the app only for notification IDs belonging to our catalog.
                    val known = component.aiModelDao.getDownloads().any { it.downloadId in downloadIds }
                    if (known) {
                        context.startActivity(Intent(context, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                    }
                }
            } catch (error: Exception) {
                if (error !is CancellationException) Log.w("ModelDownloads", "Could not open download notification", error)
            } finally {
                pending.finish()
                owner.cancel()
            }
        }
    }
}
