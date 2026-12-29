package dev.edgardeleonortega.teloanoto.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.edgardeleonortega.teloanoto.ui.backup.BackupScreen
import dev.edgardeleonortega.teloanoto.ui.editor.EditorScreen
import dev.edgardeleonortega.teloanoto.ui.notes.NotesScreen
import dev.edgardeleonortega.teloanoto.ui.settings.SettingsScreen
import dev.edgardeleonortega.teloanoto.ui.trash.TrashScreen

private const val NOTES = "notes"
private const val SETTINGS = "settings"
private const val TRASH = "trash"
private const val BACKUP = "backup"
private const val NOTE_ID = "id"

@Composable
fun AppNavHost(requestedNote: String?, onRequestHandled: () -> Unit) {
    val nav = rememberNavController()

    fun openNote(id: String) = nav.navigate("note/$id") {
        popUpTo(NOTES)
        launchSingleTop = true
    }

    NavHost(navController = nav, startDestination = NOTES) {
        composable(NOTES) {
            NotesScreen(
                onOpenNote = ::openNote,
                onOpenTrash = { nav.navigate(TRASH) { launchSingleTop = true } },
                onOpenSettings = { nav.navigate(SETTINGS) { launchSingleTop = true } },
            )
        }
        composable(TRASH) { TrashScreen(onBack = { nav.popBackStack(NOTES, inclusive = false) }) }
        composable(SETTINGS) {
            SettingsScreen(
                onBack = { nav.popBackStack(NOTES, inclusive = false) },
                onOpenBackup = { nav.navigate(BACKUP) { launchSingleTop = true } },
            )
        }
        composable(BACKUP) { BackupScreen(onBack = { nav.popBackStack(SETTINGS, inclusive = false) }) }
        composable("note/{$NOTE_ID}") { entry ->
            val id = entry.arguments?.getString(NOTE_ID).orEmpty()
            // popBackStack(NOTES), a plain popBackStack() leaves an empty screen on a double tap.
            EditorScreen(noteId = id, onClose = { nav.popBackStack(NOTES, inclusive = false) })
        }
    }

    // After the NavHost so the graph exists before navigating.
    LaunchedEffect(requestedNote) {
        if (requestedNote != null) {
            openNote(requestedNote)
            onRequestHandled()
        }
    }
}
