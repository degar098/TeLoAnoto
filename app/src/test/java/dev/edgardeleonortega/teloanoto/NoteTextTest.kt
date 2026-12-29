package dev.edgardeleonortega.teloanoto

import dev.edgardeleonortega.teloanoto.domain.NoteText
import dev.edgardeleonortega.teloanoto.domain.NoteType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NoteTextTest {
    @Test
    fun exportsShoppingListWithMarks() {
        val text = NoteText.build(NoteType.SHOPPING, "Despensa", null, "- Leche\nx Pan")
        assertEquals("Despensa\n\n[ ] Leche\n[x] Pan\n", text)
    }

    @Test
    fun exportsDiaryWithItsDay() {
        assertEquals("Hoy\n23 dic\n\nHola\n", NoteText.build(NoteType.DIARY, "Hoy", "23 dic", "Hola\n"))
    }

    @Test
    fun neverExportsPasswords() {
        assertThrows(IllegalArgumentException::class.java) { NoteText.build(NoteType.PASSWORDS, "a", null, "b") }
    }

    @Test
    fun makesValidFileNames() {
        assertEquals("24 12 cena", NoteText.fileName("24/12: cena?", "Sin título"))
        assertEquals("Sin título", NoteText.fileName(" ../ ", "Sin título"))
    }
}
