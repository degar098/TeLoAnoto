package dev.edgardeleonortega.teloanoto.data

import android.util.Log
import dev.edgardeleonortega.teloanoto.data.backup.BackupNote
import dev.edgardeleonortega.teloanoto.data.local.NoteDao
import dev.edgardeleonortega.teloanoto.data.local.NoteEntity
import dev.edgardeleonortega.teloanoto.data.local.TrashedNote
import dev.edgardeleonortega.teloanoto.data.reminders.ReminderScheduler
import dev.edgardeleonortega.teloanoto.data.security.KeyLostException
import dev.edgardeleonortega.teloanoto.data.security.PasswordVault
import dev.edgardeleonortega.teloanoto.domain.Note
import dev.edgardeleonortega.teloanoto.domain.NoteType
import dev.edgardeleonortega.teloanoto.domain.Repeat
import dev.edgardeleonortega.teloanoto.domain.ShoppingList
import dev.edgardeleonortega.teloanoto.domain.TaskList
import dev.edgardeleonortega.teloanoto.domain.TaskNotice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.crypto.SecretKey

sealed interface UnlockResult {
    /** [content] is null when nothing has been written yet. */
    class Open(val dataKey: SecretKey, val content: ByteArray?) : UnlockResult

    /** The content is gone for good. */
    data object KeyLost : UnlockResult

    /** Anything else, worth another try. */
    data object Failed : UnlockResult
}

class DueAlarm(val noteId: String, val title: String, val text: String)

/** Backup notes that aren't here, and the ones sitting in the trash. */
class RestorePlan(val missing: List<BackupNote>, val trashed: List<BackupNote>) {
    val size: Int get() = missing.size + trashed.size
    val hasProtected: Boolean get() = (missing + trashed).any { it.type.isProtected }
}

/** [unreadable]: protected notes skipped because their key is gone. */
class ExportedNotes(val notes: List<BackupNote>, val unreadable: Int)

/**
 * Runs one operation at a time, in call order, in its own scope so leaving the editor never cuts a
 * save short.
 */
class NoteRepository(
    private val dao: NoteDao,
    private val vault: PasswordVault,
    private val reminders: ReminderScheduler,
    /** e.g. no space left */
    private val onWriteFailed: () -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queue = Mutex()

    val notes: Flow<List<Note>> = dao.observeAll()
    val trash: Flow<List<TrashedNote>> = dao.observeTrash()

    suspend fun get(id: String): Note? = enqueue { dao.get(id) }.await()

    suspend fun create(title: String, type: NoteType, body: String = ""): String = enqueue {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        dao.insert(NoteEntity(id = id, type = type, title = title, body = body, createdAt = now, updatedAt = now))
        id
    }.await()

    fun save(id: String, title: String, body: String) = enqueueWrite {
        dao.updateText(id, title, body, System.currentTimeMillis())
    }

    fun saveTasks(id: String, title: String, body: String) = enqueueWrite { writeTasks(id, title, body) }

    private suspend fun writeTasks(id: String, title: String, body: String) {
        val now = System.currentTimeMillis()
        val old = dao.entity(id) ?: return
        dao.updateText(id, title, body, now)
        if (old.noticeDays == null) return
        // Don't fire for tasks added past their notice time. If Android is just delivering one
        // late, keep it.
        val late = nextNotice(old)?.let { it <= now } == true
        if (!late) dao.setAlarm(id, old.remindAt, old.reminded, old.snoozeUntil, noticedAt = now)
        arm(id)
    }

    /** From the widget. */
    suspend fun setDone(id: String, index: Int, text: String, done: Boolean) = enqueue {
        val note = dao.get(id) ?: return@enqueue
        if (note.type == NoteType.SHOPPING) {
            val body = ShoppingList.withDone(note.body, index, text, done)
            if (body != note.body) dao.updateText(id, note.title, body, System.currentTimeMillis())
        } else if (note.type == NoteType.TASKS) {
            val body = TaskList.withDone(note.body, index, text, done)
            if (body != note.body) writeTasks(id, note.title, body)
        }
    }.await()

    // Reminders and task notices

    fun setReminder(id: String, remindAt: Long?, repeats: Repeat?) = enqueueWrite {
        val now = System.currentTimeMillis()
        dao.setReminder(id, remindAt, repeats, reminded = remindAt != null && remindAt <= now, updatedAt = now)
        arm(id)
    }

    fun setTaskNotice(id: String, notice: TaskNotice?) = enqueueWrite {
        dao.setTaskNotice(id, notice?.days, notice?.minutes, noticedAt = System.currentTimeMillis())
        arm(id)
    }

    suspend fun snooze(id: String, until: Long) = enqueue {
        val note = dao.entity(id) ?: return@enqueue
        dao.setAlarm(id, note.remindAt, note.reminded, snoozeUntil = until, noticedAt = note.noticedAt)
        arm(id)
    }.await()

    /** Marks it as given. Null if there's nothing to show anymore. */
    suspend fun takeDueAlarm(id: String): DueAlarm? = enqueue {
        val note = dao.entity(id) ?: return@enqueue null
        val now = System.currentTimeMillis()
        // A minute of slack in case the clock was adjusted.
        val limit = now + 60_000
        val snoozed = note.snoozeUntil != null && note.snoozeUntil <= limit
        val remindAt = note.remindAt
        val reminder = remindAt != null && !note.reminded && remindAt <= limit
        val notice = nextNotice(note)?.takeIf { it <= limit }
        if (snoozed || reminder || notice != null) {
            val repeats = note.repeats
            dao.setAlarm(
                id,
                remindAt = if (reminder && repeats != null) repeats.next(note.repeatFrom ?: remindAt, maxOf(now, remindAt)) else remindAt,
                reminded = note.reminded || (reminder && repeats == null),
                snoozeUntil = if (snoozed) null else note.snoozeUntil,
                noticedAt = if (notice != null) maxOf(now, notice) else note.noticedAt,
            )
        }
        arm(id)
        val text = if (note.type == NoteType.TASKS) {
            val tasks = noticeOf(note)?.due(TaskList.parse(note.body), limit).orEmpty()
            // All done in the meantime.
            if (tasks.isEmpty()) return@enqueue null
            tasks.joinToString("\n") { it.text }
        } else {
            note.body
        }
        if (snoozed || reminder || notice != null) DueAlarm(id, note.title, text) else null
    }.await()

    /** Anything missed while the phone was off goes off now. */
    suspend fun rescheduleReminders() = enqueue {
        dao.withAlarms().forEach { arm(it) }
    }.await()

    private suspend fun arm(id: String) {
        val note = dao.entity(id)
        if (note != null) arm(note) else reminders.cancel(id)
    }

    /** One alarm per note, for whatever comes first. */
    private fun arm(note: NoteEntity) {
        val next = listOfNotNull(note.snoozeUntil, note.remindAt.takeIf { !note.reminded }, nextNotice(note)).minOrNull()
        if (next != null) reminders.schedule(note.id, next) else reminders.cancel(note.id)
    }

    private fun noticeOf(note: NoteEntity): TaskNotice? =
        if (note.type != NoteType.TASKS) null else note.noticeDays?.let { TaskNotice(it, note.noticeMinutes ?: TaskNotice.DEFAULT_MINUTES) }

    private fun nextNotice(note: NoteEntity): Long? =
        noticeOf(note)?.next(TaskList.parse(note.body), after = note.noticedAt ?: System.currentTimeMillis())

    // Trash

    fun moveToTrash(id: String) = enqueueWrite {
        reminders.clear(id)
        dao.trash(id, System.currentTimeMillis())
    }

    fun restoreFromTrash(id: String) = enqueueWrite { untrash(id) }

    private suspend fun untrash(id: String) {
        dao.untrash(id)
        val note = dao.entity(id) ?: return
        val now = System.currentTimeMillis()
        // Don't fire what passed while it was in the trash.
        val passed = note.remindAt != null && note.remindAt <= now
        dao.setAlarm(
            id,
            remindAt = if (passed && note.repeats != null) note.repeats.next(note.repeatFrom ?: note.remindAt!!, now) else note.remindAt,
            reminded = note.reminded || (passed && note.repeats == null),
            snoozeUntil = null,
            noticedAt = now,
        )
        arm(id)
    }

    fun deleteForever(ids: List<String>) = enqueueWrite { ids.forEach { erase(it) } }

    suspend fun emptyOldTrash() = enqueue {
        val limit = System.currentTimeMillis() - Note.TRASH_DAYS * 24L * 60 * 60 * 1000
        dao.trashedBefore(limit).forEach { erase(it) }
    }.await()

    private suspend fun erase(id: String) {
        reminders.clear(id)
        dao.delete(id)
        // No-op for notes without a key.
        runCatching { vault.destroy(id) }
    }

    /** Encrypts [content], then wipes it. */
    fun saveProtected(id: String, title: String, content: ByteArray, dataKey: SecretKey) = enqueueWrite {
        val secret = vault.encrypt(dataKey, id, content)
        content.fill(0)
        dao.updateSecret(id, title, secret, System.currentTimeMillis())
    }

    /** Call right after the PIN is confirmed. */
    suspend fun unlock(id: String): UnlockResult = enqueue {
        try {
            val stored = dao.secretOf(id)
                ?: return@enqueue UnlockResult.Failed
            val wrapped = stored.wrappedKey
            if (wrapped == null) {
                // First unlock. Diaries from before encryption already have text, encrypt it now.
                val (dataKey, newWrapped) = vault.createDataKey(id)
                val content = stored.body.takeIf { it.isNotEmpty() }?.toByteArray(Charsets.UTF_8)
                dao.protect(id, newWrapped, content?.let { vault.encrypt(dataKey, id, it) })
                UnlockResult.Open(dataKey, content)
            } else {
                val dataKey = vault.openDataKey(id, wrapped)
                UnlockResult.Open(dataKey, stored.secret?.let { vault.decrypt(dataKey, id, it) })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: KeyLostException) {
            UnlockResult.KeyLost
        } catch (_: Exception) {
            UnlockResult.Failed
        }
    }.await()

    // Backups

    suspend fun hasProtectedNotes(types: Set<NoteType>): Boolean = enqueue {
        dao.all().any { it.type.isProtected && it.type in types }
    }.await()

    /** Call right after the PIN is confirmed if [types] includes protected ones. */
    suspend fun exportNotes(types: Set<NoteType>): ExportedNotes = enqueue {
        var unreadable = 0
        val notes = dao.all().filter { it.type in types }.mapNotNull { note ->
            val content = try {
                readContent(note)
            } catch (_: KeyLostException) {
                unreadable++
                return@mapNotNull null
            }
            BackupNote(
                id = note.id,
                type = note.type,
                title = note.title,
                content = content,
                remindAt = note.remindAt,
                pinnedAt = note.pinnedAt,
                createdAt = note.createdAt,
                updatedAt = note.updatedAt,
                repeats = note.repeats,
                repeatFrom = note.repeatFrom,
                notice = noticeOf(note),
            )
        }
        ExportedNotes(notes, unreadable)
    }.await()

    private fun readContent(note: NoteEntity): String {
        val wrapped = note.wrappedKey ?: return note.body
        val secret = note.secret ?: return ""
        val plain = vault.decrypt(vault.openDataKey(note.id, wrapped), note.id, secret)
        return plain.toString(Charsets.UTF_8).also { plain.fill(0) }
    }

    suspend fun planRestore(notes: List<BackupNote>): RestorePlan = enqueue {
        val existing = dao.states().associateBy { it.id }
        RestorePlan(
            missing = notes.filter { it.id !in existing },
            // The type has to match, so a crafted backup can't turn a protected note into a plain
            // one.
            trashed = notes.filter { note -> existing[note.id]?.let { it.deletedAt != null && it.type == note.type } == true },
        )
    }.await()

    /**
     * All or nothing. Notes in the trash come back as they are, they may be newer than the backup.
     * Protected notes get new keys from this phone, so call it right after the PIN is confirmed.
     */
    suspend fun restore(plan: RestorePlan) = enqueue {
        // In the trash and its key is gone: use the backup's copy.
        val lost = plan.trashed.filter { it.type.isProtected && isKeyLost(it.id) }
        lost.forEach { dao.delete(it.id) }
        val notes = plan.missing + lost
        val now = System.currentTimeMillis()
        var freePins = Note.MAX_PINNED - dao.countPinned(exceptId = "")
        try {
            val entities = notes.map { note ->
                var wrappedKey: ByteArray? = null
                var secret: ByteArray? = null
                if (note.type.isProtected) {
                    val (dataKey, wrapped) = vault.createDataKey(note.id)
                    wrappedKey = wrapped
                    if (note.content.isNotEmpty()) secret = vault.encrypt(dataKey, note.id, note.content.toByteArray(Charsets.UTF_8))
                }
                val passed = note.remindAt != null && note.remindAt <= now
                NoteEntity(
                    id = note.id,
                    type = note.type,
                    title = note.title,
                    body = if (note.type.isProtected) "" else note.content,
                    // Old reminders shouldn't all go off at once.
                    remindAt = if (passed && note.repeats != null) note.repeats.next(note.repeatFrom ?: note.remindAt!!, now) else note.remindAt,
                    reminded = passed && note.repeats == null,
                    wrappedKey = wrappedKey,
                    secret = secret,
                    createdAt = note.createdAt,
                    updatedAt = note.updatedAt,
                    pinnedAt = note.pinnedAt?.takeIf { freePins-- > 0 },
                    repeats = note.repeats,
                    repeatFrom = note.repeatFrom,
                    noticeDays = note.notice?.days,
                    noticeMinutes = note.notice?.minutes,
                    noticedAt = now,
                )
            }
            dao.insertAll(entities)
        } catch (e: Exception) {
            notes.filter { it.type.isProtected }.forEach { runCatching { vault.destroy(it.id) } }
            throw e
        }
        (plan.trashed - lost.toSet()).forEach { untrash(it.id) }
        dao.withAlarms().forEach { arm(it) }
    }.await()

    private suspend fun isKeyLost(id: String): Boolean {
        val wrapped = dao.secretOf(id)?.wrappedKey ?: return false
        return try {
            vault.openDataKey(id, wrapped)
            false
        } catch (_: KeyLostException) {
            true
        }
    }

    /** False if there are already [Note.MAX_PINNED] pinned. */
    suspend fun setPinned(id: String, pinned: Boolean): Boolean = enqueue {
        if (pinned && dao.countPinned(exceptId = id) >= Note.MAX_PINNED) return@enqueue false
        dao.setPinned(id, if (pinned) System.currentTimeMillis() else null)
        true
    }.await()

    // UNDISPATCHED so each call takes its place in the queue before returning.
    private fun <T> enqueue(block: suspend () -> T): Deferred<T> = scope.async(start = CoroutineStart.UNDISPATCHED) {
        queue.withLock { withContext(Dispatchers.IO) { block() } }
    }

    private fun enqueueWrite(block: suspend () -> Unit) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                queue.withLock { withContext(Dispatchers.IO) { block() } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Class name only, the message could contain the note's text.
                Log.e("NoteRepository", "Write failed: ${e.javaClass.name}")
                onWriteFailed()
            }
        }
    }
}
