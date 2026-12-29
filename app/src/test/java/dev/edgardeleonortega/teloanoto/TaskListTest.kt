package dev.edgardeleonortega.teloanoto

import dev.edgardeleonortega.teloanoto.domain.NoteText
import dev.edgardeleonortega.teloanoto.domain.NoteType
import dev.edgardeleonortega.teloanoto.domain.TaskItem
import dev.edgardeleonortega.teloanoto.domain.TaskList
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TaskListTest {
    private val tasks = listOf(
        TaskItem(0, "none de 2 palabras", false),
        TaskItem(1, "Ensayo", true, LocalDate.of(2026, 12, 24)),
        TaskItem(2, "2026-01-01 x", false, LocalDate.of(2026, 12, 23)),
    )

    @Test
    fun keepsTextStateAndDate() = assertEquals(tasks, TaskList.parse(TaskList.encode(tasks)))

    @Test
    fun sortsByDateWithUndatedLast() =
        assertEquals(listOf(2L, 1L, 0L), tasks.sortedWith(TaskList.byDueDate).map { it.id })

    @Test
    fun exportsDates() = assertEquals(
        "Escuela\n\n[x] Ensayo (24/12/2026)\n",
        NoteText.build(NoteType.TASKS, "Escuela", null, TaskList.encode(tasks.subList(1, 2))),
    )
}
