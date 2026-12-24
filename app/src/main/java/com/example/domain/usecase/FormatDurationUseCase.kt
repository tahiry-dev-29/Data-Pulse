package com.example.domain.usecase

import java.util.Locale

/**
 * Formats cumulative playtime durations without seconds (e.g. "0h 00m", "40h 12m")
 * using zero-padded minutes to prevent horizontal layout jitter.
 */
class FormatDurationUseCase {

    fun formatPlaytime(durationMs: Long): String {
        val totalMinutes = (durationMs.coerceAtLeast(0L) / MILLIS_PER_MINUTE)
        val hours = totalMinutes / MINUTES_PER_HOUR
        val minutes = totalMinutes % MINUTES_PER_HOUR
        return String.format(Locale.US, "%dh %02dm", hours, minutes)
    }

    companion object {
        private const val MILLIS_PER_MINUTE = 60_000L
        private const val MINUTES_PER_HOUR = 60L
    }
}
