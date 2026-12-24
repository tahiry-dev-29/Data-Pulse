package com.example.domain.usecase

import com.example.domain.model.NetworkKind
import com.example.domain.model.TrafficCounters
import com.example.domain.model.TrafficDelta

/**
 * Calculates download/upload speed and mobile/Wi-Fi byte deltas between two counter readings.
 * Gracefully handles counter resets after device reboot (current < previous).
 */
class CalculateSpeedUseCase {

    fun calculate(
        previous: TrafficCounters?,
        current: TrafficCounters,
        activeNetwork: NetworkKind
    ): TrafficDelta {
        if (previous == null) return TrafficDelta.ZERO
        val elapsedMs = current.elapsedRealtimeMs - previous.elapsedRealtimeMs
        if (elapsedMs <= 0L) return TrafficDelta.ZERO

        // Handle reboot or interface wrap-around safely by ignoring negative deltas
        val rawTotalRx = safeDelta(previous.totalRxBytes, current.totalRxBytes)
        val rawTotalTx = safeDelta(previous.totalTxBytes, current.totalTxBytes)
        val rawMobileRx = safeDelta(previous.mobileRxBytes, current.mobileRxBytes)
        val rawMobileTx = safeDelta(previous.mobileTxBytes, current.mobileTxBytes)

        val mobileRx = rawMobileRx.coerceAtMost(rawTotalRx)
        val mobileTx = rawMobileTx.coerceAtMost(rawTotalTx)

        var wifiRx = (rawTotalRx - mobileRx).coerceAtLeast(0L)
        var wifiTx = (rawTotalTx - mobileTx).coerceAtLeast(0L)

        // When total counters equal mobile counters on some devices while on Wi-Fi, keep attribution clean
        var finalMobileRx = mobileRx
        var finalMobileTx = mobileTx
        if (activeNetwork == NetworkKind.MOBILE && wifiRx == 0L && wifiTx == 0L && mobileRx == 0L && mobileTx == 0L) {
            finalMobileRx = rawTotalRx
            finalMobileTx = rawTotalTx
        } else if (activeNetwork == NetworkKind.NONE && rawTotalRx == 0L && rawTotalTx == 0L) {
            wifiRx = 0L
            wifiTx = 0L
        }

        val elapsedSeconds = elapsedMs / 1000.0
        val downBps = (rawTotalRx / elapsedSeconds).toLong().coerceAtLeast(0L)
        val upBps = (rawTotalTx / elapsedSeconds).toLong().coerceAtLeast(0L)

        return TrafficDelta(
            downBytesPerSec = downBps,
            upBytesPerSec = upBps,
            mobileRxDelta = finalMobileRx,
            mobileTxDelta = finalMobileTx,
            wifiRxDelta = wifiRx,
            wifiTxDelta = wifiTx
        )
    }

    private fun safeDelta(previous: Long, current: Long): Long {
        if (previous < 0L || current < 0L) return 0L
        return if (current >= previous) current - previous else 0L
    }
}
