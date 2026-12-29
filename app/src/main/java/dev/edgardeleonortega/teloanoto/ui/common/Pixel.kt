package dev.edgardeleonortega.teloanoto.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.domain.NoteType
import dev.edgardeleonortega.teloanoto.domain.Repeat
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcons
import dev.edgardeleonortega.teloanoto.ui.theme.Ink
import dev.edgardeleonortega.teloanoto.ui.theme.Leaf

val NoteType.icon: ImageVector
    get() = when (this) {
        NoteType.NOTE -> PixelIcons.Note
        NoteType.TASKS -> PixelIcons.Tasks
        NoteType.REMINDER -> PixelIcons.Reminder
        NoteType.SHOPPING -> PixelIcons.Shopping
        NoteType.DIARY -> PixelIcons.Diary
        NoteType.PASSWORDS -> PixelIcons.Lock
    }

val NoteType.labelRes: Int
    get() = when (this) {
        NoteType.NOTE -> R.string.type_note
        NoteType.TASKS -> R.string.type_tasks
        NoteType.REMINDER -> R.string.type_reminder
        NoteType.SHOPPING -> R.string.type_shopping
        NoteType.DIARY -> R.string.type_diary
        NoteType.PASSWORDS -> R.string.type_passwords
    }

val NoteType.descriptionRes: Int
    get() = when (this) {
        NoteType.NOTE -> R.string.type_note_desc
        NoteType.TASKS -> R.string.type_tasks_desc
        NoteType.REMINDER -> R.string.type_reminder_desc
        NoteType.SHOPPING -> R.string.type_shopping_desc
        NoteType.DIARY -> R.string.type_diary_desc
        NoteType.PASSWORDS -> R.string.type_passwords_desc
    }

/** Null = doesn't repeat. */
val Repeat?.labelRes: Int
    get() = when (this) {
        null -> R.string.repeat_never
        Repeat.DAILY -> R.string.repeat_daily
        Repeat.WEEKLY -> R.string.repeat_weekly
        Repeat.MONTHLY -> R.string.repeat_monthly
    }

val CardShape = RoundedCornerShape(12.dp)

/** Outlined card. */
@Composable
fun PixelCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val color = MaterialTheme.colorScheme.surfaceContainer
    val border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline)
    val body: @Composable () -> Unit = {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = CardShape, color = color, border = border, content = body)
    } else {
        Surface(modifier = modifier, shape = CardShape, color = color, border = border, content = body)
    }
}

/** Progress bar made of blocks. */
@Composable
fun PixelProgress(done: Int, total: Int, modifier: Modifier = Modifier) {
    val blocks = total.coerceIn(1, 10)
    // Integer division on purpose, it only fills up when everything is done.
    val filled = if (total == 0) 0 else done * blocks / total
    Row(
        modifier = modifier.fillMaxWidth().height(12.dp).background(Ink).padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        repeat(blocks) { i ->
            val color = if (i < filled) Leaf else MaterialTheme.colorScheme.surfaceContainerHighest
            Box(Modifier.weight(1f).fillMaxHeight().background(color))
        }
    }
}

@Composable
fun CheckOption(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelIcon(if (checked) PixelIcons.SelectAll else PixelIcons.CheckboxOff, contentDescription = null, modifier = Modifier.size(24.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** No box, for writing straight on the note. */
@Composable
fun PlainTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    singleLine: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        textStyle = style.copy(color = style.color.takeOrElse { colors.onSurface }),
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        cursorBrush = SolidColor(colors.primary),
        decorationBox = { field ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = style, color = colors.onSurfaceVariant)
                field()
            }
        },
    )
}
