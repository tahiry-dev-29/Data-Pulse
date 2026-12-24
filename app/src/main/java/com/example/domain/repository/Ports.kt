package com.example.domain.repository

import com.example.domain.model.DailyTraffic
import com.example.domain.model.TrafficCounters
import com.example.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow

/**
 * Testable clock abstraction (zero Android dependency).
 */
interface Clock {
    fun currentTimeMillis(): Long
    fun elapsedRealtimeMillis(): Long
}

interface TrafficRepository {
    fun observeAllDaily(): Flow<List<DailyTraffic>>
    suspend fun addTrafficDelta(delta: DailyTraffic)
    suspend fun clearAll()
    suspend fun clearSelective(clearMobile: Boolean, clearWifi: Boolean, clearHotspot: Boolean = false)
}

interface SettingsRepository {
    val settings: Flow<UserSettings>
    suspend fun updateSettings(transform: (UserSettings) -> UserSettings)
    suspend fun addPlaytimeDelta(deltaMs: Long) {}
}

interface TrafficStatsSource {
    fun readCounters(): TrafficCounters?
}

data class HotspotInspectionSnapshot(
    val isHotspotActive: Boolean = false,
    val hasUsageAccessPermission: Boolean = false,
    val connectedClientCount: Int? = null
)

interface HotspotInspector {
    fun hasUsageAccessPermission(): Boolean
    fun isHotspotEnabled(): Boolean
    fun inspect(activeTrafficDetected: Boolean = false): HotspotInspectionSnapshot
    fun startObservingClients() {}
    fun stopObservingClients() {}
    fun setStateChangedListener(listener: (() -> Unit)?) {}
    fun isClientNotificationAccessEnabled(): Boolean = false
}

