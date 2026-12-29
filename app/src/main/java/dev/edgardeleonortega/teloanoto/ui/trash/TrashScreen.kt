package dev.edgardeleonortega.teloanoto.ui.trash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.TeLoAnotoApp
import dev.edgardeleonortega.teloanoto.data.local.TrashedNote
import dev.edgardeleonortega.teloanoto.domain.Note
import dev.edgardeleonortega.teloanoto.ui.common.PixelCard
import dev.edgardeleonortega.teloanoto.ui.common.hasScreenLock
import dev.edgardeleonortega.teloanoto.ui.common.icon
import dev.edgardeleonortega.teloanoto.ui.common.labelRes
import dev.edgardeleonortega.teloanoto.ui.common.rememberCredentialPrompt
import dev.edgardeleonortega.teloanoto.ui.editor.ConfirmDialog
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcons
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon as Icon

/** Protected notes need the PIN to be restored or deleted. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = remember { (context.applicationContext as TeLoAnotoApp).container.notes }
    val trash by remember { repository.trash }.collectAsState(null)
    var deleting by remember { mutableStateOf<List<TrashedNote>?>(null) }
    LaunchedEffect(Unit) { repository.emptyOldTrash() }

    var afterPin by remember { mutableStateOf<(() -> Unit)?>(null) }
    val askPin = rememberCredentialPrompt(stringResource(R.string.trash_pin_title)) { confirmed ->
        val action = afterPin
        afterPin = null
        if (confirmed) action?.invoke()
    }
    fun withPinIfProtected(notes: List<TrashedNote>, action: () -> Unit) {
        // No screen lock means no PIN to ask for, and the content is already lost.
        if (notes.none { it.type.isProtected } || !context.hasScreenLock()) {
            action()
        } else {
            afterPin = action
            askPin()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.trash)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(PixelIcons.Back, stringResource(R.string.back)) } },
                actions = {
                    val all = trash.orEmpty()
                    if (all.isNotEmpty()) {
                        TextButton(onClick = { deleting = all }) { Text(stringResource(R.string.trash_empty_action)) }
                    }
                },
            )
        },
    ) { padding ->
        val notes = trash ?: return@Scaffold
        if (notes.isEmpty()) {
            EmptyTrash(Modifier.padding(padding))
            return@Scaffold
        }
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "info") {
                Text(
                    stringResource(R.string.trash_info, Note.TRASH_DAYS),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(notes, key = { it.id }) { note ->
                TrashedCard(
                    note = note,
                    onRestore = { withPinIfProtected(listOf(note)) { repository.restoreFromTrash(note.id) } },
                    onDelete = { deleting = listOf(note) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }

    deleting?.let { notes ->
        val single = notes.singleOrNull()
        ConfirmDialog(
            title = stringResource(if (single != null) R.string.trash_delete_question else R.string.trash_empty_question),
            body = if (single != null) {
                stringResource(R.string.trash_delete_body, single.title.ifBlank { stringResource(R.string.untitled) })
            } else {
                stringResource(R.string.trash_empty_body, notes.size)
            },
            confirm = stringResource(R.string.trash_delete),
            onDismiss = { deleting = null },
            onConfirm = {
                deleting = null
                withPinIfProtected(notes) { repository.deleteForever(notes.map { it.id }) }
            },
        )
    }
}

@Composable
private fun TrashedCard(note: TrashedNote, onRestore: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    PixelCard(modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(note.type.icon, contentDescription = null, modifier = Modifier.size(32.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    note.title.ifBlank { stringResource(R.string.untitled) },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(stringResource(note.type.labelRes), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Text(
                    stringResource(R.string.trash_days_left, note.daysLeft()),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDelete) { Text(stringResource(R.string.trash_delete), color = colors.error) }
            TextButton(onClick = onRestore) { Text(stringResource(R.string.trash_restore)) }
        }
    }
}

private const val DAY_MS = 24L * 60 * 60 * 1000

private fun TrashedNote.daysLeft(): Int {
    val left = deletedAt + Note.TRASH_DAYS * DAY_MS - System.currentTimeMillis()
    return ((left + DAY_MS - 1) / DAY_MS).toInt().coerceIn(1, Note.TRASH_DAYS)
}

@Composable
private fun EmptyTrash(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Icon(PixelIcons.Delete, contentDescription = null, modifier = Modifier.size(72.dp))
        Text(stringResource(R.string.trash_nothing), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.trash_info, Note.TRASH_DAYS),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
