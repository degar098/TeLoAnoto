package dev.edgardeleonortega.teloanoto.domain

import org.json.JSONException
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * Diary text by day, as JSON. The mark at the start tells it apart from old diaries, which were a
 * single text.
 */
object DiaryEntries {
    private const val MARK = "\u0001diary1\n"

    /** Measured with [sizeOf]. Android can't read database rows over 2 MB. */
    const val MAX_SIZE = 1_500_000

    fun encode(days: Map<LocalDate, String>): String {
        val written = days.filterValues { it.isNotBlank() }
        if (written.isEmpty()) return ""
        val json = JSONObject()
        written.toSortedMap().forEach { (day, text) -> json.put(day.toString(), text) }
        return MARK + json
    }

    /** An old diary becomes a single entry on [firstDay]. */
    fun decode(content: String, firstDay: LocalDate): Map<LocalDate, String> {
        if (!content.startsWith(MARK)) return if (content.isBlank()) emptyMap() else mapOf(firstDay to content)
        val json = try {
            JSONObject(content.removePrefix(MARK))
        } catch (_: JSONException) {
            // Damaged. Show it raw rather than lose it.
            return mapOf(firstDay to content.removePrefix(MARK))
        }
        val days = mutableMapOf<LocalDate, String>()
        for (key in json.keys()) {
            val day = runCatching { LocalDate.parse(key) }.getOrNull() ?: continue
            json.optString(key).takeIf { it.isNotBlank() }?.let { days[day] = it }
        }
        return days
    }

    /** Bytes once saved, counting JSON escapes. */
    fun sizeOf(text: String): Int {
        var size = 0
        for (c in text) {
            size += when {
                c == '\n' || c == '\r' || c == '\t' || c == '"' || c == '\\' || c == '/' -> 2
                c < ' ' || c == '\u2028' || c == '\u2029' -> 6
                c < '\u0080' -> 1
                // Half an emoji, the pair takes 4 bytes.
                c < '\u0800' || c.isSurrogate() -> 2
                else -> 3
            }
        }
        return size
    }

    /** Weeks of 7 starting on [firstDay], null outside the month. */
    fun weeksOf(month: YearMonth, firstDay: DayOfWeek): List<List<LocalDate?>> {
        val blanks = (month.atDay(1).dayOfWeek.value - firstDay.value + 7) % 7
        val cells = List<LocalDate?>(blanks) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        return cells.chunked(7).map { week -> week + List(7 - week.size) { null } }
    }
}
