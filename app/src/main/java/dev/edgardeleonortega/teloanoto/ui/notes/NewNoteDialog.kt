package dev.edgardeleonortega.teloanoto.ui.notes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.domain.NoteType
import dev.edgardeleonortega.teloanoto.ui.common.CardShape
import dev.edgardeleonortega.teloanoto.ui.common.descriptionRes
import dev.edgardeleonortega.teloanoto.ui.common.icon
import dev.edgardeleonortega.teloanoto.ui.common.labelRes
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon as Icon

/** Protected types go through [EncryptionConsentDialog] first. */
@Composable
fun NewNoteDialog(onDismiss: () -> Unit, onCreate: (title: String, type: NoteType) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf<NoteType?>(null) }

    var explaining by rememberSaveable { mutableStateOf(false) }

    val chosen = type
    if (explaining && chosen != null) {
        // Going back keeps the form as it was.
        EncryptionConsentDialog(
            type = chosen,
            onCancel = { explaining = false },
            onAccept = { onCreate(title, chosen) },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_note)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.note_title)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.note_type),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NoteType.entries.forEach { option ->
                        TypeOption(option, selected = type == option, onClick = { type = option })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { type?.let { if (it.isProtected) explaining = true else onCreate(title, it) } },
                enabled = title.isNotBlank() && type != null,
            ) {
                Text(stringResource(R.string.create))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun TypeOption(type: NoteType, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        selected = selected,
        onClick = onClick,
        shape = CardShape,
        color = if (selected) colors.secondaryContainer else colors.surfaceContainerLow,
        contentColor = if (selected) colors.onSecondaryContainer else colors.onSurface,
        border = BorderStroke(2.dp, if (selected) colors.primary else colors.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(type.icon, contentDescription = null, modifier = Modifier.size(32.dp))
            Column {
                Text(stringResource(type.labelRes), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(type.descriptionRes), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
