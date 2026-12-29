package dev.edgardeleonortega.teloanoto.ui.backup

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.data.backup.BackupCrypto
import dev.edgardeleonortega.teloanoto.domain.NoteType
import dev.edgardeleonortega.teloanoto.ui.common.CheckOption
import dev.edgardeleonortega.teloanoto.ui.common.PixelCard
import dev.edgardeleonortega.teloanoto.ui.common.SecureScreen
import dev.edgardeleonortega.teloanoto.ui.common.hasScreenLock
import dev.edgardeleonortega.teloanoto.ui.common.rememberCredentialPrompt
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcons
import dev.edgardeleonortega.teloanoto.ui.theme.SecretFontFamily
import java.time.LocalDate
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon as Icon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(onBack: () -> Unit, viewModel: BackupViewModel = viewModel(factory = BackupViewModel.Factory)) {
    val context = LocalContext.current
    SecureScreen()
    // Leaving halfway would leave a broken file.
    BackHandler(enabled = viewModel.busy) {}

    val askPin = rememberCredentialPrompt(stringResource(R.string.backup_pin_title), viewModel::onPin)
    val waitingPin = viewModel.step == BackupStep.AskPin
    LaunchedEffect(waitingPin) { if (waitingPin) askPin() }

    // Passwords stay out of the saved state, so they're lost if Android kills the app.
    var password by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    var includeDiary by rememberSaveable { mutableStateOf(true) }
    var includePasswords by rememberSaveable { mutableStateOf(false) }
    var restoring by remember { mutableStateOf<Uri?>(null) }

    val createFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null && !BackupCrypto.isStrongEnough(password)) {
            // Killed while the picker was open, the password is gone.
            viewModel.abandon(uri)
        } else if (uri != null) {
            val types = NoteType.entries.filterTo(mutableSetOf()) {
                (it != NoteType.DIARY || includeDiary) && (it != NoteType.PASSWORDS || includePasswords)
            }
            viewModel.create(uri, password, types, context.hasScreenLock())
            password = ""
            repeated = ""
        }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { restoring = it }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.backup)) },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !viewModel.busy) { Icon(PixelIcons.Back, stringResource(R.string.back)) }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PixelCard(Modifier.fillMaxWidth()) {
                Header(PixelIcons.Archive, stringResource(R.string.backup_create))
                Text(stringResource(R.string.backup_create_body), style = MaterialTheme.typography.bodyMedium)
                CheckOption(stringResource(R.string.backup_include_diary), includeDiary) { includeDiary = it }
                CheckOption(stringResource(R.string.backup_include_passwords), includePasswords) { includePasswords = it }
                if (includePasswords) Notice(stringResource(R.string.backup_passwords_warning))

                val strong = BackupCrypto.isStrongEnough(password)
                val matches = password == repeated
                PasswordField(
                    value = password,
                    onChange = { password = it },
                    label = stringResource(R.string.backup_password),
                    help = stringResource(R.string.backup_password_help, BackupCrypto.MIN_PASSWORD),
                    isError = password.isNotEmpty() && !strong,
                )
                PasswordField(
                    value = repeated,
                    onChange = { repeated = it },
                    label = stringResource(R.string.backup_password_repeat),
                    help = if (repeated.isNotEmpty() && !matches) stringResource(R.string.backup_password_mismatch) else null,
                    isError = repeated.isNotEmpty() && !matches,
                )
                Notice(stringResource(R.string.backup_forgotten_warning))
                Button(
                    onClick = { createFile.launch("TeLoAnoto ${LocalDate.now()}.tlabackup") },
                    enabled = strong && matches && !viewModel.busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.backup_create)) }
            }

            PixelCard(Modifier.fillMaxWidth()) {
                Header(PixelIcons.Unarchive, stringResource(R.string.backup_restore))
                Text(stringResource(R.string.backup_restore_body), style = MaterialTheme.typography.bodyMedium)
                Button(
                    // No MIME type for .tlabackup.
                    onClick = { openFile.launch(arrayOf("*/*")) },
                    enabled = !viewModel.busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.backup_choose_file)) }
            }
        }
    }

    restoring?.let { uri ->
        RestoreDialog(
            onDismiss = { restoring = null },
            onRestore = { given ->
                restoring = null
                viewModel.restore(uri, given, context.hasScreenLock())
            },
        )
    }
    StepDialog(viewModel.step, onDismiss = viewModel::dismissResult)
}

@Composable
private fun Header(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp))
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Notice(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(PixelIcons.Error, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun PasswordField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    help: String? = null,
    isError: Boolean = false,
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        supportingText = if (help != null) ({ Text(help) }) else null,
        isError = isError,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = SecretFontFamily),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) PixelIcons.EyeOff else PixelIcons.Eye,
                    stringResource(if (visible) R.string.password_hide else R.string.password_show),
                )
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun RestoreDialog(onDismiss: () -> Unit, onRestore: (password: String) -> Unit) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_restore)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.backup_restore_password))
                PasswordField(password, { password = it }, stringResource(R.string.backup_password))
            }
        },
        confirmButton = {
            TextButton(onClick = { onRestore(password) }, enabled = password.isNotEmpty()) {
                Text(stringResource(R.string.backup_restore_action))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun StepDialog(step: BackupStep, onDismiss: () -> Unit) {
    val title: String
    val body: String
    when (step) {
        BackupStep.Idle, BackupStep.AskPin -> return
        BackupStep.Working -> {
            AlertDialog(
                onDismissRequest = {},
                confirmButton = {},
                text = {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.backup_working))
                    }
                },
            )
            return
        }
        is BackupStep.Created -> {
            title = stringResource(R.string.backup_created)
            val saved = stringResource(R.string.backup_created_body, step.notes)
            body = if (step.unreadable == 0) saved else saved + "\n\n" + stringResource(R.string.backup_unreadable, step.unreadable)
        }
        is BackupStep.Restored -> {
            title = stringResource(R.string.backup_restored)
            body = stringResource(R.string.backup_restored_body, step.added, step.alreadyThere)
        }
        BackupStep.NothingToSave -> {
            title = stringResource(R.string.backup_not_created)
            body = stringResource(R.string.backup_nothing)
        }
        BackupStep.NeedsScreenLock -> {
            title = stringResource(R.string.no_screen_lock_title)
            body = stringResource(R.string.no_screen_lock_body)
        }
        BackupStep.WrongPassword -> {
            title = stringResource(R.string.backup_cannot_open)
            body = stringResource(R.string.backup_wrong_password)
        }
        BackupStep.NotABackup -> {
            title = stringResource(R.string.backup_cannot_open)
            body = stringResource(R.string.backup_invalid)
        }
        BackupStep.Failed -> {
            title = stringResource(R.string.backup_failed)
            body = stringResource(R.string.backup_failed_body)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.accept)) } },
    )
}
