package dev.edgardeleonortega.teloanoto.ui.editor

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.ui.common.PlainTextField

@Composable
fun ColumnScope.FreeNoteEditor(viewModel: EditorViewModel) {
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        PlainTextField(
            value = viewModel.body,
            onValueChange = viewModel::changeBody,
            placeholder = stringResource(R.string.note_hint),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                // Fill the sheet so tapping anywhere starts writing.
                .heightIn(min = maxHeight)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
