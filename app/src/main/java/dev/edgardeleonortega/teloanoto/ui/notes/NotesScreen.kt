package dev.edgardeleonortega.teloanoto.ui.notes

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.domain.Note
import dev.edgardeleonortega.teloanoto.domain.NoteType
import dev.edgardeleonortega.teloanoto.domain.ShoppingList
import dev.edgardeleonortega.teloanoto.domain.TaskList
import dev.edgardeleonortega.teloanoto.domain.limitedTo
import dev.edgardeleonortega.teloanoto.ui.common.CardCell
import dev.edgardeleonortega.teloanoto.ui.common.NoteSheet
import dev.edgardeleonortega.teloanoto.ui.common.PixelProgress
import dev.edgardeleonortega.teloanoto.ui.common.formatDate
import dev.edgardeleonortega.teloanoto.ui.common.formatDue
import dev.edgardeleonortega.teloanoto.ui.common.formatReminder
import dev.edgardeleonortega.teloanoto.ui.common.icon
import dev.edgardeleonortega.teloanoto.ui.common.labelRes
import dev.edgardeleonortega.teloanoto.ui.common.ruled
import dev.edgardeleonortega.teloanoto.ui.common.ruledHeight
import dev.edgardeleonortega.teloanoto.ui.common.ruledLines
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcons
import java.time.Instant
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon as Icon

/** Lines shown on a shopping or task card. */
private const val CARD_ITEMS = 4

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    onOpenNote: (id: String) -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: NotesViewModel = viewModel(factory = NotesViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var creating by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val pinLimit = stringResource(R.string.pin_limit, Note.MAX_PINNED)
    fun togglePin(note: Note) = viewModel.togglePin(note, onLimitReached = {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(pinLimit)
        }
    })

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenTrash) { Icon(PixelIcons.Delete, stringResource(R.string.trash)) }
                    IconButton(onClick = onOpenSettings) { Icon(PixelIcons.Settings, stringResource(R.string.settings)) }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(PixelIcons.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.new_note)) },
            )
        },
    ) { padding ->
        val current = state ?: return@Scaffold
        Column(Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize()) {
            if (!current.hasNotes) {
                EmptyNotes(Modifier.weight(1f))
                return@Column
            }
            SearchField(viewModel.query, onChange = { viewModel.query = it })
            TypeFilters(viewModel.filter, onChange = { viewModel.filter = it })
            if (current.notes.isEmpty()) {
                Text(
                    stringResource(R.string.no_results),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                )
            }
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Adaptive(160.dp),
                // Room for the FAB.
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = padding.calculateBottomPadding() + 88.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalItemSpacing = 12.dp,
                modifier = Modifier.fillMaxSize(),
            ) {
                // Section titles only when something is pinned.
                val (pinned, others) = current.notes.partition { it.isPinned }
                if (pinned.isNotEmpty()) {
                    item(key = "pinned", span = StaggeredGridItemSpan.FullLine) {
                        SectionTitle(stringResource(R.string.section_pinned), Modifier.animateItem())
                    }
                    items(pinned, key = { it.id }) { note ->
                        NoteCard(note, { onOpenNote(note.id) }, { togglePin(note) }, Modifier.animateItem())
                    }
                    if (others.isNotEmpty()) {
                        item(key = "others", span = StaggeredGridItemSpan.FullLine) {
                            SectionTitle(stringResource(R.string.section_others), Modifier.animateItem())
                        }
                    }
                }
                items(others, key = { it.id }) { note ->
                    NoteCard(note, { onOpenNote(note.id) }, { togglePin(note) }, Modifier.animateItem())
                }
            }
        }
    }

    if (creating) {
        NewNoteDialog(
            onDismiss = { creating = false },
            onCreate = { title, type ->
                creating = false
                viewModel.create(title, type, onCreated = onOpenNote)
            },
        )
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text(stringResource(R.string.search_notes)) },
        leadingIcon = { Icon(PixelIcons.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(PixelIcons.Close, stringResource(R.string.clear_search), Modifier.size(20.dp))
                }
            }
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    )
}

@Composable
private fun TypeFilters(selected: NoteType?, onChange: (NoteType?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = selected == null,
            onClick = { onChange(null) },
            label = { Text(stringResource(R.string.filter_all)) },
        )
        NoteType.entries.forEach { type ->
            FilterChip(
                selected = selected == type,
                onClick = { onChange(if (selected == type) null else type) },
                label = { Text(stringResource(type.labelRes)) },
                leadingIcon = { Icon(type.icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

/** Long press to pin. */
@Composable
private fun NoteCard(note: Note, onClick: () -> Unit, onTogglePin: () -> Unit, modifier: Modifier = Modifier) {
    var menu by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    Box(modifier) {
        NoteCardContent(
            note = note,
            onClick = onClick,
            onLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                menu = true
            },
        )
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(if (note.isPinned) R.string.unpin_note else R.string.pin_note)) },
                leadingIcon = {
                    Icon(if (note.isPinned) PixelIcons.PinOff else PixelIcons.Pin, contentDescription = null, modifier = Modifier.size(24.dp))
                },
                onClick = {
                    menu = false
                    onTogglePin()
                },
            )
        }
    }
}

@Composable
private fun NoteCardContent(note: Note, onClick: () -> Unit, onLongClick: () -> Unit) {
    NoteSheet(
        type = note.type,
        cell = CardCell,
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        onLongClick = onLongClick,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(note.type.icon, stringResource(note.type.labelRes), Modifier.size(28.dp))
            Text(
                note.title.ifBlank { stringResource(R.string.untitled) },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (note.isPinned) Icon(PixelIcons.Pin, stringResource(R.string.pinned), Modifier.size(18.dp))
        }
        when (note.type) {
            NoteType.NOTE -> if (note.body.isBlank()) {
                MutedText(stringResource(R.string.card_empty))
            } else {
                Text(note.preview(), style = MaterialTheme.typography.bodyMedium, maxLines = 7, overflow = TextOverflow.Ellipsis)
            }
            NoteType.TASKS -> TasksPreview(note)
            NoteType.REMINDER -> ReminderPreview(note)
            NoteType.SHOPPING -> ShoppingPreview(note)
            NoteType.DIARY -> DiaryPreview(note)
            NoteType.PASSWORDS -> {
                Text("••••••••", style = MaterialTheme.typography.titleMedium)
                MutedText(stringResource(R.string.card_protected))
            }
        }
    }
}

/** Measuring a very long text for a few lines slows the list down. */
private fun Note.preview() = body.trimStart().limitedTo(400).trimEnd()

@Composable
private fun ReminderPreview(note: Note) {
    if (note.body.isNotBlank()) {
        Text(note.preview(), style = MaterialTheme.typography.bodyMedium, maxLines = 5, overflow = TextOverflow.Ellipsis)
    } else if (note.remindAt == null) {
        MutedText(stringResource(R.string.card_empty))
    }
    if (note.remindAt != null) {
        val past = note.repeats == null && note.remindAt <= System.currentTimeMillis()
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(PixelIcons.History, contentDescription = null, modifier = Modifier.size(16.dp))
            MutedText(
                formatReminder(LocalContext.current, note.remindAt),
                decoration = if (past) TextDecoration.LineThrough else null,
            )
        }
        if (note.repeats != null) MutedText(stringResource(note.repeats.labelRes))
    }
}

@Composable
private fun DiaryPreview(note: Note) {
    // Last edit, the text itself is encrypted.
    MutedText(formatDate(LocalContext.current, Instant.ofEpochMilli(note.updatedAt).atZone(ZoneId.systemDefault()).toLocalDate()))
    val style = MaterialTheme.typography.bodySmall
    Text(
        stringResource(R.string.card_protected),
        style = style.ruled(style.ruledHeight),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        minLines = 3,
        modifier = Modifier.fillMaxWidth().ruledLines(style.ruledHeight),
    )
}

private class CheckLine(val text: String, val done: Boolean, val due: LocalDate? = null)

@Composable
private fun ShoppingPreview(note: Note) {
    val lines = remember(note.body) { ShoppingList.parse(note.body).map { CheckLine(it.text, it.done) } }
    ChecklistPreview(lines)
}

@Composable
private fun TasksPreview(note: Note) {
    val lines = remember(note.body) {
        TaskList.parse(note.body).sortedWith(TaskList.byDueDate).map { CheckLine(it.text, it.done, it.due) }
    }
    ChecklistPreview(lines)
}

@Composable
private fun ChecklistPreview(lines: List<CheckLine>) {
    if (lines.isEmpty()) {
        MutedText(stringResource(R.string.card_empty))
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Pending first.
        lines.sortedBy { it.done }.take(CARD_ITEMS).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    if (line.done) PixelIcons.SelectAll else PixelIcons.CheckboxOff,
                    contentDescription = null,
                    modifier = Modifier.padding(top = 2.dp).size(16.dp),
                )
                Column {
                    Text(
                        line.text,
                        style = MaterialTheme.typography.bodyMedium,
                        textDecoration = if (line.done) TextDecoration.LineThrough else null,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (line.due != null && !line.done) {
                        Text(
                            formatDue(LocalContext.current, line.due),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.run { if (line.due < LocalDate.now()) error else onSurfaceVariant },
                        )
                    }
                }
            }
        }
        if (lines.size > CARD_ITEMS) MutedText(stringResource(R.string.card_more_items, lines.size - CARD_ITEMS))
    }
    val done = lines.count { it.done }
    PixelProgress(done = done, total = lines.size)
    MutedText(stringResource(R.string.card_progress, done, lines.size))
}

@Composable
private fun MutedText(text: String, decoration: TextDecoration? = null) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textDecoration = decoration,
    )
}

@Composable
private fun EmptyNotes(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Icon(PixelIcons.Document, contentDescription = null, modifier = Modifier.size(72.dp))
        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
