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
    private val counterLock = Any()
    private var lastCounters: TrafficCounters? = null
    private var pendingBytesSinceFlush: Long = 0L
    private var lastFlushElapsedMs: Long = container.clock.elapsedRealtimeMillis()

    fun primeBaseline() {
        val baseline = container.trafficStatsSource.readCounters()
        synchronized(counterLock) { lastCounters = baseline }
    }

    fun applyHotspotBroadcastState(explicitActive: Boolean?) {
        val snapshot = container.hotspotInspector.inspect(activeTrafficDetected = false)
        val isActive = explicitActive ?: snapshot.isHotspotActive
        container.monitorCoordinator.update { state ->
            state.copy(
                isHotspotActive = isActive,
                hasUsageAccessPermission = snapshot.hasUsageAccessPermission,
                hotspotDownBytesPerSec = if (isActive) state.hotspotDownBytesPerSec else 0L,
                hotspotUpBytesPerSec = if (isActive) state.hotspotUpBytesPerSec else 0L,
                hotspotSessionBytes = if (isActive) state.hotspotSessionBytes else 0L,
                hotspotConnectedClients = if (isActive) snapshot.connectedClientCount else null
            )
        }
    }

    fun refreshHotspotSnapshot() {
        val snapshot = container.hotspotInspector.inspect(activeTrafficDetected = false)
        container.monitorCoordinator.update { state ->
            state.copy(
                isHotspotActive = snapshot.isHotspotActive,
                hasUsageAccessPermission = snapshot.hasUsageAccessPermission,
                hotspotDownBytesPerSec = if (snapshot.isHotspotActive) state.hotspotDownBytesPerSec else 0L,
                hotspotUpBytesPerSec = if (snapshot.isHotspotActive) state.hotspotUpBytesPerSec else 0L,
                hotspotSessionBytes = if (snapshot.isHotspotActive) state.hotspotSessionBytes else 0L,
                hotspotConnectedClients = if (snapshot.isHotspotActive) snapshot.connectedClientCount else null
            )
        }
    }

    fun resetLiveSpeedsForTransition() {
        primeBaseline()
        container.monitorCoordinator.update { state ->
            state.copy(
                downBytesPerSec = 0L,
                upBytesPerSec = 0L,
                hotspotDownBytesPerSec = if (state.isHotspotActive) state.hotspotDownBytesPerSec else 0L,
                hotspotUpBytesPerSec = if (state.isHotspotActive) state.hotspotUpBytesPerSec else 0L
            )
        }
    }

    suspend fun sampleOnce(
        activeNetwork: NetworkKind,
        startingHourOfDay: Int,
        isVpnActive: Boolean = false
    ) {
        val current = container.trafficStatsSource.readCounters() ?: return
        val delta = synchronized(counterLock) {
            val prev = lastCounters
            if (prev == null) {
                lastCounters = current
                return
            }
            val elapsedMs = current.elapsedRealtimeMs - prev.elapsedRealtimeMs
            if (elapsedMs < 0L) {
                lastCounters = current
                return
            }
            // Ignore degenerate sub-150ms windows so transition restarts never emit 0 or false spikes.
            if (elapsedMs < MIN_SAMPLE_WINDOW_MS) {
                return
            }
            val computed = container.calculateSpeedUseCase.calculate(
                previous = prev,
                current = current,
                activeNetwork = activeNetwork,
                isVpnActive = isVpnActive
            )
            lastCounters = current
            computed
        }

        val nowElapsed = container.clock.elapsedRealtimeMillis()
        // Instant state: reflect current OS hotspot state immediately without a 30s hold window.
        val hotspotSnapshot = container.hotspotInspector.inspect(
            activeTrafficDetected = current.isHotspotActive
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

            val hotspotActiveNow = hotspotSnapshot.isHotspotActive
            val updatedHotspotSessionBytes = when {
                !hotspotActiveNow -> 0L
                !state.isHotspotActive -> delta.hotspotDeltaBytes
                else -> state.hotspotSessionBytes + delta.hotspotDeltaBytes
            }

            val history = (state.speedHistory + delta.totalSpeedBps).takeLast(MAX_HISTORY_POINTS)

            state.copy(
                downBytesPerSec = delta.downBytesPerSec,
                upBytesPerSec = delta.upBytesPerSec,
                isHotspotActive = hotspotActiveNow,
                hasUsageAccessPermission = hotspotSnapshot.hasUsageAccessPermission,
                hotspotDownBytesPerSec = if (hotspotActiveNow) delta.hotspotDownBytesPerSec else 0L,
                hotspotUpBytesPerSec = if (hotspotActiveNow) delta.hotspotUpBytesPerSec else 0L,
                hotspotSessionBytes = updatedHotspotSessionBytes,
                hotspotConnectedClients = if (hotspotActiveNow) hotspotSnapshot.connectedClientCount else null,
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
        if (clearHotspot) {
            container.monitorCoordinator.update { it.copy(hotspotSessionBytes = 0L) }
        }
        if (clearMobile && clearWifi && clearHotspot) {
            primeBaseline()
        }
    }

    fun currentLogicalDay(startingHourOfDay: Int): Long =
        container.logicalDayUseCase.epochDayFor(container.clock.currentTimeMillis(), startingHourOfDay)

    companion object {
        private const val FLUSH_INTERVAL_MS = 60_000L
        private const val MIN_SAMPLE_WINDOW_MS = 150L
        private const val MAX_HISTORY_POINTS = 32
    }
}
