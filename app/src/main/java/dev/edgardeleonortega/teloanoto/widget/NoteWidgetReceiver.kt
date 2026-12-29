package dev.edgardeleonortega.teloanoto.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import dev.edgardeleonortega.teloanoto.TeLoAnotoApp

class NoteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NoteWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        (context.applicationContext as TeLoAnotoApp).container.widgets.forget(appWidgetIds.toList())
    }
}
