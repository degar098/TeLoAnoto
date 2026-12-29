package dev.edgardeleonortega.teloanoto

import android.app.Application
import android.content.res.Configuration
import dev.edgardeleonortega.teloanoto.i18n.AppLocale
import dev.edgardeleonortega.teloanoto.widget.NoteWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TeLoAnotoApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // Sets the default locale, notifications and widgets need it too.
        AppLocale.wrap(this)
        // A force stop kills the alarms, set them again on launch.
        CoroutineScope(Dispatchers.IO).launch { container.notes.rescheduleReminders() }
        CoroutineScope(Dispatchers.IO).launch { runCatching { container.notes.emptyOldTrash() } }
        NoteWidgetUpdater.start(this, container)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Android just reset the locale to the phone's.
        AppLocale.wrap(this)
    }
}
