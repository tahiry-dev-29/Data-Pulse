package com.example.domain

import com.example.domain.model.HotspotNotificationDisplay
import com.example.domain.model.LiveMonitorState
import com.example.domain.model.MonitorStatus
import com.example.domain.model.NetworkKind
import com.example.domain.usecase.ResolveNotificationSlotsUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResolveNotificationSlotsUseCaseTest {

    private val resolver = ResolveNotificationSlotsUseCase()

    @Test
    fun wifiOnly_showsWifiAndHidesHotspot() {
        val state = LiveMonitorState(
            status = MonitorStatus.RUNNING,
            networkKind = NetworkKind.WIFI,
            isHotspotActive = false,
            downBytesPerSec = 12_000L,
            upBytesPerSec = 3_000L
        )
        val result = resolver.resolve(state, todayHotspotBytes = 5_000L, HotspotNotificationDisplay.TODAY_TOTAL)
        assertTrue(result.showWifiSlot)
        assertFalse(result.showHotspotSlot)
        assertEquals(12_000L, result.iconDownBytesPerSec)
        assertEquals(12_000L, result.displayDownBytesPerSec)
        assertEquals(3_000L, result.displayUpBytesPerSec)
    }

    @Test
    fun hotspotOnly_replacesWifiWithHotspot() {
        val state = LiveMonitorState(
            status = MonitorStatus.RUNNING,
            networkKind = NetworkKind.MOBILE,
            isHotspotActive = true,
            downBytesPerSec = 8_000L,
            upBytesPerSec = 2_000L,
            hotspotDownBytesPerSec = 5_000L,
            hotspotUpBytesPerSec = 1_000L,
            hotspotSessionBytes = 90_000L
        )
        val result = resolver.resolve(state, todayHotspotBytes = 250_000L, HotspotNotificationDisplay.TODAY_TOTAL)
        assertFalse(result.showWifiSlot)
        assertTrue(result.showHotspotSlot)
        assertEquals(250_000L, result.hotspotMetricBytesOrBps)
        assertFalse(result.hotspotMetricIsSpeed)
        assertEquals(8_000L, result.iconDownBytesPerSec)
    }

    @Test
    fun wifiAndHotspotActive_showsBothSideBySide() {
        val state = LiveMonitorState(
            status = MonitorStatus.RUNNING,
            networkKind = NetworkKind.WIFI,
            isHotspotActive = true,
            downBytesPerSec = 20_000L,
            upBytesPerSec = 4_000L,
            hotspotDownBytesPerSec = 6_000L,
            hotspotUpBytesPerSec = 1_500L,
            hotspotSessionBytes = 42_000L
        )
        val sessionRes = resolver.resolve(state, todayHotspotBytes = 250_000L, HotspotNotificationDisplay.SESSION_TOTAL)
        assertTrue(sessionRes.showWifiSlot)
        assertTrue(sessionRes.showHotspotSlot)
        assertEquals(42_000L, sessionRes.hotspotMetricBytesOrBps)
        assertFalse(sessionRes.hotspotMetricIsSpeed)

        val speedRes = resolver.resolve(state, todayHotspotBytes = 250_000L, HotspotNotificationDisplay.LIVE_SPEED)
        assertTrue(speedRes.showWifiSlot)
        assertTrue(speedRes.showHotspotSlot)
        assertEquals(7_500L, speedRes.hotspotMetricBytesOrBps)
        assertTrue(speedRes.hotspotMetricIsSpeed)
    }

    @Test
    fun neitherActive_keepsWifiTotalSlotAndZerosSpeeds() {
        val state = LiveMonitorState(
            status = MonitorStatus.RUNNING,
            networkKind = NetworkKind.NONE,
            isHotspotActive = false,
            downBytesPerSec = 9_999L,
            upBytesPerSec = 4_444L
        )
        val result = resolver.resolve(state, todayHotspotBytes = 10_000L, HotspotNotificationDisplay.TODAY_TOTAL)
        assertTrue(result.showWifiSlot)
        assertFalse(result.showHotspotSlot)
        assertEquals(0L, result.iconDownBytesPerSec)
        assertEquals(0L, result.displayDownBytesPerSec)
        assertEquals(0L, result.displayUpBytesPerSec)
    }

    @Test
    fun pausedOrExcluded_zerosIconSpeedAndHotspotLiveSpeed() {
        val paused = LiveMonitorState(
            status = MonitorStatus.PAUSED,
            networkKind = NetworkKind.WIFI,
            isHotspotActive = true,
            downBytesPerSec = 5_000L,
            upBytesPerSec = 1_000L,
            hotspotDownBytesPerSec = 3_000L,
            hotspotUpBytesPerSec = 500L
        )
        val result = resolver.resolve(paused, todayHotspotBytes = 50_000L, HotspotNotificationDisplay.LIVE_SPEED)
        assertEquals(0L, result.iconDownBytesPerSec)
        assertEquals(0L, result.hotspotMetricBytesOrBps)
        assertTrue(result.hotspotMetricIsSpeed)
    }

    @Test
    fun onlyWhenConnected_hidesOnlyWhenOfflineAndHotspotInactive() {
        val offline = LiveMonitorState(networkKind = NetworkKind.NONE, isHotspotActive = false)
        val offlineHotspot = LiveMonitorState(networkKind = NetworkKind.NONE, isHotspotActive = true)
        val wifi = LiveMonitorState(networkKind = NetworkKind.WIFI, isHotspotActive = false)
        val mobile = LiveMonitorState(networkKind = NetworkKind.MOBILE, isHotspotActive = false)

        assertTrue(resolver.shouldHideNotification(offline, showOnlyWhenConnected = true))
        assertFalse(resolver.shouldHideNotification(offline, showOnlyWhenConnected = false))
        assertFalse(resolver.shouldHideNotification(offlineHotspot, showOnlyWhenConnected = true))
        assertFalse(resolver.shouldHideNotification(wifi, showOnlyWhenConnected = true))
        assertFalse(resolver.shouldHideNotification(mobile, showOnlyWhenConnected = true))
    }
}
