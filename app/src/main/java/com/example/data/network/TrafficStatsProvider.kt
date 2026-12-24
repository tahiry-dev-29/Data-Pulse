package com.example.data.network

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.TrafficStats
import android.os.SystemClock
import com.example.domain.model.TrafficCounters
import com.example.domain.repository.HotspotInspector
import com.example.domain.repository.TrafficStatsSource

class TrafficStatsProvider(
    context: Context,
    private val hotspotInspector: HotspotInspector
) : TrafficStatsSource {

    private val appContext = context.applicationContext
    private val networkStatsManager =
        appContext.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
    private val tetheringQueryStartMs: Long =
        (System.currentTimeMillis() - ONE_DAY_MS).coerceAtLeast(0L)
    private var hadHotspotEnabled: Boolean = false

    override fun readCounters(): TrafficCounters? {
        val totalRx = TrafficStats.getTotalRxBytes()
        val totalTx = TrafficStats.getTotalTxBytes()
        if (totalRx == TrafficStats.UNSUPPORTED.toLong() || totalTx == TrafficStats.UNSUPPORTED.toLong()) {
            return null
        }
        val mobileRx = TrafficStats.getMobileRxBytes().coerceAtLeast(0L)
        val mobileTx = TrafficStats.getMobileTxBytes().coerceAtLeast(0L)

        val hotspotEnabled = hotspotInspector.isHotspotEnabled()
        val shouldQueryTethering = hotspotEnabled || hadHotspotEnabled
        val hasUsageAccess = shouldQueryTethering && hotspotInspector.hasUsageAccessPermission()
        val tethering = if (hasUsageAccess) readTetheringTotals() else null
        hadHotspotEnabled = hotspotEnabled

        return TrafficCounters(
            totalRxBytes = totalRx,
            totalTxBytes = totalTx,
            mobileRxBytes = mobileRx,
            mobileTxBytes = mobileTx,
            elapsedRealtimeMs = SystemClock.elapsedRealtime(),
            hotspotRxBytes = tethering?.first ?: 0L,
            hotspotTxBytes = tethering?.second ?: 0L,
            hasHotspotCounters = tethering != null,
            isHotspotActive = hotspotEnabled
        )
    }

    @Suppress("DEPRECATION")
    private fun readTetheringTotals(): Pair<Long, Long>? {
        val manager = networkStatsManager ?: return null
        val now = System.currentTimeMillis()
        var totalRx = 0L
        var totalTx = 0L
        var anySucceeded = false

        for (networkType in listOf(ConnectivityManager.TYPE_MOBILE, ConnectivityManager.TYPE_WIFI)) {
            runCatching {
                val stats = manager.querySummary(
                    networkType,
                    null,
                    tetheringQueryStartMs,
                    now
                )
                try {
                    val bucket = NetworkStats.Bucket()
                    while (stats.hasNextBucket()) {
                        stats.getNextBucket(bucket)
                        if (bucket.uid == NetworkStats.Bucket.UID_TETHERING) {
                            totalRx += bucket.rxBytes.coerceAtLeast(0L)
                            totalTx += bucket.txBytes.coerceAtLeast(0L)
                        }
                    }
                } finally {
                    stats.close()
                }
                anySucceeded = true
            }
        }
        return if (anySucceeded) totalRx to totalTx else null
    }

    private companion object {
        const val ONE_DAY_MS = 86_400_000L
    }
}

