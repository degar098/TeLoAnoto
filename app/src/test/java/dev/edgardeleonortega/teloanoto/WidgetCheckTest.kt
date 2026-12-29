package dev.edgardeleonortega.teloanoto

import dev.edgardeleonortega.teloanoto.domain.ShoppingList
import dev.edgardeleonortega.teloanoto.domain.TaskList
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetCheckTest {
    private val list = "- Leche\nx Pan\n- Leche"

    @Test
    fun checksTheTappedProductEvenIfRepeated() =
        assertEquals("- Leche\nx Pan\nx Leche", ShoppingList.withDone(list, 2, "Leche", true))

    @Test
    fun findsItIfTheListChanged() = assertEquals("- Leche\n- Pan\n- Leche", ShoppingList.withDone(list, 0, "Pan", false))

    @Test
    fun changesNothingIfItIsGone() = assertEquals(list, ShoppingList.withDone(list, 1, "Huevos", true))

    @Test
    fun keepsTheDateOfTasks() =
        assertEquals("x 2026-12-24 Ensayo", TaskList.withDone("- 2026-12-24 Ensayo", 0, "Ensayo", true))
}
