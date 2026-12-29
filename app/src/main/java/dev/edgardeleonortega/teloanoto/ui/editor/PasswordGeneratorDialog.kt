package dev.edgardeleonortega.teloanoto.ui.editor

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.domain.PasswordGenerator
import dev.edgardeleonortega.teloanoto.domain.PasswordOptions
import dev.edgardeleonortega.teloanoto.ui.common.CheckOption
import dev.edgardeleonortega.teloanoto.ui.common.PixelCard
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcons
import dev.edgardeleonortega.teloanoto.ui.theme.SecretFontFamily
import kotlinx.coroutines.delay
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon as Icon

/** [replaces]: there's already a password, ask first. */
@Composable
fun PasswordGeneratorDialog(replaces: Boolean, onDismiss: () -> Unit, onUse: (password: String) -> Unit) {
    var options by remember { mutableStateOf(PasswordOptions()) }
    var password by remember { mutableStateOf(PasswordGenerator.generate(options)) }
    var confirming by remember { mutableStateOf(false) }

    fun change(new: PasswordOptions) {
        if (new == options) return
        options = new
        password = PasswordGenerator.generate(new)
    }

    if (confirming) {
        ConfirmDialog(
            title = stringResource(R.string.generator_replace_question),
            body = stringResource(R.string.generator_replace_body),
            confirm = stringResource(R.string.generator_replace),
            // Back to the same password, not a new one.
            onDismiss = { confirming = false },
            onConfirm = { onUse(password) },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.generator_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelCard(Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            password,
                            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = SecretFontFamily),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { password = PasswordGenerator.generate(options) }) {
                            Icon(PixelIcons.Refresh, stringResource(R.string.generator_another), Modifier.size(24.dp))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StepButton(
                        icon = PixelIcons.Remove,
                        label = stringResource(R.string.generator_shorter),
                        enabled = options.length > PasswordGenerator.LENGTHS.first,
                        onStep = { change(options.copy(length = (options.length - 1).coerceIn(PasswordGenerator.LENGTHS))) },
                    )
                    Text(
                        stringResource(R.string.generator_length, options.length),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    StepButton(
                        icon = PixelIcons.Add,
                        label = stringResource(R.string.generator_longer),
                        enabled = options.length < PasswordGenerator.LENGTHS.last,
                        onStep = { change(options.copy(length = (options.length + 1).coerceIn(PasswordGenerator.LENGTHS))) },
                    )
                }
                CheckOption(stringResource(R.string.generator_uppercase), options.uppercase) { change(options.copy(uppercase = it)) }
                CheckOption(stringResource(R.string.generator_digits), options.digits) { change(options.copy(digits = it)) }
                CheckOption(stringResource(R.string.generator_symbols), options.symbols) { change(options.copy(symbols = it)) }
                CheckOption(stringResource(R.string.generator_similar), options.avoidSimilar) { change(options.copy(avoidSimilar = it)) }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (replaces) confirming = true else onUse(password) }) {
                Text(stringResource(R.string.generator_use))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Repeats while held down. */
@Composable
private fun StepButton(icon: ImageVector, label: String, enabled: Boolean, onStep: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val currentOnStep by rememberUpdatedState(onStep)
    var repeated by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (!pressed) return@LaunchedEffect
        repeated = false
        delay(400)
        while (true) {
            repeated = true
            currentOnStep()
            delay(80)
        }
    }
    IconButton(
        // Releasing after a hold also counts as a click, skip it.
        onClick = { if (repeated) repeated = false else currentOnStep() },
        enabled = enabled,
        interactionSource = interactions,
    ) {
        Icon(icon, label, Modifier.size(28.dp))
    }
}
