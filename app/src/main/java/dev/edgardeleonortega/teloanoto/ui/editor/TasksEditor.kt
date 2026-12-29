package dev.edgardeleonortega.teloanoto.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.domain.TaskItem
import dev.edgardeleonortega.teloanoto.domain.TaskList
import dev.edgardeleonortega.teloanoto.domain.singleLine
import dev.edgardeleonortega.teloanoto.ui.common.PixelProgress
import dev.edgardeleonortega.teloanoto.ui.common.PlainTextField
import dev.edgardeleonortega.teloanoto.ui.common.formatDue
import dev.edgardeleonortega.teloanoto.ui.common.formatMinutes
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcons
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon as Icon

/** Pending by due date, finished below. */
@Composable
fun ColumnScope.TasksEditor(viewModel: EditorViewModel) {
    val (done, unsorted) = viewModel.tasks.partition { it.done }
    val pending = unsorted.sortedWith(TaskList.byDueDate)
    var choosingNotice by rememberSaveable { mutableStateOf(false) }
    val permissions = rememberReminderPermissions()
    var dating by remember { mutableStateOf<TaskItem?>(null) }

    if (viewModel.tasks.isNotEmpty()) {
        PixelProgress(done.size, viewModel.tasks.size, Modifier.padding(horizontal = 8.dp, vertical = 8.dp))
    }
    // Pointless until there's a date.
    if (viewModel.notice != null || pending.any { it.due != null }) {
        NoticeRow(viewModel, onClick = { choosingNotice = true })
        if (viewModel.notice != null) PermissionWarning(permissions, Modifier.padding(horizontal = 8.dp))
    }
    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) {
        items(pending, key = { it.id }) { task ->
            TaskRow(task, viewModel, onPickDate = { dating = task }, modifier = Modifier.animateItem())
        }
        if (done.isNotEmpty()) {
            item(key = "done") {
                Row(
                    Modifier.fillMaxWidth().padding(start = 8.dp, top = 12.dp).animateItem(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.tasks_done, done.size),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(onClick = viewModel::removeDoneTasks) { Text(stringResource(R.string.tasks_clear_done)) }
                }
            }
            items(done, key = { it.id }) { task ->
                TaskRow(task, viewModel, onPickDate = { dating = task }, modifier = Modifier.animateItem())
            }
        }
    }
    AddItem(hint = stringResource(R.string.tasks_add_hint), onAdd = viewModel::addTask)

    if (choosingNotice) {
        TaskNoticeDialog(
            initial = viewModel.notice,
            onDismiss = { choosingNotice = false },
            onPick = { notice ->
                choosingNotice = false
                viewModel.changeNotice(notice)
                if (notice != null) permissions.askIfNeeded()
            },
        )
    }
    dating?.let { task ->
        DueDatePicker(
            initial = task.due,
            onDismiss = { dating = null },
            onPick = { due ->
                dating = null
                viewModel.changeTaskDue(task.id, due)
            },
        )
    }
}

@Composable
private fun NoticeRow(viewModel: EditorViewModel, onClick: () -> Unit) {
    val notice = viewModel.notice
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(PixelIcons.Reminder, contentDescription = null, modifier = Modifier.size(20.dp))
        val label = taskNoticeLabel(notice?.days)
        Text(
            if (notice == null) stringResource(R.string.notice_add) else "$label, ${formatMinutes(LocalContext.current, notice.minutes)}",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun TaskRow(task: TaskItem, viewModel: EditorViewModel, onPickDate: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { viewModel.changeTask(task.copy(done = !task.done)) }) {
            if (task.done) {
                Icon(PixelIcons.SelectAll, stringResource(R.string.shopping_unmark))
            } else {
                Icon(PixelIcons.CheckboxOff, stringResource(R.string.tasks_mark))
            }
        }
        Column(Modifier.weight(1f)) {
            PlainTextField(
                value = task.text,
                onValueChange = { viewModel.changeTask(task.copy(text = it.singleLine())) },
                placeholder = "",
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = if (task.done) colors.onSurfaceVariant else colors.onSurface,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null,
                ),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            val due = task.due
            // No need to offer a date once it's done.
            if (due != null || !task.done) {
                val overdue = !task.done && due != null && due < LocalDate.now()
                Row(
                    Modifier.clickable(onClick = onPickDate).padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(PixelIcons.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(
                        if (due == null) stringResource(R.string.tasks_add_date) else formatDue(LocalContext.current, due),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (overdue) colors.error else colors.onSurfaceVariant,
                    )
                }
            }
        }
        IconButton(onClick = { viewModel.removeTask(task.id) }) {
            Icon(PixelIcons.Close, stringResource(R.string.tasks_remove), Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DueDatePicker(initial: LocalDate?, onDismiss: () -> Unit, onPick: (LocalDate?) -> Unit) {
    // The date picker works in UTC midnights.
    val state = rememberDatePickerState(
        initialSelectedDateMillis = (initial ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = state.selectedDateMillis ?: return@TextButton
                    onPick(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                },
                enabled = state.selectedDateMillis != null,
            ) { Text(stringResource(R.string.accept)) }
        },
        dismissButton = {
            Row {
                if (initial != null) {
                    TextButton(onClick = { onPick(null) }) { Text(stringResource(R.string.tasks_remove_date)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    ) {
        DatePicker(state = state)
    }
}
