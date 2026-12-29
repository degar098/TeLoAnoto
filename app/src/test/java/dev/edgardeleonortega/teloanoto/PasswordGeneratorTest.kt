package dev.edgardeleonortega.teloanoto

import dev.edgardeleonortega.teloanoto.domain.PasswordGenerator
import dev.edgardeleonortega.teloanoto.domain.PasswordOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordGeneratorTest {
    @Test
    fun followsTheOptions() {
        for (length in PasswordGenerator.LENGTHS) repeat(50) {
            val all = PasswordGenerator.generate(PasswordOptions(length))
            assertEquals(length, all.length)
            assertTrue(all.any(Char::isUpperCase) && all.any(Char::isLowerCase) && all.any(Char::isDigit))
            assertTrue(all.any { !it.isLetterOrDigit() })

            val simple = PasswordGenerator.generate(PasswordOptions(length, uppercase = false, digits = false, symbols = false))
            assertTrue(simple.all { it in 'a'..'z' })

            val clear = PasswordGenerator.generate(PasswordOptions(length, avoidSimilar = true))
            assertTrue(clear.none { it in "0Oo1lI" })
        }
    }
}
