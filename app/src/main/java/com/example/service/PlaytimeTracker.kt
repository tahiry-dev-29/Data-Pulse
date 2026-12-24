package com.example.service

import com.example.domain.repository.Clock
import com.example.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Tracks cumulative foreground usage duration monotonically via [Clock.elapsedRealtimeMillis]
 * and persists deltas to [SettingsRepository] independently of network data resets.
 */
class PlaytimeTracker(
    private val settingsRepository: SettingsRepository,
    private val clock: Clock,
    private val scope: CoroutineScope
) {
    private val lock = Any()
    private var activeStartElapsedMs: Long? = null

    fun onForegroundStarted() {
        synchronized(lock) {
            if (activeStartElapsedMs == null) {
                activeStartElapsedMs = clock.elapsedRealtimeMillis()
            }
        }
    }

    fun onForegroundStoppedAsync() {
        val deltaMs = synchronized(lock) {
            val start = activeStartElapsedMs ?: return@synchronized 0L
            activeStartElapsedMs = null
            (clock.elapsedRealtimeMillis() - start).coerceAtLeast(0L)
        }
        if (deltaMs > 0L) {
            scope.launch {
                settingsRepository.addPlaytimeDelta(deltaMs)
            }
        }
    }

    suspend fun flushActiveInterval() {
        val deltaMs = synchronized(lock) {
            val start = activeStartElapsedMs ?: return@synchronized 0L
            val now = clock.elapsedRealtimeMillis()
            activeStartElapsedMs = now
            (now - start).coerceAtLeast(0L)
        }
        if (deltaMs > 0L) {
            settingsRepository.addPlaytimeDelta(deltaMs)
        }
    }

    fun currentActiveElapsedMs(): Long = synchronized(lock) {
        val start = activeStartElapsedMs ?: return@synchronized 0L
        (clock.elapsedRealtimeMillis() - start).coerceAtLeast(0L)
    }
}
