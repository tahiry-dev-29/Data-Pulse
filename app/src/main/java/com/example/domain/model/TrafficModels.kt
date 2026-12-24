package com.example.domain.model

/**
 * Snapshot of cumulative device traffic counters from the OS.
 */
data class TrafficCounters(
    val totalRxBytes: Long,
    val totalTxBytes: Long,
    val mobileRxBytes: Long,
    val mobileTxBytes: Long,
    val elapsedRealtimeMs: Long,
    val hotspotRxBytes: Long = 0L,
    val hotspotTxBytes: Long = 0L,
    val hasHotspotCounters: Boolean = false,
    val isHotspotActive: Boolean = false
)

/**
 * Delta bytes measured between two samples, classified by network interface.
 */
data class TrafficDelta(
    val downBytesPerSec: Long,
    val upBytesPerSec: Long,
    val mobileRxDelta: Long,
    val mobileTxDelta: Long,
    val wifiRxDelta: Long,
    val wifiTxDelta: Long,
    val hotspotRxDelta: Long = 0L,
    val hotspotTxDelta: Long = 0L,
    val hotspotDownBytesPerSec: Long = 0L,
    val hotspotUpBytesPerSec: Long = 0L
) {
    val totalSpeedBps: Long get() = downBytesPerSec + upBytesPerSec
    val hotspotTotalSpeedBps: Long get() = hotspotDownBytesPerSec + hotspotUpBytesPerSec
    val totalDeltaBytes: Long get() =
        mobileRxDelta + mobileTxDelta + wifiRxDelta + wifiTxDelta + hotspotRxDelta + hotspotTxDelta
    val mobileDeltaBytes: Long get() = mobileRxDelta + mobileTxDelta
    val wifiDeltaBytes: Long get() = wifiRxDelta + wifiTxDelta
    val hotspotDeltaBytes: Long get() = hotspotRxDelta + hotspotTxDelta

    companion object {
        val ZERO = TrafficDelta(0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L)
    }
}

/**
 * Aggregated traffic record for a single logical day (shifted by startingHourOfDay).
 */
data class DailyTraffic(
    val epochDay: Long,
    val mobileRxBytes: Long = 0L,
    val mobileTxBytes: Long = 0L,
    val wifiRxBytes: Long = 0L,
    val wifiTxBytes: Long = 0L,
    val hotspotRxBytes: Long = 0L,
    val hotspotTxBytes: Long = 0L
) {
    val mobileBytes: Long get() = mobileRxBytes + mobileTxBytes
    val wifiBytes: Long get() = wifiRxBytes + wifiTxBytes
    val hotspotBytes: Long get() = hotspotRxBytes + hotspotTxBytes
    val totalBytes: Long get() = mobileBytes + wifiBytes + hotspotBytes

    operator fun plus(other: DailyTraffic): DailyTraffic = DailyTraffic(
        epochDay = epochDay,
        mobileRxBytes = mobileRxBytes + other.mobileRxBytes,
        mobileTxBytes = mobileTxBytes + other.mobileTxBytes,
        wifiRxBytes = wifiRxBytes + other.wifiRxBytes,
        wifiTxBytes = wifiTxBytes + other.wifiTxBytes,
        hotspotRxBytes = hotspotRxBytes + other.hotspotRxBytes,
        hotspotTxBytes = hotspotTxBytes + other.hotspotTxBytes
    )
}

/**
 * Active network session accumulated in RAM. Reset behavior follows [SessionResetPolicy].
 */
data class SessionStats(
    val networkKind: NetworkKind = NetworkKind.NONE,
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val startedAtMs: Long = 0L,
    val mobileBytes: Long = if (networkKind == NetworkKind.MOBILE) rxBytes + txBytes else 0L,
    val wifiBytes: Long = if (networkKind == NetworkKind.WIFI) rxBytes + txBytes else 0L,
    val hotspotBytes: Long = 0L
) {
    val totalBytes: Long get() = rxBytes + txBytes
}

data class TrafficPeriodTotals(
    val mobileBytes: Long = 0L,
    val wifiBytes: Long = 0L,
    val hotspotBytes: Long = 0L
) {
    val totalBytes: Long get() = mobileBytes + wifiBytes + hotspotBytes

    companion object {
        val ZERO = TrafficPeriodTotals(0L, 0L, 0L)
    }
}

data class DashboardSummary(
    val session: SessionStats = SessionStats(),
    val today: TrafficPeriodTotals = TrafficPeriodTotals.ZERO,
    val thisWeek: TrafficPeriodTotals = TrafficPeriodTotals.ZERO,
    val last7Days: TrafficPeriodTotals = TrafficPeriodTotals.ZERO,
    val last30Days: TrafficPeriodTotals = TrafficPeriodTotals.ZERO,
    val thisMonth: TrafficPeriodTotals = TrafficPeriodTotals.ZERO,
    val monthlyMobileLimitBytes: Long = 0L
) {
    // Carrier cellular quota includes device mobile usage plus mobile-backed hotspot sharing.
    private val cellularMonthBytes: Long get() = thisMonth.mobileBytes + thisMonth.hotspotBytes

    val quotaProgress: Float?
        get() = if (monthlyMobileLimitBytes <= 0L) null
        else (cellularMonthBytes.toFloat() / monthlyMobileLimitBytes.toFloat()).coerceIn(0f, 1f)

    val isQuotaExceeded: Boolean
        get() = monthlyMobileLimitBytes > 0L && cellularMonthBytes >= monthlyMobileLimitBytes
}

data class UserSettings(
    val speedUnit: SpeedUnit = SpeedUnit.BYTES_PER_SEC,
    val dataDisplayUnit: DataDisplayUnit = DataDisplayUnit.AUTO,
    val notificationIconScalePercent: Int = DEFAULT_ICON_SCALE_PERCENT,
    val monthlyLimitMb: Long = 0L,
    val startingHourOfDay: Int = 0,
    val hideLockscreenNotification: Boolean = false,
    val showOnlyWhenConnected: Boolean = false,
    val tapAction: NotificationTapAction = NotificationTapAction.OPEN_APP,
    val autoStartOnBoot: Boolean = true,
    val excludedWifiSsids: Set<String> = emptySet(),
    val historyRange: HistoryRange = HistoryRange.DAYS_30,
    val sessionResetPolicy: SessionResetPolicy = SessionResetPolicy.NETWORK_CHANGE,
    val refreshIntervalMs: Long = DEFAULT_REFRESH_INTERVAL_MS,
    val hotspotNotificationDisplay: HotspotNotificationDisplay = HotspotNotificationDisplay.TODAY_TOTAL,
    val totalPlaytimeMs: Long = 0L
) {
    val monthlyLimitBytes: Long get() = monthlyLimitMb.coerceAtLeast(0L) * 1024L * 1024L

    companion object {
        const val MIN_ICON_SCALE_PERCENT = 40
        const val MAX_ICON_SCALE_PERCENT = 120
        const val DEFAULT_ICON_SCALE_PERCENT = 100
        const val ICON_SCALE_STEP_PERCENT = 5
        const val MIN_REFRESH_INTERVAL_MS = 1_000L
        const val MAX_REFRESH_INTERVAL_MS = 5_000L
        const val DEFAULT_REFRESH_INTERVAL_MS = 1_000L
        val REFRESH_INTERVAL_OPTIONS_MS = listOf(1_000L, 2_000L, 3_000L, 5_000L)
    }
}

data class LiveMonitorState(
    val status: MonitorStatus = MonitorStatus.STOPPED,
    val networkKind: NetworkKind = NetworkKind.NONE,
    val currentSsid: String? = null,
    val isSsidExcluded: Boolean = false,
    val downBytesPerSec: Long = 0L,
    val upBytesPerSec: Long = 0L,
    val isHotspotActive: Boolean = false,
    val hasUsageAccessPermission: Boolean = false,
    val hotspotDownBytesPerSec: Long = 0L,
    val hotspotUpBytesPerSec: Long = 0L,
    val hotspotSessionBytes: Long = 0L,
    val hotspotConnectedClients: Int? = null,
    val session: SessionStats = SessionStats(),
    val pendingFlush: DailyTraffic = DailyTraffic(epochDay = 0L),
    val speedHistory: List<Long> = emptyList()
) {
    val totalSpeedBps: Long get() = downBytesPerSec + upBytesPerSec
    val hotspotTotalSpeedBps: Long get() = hotspotDownBytesPerSec + hotspotUpBytesPerSec
    val isWifiConnected: Boolean get() = networkKind == NetworkKind.WIFI
}

