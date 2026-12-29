package dev.edgardeleonortega.teloanoto.data.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import dev.edgardeleonortega.teloanoto.MainActivity
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.TeLoAnotoApp
import dev.edgardeleonortega.teloanoto.data.DueAlarm
import dev.edgardeleonortega.teloanoto.domain.limitedTo
import dev.edgardeleonortega.teloanoto.i18n.AppLocale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val CHANNEL = "reminders"
private const val EXTRA_MINUTES = "minutes"

/** Three is the most Android shows. */
private val SnoozeOptions = listOf(
    10 to R.string.snooze_10_minutes,
    60 to R.string.snooze_1_hour,
    24 * 60 to R.string.snooze_1_day,
)

/** The note's alarm: a reminder or tasks about to be due. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val noteId = intent.data?.schemeSpecificPart ?: return
        runAsync {
            val due = context.repository.takeDueAlarm(noteId)
            if (due != null) notify(AppLocale.wrap(context), due)
        }
    }

    private fun notify(context: Context, due: DueAlarm) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_HIGH),
        )
        val note = Uri.fromParts("note", due.noteId, null)
        val open = PendingIntent.getActivity(
            context,
            0,
            MainActivity.openNoteIntent(context, due.noteId).setData(note),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // Android rejects notifications that are too large.
        val text = due.text.limitedTo(2_000)
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(due.title.ifBlank { context.getString(R.string.untitled) })
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
        for ((minutes, label) in SnoozeOptions) {
            val snooze = PendingIntent.getBroadcast(
                context,
                // Used as request code, extras alone don't make a PendingIntent different.
                minutes,
                Intent(context, SnoozeReceiver::class.java).setData(note).putExtra(EXTRA_MINUTES, minutes),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, context.getString(label), snooze)
        }
        // Ignored by Android without the notification permission.
        manager.notify(due.noteId, 0, builder.build())
    }
}

class SnoozeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val noteId = intent.data?.schemeSpecificPart ?: return
        val minutes = intent.getIntExtra(EXTRA_MINUTES, 10)
        context.getSystemService(NotificationManager::class.java).cancel(noteId, 0)
        runAsync { context.repository.snooze(noteId, System.currentTimeMillis() + minutes * 60_000L) }
    }
}

/** Alarms don't survive a restart or an update, and clock changes move them. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runAsync { context.repository.rescheduleReminders() }
}

private val Context.repository get() = (applicationContext as TeLoAnotoApp).container.notes

private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val result = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            block()
        } finally {
            result.finish()
        }
    }
}
