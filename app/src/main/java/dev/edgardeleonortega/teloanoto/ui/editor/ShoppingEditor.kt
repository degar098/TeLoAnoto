package dev.edgardeleonortega.teloanoto.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.domain.ShoppingItem
import dev.edgardeleonortega.teloanoto.ui.common.PixelProgress
import dev.edgardeleonortega.teloanoto.ui.common.PlainTextField
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcons
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon as Icon

/** Pending on top, bought below. */
@Composable
fun ColumnScope.ShoppingEditor(viewModel: EditorViewModel) {
    val (done, pending) = viewModel.items.partition { it.done }

    if (viewModel.items.isNotEmpty()) {
        PixelProgress(done.size, viewModel.items.size, Modifier.padding(horizontal = 8.dp, vertical = 8.dp))
    }
    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) {
        items(pending, key = { it.id }) { item -> ItemRow(item, viewModel, Modifier.animateItem()) }
        if (done.isNotEmpty()) {
            item(key = "done") {
                Row(
                    Modifier.fillMaxWidth().padding(start = 8.dp, top = 12.dp).animateItem(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.shopping_done, done.size),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(onClick = viewModel::removeDoneItems) { Text(stringResource(R.string.shopping_clear_done)) }
                }
            }
            items(done, key = { it.id }) { item -> ItemRow(item, viewModel, Modifier.animateItem()) }
        }
    }
    AddItem(hint = stringResource(R.string.shopping_add_hint), onAdd = viewModel::addItem)
}

@Composable
private fun ItemRow(item: ShoppingItem, viewModel: EditorViewModel, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { viewModel.changeItem(item.copy(done = !item.done)) }) {
            if (item.done) {
                Icon(PixelIcons.SelectAll, stringResource(R.string.shopping_unmark))
            } else {
                Icon(PixelIcons.CheckboxOff, stringResource(R.string.shopping_mark))
            }
        }
        PlainTextField(
            value = item.text,
            onValueChange = { viewModel.changeItem(item.copy(text = it)) },
            placeholder = "",
            style = MaterialTheme.typography.bodyLarge.copy(
                color = if (item.done) colors.onSurfaceVariant else colors.onSurface,
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
            ),
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { viewModel.removeItem(item.id) }) {
            Icon(PixelIcons.Close, stringResource(R.string.shopping_remove), Modifier.size(18.dp))
        }
    }
}

/** Stays at the bottom of the list. */
@Composable
internal fun AddItem(hint: String, onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    fun add() {
        onAdd(text)
        text = ""
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        placeholder = { Text(hint) },
        singleLine = true,
        trailingIcon = {
            IconButton(onClick = ::add, enabled = text.isNotBlank()) { Icon(PixelIcons.Add, stringResource(R.string.shopping_add)) }
        },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        // Keep the keyboard open for the next one.
        keyboardActions = KeyboardActions(onDone = { add() }),
        modifier = Modifier.fillMaxWidth().padding(8.dp),
    )
}
