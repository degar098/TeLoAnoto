package dev.edgardeleonortega.teloanoto.ui.editor

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.domain.Note
import dev.edgardeleonortega.teloanoto.domain.NoteType
import dev.edgardeleonortega.teloanoto.domain.singleLine
import dev.edgardeleonortega.teloanoto.ui.common.EditorCell
import dev.edgardeleonortega.teloanoto.ui.common.NoteSheet
import dev.edgardeleonortega.teloanoto.ui.common.SecureScreen
import dev.edgardeleonortega.teloanoto.ui.common.formatDay
import dev.edgardeleonortega.teloanoto.ui.common.formatReminder
import dev.edgardeleonortega.teloanoto.ui.common.labelRes
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcons
import kotlinx.coroutines.launch
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon as Icon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    noteId: String,
    onClose: () -> Unit,
    viewModel: EditorViewModel = viewModel(key = noteId, factory = EditorViewModel.factory(noteId)),
) {
    val type = viewModel.type
    val snackbar = remember { SnackbarHostState() }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmExport by rememberSaveable { mutableStateOf(false) }
    val activity = LocalActivity.current

    LaunchedEffect(viewModel.missing) { if (viewModel.missing) onClose() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.refresh() }
    // Leaving the app saves and locks. Rotating doesn't count.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.flush()
        if (activity?.isChangingConfigurations != true) {
            viewModel.lockNow()
            // Don't bring back an open dialog after unlocking.
            confirmDelete = false
            confirmExport = false
        }
    }
    val isProtected = type?.isProtected == true
    if (isProtected) SecureScreen()

    val isOpen = type != null && (!isProtected || viewModel.lock == LockState.OPEN)
    // Deleting needs the PIN too, the phone may be unlocked in someone else's hands.
    val canDelete = isOpen || viewModel.lock == LockState.KEY_LOST
    val canExport = isOpen && type?.canExport == true

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel.limitHits) {
        if (viewModel.limitHits > 0) snackbar.showSnackbar(context.getString(R.string.limit_reached))
    }
    fun export() {
        val detail = when (type) {
            NoteType.REMINDER -> viewModel.remindAt?.let { formatReminder(context, it) }
            else -> null
        }
        viewModel.export(detail, fallbackName = context.getString(R.string.untitled), dayTitle = { formatDay(context, it) }) { name ->
            val message = if (name != null) context.getString(R.string.exported, name) else context.getString(R.string.export_failed)
            scope.launch { snackbar.showSnackbar(message) }
        }
    }
    val askStorage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) export() else scope.launch { snackbar.showSnackbar(context.getString(R.string.export_no_permission)) }
    }
    fun startExport() {
        // Only Android 8 and 9 need the permission.
        val allowed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
            context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        if (allowed) export() else askStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { if (type != null) Text(stringResource(type.labelRes)) },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(PixelIcons.Back, stringResource(R.string.back)) }
                },
                actions = {
                    if (type != null) {
                        IconButton(
                            onClick = {
                                viewModel.togglePin(onLimitReached = {
                                    scope.launch {
                                        snackbar.currentSnackbarData?.dismiss()
                                        snackbar.showSnackbar(context.getString(R.string.pin_limit, Note.MAX_PINNED))
                                    }
                                })
                            },
                        ) {
                            Icon(
                                if (viewModel.pinned) PixelIcons.Pin else PixelIcons.PinOff,
                                stringResource(if (viewModel.pinned) R.string.unpin_note else R.string.pin_note),
                            )
                        }
                    }
                    if (isProtected && isOpen) {
                        IconButton(onClick = viewModel::lockNow) { Icon(PixelIcons.Lock, stringResource(R.string.lock_now)) }
                    }
                    if (canExport) {
                        IconButton(onClick = { confirmExport = true }) {
                            Icon(PixelIcons.Download, stringResource(R.string.export_note))
                        }
                    }
                    if (canDelete) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(PixelIcons.Delete, stringResource(R.string.delete_note))
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
            if (type != null) {
                NoteSheet(
                    type = type,
                    cell = EditorCell,
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                ) {
                    if (!isOpen) {
                        LockedNote(viewModel)
                    } else {
                        TitleField(viewModel)
                        when (type) {
                            NoteType.NOTE -> FreeNoteEditor(viewModel)
                            NoteType.TASKS -> TasksEditor(viewModel)
                            NoteType.REMINDER -> ReminderEditor(viewModel)
                            NoteType.SHOPPING -> ShoppingEditor(viewModel)
                            NoteType.DIARY -> DiaryEditor(viewModel)
                            NoteType.PASSWORDS -> PasswordsEditor(viewModel, snackbar)
                        }
                    }
                }
            }
        }
    }

    if (confirmExport && canExport) {
        ConfirmDialog(
            // The exported diary isn't encrypted anymore, say so.
            title = stringResource(if (isProtected) R.string.export_diary_question else R.string.export_question),
            body = stringResource(if (isProtected) R.string.export_diary_body else R.string.export_body),
            confirm = stringResource(R.string.export),
            confirmColor = if (isProtected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            onDismiss = { confirmExport = false },
            onConfirm = {
                confirmExport = false
                startExport()
            },
        )
    }

    if (confirmDelete && canDelete) {
        val lost = viewModel.lock == LockState.KEY_LOST
        ConfirmDialog(
            title = stringResource(if (lost) R.string.trash_delete_question else R.string.delete_note_question),
            body = if (lost) {
                stringResource(R.string.trash_delete_body, viewModel.title.ifBlank { stringResource(R.string.untitled) })
            } else stringResource(
                when (type) {
                    NoteType.TASKS -> R.string.delete_tasks_body
                    NoteType.REMINDER -> R.string.delete_reminder_body
                    NoteType.SHOPPING -> R.string.delete_shopping_body
                    NoteType.PASSWORDS -> R.string.delete_passwords_body
                    // Free note and diary.
                    else -> R.string.delete_text_body
                },
                viewModel.title.ifBlank { stringResource(R.string.untitled) },
                Note.TRASH_DAYS,
            ),
            confirm = stringResource(R.string.delete),
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                viewModel.delete()
                onClose()
            },
        )
    }
}

/** The pencil turns into a check mark while editing. */
@Composable
private fun TitleField(viewModel: EditorViewModel) {
    // TextFieldValue so the pencil can put the cursor at the end.
    var field by remember { mutableStateOf(TextFieldValue(viewModel.title)) }
    var editing by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.headlineSmall

    Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            value = field,
            onValueChange = {
                field = it.copy(text = it.text.singleLine())
                if (field.text != viewModel.title) {
                    viewModel.changeTitle(field.text)
                    // Over the limit, it got cut.
                    if (field.text != viewModel.title) field = field.copy(text = viewModel.title)
                }
            },
            textStyle = style.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            decorationBox = { text ->
                Box {
                    if (field.text.isEmpty()) {
                        Text(stringResource(R.string.title_hint), style = style, color = colors.onSurfaceVariant)
                    }
                    text()
                }
            },
            // As wide as the text so the pencil stays next to it.
            modifier = Modifier
                .weight(1f, fill = false)
                .focusRequester(focus)
                .onFocusChanged { editing = it.isFocused },
        )
        IconButton(
            onClick = {
                if (editing) {
                    focusManager.clearFocus()
                } else {
                    field = field.copy(selection = TextRange(field.text.length))
                    focus.requestFocus()
                    keyboard?.show()
                }
            },
        ) {
            Icon(
                if (editing) PixelIcons.CheckCircle else PixelIcons.Rename,
                stringResource(if (editing) R.string.title_done else R.string.title_edit),
                Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirm: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmColor: Color = MaterialTheme.colorScheme.error,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirm, color = confirmColor) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
