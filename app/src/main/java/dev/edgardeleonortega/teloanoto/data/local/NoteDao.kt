package dev.edgardeleonortega.teloanoto.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import dev.edgardeleonortega.teloanoto.domain.Note
import dev.edgardeleonortega.teloanoto.domain.Repeat
import kotlinx.coroutines.flow.Flow

/**
 * Skips the trash and never returns the text of protected notes, not even old diaries that aren't
 * encrypted yet.
 */
private const val NOTE_COLUMNS = "SELECT id, type, title, " +
    "CASE WHEN type IN ('DIARY', 'PASSWORDS') THEN '' ELSE body END AS body, " +
    "remindAt, createdAt, updatedAt, pinnedAt, repeats, noticeDays, noticeMinutes FROM notes WHERE deletedAt IS NULL"

/** Saves are UPDATEs, not upserts, so a late autosave can't bring back a deleted note. */
@Dao
interface NoteDao {
    /** Pinned first, in the order they were pinned, then last edited. */
    @Query("$NOTE_COLUMNS ORDER BY pinnedAt IS NULL, pinnedAt, updatedAt DESC")
    fun observeAll(): Flow<List<Note>>

    @Query("$NOTE_COLUMNS AND id = :id")
    suspend fun get(id: String): Note?

    @Insert
    suspend fun insert(note: NoteEntity)

    /** For backups. Protected notes come encrypted. */
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL ORDER BY createdAt")
    suspend fun all(): List<NoteEntity>

    /** Includes the trash. */
    @Query("SELECT id, type, deletedAt FROM notes")
    suspend fun states(): List<NoteState>

    @Insert
    suspend fun insertAll(notes: List<NoteEntity>)

    @Query("UPDATE notes SET title = :title, body = :body, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateText(id: String, title: String, body: String, updatedAt: Long)

    @Query("SELECT wrappedKey, secret, body FROM notes WHERE id = :id")
    suspend fun secretOf(id: String): SecretColumns?

    /** Saves the key and the ciphertext and erases the plain text in one step. */
    @Query("UPDATE notes SET wrappedKey = :wrappedKey, secret = :secret, body = '' WHERE id = :id")
    suspend fun protect(id: String, wrappedKey: ByteArray, secret: ByteArray?)

    @Query("UPDATE notes SET title = :title, secret = :secret, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSecret(id: String, title: String, secret: ByteArray, updatedAt: Long)

    @Query("SELECT COUNT(*) FROM notes WHERE pinnedAt IS NOT NULL AND id != :exceptId")
    suspend fun countPinned(exceptId: String): Int

    /** Leaves updatedAt alone, pinning isn't editing. */
    @Query("UPDATE notes SET pinnedAt = :pinnedAt WHERE id = :id")
    suspend fun setPinned(id: String, pinnedAt: Long?)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: String)

    // Reminders and task notices

    @Query("SELECT * FROM notes WHERE id = :id AND deletedAt IS NULL")
    suspend fun entity(id: String): NoteEntity?

    @Query(
        "SELECT * FROM notes WHERE deletedAt IS NULL AND " +
            "(remindAt IS NOT NULL OR snoozeUntil IS NOT NULL OR noticeDays IS NOT NULL)",
    )
    suspend fun withAlarms(): List<NoteEntity>

    /** The user picked a new time, repetitions count from it. */
    @Query(
        "UPDATE notes SET remindAt = :remindAt, repeatFrom = :remindAt, repeats = :repeats, reminded = :reminded, " +
            "snoozeUntil = NULL, updatedAt = :updatedAt WHERE id = :id",
    )
    suspend fun setReminder(id: String, remindAt: Long?, repeats: Repeat?, reminded: Boolean, updatedAt: Long)

    @Query(
        "UPDATE notes SET noticeDays = :days, noticeMinutes = :minutes, noticedAt = :noticedAt, snoozeUntil = NULL WHERE id = :id",
    )
    suspend fun setTaskNotice(id: String, days: Int?, minutes: Int?, noticedAt: Long)

    /** After an alarm goes off or gets snoozed. */
    @Query(
        "UPDATE notes SET remindAt = :remindAt, reminded = :reminded, snoozeUntil = :snoozeUntil, " +
            "noticedAt = :noticedAt WHERE id = :id",
    )
    suspend fun setAlarm(id: String, remindAt: Long?, reminded: Boolean, snoozeUntil: Long?, noticedAt: Long?)

    // Trash

    @Query("SELECT id, type, title, deletedAt FROM notes WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<TrashedNote>>

    @Query("UPDATE notes SET deletedAt = :deletedAt, pinnedAt = NULL, snoozeUntil = NULL WHERE id = :id")
    suspend fun trash(id: String, deletedAt: Long)

    @Query("UPDATE notes SET deletedAt = NULL WHERE id = :id")
    suspend fun untrash(id: String)

    @Query("SELECT id FROM notes WHERE deletedAt <= :before")
    suspend fun trashedBefore(before: Long): List<String>
}
