package dev.edgardeleonortega.teloanoto

import dev.edgardeleonortega.teloanoto.domain.Repeat
import dev.edgardeleonortega.teloanoto.domain.TaskItem
import dev.edgardeleonortega.teloanoto.domain.TaskNotice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class RemindersTest {
    private val zone = ZoneId.of("America/New_York")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun monthlyGoesBackToThe31st() {
        val from = at("2026-01-31T08:00")
        assertEquals(at("2026-02-28T08:00"), Repeat.MONTHLY.next(from, from, zone))
        assertEquals(at("2026-03-31T08:00"), Repeat.MONTHLY.next(from, at("2026-02-28T08:00"), zone))
    }

    @Test
    fun dailyKeepsTheHourWhenClocksChange() {
        assertEquals(at("2026-03-08T08:00"), Repeat.DAILY.next(at("2026-03-07T08:00"), at("2026-03-07T09:00"), zone))
    }

    @Test
    fun weeklySkipsWhatWasMissed() {
        assertEquals(at("2026-02-12T08:00"), Repeat.WEEKLY.next(at("2026-01-01T08:00"), at("2026-02-10T08:00"), zone))
    }

    @Test
    fun taskNoticeIgnoresFinishedAndUndated() {
        val notice = TaskNotice(days = 1, minutes = 9 * 60)
        val tasks = listOf(
            TaskItem(0, "Done", done = true, due = LocalDate.of(2026, 5, 2)),
            TaskItem(1, "Essay", done = false, due = LocalDate.of(2026, 5, 5)),
            TaskItem(2, "No date", done = false),
        )
        assertEquals(at("2026-05-04T09:00"), notice.next(tasks, at("2026-05-01T00:00"), zone))
        assertNull(notice.next(tasks, at("2026-05-04T09:00"), zone))
        assertEquals(listOf("Essay"), notice.due(tasks, at("2026-05-04T09:00"), zone).map { it.text })
    }
}
