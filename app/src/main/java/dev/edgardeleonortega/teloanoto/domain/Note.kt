package dev.edgardeleonortega.teloanoto.domain

enum class NoteType {
    // Stored by name, so the order can change. It's the one the filters and the new note dialog
    // use.
    NOTE, REMINDER, TASKS, SHOPPING, DIARY, PASSWORDS;

    /** Encrypted, needs the phone's PIN. */
    val isProtected: Boolean get() = this == DIARY || this == PASSWORDS

    /** Passwords never go to a plain text file. */
    val canExport: Boolean get() = this != PASSWORDS
}

/** What the list shows. [body] is always empty for protected types, reading them takes the PIN. */
data class Note(
    val id: String,
    val type: NoteType,
    val title: String,
    val body: String,
    val remindAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val pinnedAt: Long?,
    val repeats: Repeat?,
    val noticeDays: Int?,
    val noticeMinutes: Int?,
) {
    val isPinned: Boolean get() = pinnedAt != null

    companion object {
        const val MAX_PINNED = 4

        const val TRASH_DAYS = 30
    }
}
