package dev.edgardeleonortega.teloanoto

import dev.edgardeleonortega.teloanoto.domain.NoteType
import dev.edgardeleonortega.teloanoto.domain.limitedTo
import dev.edgardeleonortega.teloanoto.ui.common.SheetArt
import org.junit.Assert.assertEquals
import org.junit.Test

class SheetArtTest {
    @Test
    fun drawsAtAnySize() {
        for (type in NoteType.entries) for (cols in 1..260 step 3) for (rows in 1..300 step 7) {
            assertEquals(cols * rows, SheetArt.render(type, cols, rows, night = false).size)
        }
    }

    @Test
    fun limitsTextWithoutBreakingEmoji() {
        assertEquals("ab", "abc".limitedTo(2))
        assertEquals("a", "a😀b".limitedTo(2))
        assertEquals("a😀", "a😀b".limitedTo(3))
    }
}
