package com.example.domain.usecase

import com.example.domain.model.HotspotNotificationDisplay
import com.example.domain.model.LiveMonitorState
import com.example.domain.model.MonitorStatus
import com.example.domain.model.NetworkKind

/**
 * Visibility and metric rules for the persistent notification's Wi-Fi and Hotspot slots,
 * as well as the status-bar speed icon value.
 */
data class NotificationSlotState(
    val showWifiSlot: Boolean,
    val showHotspotSlot: Boolean,
    val iconDownBytesPerSec: Long,
    val displayDownBytesPerSec: Long,
    val displayUpBytesPerSec: Long,
    val hotspotMetricBytesOrBps: Long,
    val hotspotMetricIsSpeed: Boolean
)

class ResolveNotificationSlotsUseCase {

    fun resolve(
        live: LiveMonitorState,
        todayHotspotBytes: Long,
        hotspotDisplay: HotspotNotificationDisplay
    ): NotificationSlotState {
        val isWifiConnected = live.networkKind == NetworkKind.WIFI
        val isHotspotActive = live.isHotspotActive

        // Rules:
        // - Both Wi-Fi & Hotspot active -> show both side by side
        // - Hotspot active only         -> replace Wi-Fi with Hotspot
        // - Wi-Fi active only           -> show Wi-Fi only
        // - Neither active              -> show Wi-Fi with today's Wi-Fi total
        val showHotspotSlot = isHotspotActive
        val showWifiSlot = isWifiConnected || !isHotspotActive

        val isIdle = live.status == MonitorStatus.PAUSED ||
            live.isSsidExcluded ||
            live.networkKind == NetworkKind.NONE
        val downBps = if (isIdle) 0L else live.downBytesPerSec.coerceAtLeast(0L)
        val upBps = if (isIdle) 0L else live.upBytesPerSec.coerceAtLeast(0L)

        val (hotspotValue, isSpeed) = when (hotspotDisplay) {
            HotspotNotificationDisplay.TODAY_TOTAL -> todayHotspotBytes.coerceAtLeast(0L) to false
            HotspotNotificationDisplay.SESSION_TOTAL -> live.hotspotSessionBytes.coerceAtLeast(0L) to false
            HotspotNotificationDisplay.LIVE_SPEED -> {
                val speed = if (isHotspotActive && live.status != MonitorStatus.PAUSED) {
                    live.hotspotTotalSpeedBps.coerceAtLeast(0L)
                } else {
                    0L
                }
                speed to true
            }
        }

        return NotificationSlotState(
            showWifiSlot = showWifiSlot,
            showHotspotSlot = showHotspotSlot,
            iconDownBytesPerSec = downBps,
            displayDownBytesPerSec = downBps,
            displayUpBytesPerSec = upBps,
            hotspotMetricBytesOrBps = hotspotValue,
            hotspotMetricIsSpeed = isSpeed
        )
    }

    fun shouldHideNotification(live: LiveMonitorState, showOnlyWhenConnected: Boolean): Boolean =
        showOnlyWhenConnected && live.networkKind == NetworkKind.NONE && !live.isHotspotActive
}
