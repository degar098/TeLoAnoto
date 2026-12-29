package dev.edgardeleonortega.teloanoto.share

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.TeLoAnotoApp
import dev.edgardeleonortega.teloanoto.domain.NoteType
import dev.edgardeleonortega.teloanoto.domain.TextLimits
import dev.edgardeleonortega.teloanoto.domain.limitedTo
import dev.edgardeleonortega.teloanoto.domain.singleLine
import dev.edgardeleonortega.teloanoto.i18n.AppLocale
import dev.edgardeleonortega.teloanoto.ui.theme.TeLoAnotoTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * "Share" from another app, saved as a free note. Any app can open this, so nothing gets saved
 * until the user accepts.
 */
class ShareActivity : ComponentActivity() {
    private var saving = false

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shared = textIn(Intent.EXTRA_TEXT)
        if (intent.action != Intent.ACTION_SEND || shared.isBlank()) {
            toast(R.string.share_no_text)
            finish()
            return
        }
        val text = shared.trim().limitedTo(TextLimits.BODY)
        // Browsers send the page title, otherwise use the first line.
        val title = textIn(Intent.EXTRA_SUBJECT).ifBlank { text.lineSequence().first().limitedTo(60) }
        val appearance = (application as TeLoAnotoApp).container.appearance
        setContent {
            TeLoAnotoTheme(font = appearance.font, textScale = appearance.textSize / 100f) {
                ShareDialog(
                    suggestedTitle = title.singleLine().trim().limitedTo(TextLimits.TITLE),
                    text = text,
                    onDismiss = ::finish,
                    onSave = { save(it, text, shortened = text.length < shared.trim().length) },
                )
            }
        }
    }

    // Extras from an unknown app can throw all kinds of things.
    private fun textIn(extra: String): String =
        runCatching { intent.getCharSequenceExtra(extra)?.toString() }.getOrNull().orEmpty()

    private fun save(title: String, text: String, shortened: Boolean) {
        if (saving) return
        saving = true
        val notes = (application as TeLoAnotoApp).container.notes
        lifecycleScope.launch {
            try {
                notes.create(title.trim(), NoteType.NOTE, text)
                toast(if (shortened) R.string.limit_reached else R.string.share_saved)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                toast(R.string.save_failed)
            }
            finish()
        }
    }

    private fun toast(message: Int) = Toast.makeText(this, getString(message), Toast.LENGTH_LONG).show()
}

@Composable
private fun ShareDialog(suggestedTitle: String, text: String, onDismiss: () -> Unit, onSave: (title: String) -> Unit) {
    var title by rememberSaveable { mutableStateOf(suggestedTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.share_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.singleLine().limitedTo(TextLimits.TITLE) },
                    label = { Text(stringResource(R.string.note_title)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text.limitedTo(400),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(title) }) { Text(stringResource(R.string.share_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
