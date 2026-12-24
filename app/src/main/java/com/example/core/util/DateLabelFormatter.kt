package com.example.core.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Formats logical epochDay values using the active system locale.
 */
object DateLabelFormatter {
    fun formatShortDate(epochDay: Long, locale: Locale = Locale.getDefault()): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDay * 86_400_000L
        }
        val sdf = SimpleDateFormat("dd MMM yyyy", locale).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(cal.time)
    }

    fun formatMonthYear(epochDay: Long, locale: Locale = Locale.getDefault()): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDay * 86_400_000L
        }
        val sdf = SimpleDateFormat("MMMM yyyy", locale).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(cal.time).replaceFirstChar { it.titlecase(locale) }
    }
}
