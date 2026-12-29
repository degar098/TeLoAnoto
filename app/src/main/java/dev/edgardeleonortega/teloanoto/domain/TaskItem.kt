package dev.edgardeleonortega.teloanoto.domain

import java.time.LocalDate

/** [id] is only for the UI, it isn't saved. */
data class TaskItem(val id: Long, val text: String, val done: Boolean, val due: LocalDate? = null)

/** One task per line: "- 2026-12-24 Essay" or "x none Read chapter 3" (done, no date). */
object TaskList {
    private const val DONE = "x"
    private const val PENDING = "-"
    private const val NO_DATE = "none"

    fun parse(body: String): List<TaskItem> = body.lines().mapIndexedNotNull { i, line ->
        val parts = line.split(' ', limit = 3)
        if (parts.size < 3 || parts[2].isBlank()) return@mapIndexedNotNull null
        TaskItem(
            id = i.toLong(),
            text = parts[2],
            done = parts[0] == DONE,
            due = runCatching { LocalDate.parse(parts[1]) }.getOrNull(),
        )
    }

    /** Same as [ShoppingList.withDone]. */
    fun withDone(body: String, index: Int, text: String, done: Boolean): String {
        val tasks = parse(body)
        val target = tasks.firstOrNull { it.id == index.toLong() && it.text == text } ?: tasks.firstOrNull { it.text == text } ?: return body
        return encode(tasks.map { if (it.id == target.id) it.copy(done = done) else it })
    }

    fun encode(tasks: List<TaskItem>): String = tasks
        .map { it.copy(text = it.text.singleLine().trim()) }
        .filter { it.text.isNotEmpty() }
        .joinToString("\n") { "${if (it.done) DONE else PENDING} ${it.due ?: NO_DATE} ${it.text}" }

    /** Undated ones go last. */
    val byDueDate: Comparator<TaskItem> = compareBy(nullsLast<LocalDate>()) { it.due }
}
