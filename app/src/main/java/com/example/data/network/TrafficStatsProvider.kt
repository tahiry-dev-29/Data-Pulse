package com.example.data.network

import android.net.TrafficStats
import android.os.SystemClock
import com.example.domain.model.TrafficCounters
import com.example.domain.repository.TrafficStatsSource

class TrafficStatsProvider : TrafficStatsSource {

    override fun readCounters(): TrafficCounters? {
        val totalRx = TrafficStats.getTotalRxBytes()
        val totalTx = TrafficStats.getTotalTxBytes()
        if (totalRx == TrafficStats.UNSUPPORTED.toLong() || totalTx == TrafficStats.UNSUPPORTED.toLong()) {
            return null
        }
        val mobileRx = TrafficStats.getMobileRxBytes().coerceAtLeast(0L)
        val mobileTx = TrafficStats.getMobileTxBytes().coerceAtLeast(0L)
        return TrafficCounters(
            totalRxBytes = totalRx,
            totalTxBytes = totalTx,
            mobileRxBytes = mobileRx,
            mobileTxBytes = mobileTx,
            elapsedRealtimeMs = SystemClock.elapsedRealtime()
        )
    }
}
