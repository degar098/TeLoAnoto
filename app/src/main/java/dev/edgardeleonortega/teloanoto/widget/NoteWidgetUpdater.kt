package dev.edgardeleonortega.teloanoto.widget

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import dev.edgardeleonortega.teloanoto.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Redraws the widgets when one of their notes changes. */
object NoteWidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @OptIn(FlowPreview::class)
    fun start(context: Context, container: AppContainer) {
        scope.launch {
            combine(container.notes.notes, container.widgets.chosen) { notes, chosen ->
                // Only what's on screen, other notes don't matter.
                val shown = chosen.values.toSet()
                chosen to notes.filter { it.id in shown }.associate { it.id to listOf(it.title, it.body, it.remindAt) }
            }
                .distinctUntilChanged()
                // Shorter than the autosave delay, so leaving right after typing still counts.
                .debounce(300)
                .collect { (chosen, _) ->
                    if (chosen.isEmpty()) return@collect
                    update(context)
                }
        }
    }

    /** After changing the language. */
    fun redraw(context: Context) {
        scope.launch { update(context) }
    }

    private suspend fun update(context: Context) {
        try {
            NoteWidget().updateAll(context)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Not worth crashing the app.
            Log.w("NoteWidget", "Update failed: ${e.javaClass.name}")
        }
    }
}
