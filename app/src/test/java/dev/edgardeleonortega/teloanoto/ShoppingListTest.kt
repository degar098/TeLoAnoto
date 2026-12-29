package dev.edgardeleonortega.teloanoto

import dev.edgardeleonortega.teloanoto.domain.ShoppingItem
import dev.edgardeleonortega.teloanoto.domain.ShoppingList
import org.junit.Assert.assertEquals
import org.junit.Test

class ShoppingListTest {
    @Test
    fun keepsTextAndState() {
        val items = listOf(ShoppingItem(0, "Leche", true), ShoppingItem(1, "x - Pan", false), ShoppingItem(2, "Té", false))
        assertEquals(items, ShoppingList.parse(ShoppingList.encode(items)))
    }

    @Test
    fun dropsBlankItemsAndLineBreaks() {
        val items = listOf(ShoppingItem(0, "  ", false), ShoppingItem(1, "Pan\nintegral ", true))
        assertEquals("x Pan integral", ShoppingList.encode(items))
        assertEquals(emptyList<ShoppingItem>(), ShoppingList.parse(""))
    }
}
