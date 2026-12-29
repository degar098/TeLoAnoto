package dev.edgardeleonortega.teloanoto.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.domain.DiaryEntries
import dev.edgardeleonortega.teloanoto.ui.common.PlainTextField
import dev.edgardeleonortega.teloanoto.ui.common.formatDate
import dev.edgardeleonortega.teloanoto.ui.common.formatDay
import dev.edgardeleonortega.teloanoto.ui.common.formatMonth
import dev.edgardeleonortega.teloanoto.ui.common.ruled
import dev.edgardeleonortega.teloanoto.ui.common.ruledHeight
import dev.edgardeleonortega.teloanoto.ui.common.ruledLines
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcons
import dev.edgardeleonortega.teloanoto.ui.theme.Leaf
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon as Icon

/** One page per day. */
@Composable
fun ColumnScope.DiaryEditor(viewModel: EditorViewModel) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val today = LocalDate.now()
    val day = viewModel.diaryDay
    var showCalendar by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { viewModel.openDay(day.minusDays(1)) }) {
            Icon(PixelIcons.Previous, stringResource(R.string.diary_previous), Modifier.size(20.dp))
        }
        Text(
            formatDay(context, day),
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        val hasNext = viewModel.canOpenDay(day.plusDays(1))
        IconButton(onClick = { viewModel.openDay(day.plusDays(1)) }, enabled = hasNext) {
            Icon(PixelIcons.Next, stringResource(R.string.diary_next), Modifier.size(20.dp).alpha(if (hasNext) 1f else 0.3f))
        }
        IconButton(
            onClick = {
                // The keyboard would cover the month.
                focusManager.clearFocus()
                showCalendar = !showCalendar
            },
        ) {
            Icon(PixelIcons.Calendar, stringResource(R.string.diary_calendar), Modifier.size(26.dp))
        }
    }

    if (showCalendar) {
        DiaryCalendar(
            selected = day,
            today = today,
            hasEntry = viewModel::hasEntry,
            canOpen = viewModel::canOpenDay,
            onPick = {
                viewModel.openDay(it)
                showCalendar = false
            },
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
        )
    } else if (viewModel.body.isEmpty()) {
        // An empty page shouldn't look like the diary was lost.
        viewModel.lastEntryBefore(day)?.let { last ->
            TextButton(onClick = { viewModel.openDay(last) }) {
                Text(stringResource(R.string.diary_last_entry, formatDate(context, last)))
            }
        }
    }

    val style = MaterialTheme.typography.bodyLarge
    // New page per day, with its own cursor and scroll.
    if (!showCalendar) key(day) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            PlainTextField(
                value = viewModel.body,
                onValueChange = viewModel::changeDiary,
                placeholder = stringResource(if (day == today) R.string.diary_hint else R.string.diary_hint_past),
                style = style.ruled(style.ruledHeight),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth()
                    // Fill the page so tapping anywhere starts writing.
                    .heightIn(min = maxHeight)
                    .ruledLines(style.ruledHeight)
                    .padding(horizontal = 8.dp),
            )
        }
    }
}

/** Days with an entry get a green mark. */
@Composable
private fun DiaryCalendar(
    selected: LocalDate,
    today: LocalDate,
    hasEntry: (LocalDate) -> Boolean,
    canOpen: (LocalDate) -> Boolean,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    var month by remember { mutableStateOf(YearMonth.from(selected)) }
    val locale = Locale.getDefault()
    val firstDay = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
    val colors = MaterialTheme.colorScheme

    Column(modifier.padding(horizontal = 4.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { month = month.minusMonths(1) }) {
                Icon(PixelIcons.Previous, stringResource(R.string.diary_previous_month), Modifier.size(20.dp))
            }
            Text(
                formatMonth(LocalContext.current, month),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { month = month.plusMonths(1) }) {
                Icon(PixelIcons.Next, stringResource(R.string.diary_next_month), Modifier.size(20.dp))
            }
        }
        Row {
            (0L..6L).forEach { i ->
                Text(
                    firstDay.plus(i).getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        DiaryEntries.weeksOf(month, firstDay).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { date ->
                    if (date == null) {
                        Box(Modifier.weight(1f))
                    } else {
                        val enabled = canOpen(date)
                        Column(
                            Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .background(if (date == selected) colors.primaryContainer else Color.Transparent)
                                .border(2.dp, if (date == today) colors.primary else colors.outlineVariant)
                                .clickable(enabled = enabled) { onPick(date) }
                                .padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                date.dayOfMonth.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (enabled) colors.onSurface else colors.outlineVariant,
                            )
                            // Always there so the numbers line up.
                            Box(Modifier.size(width = 12.dp, height = 4.dp).background(if (hasEntry(date)) Leaf else Color.Transparent))
                        }
                    }
                }
            }
        }
        TextButton(onClick = { onPick(today) }, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(R.string.diary_today))
        }
    }
}
