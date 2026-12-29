package dev.edgardeleonortega.teloanoto.ui.settings

import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.TeLoAnotoApp
import dev.edgardeleonortega.teloanoto.data.settings.AppearanceStore
import dev.edgardeleonortega.teloanoto.data.settings.FontImport
import dev.edgardeleonortega.teloanoto.i18n.AppLanguage
import dev.edgardeleonortega.teloanoto.i18n.AppLocale
import dev.edgardeleonortega.teloanoto.ui.common.CardShape
import dev.edgardeleonortega.teloanoto.ui.common.PixelCard
import dev.edgardeleonortega.teloanoto.ui.editor.ConfirmDialog
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcons
import dev.edgardeleonortega.teloanoto.ui.theme.AppFont
import dev.edgardeleonortega.teloanoto.ui.theme.Ink
import dev.edgardeleonortega.teloanoto.ui.theme.Leaf
import dev.edgardeleonortega.teloanoto.widget.NoteWidgetUpdater
import kotlinx.coroutines.launch
import dev.edgardeleonortega.teloanoto.ui.icons.PixelIcon as Icon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenBackup: () -> Unit) {
    val context = LocalContext.current
    val appearance = remember { (context.applicationContext as TeLoAnotoApp).container.appearance }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val activity = LocalActivity.current
    val language = remember { AppLocale.current(context) }
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    var choosingLanguage by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<AppFont?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importing = true
            scope.launch {
                val message = when (val result = appearance.importFont(uri)) {
                    is FontImport.Added -> context.getString(R.string.font_added, result.font.name.orEmpty())
                    FontImport.NotAFont -> context.getString(R.string.font_invalid)
                    FontImport.TooBig -> context.getString(R.string.font_too_big)
                    FontImport.Failed -> context.getString(R.string.font_failed)
                }
                importing = false
                snackbar.showSnackbar(message)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(PixelIcons.Back, stringResource(R.string.back)) } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "language-title") { SectionTitle(stringResource(R.string.settings_language)) }
            item(key = "language") {
                PixelCard(Modifier.fillMaxWidth(), onClick = { choosingLanguage = true }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(PixelIcons.Language, contentDescription = null, modifier = Modifier.size(28.dp))
                        Text(language.displayName(), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }

            item(key = "size-title") { SectionTitle(stringResource(R.string.settings_text_size)) }
            item(key = "size") { TextSizeCard(appearance.textSize, onChange = appearance::chooseTextSize) }

            item(key = "font-title") { SectionTitle(stringResource(R.string.settings_font)) }
            items(AppFont.BuiltIn, key = { it.id }) { font ->
                FontRow(font, selected = font.id == appearance.font.id, onSelect = { appearance.chooseFont(font) })
            }

            item(key = "custom-title") { SectionTitle(stringResource(R.string.settings_custom_fonts)) }
            items(appearance.customFonts, key = { it.id }) { font ->
                FontRow(
                    font = font,
                    selected = font.id == appearance.font.id,
                    onSelect = { appearance.chooseFont(font) },
                    onRemove = { removing = font },
                )
            }
            item(key = "import") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // "*/*" because many phones have no MIME type for .ttf. The content is checked
                    // later.
                    Button(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !importing, modifier = Modifier.fillMaxWidth()) {
                        Icon(PixelIcons.Add, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(20.dp))
                        Text(stringResource(R.string.font_import))
                    }
                    Text(
                        stringResource(R.string.font_import_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "backup-title") { SectionTitle(stringResource(R.string.backup)) }
            item(key = "backup") {
                PixelCard(Modifier.fillMaxWidth(), onClick = onOpenBackup) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(PixelIcons.Archive, contentDescription = null, modifier = Modifier.size(28.dp))
                        Column {
                            Text(stringResource(R.string.backup_open), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.backup_open_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item(key = "about-title") { SectionTitle(stringResource(R.string.settings_about)) }
            item(key = "about") {
                PixelCard(Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(PixelIcons.Info, contentDescription = null, modifier = Modifier.size(28.dp))
                        Column {
                            Text("${stringResource(R.string.app_name)} $version", style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.settings_about_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (choosingLanguage) {
        LanguageDialog(
            current = language,
            onDismiss = { choosingLanguage = false },
            onSelect = { selected ->
                choosingLanguage = false
                if (selected != language && activity != null) {
                    AppLocale.change(activity, selected)
                    NoteWidgetUpdater.redraw(context.applicationContext)
                }
            },
        )
    }
    removing?.let { font ->
        ConfirmDialog(
            title = stringResource(R.string.font_remove_question),
            body = stringResource(R.string.font_remove_body, font.name.orEmpty()),
            confirm = stringResource(R.string.delete),
            onDismiss = { removing = null },
            onConfirm = {
                appearance.removeFont(font)
                removing = null
            },
        )
    }
}

@Composable
private fun AppLanguage.displayName(): String =
    if (this == AppLanguage.SYSTEM) stringResource(R.string.language_system) else nativeName

@Composable
private fun LanguageDialog(current: AppLanguage, onDismiss: () -> Unit, onSelect: (AppLanguage) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_language)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                AppLanguage.entries.forEach { language ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = language == current, role = Role.RadioButton) { onSelect(language) }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = language == current, onClick = null)
                        Text(language.displayName(), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun TextSizeCard(percent: Int, onChange: (Int) -> Unit) {
    val sizes = AppearanceStore.SIZES
    val step = sizes.indexOfLast { it <= percent }.coerceAtLeast(0)
    PixelCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.settings_sample), style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onChange(sizes[step - 1]) }, enabled = step > 0) {
                Icon(PixelIcons.LetterSmall, stringResource(R.string.size_smaller), Modifier.size(28.dp))
            }
            Row(
                Modifier.weight(1f).height(16.dp).background(Ink).padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                sizes.indices.forEach { i ->
                    val color = if (i <= step) Leaf else MaterialTheme.colorScheme.surfaceContainerHighest
                    Box(Modifier.weight(1f).fillMaxHeight().background(color))
                }
            }
            IconButton(onClick = { onChange(sizes[step + 1]) }, enabled = step < sizes.lastIndex) {
                Icon(PixelIcons.LetterLarge, stringResource(R.string.size_larger), Modifier.size(28.dp))
            }
        }
        Text(
            stringResource(R.string.size_percent, percent),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Each option is rendered in its own font as a preview. */
@Composable
private fun FontRow(font: AppFont, selected: Boolean, onSelect: () -> Unit, onRemove: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    Surface(
        selected = selected,
        onClick = onSelect,
        shape = CardShape,
        color = if (selected) colors.secondaryContainer else colors.surfaceContainerLow,
        contentColor = if (selected) colors.onSecondaryContainer else colors.onSurface,
        border = BorderStroke(2.dp, if (selected) colors.primary else colors.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                font.name ?: stringResource(R.string.font_system),
                fontFamily = font.family,
                fontSize = 18.sp * font.scale,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            )
            if (selected) Icon(PixelIcons.CheckCircle, contentDescription = null, modifier = Modifier.size(22.dp))
            if (onRemove != null) {
                IconButton(onClick = onRemove) {
                    Icon(PixelIcons.Delete, stringResource(R.string.font_remove), Modifier.size(22.dp))
                }
            }
        }
    }
}
