package com.example.service

import com.example.di.AppContainer
import com.example.domain.model.DailyTraffic
import com.example.domain.model.NetworkKind
import com.example.domain.model.TrafficCounters
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Pure sampling & batched Room flush engine owned by [SpeedMonitorService].
 */
class TrafficSamplerEngine(
    private val container: AppContainer
) {
    private val flushMutex = Mutex()
    private var lastCounters: TrafficCounters? = null
    private var pendingBytesSinceFlush: Long = 0L
    private var lastFlushElapsedMs: Long = container.clock.elapsedRealtimeMillis()
    private var lastHotspotTrafficElapsedMs: Long = 0L

    fun primeBaseline() {
        lastCounters = container.trafficStatsSource.readCounters()
    }

    fun refreshHotspotSnapshot() {
        val nowElapsed = container.clock.elapsedRealtimeMillis()
        val recentTraffic = lastHotspotTrafficElapsedMs > 0L &&
            (nowElapsed - lastHotspotTrafficElapsedMs) <= HOTSPOT_HOLD_WINDOW_MS
        val snapshot = container.hotspotInspector.inspect(activeTrafficDetected = recentTraffic)
        container.monitorCoordinator.update {
            it.copy(
                isHotspotActive = snapshot.isHotspotActive,
                hasUsageAccessPermission = snapshot.hasUsageAccessPermission
            )
        }
    }

    suspend fun sampleOnce(
        activeNetwork: NetworkKind,
        startingHourOfDay: Int,
        isVpnActive: Boolean = false
    ) {
        val current = container.trafficStatsSource.readCounters() ?: return
        val delta = container.calculateSpeedUseCase.calculate(
            previous = lastCounters,
            current = current,
            activeNetwork = activeNetwork,
            isVpnActive = isVpnActive
        )
        lastCounters = current

        val nowElapsed = container.clock.elapsedRealtimeMillis()
        if (delta.hotspotDeltaBytes > 0L) {
            lastHotspotTrafficElapsedMs = nowElapsed
        }
        val recentTraffic = lastHotspotTrafficElapsedMs > 0L &&
            (nowElapsed - lastHotspotTrafficElapsedMs) <= HOTSPOT_HOLD_WINDOW_MS
        val hotspotSnapshot = container.hotspotInspector.inspect(
            activeTrafficDetected = current.isHotspotActive || recentTraffic
        )

        val logicalDay = currentLogicalDay(startingHourOfDay)
        val prevPending = container.monitorCoordinator.state.value.pendingFlush
        if (prevPending.epochDay > 0L && prevPending.epochDay != logicalDay) {
            flushPendingToDb(startingHourOfDay)
        }

        container.monitorCoordinator.update { state ->
            val updatedPending = if (state.pendingFlush.epochDay == logicalDay) {
                DailyTraffic(
                    epochDay = logicalDay,
                    mobileRxBytes = state.pendingFlush.mobileRxBytes + delta.mobileRxDelta,
                    mobileTxBytes = state.pendingFlush.mobileTxBytes + delta.mobileTxDelta,
                    wifiRxBytes = state.pendingFlush.wifiRxBytes + delta.wifiRxDelta,
                    wifiTxBytes = state.pendingFlush.wifiTxBytes + delta.wifiTxDelta,
                    hotspotRxBytes = state.pendingFlush.hotspotRxBytes + delta.hotspotRxDelta,
                    hotspotTxBytes = state.pendingFlush.hotspotTxBytes + delta.hotspotTxDelta
                )
            } else {
                DailyTraffic(
                    epochDay = logicalDay,
                    mobileRxBytes = delta.mobileRxDelta,
                    mobileTxBytes = delta.mobileTxDelta,
                    wifiRxBytes = delta.wifiRxDelta,
                    wifiTxBytes = delta.wifiTxDelta,
                    hotspotRxBytes = delta.hotspotRxDelta,
                    hotspotTxBytes = delta.hotspotTxDelta
                )
            }

            val updatedSession = state.session.copy(
                networkKind = activeNetwork,
                rxBytes = state.session.rxBytes + delta.mobileRxDelta + delta.wifiRxDelta + delta.hotspotRxDelta,
                txBytes = state.session.txBytes + delta.mobileTxDelta + delta.wifiTxDelta + delta.hotspotTxDelta,
                mobileBytes = state.session.mobileBytes + delta.mobileDeltaBytes,
                wifiBytes = state.session.wifiBytes + delta.wifiDeltaBytes,
                hotspotBytes = state.session.hotspotBytes + delta.hotspotDeltaBytes
            )

            val history = (state.speedHistory + delta.totalSpeedBps).takeLast(MAX_HISTORY_POINTS)

            state.copy(
                downBytesPerSec = delta.downBytesPerSec,
                upBytesPerSec = delta.upBytesPerSec,
                isHotspotActive = hotspotSnapshot.isHotspotActive,
                hasUsageAccessPermission = hotspotSnapshot.hasUsageAccessPermission,
                hotspotDownBytesPerSec = delta.hotspotDownBytesPerSec,
                hotspotUpBytesPerSec = delta.hotspotUpBytesPerSec,
                session = updatedSession,
                pendingFlush = updatedPending,
                speedHistory = history
            )
        }

        pendingBytesSinceFlush += delta.totalDeltaBytes
        if (pendingBytesSinceFlush > 0L && nowElapsed - lastFlushElapsedMs >= FLUSH_INTERVAL_MS) {
            flushPendingToDb(startingHourOfDay)
        }
    }

    suspend fun flushPendingToDb(startingHourOfDay: Int) {
        flushMutex.withLock {
            val pending = container.monitorCoordinator.state.value.pendingFlush
            if (pending.totalBytes > 0L && pending.epochDay > 0L) {
                container.trafficRepository.addTrafficDelta(pending)
                container.monitorCoordinator.clearPendingFlush(currentLogicalDay(startingHourOfDay))
            }
            pendingBytesSinceFlush = 0L
            lastFlushElapsedMs = container.clock.elapsedRealtimeMillis()
        }
    }

    suspend fun clearSelectiveStats(
        clearSession: Boolean,
        clearMobile: Boolean,
        clearWifi: Boolean,
        clearHotspot: Boolean,
        startingHourOfDay: Int,
        activeNetwork: NetworkKind
    ) {
        flushMutex.withLock {
            if (clearMobile || clearWifi || clearHotspot) {
                container.monitorCoordinator.clearPendingSelective(
                    clearMobile = clearMobile,
                    clearWifi = clearWifi,
                    clearHotspot = clearHotspot,
                    newEpochDay = currentLogicalDay(startingHourOfDay)
                )
                container.trafficRepository.clearSelective(
                    clearMobile = clearMobile,
                    clearWifi = clearWifi,
                    clearHotspot = clearHotspot
                )
                if (clearMobile && clearWifi && clearHotspot) {
                    pendingBytesSinceFlush = 0L
                }
            }
        }
        if (clearSession) {
            container.monitorCoordinator.resetSession(container.clock.currentTimeMillis(), activeNetwork)
        }
        if (clearMobile && clearWifi && clearHotspot) {
            primeBaseline()
        }
    }

    fun currentLogicalDay(startingHourOfDay: Int): Long =
        container.logicalDayUseCase.epochDayFor(container.clock.currentTimeMillis(), startingHourOfDay)

    companion object {
        private const val FLUSH_INTERVAL_MS = 60_000L
        private const val HOTSPOT_HOLD_WINDOW_MS = 30_000L
        private const val MAX_HISTORY_POINTS = 32
    }
}
