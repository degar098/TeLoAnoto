package dev.edgardeleonortega.teloanoto.ui.editor

import android.text.format.DateFormat
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.unit.dp
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.domain.Repeat
import dev.edgardeleonortega.teloanoto.ui.common.PixelCard
import dev.edgardeleonortega.teloanoto.ui.common.PlainTextField
import dev.edgardeleonortega.teloanoto.ui.common.formatReminder
import dev.edgardeleonortega.teloanoto.ui.common.labelRes
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcons
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon as Icon

@Composable
fun ColumnScope.ReminderEditor(viewModel: EditorViewModel) {
    val context = LocalContext.current
    val permissions = rememberReminderPermissions()
    var picking by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val at = viewModel.remindAt
        PixelCard(Modifier.fillMaxWidth(), onClick = { picking = true }) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(PixelIcons.Reminder, contentDescription = null, modifier = Modifier.size(28.dp))
                Text(
                    if (at == null) stringResource(R.string.reminder_add) else formatReminder(context, at),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (at != null) {
                    IconButton(onClick = { viewModel.changeReminder(null) }) {
                        Icon(PixelIcons.Close, stringResource(R.string.reminder_remove), Modifier.size(20.dp))
                    }
                }
            }
        }
        if (at != null) {
            RepeatOptions(viewModel.repeats, onChange = viewModel::changeRepeat)
            if (at > System.currentTimeMillis()) PermissionWarning(permissions)
        }
        PlainTextField(
            value = viewModel.body,
            onValueChange = viewModel::changeBody,
            placeholder = stringResource(R.string.reminder_hint),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
    }

    if (picking) {
        ReminderPicker(
            initial = viewModel.remindAt,
            onDismiss = { picking = false },
            onPick = { at ->
                picking = false
                viewModel.changeReminder(at)
                permissions.askIfNeeded()
            },
        )
    }
}

@Composable
private fun RepeatOptions(selected: Repeat?, onChange: (Repeat?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        (listOf(null) + Repeat.entries).forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onChange(option) },
                label = { Text(stringResource(option.labelRes)) },
            )
        }
    }
}

/** Day first, then time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderPicker(initial: Long?, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val start = remember {
        val now = ZonedDateTime.now()
        val saved = initial?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()) }
        // New reminders start at the next full hour.
        saved?.takeIf { it.isAfter(now) } ?: now.plusHours(1).withMinute(0)
    }
    // The date picker works in UTC midnights.
    val date = rememberDatePickerState(
        initialSelectedDateMillis = start.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    val time = rememberTimePickerState(
        initialHour = start.hour,
        initialMinute = start.minute,
        is24Hour = DateFormat.is24HourFormat(LocalContext.current),
    )
    var choosingTime by rememberSaveable { mutableStateOf(false) }
    var past by rememberSaveable { mutableStateOf(false) }

    if (!choosingTime) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(onClick = { choosingTime = true }, enabled = date.selectedDateMillis != null) {
                    Text(stringResource(R.string.next))
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        ) {
            DatePicker(state = date)
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.reminder_choose_time)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    TimePicker(state = time)
                    if (past) Text(stringResource(R.string.reminder_past), color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val day: LocalDate = Instant.ofEpochMilli(date.selectedDateMillis ?: return@TextButton)
                            .atZone(ZoneOffset.UTC).toLocalDate()
                        val at = day.atTime(LocalTime.of(time.hour, time.minute))
                            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        if (at > System.currentTimeMillis()) onPick(at) else past = true
                    },
                ) { Text(stringResource(R.string.accept)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    choosingTime = false
                    past = false
                }) { Text(stringResource(R.string.back)) }
            },
        )
    }
}
