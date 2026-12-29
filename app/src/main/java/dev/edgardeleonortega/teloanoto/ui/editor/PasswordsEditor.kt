package dev.edgardeleonortega.teloanoto.ui.editor

import android.content.Context
import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.data.security.SecretClipboard
import dev.edgardeleonortega.teloanoto.domain.PasswordEntry
import dev.edgardeleonortega.teloanoto.ui.common.PixelCard
import dev.edgardeleonortega.teloanoto.ui.common.hasScreenLock
import dev.edgardeleonortega.teloanoto.ui.common.rememberCredentialPrompt
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcons
import dev.edgardeleonortega.teloanoto.ui.theme.SecretFontFamily
import kotlinx.coroutines.launch
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon as Icon

/** Shown until the PIN is confirmed. */
@Composable
fun ColumnScope.LockedNote(viewModel: EditorViewModel) {
    val context = LocalContext.current
    var hasLock by remember { mutableStateOf(context.hasScreenLock()) }
    // Also after setting up a PIN in Settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hasLock = context.hasScreenLock() }

    val askPin = rememberCredentialPrompt(stringResource(R.string.unlock_prompt_title)) { confirmed ->
        if (confirmed) viewModel.unlock() else viewModel.unlockCancelled()
    }
    // Asks on its own when opening the note. After locking, wait for the button.
    LaunchedEffect(Unit) {
        if (viewModel.takeAutoUnlock() && hasLock) askPin()
    }

    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        when {
            viewModel.lock == LockState.KEY_LOST -> {
                Message(
                    icon = PixelIcons.Error,
                    title = stringResource(R.string.key_lost_title),
                    body = stringResource(R.string.key_lost_body),
                )
                // Deleting is final, give it another chance first.
                if (hasLock) Button(onClick = askPin) { Text(stringResource(R.string.try_again)) }
            }
            !hasLock -> {
                Message(
                    icon = PixelIcons.Error,
                    title = stringResource(R.string.no_screen_lock_title),
                    body = stringResource(R.string.no_screen_lock_body),
                )
                Button(onClick = { context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }) {
                    Text(stringResource(R.string.open_settings))
                }
            }
            else -> {
                Message(
                    icon = PixelIcons.Lock,
                    title = viewModel.title.ifBlank { stringResource(R.string.unlock_title) },
                    body = stringResource(R.string.unlock_body),
                )
                if (viewModel.lock == LockState.FAILED) {
                    Text(
                        stringResource(R.string.unlock_failed),
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }
                Button(onClick = askPin, enabled = viewModel.lock != LockState.OPENING) {
                    Text(stringResource(R.string.unlock))
                }
                Text(
                    stringResource(R.string.unlock_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun Message(icon: ImageVector, title: String, body: String) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(72.dp))
    Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    Text(body, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
}

@Composable
fun ColumnScope.PasswordsEditor(viewModel: EditorViewModel, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val passwordCopied = stringResource(R.string.password_copied)
    val userCopied = stringResource(R.string.user_copied)
    var removing by remember { mutableStateOf<PasswordEntry?>(null) }
    var generatingFor by remember { mutableStateOf<Long?>(null) }

    fun copy(text: String, message: String) {
        SecretClipboard.copy(context, text)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }

    // Copying from the text menu gets the same protection as the button.
    val systemClipboard = LocalClipboardManager.current
    val secretClipboard = remember(context, systemClipboard) { SecretClipboardManager(context, systemClipboard) }

    CompositionLocalProvider(LocalClipboardManager provides secretClipboard) {
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (viewModel.entries.isEmpty()) {
                item(key = "empty") {
                    Text(stringResource(R.string.passwords_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(viewModel.entries, key = { it.id }) { entry ->
                EntryCard(
                    entry = entry,
                    onChange = viewModel::changeEntry,
                    onCopyUser = { copy(entry.user, userCopied) },
                    onCopyPassword = { copy(entry.password, passwordCopied) },
                    onGenerate = { generatingFor = entry.id },
                    onRemove = { if (entry.isBlank) viewModel.removeEntry(entry.id) else removing = entry },
                    modifier = Modifier.animateItem(),
                )
            }
            item(key = "add") {
                Button(onClick = viewModel::addEntry, modifier = Modifier.fillMaxWidth().animateItem()) {
                    Icon(PixelIcons.Add, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(20.dp))
                    Text(stringResource(R.string.password_add))
                }
            }
        }
    }

    viewModel.entries.firstOrNull { it.id == generatingFor }?.let { entry ->
        PasswordGeneratorDialog(
            replaces = entry.password.isNotEmpty(),
            onDismiss = { generatingFor = null },
            onUse = { password ->
                viewModel.changeEntry(entry.copy(password = password))
                generatingFor = null
            },
        )
    }

    removing?.let { entry ->
        ConfirmDialog(
            title = stringResource(R.string.password_remove_question),
            body = entry.service.ifBlank { stringResource(R.string.cannot_undo) },
            confirm = stringResource(R.string.delete),
            onDismiss = { removing = null },
            onConfirm = {
                viewModel.removeEntry(entry.id)
                removing = null
            },
        )
    }
}

/** Marks everything copied as sensitive, see [SecretClipboard]. */
private class SecretClipboardManager(private val context: Context, system: ClipboardManager) : ClipboardManager by system {
    override fun setText(annotatedString: AnnotatedString) = SecretClipboard.copy(context, annotatedString.text)
}

@Composable
private fun EntryCard(
    entry: PasswordEntry,
    onChange: (PasswordEntry) -> Unit,
    onCopyUser: () -> Unit,
    onCopyPassword: () -> Unit,
    onGenerate: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Hidden by default, except a new entry that's still empty.
    var visible by remember(entry.id) { mutableStateOf(entry.password.isEmpty()) }

    PixelCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Field(
                value = entry.service,
                onChange = { onChange(entry.copy(service = it)) },
                label = stringResource(R.string.password_service),
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onRemove) { Icon(PixelIcons.Delete, stringResource(R.string.password_remove)) }
        }
        Field(
            value = entry.user,
            onChange = { onChange(entry.copy(user = it)) },
            label = stringResource(R.string.password_user),
            keyboard = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Email),
            trailing = {
                IconButton(onClick = onCopyUser, enabled = entry.user.isNotEmpty()) {
                    Icon(PixelIcons.Copy, stringResource(R.string.user_copy), Modifier.size(20.dp))
                }
            },
        )
        Field(
            value = entry.password,
            onChange = { onChange(entry.copy(password = it)) },
            label = stringResource(R.string.password_password),
            // This also keeps the keyboard from learning it.
            keyboard = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = SecretFontFamily),
            transformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            trailing = {
                Row {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            if (visible) PixelIcons.EyeOff else PixelIcons.Eye,
                            stringResource(if (visible) R.string.password_hide else R.string.password_show),
                        )
                    }
                    IconButton(onClick = onCopyPassword, enabled = entry.password.isNotEmpty()) {
                        Icon(PixelIcons.Copy, stringResource(R.string.password_copy), Modifier.size(20.dp))
                    }
                }
            },
        )
        TextButton(onClick = onGenerate) {
            Icon(PixelIcons.Refresh, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(20.dp))
            Text(stringResource(R.string.generator_open))
        }
        Field(
            value = entry.note,
            onChange = { onChange(entry.copy(note = it)) },
            label = stringResource(R.string.password_note),
            keyboard = KeyboardOptions(autoCorrectEnabled = false),
            singleLine = false,
        )
    }
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    keyboard: KeyboardOptions,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    transformation: VisualTransformation = VisualTransformation.None,
    singleLine: Boolean = true,
    trailing: @Composable (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        textStyle = style,
        singleLine = singleLine,
        visualTransformation = transformation,
        keyboardOptions = keyboard,
        trailingIcon = trailing,
        modifier = modifier.fillMaxWidth(),
    )
}
