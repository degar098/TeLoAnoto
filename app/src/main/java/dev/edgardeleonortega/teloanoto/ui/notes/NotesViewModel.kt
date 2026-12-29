package dev.edgardeleonortega.teloanoto.ui.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.edgardeleonortega.teloanoto.TeLoAnotoApp
import dev.edgardeleonortega.teloanoto.data.NoteRepository
import dev.edgardeleonortega.teloanoto.domain.Note
import dev.edgardeleonortega.teloanoto.domain.NoteType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Normalizer

/** [hasNotes] is for telling "no notes" from "no matches". */
data class NotesUiState(val notes: List<Note>, val hasNotes: Boolean)

private data class SearchableNote(val note: Note, val text: String)

class NotesViewModel(private val repository: NoteRepository) : ViewModel() {
    var query by mutableStateOf("")
    var filter by mutableStateOf<NoteType?>(null)

    /** Null while loading. */
    val state: StateFlow<NotesUiState?> = combine(
        // Normalized once per change in the notes, not on every keystroke.
        repository.notes.map { notes -> notes.map { SearchableNote(it, "${it.title} ${it.body}".normalized()) } },
        snapshotFlow { query to filter },
    ) { notes, (text, type) ->
        val terms = text.normalized().split(' ').filter { it.isNotBlank() }
        val matching = notes.filter { (note, searchable) ->
            (type == null || note.type == type) && terms.all { it in searchable }
        }
        NotesUiState(matching.map { it.note }, hasNotes = notes.isNotEmpty())
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun togglePin(note: Note, onLimitReached: () -> Unit) {
        viewModelScope.launch { if (!repository.setPinned(note.id, !note.isPinned)) onLimitReached() }
    }

    fun create(title: String, type: NoteType, onCreated: (id: String) -> Unit) {
        viewModelScope.launch { onCreated(repository.create(title.trim(), type)) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { NotesViewModel((this[APPLICATION_KEY] as TeLoAnotoApp).container.notes) }
        }
    }
}

private val Accents = Regex("\\p{Mn}+")

/** So "cafe" finds "Café". */
private fun String.normalized() = Normalizer.normalize(this, Normalizer.Form.NFD).replace(Accents, "").lowercase()
