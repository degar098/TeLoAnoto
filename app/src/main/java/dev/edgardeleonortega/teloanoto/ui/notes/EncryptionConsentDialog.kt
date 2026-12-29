package dev.edgardeleonortega.teloanoto.ui.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.domain.NoteType
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcons
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon as Icon

/**
 * How the encryption works, why it asks for the PIN and what can't be recovered. No note until the
 * user accepts.
 */
@Composable
fun EncryptionConsentDialog(type: NoteType, onCancel: () -> Unit, onAccept: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(if (type == NoteType.DIARY) R.string.consent_title_diary else R.string.consent_title_passwords)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Point(PixelIcons.Lock, stringResource(R.string.consent_encryption_title), stringResource(R.string.consent_encryption_body))
                Point(PixelIcons.Info, stringResource(R.string.consent_pin_title), stringResource(R.string.consent_pin_body))
                Point(PixelIcons.Error, stringResource(R.string.consent_loss_title), stringResource(R.string.consent_loss_body))
                Point(PixelIcons.Eye, stringResource(R.string.consent_visible_title), stringResource(R.string.consent_visible_body))
            }
        },
        confirmButton = { TextButton(onClick = onAccept) { Text(stringResource(R.string.consent_accept)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.back)) } },
    )
}

@Composable
private fun Point(icon: ImageVector, title: String, body: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
