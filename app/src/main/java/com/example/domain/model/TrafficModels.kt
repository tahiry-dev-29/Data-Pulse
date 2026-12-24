package com.example.domain.model

/**
 * Snapshot of cumulative device traffic counters from the OS.
 */
data class TrafficCounters(
    val totalRxBytes: Long,
    val totalTxBytes: Long,
    val mobileRxBytes: Long,
    val mobileTxBytes: Long,
    val elapsedRealtimeMs: Long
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
    val wifiTxDelta: Long
) {
    val totalSpeedBps: Long get() = downBytesPerSec + upBytesPerSec
    val totalDeltaBytes: Long get() = mobileRxDelta + mobileTxDelta + wifiRxDelta + wifiTxDelta
    val mobileDeltaBytes: Long get() = mobileRxDelta + mobileTxDelta
    val wifiDeltaBytes: Long get() = wifiRxDelta + wifiTxDelta

    companion object {
        val ZERO = TrafficDelta(0L, 0L, 0L, 0L, 0L, 0L)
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
    val wifiTxBytes: Long = 0L
) {
    val mobileBytes: Long get() = mobileRxBytes + mobileTxBytes
    val wifiBytes: Long get() = wifiRxBytes + wifiTxBytes
    val totalBytes: Long get() = mobileBytes + wifiBytes

    operator fun plus(other: DailyTraffic): DailyTraffic = DailyTraffic(
        epochDay = epochDay,
        mobileRxBytes = mobileRxBytes + other.mobileRxBytes,
        mobileTxBytes = mobileTxBytes + other.mobileTxBytes,
        wifiRxBytes = wifiRxBytes + other.wifiRxBytes,
        wifiTxBytes = wifiTxBytes + other.wifiTxBytes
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
    val wifiBytes: Long = if (networkKind == NetworkKind.WIFI) rxBytes + txBytes else 0L
) {
    val totalBytes: Long get() = rxBytes + txBytes
}

data class TrafficPeriodTotals(
    val mobileBytes: Long = 0L,
    val wifiBytes: Long = 0L
) {
    val totalBytes: Long get() = mobileBytes + wifiBytes

    operator fun plus(other: TrafficPeriodTotals): TrafficPeriodTotals = TrafficPeriodTotals(
        mobileBytes = mobileBytes + other.mobileBytes,
        wifiBytes = wifiBytes + other.wifiBytes
    )

    companion object {
        val ZERO = TrafficPeriodTotals(0L, 0L)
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
    val quotaProgress: Float?
        get() = if (monthlyMobileLimitBytes <= 0L) null
        else (thisMonth.mobileBytes.toFloat() / monthlyMobileLimitBytes.toFloat()).coerceIn(0f, 1f)

    val isQuotaExceeded: Boolean
        get() = monthlyMobileLimitBytes > 0L && thisMonth.mobileBytes >= monthlyMobileLimitBytes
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
    val sessionResetPolicy: SessionResetPolicy = SessionResetPolicy.NETWORK_CHANGE
) {
    val monthlyLimitBytes: Long get() = monthlyLimitMb.coerceAtLeast(0L) * 1024L * 1024L

    companion object {
        const val MIN_ICON_SCALE_PERCENT = 40
        const val MAX_ICON_SCALE_PERCENT = 200
        const val DEFAULT_ICON_SCALE_PERCENT = 80
        const val ICON_SCALE_STEP_PERCENT = 5
    }
}

data class LiveMonitorState(
    val status: MonitorStatus = MonitorStatus.STOPPED,
    val networkKind: NetworkKind = NetworkKind.NONE,
    val currentSsid: String? = null,
    val isSsidExcluded: Boolean = false,
    val downBytesPerSec: Long = 0L,
    val upBytesPerSec: Long = 0L,
    val session: SessionStats = SessionStats(),
    val pendingFlush: DailyTraffic = DailyTraffic(epochDay = 0L),
    val speedHistory: List<Long> = emptyList()
) {
    val totalSpeedBps: Long get() = downBytesPerSec + upBytesPerSec
}
