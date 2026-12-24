package com.example.domain.usecase

import com.example.domain.model.NetworkKind
import com.example.domain.model.TrafficCounters
import com.example.domain.model.TrafficDelta

/**
 * Calculates download/upload speed and separates Mobile (device), Wi-Fi (client), and Hotspot
 * (tethering) byte deltas between two counter readings without double counting.
 */
class CalculateSpeedUseCase {

    fun calculate(
        previous: TrafficCounters?,
        current: TrafficCounters,
        activeNetwork: NetworkKind,
        isVpnActive: Boolean = false
    ): TrafficDelta {
        if (previous == null) return TrafficDelta.ZERO
        val elapsedMs = current.elapsedRealtimeMs - previous.elapsedRealtimeMs
        if (elapsedMs <= 0L) return TrafficDelta.ZERO

        val rawTotalRx = safeDelta(previous.totalRxBytes, current.totalRxBytes)
        val rawTotalTx = safeDelta(previous.totalTxBytes, current.totalTxBytes)
        val rawMobileRx = safeDelta(previous.mobileRxBytes, current.mobileRxBytes)
        val rawMobileTx = safeDelta(previous.mobileTxBytes, current.mobileTxBytes)

        val mobileRx = rawMobileRx.coerceAtMost(rawTotalRx)
        val mobileTx = rawMobileTx.coerceAtMost(rawTotalTx)

        val hasHotspotBaseline = previous.hasHotspotCounters && current.hasHotspotCounters
        val rawHotspotRx = if (hasHotspotBaseline) safeDelta(previous.hotspotRxBytes, current.hotspotRxBytes) else 0L
        val rawHotspotTx = if (hasHotspotBaseline) safeDelta(previous.hotspotTxBytes, current.hotspotTxBytes) else 0L

        var finalMobileRx: Long
        var finalMobileTx: Long
        var wifiRx: Long
        var wifiTx: Long
        var hotspotRx: Long
        var hotspotTx: Long

        when (activeNetwork) {
            NetworkKind.MOBILE -> {
                // Never attribute forwarded/AP bytes to Wi-Fi when Wi-Fi client is not active.
                wifiRx = 0L
                wifiTx = 0L
                val cellularCapRx = if (mobileRx > 0L) mobileRx else rawTotalRx
                val cellularCapTx = if (mobileTx > 0L) mobileTx else rawTotalTx
                val hasDirectHotspotDelta = rawHotspotRx > 0L || rawHotspotTx > 0L
                if (hasHotspotBaseline && hasDirectHotspotDelta) {
                    hotspotRx = rawHotspotRx.coerceAtMost(cellularCapRx)
                    hotspotTx = rawHotspotTx.coerceAtMost(cellularCapTx)
                    finalMobileRx = (cellularCapRx - hotspotRx).coerceAtLeast(0L)
                    finalMobileTx = (cellularCapTx - hotspotTx).coerceAtLeast(0L)
                } else {
                    val excessRx = (rawTotalRx - mobileRx).coerceAtLeast(0L)
                    val excessTx = (rawTotalTx - mobileTx).coerceAtLeast(0L)
                    val canInferSoftApExcess = !isVpnActive &&
                        (current.isHotspotActive || mobileRx > 0L || mobileTx > 0L)
                    if (canInferSoftApExcess && (excessRx > 0L || excessTx > 0L)) {
                        hotspotRx = excessRx
                        hotspotTx = excessTx
                    } else {
                        hotspotRx = 0L
                        hotspotTx = 0L
                    }
                    finalMobileRx = if (mobileRx == 0L && mobileTx == 0L && !current.isHotspotActive) rawTotalRx else mobileRx
                    finalMobileTx = if (mobileRx == 0L && mobileTx == 0L && !current.isHotspotActive) rawTotalTx else mobileTx
                }
            }

            NetworkKind.WIFI -> {
                val nonMobileRx = (rawTotalRx - mobileRx).coerceAtLeast(0L)
                val nonMobileTx = (rawTotalTx - mobileTx).coerceAtLeast(0L)
                if (hasHotspotBaseline) {
                    val hotspotFromMobileRx = rawHotspotRx.coerceAtMost(mobileRx)
                    val hotspotFromMobileTx = rawHotspotTx.coerceAtMost(mobileTx)
                    finalMobileRx = (mobileRx - hotspotFromMobileRx).coerceAtLeast(0L)
                    finalMobileTx = (mobileTx - hotspotFromMobileTx).coerceAtLeast(0L)
                    val hotspotFromWifiRx = (rawHotspotRx - hotspotFromMobileRx).coerceAtMost(nonMobileRx)
                    val hotspotFromWifiTx = (rawHotspotTx - hotspotFromMobileTx).coerceAtMost(nonMobileTx)
                    hotspotRx = hotspotFromMobileRx + hotspotFromWifiRx
                    hotspotTx = hotspotFromMobileTx + hotspotFromWifiTx
                    wifiRx = (nonMobileRx - hotspotFromWifiRx).coerceAtLeast(0L)
                    wifiTx = (nonMobileTx - hotspotFromWifiTx).coerceAtLeast(0L)
                } else {
                    finalMobileRx = mobileRx
                    finalMobileTx = mobileTx
                    wifiRx = nonMobileRx
                    wifiTx = nonMobileTx
                    hotspotRx = 0L
                    hotspotTx = 0L
                }
            }

            NetworkKind.NONE -> {
                finalMobileRx = 0L
                finalMobileTx = 0L
                wifiRx = 0L
                wifiTx = 0L
                if (hasHotspotBaseline) {
                    hotspotRx = rawHotspotRx.coerceAtMost(rawTotalRx)
                    hotspotTx = rawHotspotTx.coerceAtMost(rawTotalTx)
                } else {
                    hotspotRx = 0L
                    hotspotTx = 0L
                }
            }
        }

        val elapsedSeconds = elapsedMs / 1000.0
        val effectiveDownBytes = finalMobileRx + wifiRx + hotspotRx
        val effectiveUpBytes = finalMobileTx + wifiTx + hotspotTx
        val downBps = (effectiveDownBytes / elapsedSeconds).toLong().coerceAtLeast(0L)
        val upBps = (effectiveUpBytes / elapsedSeconds).toLong().coerceAtLeast(0L)
        val hotspotDownBps = (hotspotRx / elapsedSeconds).toLong().coerceAtLeast(0L)
        val hotspotUpBps = (hotspotTx / elapsedSeconds).toLong().coerceAtLeast(0L)

        return TrafficDelta(
            downBytesPerSec = downBps,
            upBytesPerSec = upBps,
            mobileRxDelta = finalMobileRx,
            mobileTxDelta = finalMobileTx,
            wifiRxDelta = wifiRx,
            wifiTxDelta = wifiTx,
            hotspotRxDelta = hotspotRx,
            hotspotTxDelta = hotspotTx,
            hotspotDownBytesPerSec = hotspotDownBps,
            hotspotUpBytesPerSec = hotspotUpBps
        )
    }

    private fun safeDelta(previous: Long, current: Long): Long {
        if (previous < 0L || current < 0L) return 0L
        return if (current >= previous) current - previous else 0L
    }
}

