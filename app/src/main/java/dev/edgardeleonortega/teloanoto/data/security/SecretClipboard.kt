package dev.edgardeleonortega.teloanoto.data.security

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import android.os.SystemClock

/** Hides copied passwords from the clipboard preview and clears them after a while. */
object SecretClipboard {
    private const val LABEL = "TeLoAnoto"
    private const val CLEAR_AFTER_MS = 30_000L

    fun copy(context: Context, text: String) {
        val clip = ClipData.newPlainText(LABEL, text)
        // ClipDescription.EXTRA_IS_SENSITIVE, the constant is Android 13+. Older versions ignore
        // it.
        clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)

        // An alarm, not a timer: the app gets frozen when the user leaves to paste.
        val pending = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ClipboardCleanReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + CLEAR_AFTER_MS,
            pending,
        )
    }

    fun clear(context: Context) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        // In the background we can't see what's there (null), so clear it to be safe.
        val description = clipboard.primaryClipDescription
        if (description != null && description.label != LABEL) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clipboard.clearPrimaryClip()
        } else {
            clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    }
}

class ClipboardCleanReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = SecretClipboard.clear(context)
}
