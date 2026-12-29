package dev.edgardeleonortega.teloanoto.data.backup

import dev.edgardeleonortega.teloanoto.domain.NoteType
import dev.edgardeleonortega.teloanoto.domain.PasswordEntries
import dev.edgardeleonortega.teloanoto.domain.Repeat
import dev.edgardeleonortega.teloanoto.domain.TaskNotice
import dev.edgardeleonortega.teloanoto.domain.TextLimits
import dev.edgardeleonortega.teloanoto.domain.limitedTo
import dev.edgardeleonortega.teloanoto.domain.singleLine
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * [content] is plain text even for protected notes. It only lives in memory, the whole file gets
 * encrypted.
 */
class BackupNote(
    val id: String,
    val type: NoteType,
    val title: String,
    val content: String,
    val remindAt: Long?,
    val pinnedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val repeats: Repeat? = null,
    val repeatFrom: Long? = null,
    val notice: TaskNotice? = null,
)

/** The JSON inside a backup, before encryption. */
object BackupContent {
    private const val MAX_NOTES = 20_000

    /** In bytes. More than the app can create, still readable from the database. */
    private const val MAX_CONTENT = 1_700_000
    private val NoteId = Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")

    fun encode(notes: List<BackupNote>): ByteArray {
        val array = JSONArray()
        for (n in notes) {
            val o = JSONObject()
                .put("id", n.id)
                .put("type", n.type.name)
                .put("title", n.title)
                .put("content", n.content)
                .put("createdAt", n.createdAt)
                .put("updatedAt", n.updatedAt)
            if (n.remindAt != null) o.put("remindAt", n.remindAt)
            if (n.pinnedAt != null) o.put("pinnedAt", n.pinnedAt)
            if (n.repeats != null) o.put("repeats", n.repeats.name)
            if (n.repeatFrom != null) o.put("repeatFrom", n.repeatFrom)
            if (n.notice != null) o.put("noticeDays", n.notice.days).put("noticeMinutes", n.notice.minutes)
            array.put(o)
        }
        return JSONObject().put("notes", array).toString().toByteArray(Charsets.UTF_8)
    }

    /**
     * Skips anything invalid. The file may come from someone else, or from a newer version with
     * more types.
     */
    fun decode(bytes: ByteArray): List<BackupNote> {
        val array = try {
            JSONObject(String(bytes, Charsets.UTF_8)).getJSONArray("notes")
        } catch (_: JSONException) {
            throw NotABackupException()
        }
        return (0 until minOf(array.length(), MAX_NOTES))
            .mapNotNull { array.optJSONObject(it)?.let(::noteFrom) }
            .distinctBy { it.id }
    }

    private fun noteFrom(o: JSONObject): BackupNote? {
        val id = o.optString("id")
        val type = NoteType.entries.firstOrNull { it.name == o.optString("type") } ?: return null
        val content = o.optString("content")
        if (!NoteId.matches(id) || content.length > MAX_CONTENT || content.toByteArray(Charsets.UTF_8).size > MAX_CONTENT) return null
        if (type == NoteType.PASSWORDS && content.isNotEmpty()) {
            runCatching { PasswordEntries.decode(content.toByteArray(Charsets.UTF_8)) }.getOrElse { return null }
        }
        return BackupNote(
            id = id,
            type = type,
            title = o.optString("title").singleLine().limitedTo(TextLimits.TITLE),
            content = content,
            remindAt = if (type == NoteType.REMINDER) o.time("remindAt") else null,
            pinnedAt = o.time("pinnedAt"),
            createdAt = o.time("createdAt") ?: 0L,
            updatedAt = o.time("updatedAt") ?: 0L,
            repeats = Repeat.entries.firstOrNull { type == NoteType.REMINDER && it.name == o.optString("repeats") },
            repeatFrom = o.time("repeatFrom"),
            notice = if (type == NoteType.TASKS) o.notice() else null,
        )
    }

    private fun JSONObject.notice(): TaskNotice? {
        val days = optInt("noticeDays", -1).takeIf { it in TaskNotice.DAYS } ?: return null
        return TaskNotice(days, optInt("noticeMinutes", -1).takeIf { it in 0 until 24 * 60 } ?: TaskNotice.DEFAULT_MINUTES)
    }

    private fun JSONObject.time(key: String): Long? = optLong(key, -1L).takeIf { it >= 0 }
}
