package dev.edgardeleonortega.teloanoto.ui.backup

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.edgardeleonortega.teloanoto.TeLoAnotoApp
import dev.edgardeleonortega.teloanoto.data.NoteRepository
import dev.edgardeleonortega.teloanoto.data.backup.BackupContent
import dev.edgardeleonortega.teloanoto.data.backup.BackupCrypto
import dev.edgardeleonortega.teloanoto.data.backup.BackupFiles
import dev.edgardeleonortega.teloanoto.data.backup.BackupNote
import dev.edgardeleonortega.teloanoto.data.backup.NotABackupException
import dev.edgardeleonortega.teloanoto.data.backup.WrongPasswordException
import dev.edgardeleonortega.teloanoto.domain.NoteType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface BackupStep {
    data object Idle : BackupStep
    data object Working : BackupStep

    /** Waiting for the PIN. */
    data object AskPin : BackupStep

    /** [unreadable]: protected notes whose key is gone. */
    class Created(val notes: Int, val unreadable: Int) : BackupStep
    class Restored(val added: Int, val alreadyThere: Int) : BackupStep
    data object NothingToSave : BackupStep
    data object NeedsScreenLock : BackupStep
    data object WrongPassword : BackupStep
    data object NotABackup : BackupStep
    data object Failed : BackupStep
}

class BackupViewModel(private val repository: NoteRepository, private val files: BackupFiles) : ViewModel() {
    var step: BackupStep by mutableStateOf(BackupStep.Idle)
        private set

    val busy: Boolean get() = step == BackupStep.Working || step == BackupStep.AskPin

    /** What to run once the PIN is confirmed, and what to clean up if it isn't. */
    private var afterPin: (suspend () -> BackupStep)? = null
    private var unfinishedFile: Uri? = null

    fun create(uri: Uri, password: String, types: Set<NoteType>, hasScreenLock: Boolean) = run {
        unfinishedFile = uri
        val work: suspend () -> BackupStep = {
            // Has to be right after the PIN, the key only works for a few seconds.
            val exported = repository.exportNotes(types)
            if (exported.notes.isEmpty()) {
                discardFile()
                BackupStep.NothingToSave
            } else {
                val file = withContext(Dispatchers.Default) {
                    val plain = BackupContent.encode(exported.notes)
                    BackupCrypto.seal(plain, password).also { plain.fill(0) }
                }
                files.write(uri, file)
                unfinishedFile = null
                BackupStep.Created(exported.notes.size, exported.unreadable)
            }
        }
        withPinIf(repository.hasProtectedNotes(types), hasScreenLock, work)
    }

    /** Nothing to back up, delete the file the picker just created. */
    fun abandon(uri: Uri) = run {
        files.discard(uri)
        BackupStep.Failed
    }

    fun restore(uri: Uri, password: String, hasScreenLock: Boolean) = run {
        val notes: List<BackupNote> = withContext(Dispatchers.Default) {
            val plain = BackupCrypto.open(files.read(uri), password)
            BackupContent.decode(plain).also { plain.fill(0) }
        }
        val plan = repository.planRestore(notes)
        withPinIf(plan.hasProtected, hasScreenLock) {
            repository.restore(plan)
            BackupStep.Restored(added = plan.size, alreadyThere = notes.size - plan.size)
        }
    }

    fun onPin(confirmed: Boolean) {
        val work = afterPin
        if (step != BackupStep.AskPin || work == null) return
        afterPin = null
        run {
            if (confirmed) {
                work()
            } else {
                discardFile()
                BackupStep.Idle
            }
        }
    }

    fun dismissResult() {
        if (!busy) step = BackupStep.Idle
    }

    private suspend fun withPinIf(needed: Boolean, hasScreenLock: Boolean, work: suspend () -> BackupStep): BackupStep = when {
        !needed -> work()
        !hasScreenLock -> {
            discardFile()
            BackupStep.NeedsScreenLock
        }
        else -> {
            afterPin = work
            BackupStep.AskPin
        }
    }

    private suspend fun discardFile() {
        unfinishedFile?.let { files.discard(it) }
        unfinishedFile = null
    }

    private fun run(work: suspend () -> BackupStep) {
        step = BackupStep.Working
        viewModelScope.launch {
            step = try {
                work()
            } catch (e: CancellationException) {
                throw e
            } catch (_: WrongPasswordException) {
                BackupStep.WrongPassword
            } catch (_: NotABackupException) {
                BackupStep.NotABackup
            } catch (_: Exception) {
                discardFile()
                BackupStep.Failed
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TeLoAnotoApp).container
                BackupViewModel(container.notes, container.backupFiles)
            }
        }
    }
}
