package dev.edgardeleonortega.teloanoto.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.edgardeleonortega.teloanoto.domain.NoteType
import dev.edgardeleonortega.teloanoto.domain.Repeat

@Entity(tableName = "notes")
class NoteEntity(
    @PrimaryKey val id: String,
    val type: NoteType,
    val title: String,
    /** Plain text. Empty for protected notes. */
    val body: String = "",
    /** Next time it goes off, or the last one if it doesn't repeat. */
    val remindAt: Long? = null,
    /** Already shown. */
    val reminded: Boolean = false,
    /** Protected notes: the data key, wrapped by a key that never leaves the Keystore. */
    val wrappedKey: ByteArray? = null,
    /** Protected notes: content encrypted with the data key. */
    val secret: ByteArray? = null,
    val createdAt: Long,
    val updatedAt: Long,
    /** Null if it isn't pinned. */
    val pinnedAt: Long? = null,
    /** Null if it isn't in the trash. */
    val deletedAt: Long? = null,
    val repeats: Repeat? = null,
    /** What the user picked. Repetitions count from here so they don't drift. */
    val repeatFrom: Long? = null,
    val snoozeUntil: Long? = null,
    /** Task lists only, null = no notice. */
    val noticeDays: Int? = null,
    val noticeMinutes: Int? = null,
    /** Task lists only: notices up to here were already given. */
    val noticedAt: Long? = null,
)

/** [body] only has text in diaries from before they were encrypted. */
class SecretColumns(val wrappedKey: ByteArray?, val secret: ByteArray?, val body: String)

data class TrashedNote(val id: String, val type: NoteType, val title: String, val deletedAt: Long)

class NoteState(val id: String, val type: NoteType, val deletedAt: Long?)
