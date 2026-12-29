package dev.edgardeleonortega.teloanoto.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Stored by name. */
enum class Repeat(internal val unit: ChronoUnit) {
    DAILY(ChronoUnit.DAYS), WEEKLY(ChronoUnit.WEEKS), MONTHLY(ChronoUnit.MONTHS);

    /**
     * Always counted from the original time: a reminder for the 31st goes back to the 31st after a
     * short month, and the hour survives daylight saving.
     */
    fun next(from: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val start = Instant.ofEpochMilli(from).atZone(zone)
        var times = unit.between(start, Instant.ofEpochMilli(now).atZone(zone)).coerceAtLeast(0)
        while (true) {
            val at = start.plus(times, unit).toInstant().toEpochMilli()
            if (at > now) return at
            times++
        }
    }
}

/** [days] before each due date, at [minutes] after midnight. */
data class TaskNotice(val days: Int, val minutes: Int = DEFAULT_MINUTES) {

    private fun timeFor(due: LocalDate, zone: ZoneId): Long =
        due.minusDays(days.toLong()).atTime(minutes / 60, minutes % 60).atZone(zone).toInstant().toEpochMilli()

    /** Null if no pending task has one left. */
    fun next(tasks: List<TaskItem>, after: Long, zone: ZoneId = ZoneId.systemDefault()): Long? = tasks
        .filter { !it.done && it.due != null }
        .map { timeFor(it.due!!, zone) }
        .filter { it > after }
        .minOrNull()

    /** Pending tasks past their notice time, most urgent first. */
    fun due(tasks: List<TaskItem>, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<TaskItem> = tasks
        .filter { !it.done && it.due != null && timeFor(it.due, zone) <= now }
        .sortedWith(TaskList.byDueDate)

    companion object {
        const val DEFAULT_MINUTES = 9 * 60
        val DAYS = listOf(0, 1, 2, 3, 7)
    }
}
