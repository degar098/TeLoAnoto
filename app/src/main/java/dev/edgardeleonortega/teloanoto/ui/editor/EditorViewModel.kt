package dev.edgardeleonortega.teloanoto.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.edgardeleonortega.teloanoto.TeLoAnotoApp
import dev.edgardeleonortega.teloanoto.data.NoteRepository
import dev.edgardeleonortega.teloanoto.data.UnlockResult
import dev.edgardeleonortega.teloanoto.data.export.TextExporter
import dev.edgardeleonortega.teloanoto.domain.DiaryEntries
import dev.edgardeleonortega.teloanoto.domain.NoteText
import dev.edgardeleonortega.teloanoto.domain.NoteType
import dev.edgardeleonortega.teloanoto.domain.PasswordEntries
import dev.edgardeleonortega.teloanoto.domain.PasswordEntry
import dev.edgardeleonortega.teloanoto.domain.Repeat
import dev.edgardeleonortega.teloanoto.domain.ShoppingItem
import dev.edgardeleonortega.teloanoto.domain.ShoppingList
import dev.edgardeleonortega.teloanoto.domain.TaskItem
import dev.edgardeleonortega.teloanoto.domain.TaskList
import dev.edgardeleonortega.teloanoto.domain.TaskNotice
import dev.edgardeleonortega.teloanoto.domain.TextLimits
import dev.edgardeleonortega.teloanoto.domain.limitedTo
import dev.edgardeleonortega.teloanoto.domain.singleLine
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.crypto.SecretKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class LockState { LOCKED, OPENING, OPEN, FAILED, KEY_LOST }

/**
 * Autosaves shortly after typing stops and when the screen is left. Text lives in Compose state so
 * the cursor doesn't jump while typing.
 */
class EditorViewModel(
    private val repository: NoteRepository,
    private val exporter: TextExporter,
    private val noteId: String,
) : ViewModel() {
    /** Null while loading. */
    var type by mutableStateOf<NoteType?>(null)
        private set

    /** e.g. from an old notification */
    var missing by mutableStateOf(false)
        private set
    var title by mutableStateOf("")
        private set
    var body by mutableStateOf("")
        private set
    var remindAt by mutableStateOf<Long?>(null)
        private set
    var repeats by mutableStateOf<Repeat?>(null)
        private set

    /** Task lists only, null = never. */
    var notice by mutableStateOf<TaskNotice?>(null)
        private set
    var pinned by mutableStateOf(false)
        private set
    val items = mutableStateListOf<ShoppingItem>()
    val tasks = mutableStateListOf<TaskItem>()

    /** Only filled while unlocked, same as a diary's [body]. */
    val entries = mutableStateListOf<PasswordEntry>()

    /** [body] is this day's text. */
    var diaryDay: LocalDate by mutableStateOf(LocalDate.now())
        private set

    /** Only filled while unlocked. */
    private val days = mutableStateMapOf<LocalDate, String>()

    private var otherDaysSize = 0
    private var dayChosenOn: LocalDate? = null
    private var createdOn: LocalDate = LocalDate.now()
    var lock by mutableStateOf(LockState.LOCKED)
        private set

    /** Bumped when something doesn't fit, the screen shows a message. */
    var limitHits by mutableIntStateOf(0)
        private set

    private var dataKey: SecretKey? = null
    private var autoUnlock = true
    private var dirty = false

    /** Bumped on every change, to tell if something was typed meanwhile. */
    private var edits = 0
    private var saveJob: Job? = null
    private var nextId = 1_000_000L

    init {
        viewModelScope.launch {
            val note = repository.get(noteId)
            if (note == null) {
                missing = true
                return@launch
            }
            title = note.title
            body = note.body
            remindAt = note.remindAt
            repeats = note.repeats
            notice = note.noticeDays?.let { TaskNotice(it, note.noticeMinutes ?: TaskNotice.DEFAULT_MINUTES) }
            createdOn = Instant.ofEpochMilli(note.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
            pinned = note.isPinned
            if (note.type == NoteType.SHOPPING) items.addAll(ShoppingList.parse(note.body))
            if (note.type == NoteType.TASKS) tasks.addAll(TaskList.parse(note.body))
            type = note.type
        }
    }

    /** The widget may have checked something off, or a reminder may have moved. */
    fun refresh() {
        val type = type ?: return
        if (type != NoteType.SHOPPING && type != NoteType.TASKS && type != NoteType.REMINDER) return
        val seen = edits
        viewModelScope.launch {
            val note = repository.get(noteId) ?: return@launch
            if (edits != seen) return@launch
            remindAt = note.remindAt
            if (type == NoteType.SHOPPING && ShoppingList.encode(items) != note.body) {
                items.clear()
                items.addAll(ShoppingList.parse(note.body))
            }
            if (type == NoteType.TASKS && TaskList.encode(tasks) != note.body) {
                tasks.clear()
                tasks.addAll(TaskList.parse(note.body))
            }
        }
    }

    fun changeTitle(value: String) {
        if (isLocked) return
        title = limited(value.singleLine(), title, TextLimits.TITLE)
        changed()
    }

    fun changeBody(value: String) {
        if (isLocked) return
        body = limited(value, body, TextLimits.BODY)
        changed()
    }

    /** Saved right away, the alarm can't wait for the autosave. */
    fun changeReminder(at: Long?) {
        remindAt = at
        if (at == null) repeats = null
        edits++
        repository.setReminder(noteId, remindAt, repeats)
    }

    fun changeRepeat(value: Repeat?) {
        val at = remindAt ?: return
        val now = System.currentTimeMillis()
        repeats = value
        // If it already went off, start from the next one.
        changeReminder(if (value != null && at <= now) value.next(at, now) else at)
    }

    fun changeNotice(value: TaskNotice?) {
        // Save the list first, the notice depends on its dates.
        flush()
        notice = value
        repository.setTaskNotice(noteId, value)
    }

    /** No PIN needed, it doesn't touch the content. */
    fun togglePin(onLimitReached: () -> Unit) {
        val pin = !pinned
        viewModelScope.launch {
            if (repository.setPinned(noteId, pin)) pinned = pin else onLimitReached()
        }
    }

    // Diary

    fun hasEntry(day: LocalDate): Boolean = !days[day].isNullOrBlank()

    fun lastEntryBefore(day: LocalDate): LocalDate? = days.keys.filter { it < day && hasEntry(it) }.maxOrNull()

    /** No writing in the future, unless there's already something there (wrong phone date). */
    fun canOpenDay(day: LocalDate): Boolean = day <= LocalDate.now() || hasEntry(day)

    fun openDay(day: LocalDate) {
        if (isLocked || !canOpenDay(day)) return
        dayChosenOn = LocalDate.now()
        showDay(day)
    }

    private fun showDay(day: LocalDate) {
        diaryDay = day
        body = days[day].orEmpty()
        otherDaysSize = days.entries.sumOf { if (it.key == day) 0 else DiaryEntries.sizeOf(it.value) }
    }

    fun changeDiary(value: String) {
        if (isLocked) return
        val text = limited(value, body, TextLimits.BODY)
        // Shortening is always fine.
        if (text.length > body.length && otherDaysSize + DiaryEntries.sizeOf(text) > DiaryEntries.MAX_SIZE) {
            limitHits++
            return
        }
        body = text
        days[diaryDay] = text
        changed()
    }

    // Shopping list

    fun addItem(text: String) {
        if (text.isBlank()) return
        if (isFull(items.size, TextLimits.LINES)) return
        items.add(ShoppingItem(nextId++, limited(text.trim(), "", TextLimits.LINE), done = false))
        changed()
    }

    fun changeItem(item: ShoppingItem) {
        val at = items.indexOfFirst { it.id == item.id }
        if (at < 0) return
        items[at] = item.copy(text = limited(item.text, items[at].text, TextLimits.LINE))
        changed()
    }

    fun removeItem(id: Long) {
        items.removeAll { it.id == id }
        changed()
    }

    fun removeDoneItems() {
        items.removeAll { it.done }
        changed()
    }

    // Tasks

    fun addTask(text: String) {
        if (text.isBlank()) return
        if (isFull(tasks.size, TextLimits.LINES)) return
        tasks.add(TaskItem(nextId++, limited(text.trim(), "", TextLimits.LINE), done = false))
        changed()
    }

    fun changeTask(task: TaskItem) {
        val at = tasks.indexOfFirst { it.id == task.id }
        if (at < 0) return
        tasks[at] = task.copy(text = limited(task.text, tasks[at].text, TextLimits.LINE))
        changed()
    }

    fun changeTaskDue(id: Long, due: LocalDate?) {
        tasks.firstOrNull { it.id == id }?.let { changeTask(it.copy(due = due)) }
    }

    fun removeTask(id: Long) {
        tasks.removeAll { it.id == id }
        changed()
    }

    fun removeDoneTasks() {
        tasks.removeAll { it.done }
        changed()
    }

    // Protected notes

    /** Only the first time, so locking doesn't bring the prompt right back. */
    fun takeAutoUnlock(): Boolean = autoUnlock.also { autoUnlock = false }

    /** Call right after the PIN is confirmed. */
    fun unlock() {
        if (lock == LockState.OPEN || lock == LockState.OPENING) return
        lock = LockState.OPENING
        viewModelScope.launch {
            when (val result = repository.unlock(noteId)) {
                is UnlockResult.Open -> {
                    val content = result.content
                    // Years of diary take a moment to parse.
                    val diary = if (type == NoteType.DIARY && content != null) {
                        withContext(Dispatchers.Default) { DiaryEntries.decode(content.toString(Charsets.UTF_8), createdOn) }
                    } else {
                        emptyMap()
                    }
                    // The app may have gone to the background meanwhile, stay locked then.
                    if (lock != LockState.OPENING) return@launch
                    dataKey = result.dataKey
                    if (type == NoteType.PASSWORDS) {
                        entries.clear()
                        if (content != null) entries.addAll(PasswordEntries.decode(content))
                    } else {
                        days.clear()
                        days.putAll(diary)
                        // Same page after a short break, today's otherwise.
                        val today = LocalDate.now()
                        showDay(if (dayChosenOn == today) diaryDay else today)
                    }
                    content?.fill(0)
                    lock = LockState.OPEN
                }
                UnlockResult.KeyLost -> lock = LockState.KEY_LOST
                UnlockResult.Failed -> lock = LockState.FAILED
            }
        }
    }

    fun unlockCancelled() {
        if (lock == LockState.FAILED) lock = LockState.LOCKED
    }

    /** Saves, then drops the content and its key from memory. */
    fun lockNow() {
        if (type?.isProtected != true || lock == LockState.KEY_LOST) return
        flush()
        lock = LockState.LOCKED
        entries.clear()
        body = ""
        days.clear()
        dataKey = null
    }

    // Passwords

    fun addEntry() {
        if (isFull(entries.size, TextLimits.ENTRIES)) return
        entries.add(PasswordEntry(nextId++))
    }

    fun changeEntry(entry: PasswordEntry) {
        val at = entries.indexOfFirst { it.id == entry.id }
        if (at < 0) return
        val old = entries[at]
        entries[at] = entry.copy(
            service = limited(entry.service, old.service, TextLimits.FIELD),
            user = limited(entry.user, old.user, TextLimits.FIELD),
            password = limited(entry.password, old.password, TextLimits.FIELD),
            note = limited(entry.note, old.note, TextLimits.FIELD_NOTE),
        )
        changed()
    }

    fun removeEntry(id: Long) {
        entries.removeAll { it.id == id }
        changed()
    }

    // Limits

    /** The keyboard can send one last change right after locking. */
    private val isLocked: Boolean get() = type?.isProtected == true && lock != LockState.OPEN

    /** Only cuts what's being added, never what was already there. */
    private fun limited(value: String, old: String, max: Int): String {
        val result = value.limitedTo(maxOf(max, old.length))
        if (result.length < value.length) limitHits++
        return result
    }

    private fun isFull(size: Int, max: Int): Boolean {
        if (size < max) return false
        limitHits++
        return true
    }

    // Saving

    private fun changed() {
        dirty = true
        edits++
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(500)
            flush()
        }
    }

    fun flush() {
        if (!dirty) return
        when (type) {
            null -> return
            NoteType.NOTE, NoteType.REMINDER -> repository.save(noteId, title, body)
            NoteType.TASKS -> repository.saveTasks(noteId, title, TaskList.encode(tasks))
            NoteType.SHOPPING -> repository.save(noteId, title, ShoppingList.encode(items))
            NoteType.DIARY -> saveProtected(DiaryEntries.encode(days).toByteArray(Charsets.UTF_8))
            NoteType.PASSWORDS -> saveProtected(PasswordEntries.encode(entries))
        }
        dirty = false
    }

    private fun saveProtected(content: ByteArray) {
        // Locked, nothing on screen to save.
        val key = dataKey ?: return
        repository.saveProtected(noteId, title, content, key)
    }

    /**
     * Exports to Documents. [detail] goes under the title and a diary goes whole, each day under
     * its [dayTitle]. [onDone] gets the file name, null if it failed.
     */
    fun export(detail: String?, fallbackName: String, dayTitle: (LocalDate) -> String, onDone: (fileName: String?) -> Unit) {
        val type = type ?: return
        if (!type.canExport || (type.isProtected && lock != LockState.OPEN)) return
        val content = when (type) {
            NoteType.SHOPPING -> ShoppingList.encode(items)
            NoteType.TASKS -> TaskList.encode(tasks.sortedWith(TaskList.byDueDate))
            NoteType.DIARY -> days.toSortedMap().filterValues { it.isNotBlank() }
                .map { (day, text) -> dayTitle(day) + "\n" + text.trim() }.joinToString("\n\n")
            else -> body
        }
        val text = NoteText.build(type, title, detail, content)
        val name = NoteText.fileName(title, fallbackName)
        viewModelScope.launch {
            val saved = try {
                exporter.save(name, text)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            onDone(saved)
        }
    }

    /** To the trash, unless the content is already lost. */
    fun delete() {
        // Keep what was just typed.
        flush()
        saveJob?.cancel()
        if (lock == LockState.KEY_LOST) repository.deleteForever(listOf(noteId)) else repository.moveToTrash(noteId)
    }

    override fun onCleared() = flush()

    companion object {
        fun factory(noteId: String) = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TeLoAnotoApp).container
                EditorViewModel(container.notes, container.exporter, noteId)
            }
        }
    }
}
