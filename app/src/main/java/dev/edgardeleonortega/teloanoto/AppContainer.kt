package dev.edgardeleonortega.teloanoto

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import dev.edgardeleonortega.teloanoto.data.NoteRepository
import dev.edgardeleonortega.teloanoto.data.backup.BackupFiles
import dev.edgardeleonortega.teloanoto.data.export.TextExporter
import dev.edgardeleonortega.teloanoto.data.local.AppDatabase
import dev.edgardeleonortega.teloanoto.data.reminders.ReminderScheduler
import dev.edgardeleonortega.teloanoto.data.security.PasswordVault
import dev.edgardeleonortega.teloanoto.data.settings.AppearanceStore
import dev.edgardeleonortega.teloanoto.widget.WidgetStore

/** Manual DI container. */
class AppContainer(context: Context) {
    val appearance = AppearanceStore(context)
    val exporter = TextExporter(context)
    val backupFiles = BackupFiles(context)
    val widgets = WidgetStore(context)
    val reminders = ReminderScheduler(context)
    val notes = NoteRepository(
        dao = AppDatabase.build(context).noteDao(),
        vault = PasswordVault(),
        reminders = reminders,
        onWriteFailed = {
            // Can come from any thread, even with every screen closed.
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, R.string.save_failed, Toast.LENGTH_LONG).show()
            }
        },
    )
}
