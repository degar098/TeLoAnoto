package dev.edgardeleonortega.teloanoto

import dev.edgardeleonortega.teloanoto.domain.DiaryEntries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** No encode tests here, org.json is only a stub in local unit tests. */
class DiaryEntriesTest {

    @Test
    fun oldDiaryBecomesTheEntryOfItsFirstDay() {
        val day = LocalDate.of(2026, 12, 23)
        assertEquals(mapOf(day to "Dear diary"), DiaryEntries.decode("Dear diary", day))
        assertTrue(DiaryEntries.decode("", day).isEmpty())
    }

    @Test
    fun monthStartsOnTheRightDay() {
        val weeks = DiaryEntries.weeksOf(YearMonth.of(2026, 12), DayOfWeek.MONDAY)
        // December 1, 2026 is a Tuesday.
        assertEquals(listOf(null, LocalDate.of(2026, 12, 1)), weeks.first().take(2))
        assertTrue(weeks.all { it.size == 7 })
        assertEquals(31, weeks.flatten().count { it != null })
    }

    @Test
    fun sizeCountsWhatIsSaved() {
        assertEquals(1, DiaryEntries.sizeOf("a"))
        assertEquals(2, DiaryEntries.sizeOf("\n"))
        assertEquals(2, DiaryEntries.sizeOf("ñ"))
        assertEquals(4, DiaryEntries.sizeOf("\uD83D\uDE00"))
    }
}
