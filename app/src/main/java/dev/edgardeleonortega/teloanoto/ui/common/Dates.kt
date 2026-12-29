package dev.edgardeleonortega.teloanoto.ui.common

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import dev.edgardeleonortega.teloanoto.R
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date

/** "Wed, Dec 24, 18:30", 12 or 24 hours as set on the phone. */
fun formatReminder(context: Context, at: Long): String = DateUtils.formatDateTime(
    context,
    at,
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_ALL,
)

/** "Wednesday, December 23, 2026" */
fun formatDay(context: Context, day: LocalDate): String =
    format(context, day, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_YEAR)

/** "December 2026" */
fun formatMonth(context: Context, month: YearMonth): String =
    format(context, month.atDay(1), DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_NO_MONTH_DAY or DateUtils.FORMAT_SHOW_YEAR)

/** "09:00" or "9:00 AM", from minutes after midnight. */
fun formatMinutes(context: Context, minutes: Int): String = DateFormat.getTimeFormat(context)
    .format(Date.from(LocalDate.now().atTime(minutes / 60, minutes % 60).atZone(ZoneId.systemDefault()).toInstant()))

/** "Due today", "Due tomorrow" or "Thu, Jan 8". */
fun formatDue(context: Context, due: LocalDate): String {
    val today = LocalDate.now()
    return when (due) {
        today -> context.getString(R.string.due_today)
        today.plusDays(1) -> context.getString(R.string.due_tomorrow)
        else -> formatDate(context, due)
    }
}

/** "Thu, Jan 8" */
fun formatDate(context: Context, date: LocalDate): String =
    format(context, date, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_ALL)

private fun format(context: Context, date: LocalDate, flags: Int): String = DateUtils.formatDateTime(
    context,
    // Noon, so no time zone can move it to another day.
    date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    flags,
)
