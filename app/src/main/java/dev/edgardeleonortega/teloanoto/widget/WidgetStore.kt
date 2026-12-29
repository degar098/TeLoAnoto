package dev.edgardeleonortega.teloanoto.widget

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Widget id to note id. */
class WidgetStore(context: Context) {
    private val prefs = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    private val _chosen = MutableStateFlow(
        prefs.all.mapNotNull { (key, value) -> key.toIntOrNull()?.let { it to value.toString() } }.toMap(),
    )
    val chosen: StateFlow<Map<Int, String>> = _chosen.asStateFlow()

    @Synchronized
    fun choose(widgetId: Int, noteId: String) {
        prefs.edit().putString(widgetId.toString(), noteId).apply()
        _chosen.value += widgetId to noteId
    }

    @Synchronized
    fun forget(widgetIds: List<Int>) {
        prefs.edit().apply { widgetIds.forEach { remove(it.toString()) } }.apply()
        _chosen.value -= widgetIds.toSet()
    }
}
