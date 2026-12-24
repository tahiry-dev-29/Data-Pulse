package com.example.domain.usecase

import java.util.Calendar
import java.util.TimeZone

/**
 * Pure JVM logical day calculator (API 24+ safe without desugaring).
 * Shifts calendar boundaries backward by [startingHourOfDay] so e.g. 05:30 with startHour=6
 * belongs to the previous billing day.
 */
class LogicalDayUseCase(
    private val timeZone: TimeZone = TimeZone.getDefault()
) {
    fun epochDayFor(timestampMs: Long, startingHourOfDay: Int): Long {
        val cal = shiftedCalendar(timestampMs, startingHourOfDay)
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
        }
        return utcCal.timeInMillis / MS_PER_DAY
    }

    /**
     * Inclusive start epochDay of the Monday–Sunday calendar week containing [epochDay].
     */
    fun weekStartMonday(epochDay: Long): Long {
        val cal = calendarFromEpochDay(epochDay)
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2, ..., Sat=7
        val offsetFromMonday = when (dayOfWeek) {
            Calendar.SUNDAY -> 6L
            else -> (dayOfWeek - Calendar.MONDAY).toLong()
        }
        return epochDay - offsetFromMonday
    }

    /**
     * Inclusive start epochDay of the calendar month containing [epochDay].
     */
    fun monthStart(epochDay: Long): Long {
        val cal = calendarFromEpochDay(epochDay)
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        return epochDay - (dayOfMonth - 1).toLong()
    }

    fun toYearMonthDay(epochDay: Long): Triple<Int, Int, Int> {
        val cal = calendarFromEpochDay(epochDay)
        return Triple(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatIsoDate(epochDay: Long): String {
        val (y, m, d) = toYearMonthDay(epochDay)
        return "%04d-%02d-%02d".format(y, m, d)
    }

    private fun shiftedCalendar(timestampMs: Long, startingHourOfDay: Int): Calendar {
        val clampedHour = startingHourOfDay.coerceIn(0, 23)
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = timestampMs - clampedHour * MS_PER_HOUR
        }
    }

    private fun calendarFromEpochDay(epochDay: Long): Calendar =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDay * MS_PER_DAY
        }

    companion object {
        const val MS_PER_HOUR = 3_600_000L
        const val MS_PER_DAY = 86_400_000L
    }
}
