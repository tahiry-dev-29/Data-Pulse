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

    fun primeBaseline() {
        lastCounters = container.trafficStatsSource.readCounters()
    }

    suspend fun sampleOnce(
        activeNetwork: NetworkKind,
        startingHourOfDay: Int
    ) {
        val current = container.trafficStatsSource.readCounters() ?: return
        val delta = container.calculateSpeedUseCase.calculate(
            previous = lastCounters,
            current = current,
            activeNetwork = activeNetwork
        )
        lastCounters = current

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
                    wifiTxBytes = state.pendingFlush.wifiTxBytes + delta.wifiTxDelta
                )
            } else {
                DailyTraffic(
                    epochDay = logicalDay,
                    mobileRxBytes = delta.mobileRxDelta,
                    mobileTxBytes = delta.mobileTxDelta,
                    wifiRxBytes = delta.wifiRxDelta,
                    wifiTxBytes = delta.wifiTxDelta
                )
            }

            val updatedSession = state.session.copy(
                networkKind = activeNetwork,
                rxBytes = state.session.rxBytes + delta.mobileRxDelta + delta.wifiRxDelta,
                txBytes = state.session.txBytes + delta.mobileTxDelta + delta.wifiTxDelta,
                mobileBytes = state.session.mobileBytes + delta.mobileDeltaBytes,
                wifiBytes = state.session.wifiBytes + delta.wifiDeltaBytes
            )

            val history = (state.speedHistory + delta.totalSpeedBps).takeLast(MAX_HISTORY_POINTS)

            state.copy(
                downBytesPerSec = delta.downBytesPerSec,
                upBytesPerSec = delta.upBytesPerSec,
                session = updatedSession,
                pendingFlush = updatedPending,
                speedHistory = history
            )
        }

        pendingBytesSinceFlush += delta.totalDeltaBytes
        val nowElapsed = container.clock.elapsedRealtimeMillis()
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
        startingHourOfDay: Int,
        activeNetwork: NetworkKind
    ) {
        flushMutex.withLock {
            if (clearMobile || clearWifi) {
                container.monitorCoordinator.clearPendingSelective(
                    clearMobile = clearMobile,
                    clearWifi = clearWifi,
                    newEpochDay = currentLogicalDay(startingHourOfDay)
                )
                container.trafficRepository.clearSelective(
                    clearMobile = clearMobile,
                    clearWifi = clearWifi
                )
                if (clearMobile && clearWifi) {
                    pendingBytesSinceFlush = 0L
                }
            }
        }
        if (clearSession) {
            container.monitorCoordinator.resetSession(container.clock.currentTimeMillis(), activeNetwork)
        }
        if (clearMobile && clearWifi) {
            primeBaseline()
        }
    }

    suspend fun clearAllStats(startingHourOfDay: Int, activeNetwork: NetworkKind) {
        clearSelectiveStats(
            clearSession = true,
            clearMobile = true,
            clearWifi = true,
            startingHourOfDay = startingHourOfDay,
            activeNetwork = activeNetwork
        )
    }

    fun currentLogicalDay(startingHourOfDay: Int): Long =
        container.logicalDayUseCase.epochDayFor(container.clock.currentTimeMillis(), startingHourOfDay)

    companion object {
        private const val FLUSH_INTERVAL_MS = 60_000L
        private const val MAX_HISTORY_POINTS = 32
    }
}
