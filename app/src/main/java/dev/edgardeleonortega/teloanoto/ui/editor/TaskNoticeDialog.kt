package dev.edgardeleonortega.teloanoto.ui.editor

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.domain.TaskNotice
import dev.edgardeleonortega.teloanoto.ui.common.PixelCard
import dev.edgardeleonortega.teloanoto.ui.common.formatMinutes
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcons
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon as Icon

private const val OFF = -1

@Composable
fun taskNoticeLabel(days: Int?): String = when (days) {
    null -> stringResource(R.string.notice_off)
    0 -> stringResource(R.string.notice_same_day)
    1 -> stringResource(R.string.notice_day_before)
    7 -> stringResource(R.string.notice_week_before)
    else -> stringResource(R.string.notice_days_before, days)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskNoticeDialog(initial: TaskNotice?, onDismiss: () -> Unit, onPick: (TaskNotice?) -> Unit) {
    var days by rememberSaveable { mutableIntStateOf(initial?.days ?: OFF) }
    var minutes by rememberSaveable { mutableIntStateOf(initial?.minutes ?: TaskNotice.DEFAULT_MINUTES) }
    var choosingTime by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    if (choosingTime) {
        val time = rememberTimePickerState(minutes / 60, minutes % 60, DateFormat.is24HourFormat(context))
        AlertDialog(
            onDismissRequest = { choosingTime = false },
            title = { Text(stringResource(R.string.reminder_choose_time)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    TimePicker(state = time)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        minutes = time.hour * 60 + time.minute
                        choosingTime = false
                    },
                ) { Text(stringResource(R.string.accept)) }
            },
            dismissButton = { TextButton(onClick = { choosingTime = false }) { Text(stringResource(R.string.back)) } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notice_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                (listOf(OFF) + TaskNotice.DAYS).forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = option == days, role = Role.RadioButton) { days = option }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == days, onClick = null)
                        Text(taskNoticeLabel(option.takeIf { it != OFF }), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (days != OFF) {
                    PixelCard(Modifier.fillMaxWidth().padding(top = 8.dp), onClick = { choosingTime = true }) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(PixelIcons.History, contentDescription = null, modifier = Modifier.size(24.dp))
                            Text(
                                stringResource(R.string.notice_time, formatMinutes(context, minutes)),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(if (days == OFF) null else TaskNotice(days, minutes)) }) {
                Text(stringResource(R.string.accept))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
