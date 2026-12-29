package dev.edgardeleonortega.teloanoto.data.reminders

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

class ReminderScheduler(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    /** The user can turn exact alarms off (Android 12+) and they start off on 14+. */
    val canBeExact: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    /** Replaces the note's alarm. A past time goes off right away. */
    fun schedule(noteId: String, at: Long) {
        val intent = pendingIntent(noteId)
        try {
            if (canBeExact) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
                return
            }
        } catch (_: SecurityException) {
            // Permission removed in between.
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
    }

    fun cancel(noteId: String) = alarms.cancel(pendingIntent(noteId))

    /** Cancels the alarm and its notification. */
    fun clear(noteId: String) {
        cancel(noteId)
        context.getSystemService(NotificationManager::class.java).cancel(noteId, 0)
    }

    private fun pendingIntent(noteId: String): PendingIntent {
        // The data makes each note's PendingIntent different, extras don't count.
        val intent = Intent(context, ReminderReceiver::class.java).setData(Uri.fromParts("note", noteId, null))
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
