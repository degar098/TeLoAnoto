package dev.edgardeleonortega.teloanoto.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import dev.edgardeleonortega.teloanoto.MainActivity
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.TeLoAnotoApp
import dev.edgardeleonortega.teloanoto.domain.Note
import dev.edgardeleonortega.teloanoto.i18n.AppLocale
import dev.edgardeleonortega.teloanoto.ui.common.PixelCard
import dev.edgardeleonortega.teloanoto.ui.common.icon
import dev.edgardeleonortega.teloanoto.ui.common.labelRes
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcons
import dev.edgardeleonortega.teloanoto.ui.theme.TeLoAnotoTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon as Icon

/** Picks the widget's note, when adding it or later. */
class WidgetConfigActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Backing out means not adding the widget.
        setResult(RESULT_CANCELED)
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        enableEdgeToEdge()
        val container = (application as TeLoAnotoApp).container
        setContent {
            val appearance = container.appearance
            TeLoAnotoTheme(font = appearance.font, textScale = appearance.textSize / 100f) {
                // No protected notes, a widget can't ask for the PIN.
                val notes by remember { container.notes.notes.map { all -> all.filterNot { it.type.isProtected } } }
                    .collectAsState(null)
                ChooseNoteScreen(
                    notes = notes,
                    onChoose = { choose(widgetId, it) },
                    onOpenApp = {
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
                    },
                    onClose = ::finish,
                )
            }
        }
    }

    private fun choose(widgetId: Int, note: Note) {
        (application as TeLoAnotoApp).container.widgets.choose(widgetId, note.id)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        lifecycleScope.launch {
            try {
                NoteWidget().update(this@WidgetConfigActivity, GlanceAppWidgetManager(this@WidgetConfigActivity).getGlanceIdBy(widgetId))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The launcher may not have placed it yet, it gets drawn when it does.
            }
            finish()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChooseNoteScreen(notes: List<Note>?, onChoose: (Note) -> Unit, onOpenApp: () -> Unit, onClose: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.widget_choose)) },
                navigationIcon = { IconButton(onClick = onClose) { Icon(PixelIcons.Close, stringResource(R.string.cancel)) } },
            )
        },
    ) { padding ->
        if (notes == null) return@Scaffold
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "notice") {
                Text(
                    stringResource(if (notes.isEmpty()) R.string.widget_no_notes else R.string.widget_notice),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (notes.isEmpty()) {
                item(key = "open") { Button(onClick = onOpenApp) { Text(stringResource(R.string.widget_open_app)) } }
            }
            items(notes, key = { it.id }) { note ->
                PixelCard(Modifier.fillMaxWidth(), onClick = { onChoose(note) }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(note.type.icon, contentDescription = null, modifier = Modifier.size(32.dp))
                        Column {
                            Text(
                                note.title.ifBlank { stringResource(R.string.untitled) },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                stringResource(note.type.labelRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
