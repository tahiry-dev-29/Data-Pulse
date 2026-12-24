package com.example.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.IBinder
import androidx.test.core.app.ApplicationProvider
import com.example.core.notification.DataPulseNotificationBuilder
import com.example.data.network.HotspotMonitor
import com.example.data.network.NetworkCallbackMonitor
import com.example.domain.model.LiveMonitorState
import com.example.domain.model.MonitorStatus
import com.example.domain.model.NetworkKind
import com.example.domain.model.UserSettings
import com.example.domain.usecase.LogicalDayUseCase
import com.example.domain.usecase.RollupStatsUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnlyWhenConnectedBehaviorTest {

    private class DummyService : Service() {
        override fun onBind(intent: Intent?): IBinder? = null
    }

    private fun createController(): Triple<Service, ServiceNotificationController, NotificationManager> {
        val service = Robolectric.buildService(DummyService::class.java).create().get()
        val manager = service.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val controller = ServiceNotificationController(
            service = service,
            rollupStatsUseCase = RollupStatsUseCase(LogicalDayUseCase()),
            notificationManager = manager
        )
        return Triple(service, controller, manager)
    }

    @Test
    fun controller_hidesAndRestoresAcrossWifiMobileHotspotAndToggle() {
        val (_, controller, manager) = createController()
        val shadowManager = shadowOf(manager)
        val onlyConnected = UserSettings(showOnlyWhenConnected = true)
        val alwaysShow = UserSettings(showOnlyWhenConnected = false)

        // 1. Offline + Only when connected ON -> stays hidden (no flash)
        val offline = LiveMonitorState(status = MonitorStatus.RUNNING, networkKind = NetworkKind.NONE, isHotspotActive = false)
        controller.refresh(offline, emptyList(), todayEpochDay = 20_000L, settings = onlyConnected, force = true)
        assertFalse(controller.isInForeground)
        assertNull(shadowManager.getNotification(DataPulseNotificationBuilder.NOTIFICATION_ID))

        // 2. Wi-Fi connects -> promoted and visible
        val wifi = offline.copy(networkKind = NetworkKind.WIFI, downBytesPerSec = 4_096L)
        controller.refresh(wifi, emptyList(), todayEpochDay = 20_000L, settings = onlyConnected, force = true)
        assertTrue(controller.isInForeground)
        assertNotNull(shadowManager.getNotification(DataPulseNotificationBuilder.NOTIFICATION_ID))

        // 3. Wi-Fi disconnects (no mobile, no hotspot) -> removed even on force = true
        controller.refresh(offline, emptyList(), todayEpochDay = 20_000L, settings = onlyConnected, force = true)
        assertFalse(controller.isInForeground)
        assertNull(shadowManager.getNotification(DataPulseNotificationBuilder.NOTIFICATION_ID))

        // 4. Hotspot turns on while offline -> visible again
        val hotspotOnly = offline.copy(isHotspotActive = true)
        controller.refresh(hotspotOnly, emptyList(), todayEpochDay = 20_000L, settings = onlyConnected, force = true)
        assertTrue(controller.isInForeground)
        assertNotNull(shadowManager.getNotification(DataPulseNotificationBuilder.NOTIFICATION_ID))

        // 5. Hotspot turns off while offline -> removed again
        controller.refresh(offline, emptyList(), todayEpochDay = 20_000L, settings = onlyConnected, force = true)
        assertFalse(controller.isInForeground)
        assertNull(shadowManager.getNotification(DataPulseNotificationBuilder.NOTIFICATION_ID))

        // 6. Mobile connects -> visible again
        val mobile = offline.copy(networkKind = NetworkKind.MOBILE, downBytesPerSec = 2_048L)
        controller.refresh(mobile, emptyList(), todayEpochDay = 20_000L, settings = onlyConnected, force = true)
        assertTrue(controller.isInForeground)
        assertNotNull(shadowManager.getNotification(DataPulseNotificationBuilder.NOTIFICATION_ID))

        // 7. Disconnect then disable setting -> visible again
        controller.refresh(offline, emptyList(), todayEpochDay = 20_000L, settings = onlyConnected, force = true)
        assertFalse(controller.isInForeground)
        controller.refresh(offline, emptyList(), todayEpochDay = 20_000L, settings = alwaysShow, force = true)
        assertTrue(controller.isInForeground)
        assertNotNull(shadowManager.getNotification(DataPulseNotificationBuilder.NOTIFICATION_ID))

        controller.release()
    }

    @Test
    fun systemEventsReceiver_distinguishesWifiDisabledAndExplicitEmptyTetherArrays() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val wifiEvents = mutableListOf<Boolean>()
        val hotspotEvents = mutableListOf<Boolean?>()

        val receiver = SystemEventsReceiver(
            context = context,
            onScreenChanged = {},
            onWifiDisabledOrDisabling = { wifiEvents.add(it) },
            onHotspotStateChanged = { hotspotEvents.add(it) }
        )
        receiver.register()
        try {
            context.sendBroadcast(
                Intent(WifiManager.WIFI_STATE_CHANGED_ACTION)
                    .putExtra(WifiManager.EXTRA_WIFI_STATE, WifiManager.WIFI_STATE_DISABLING)
            )
            context.sendBroadcast(
                Intent(WifiManager.WIFI_STATE_CHANGED_ACTION)
                    .putExtra(WifiManager.EXTRA_WIFI_STATE, WifiManager.WIFI_STATE_DISABLED)
            )
            context.sendBroadcast(
                Intent(HotspotMonitor.ACTION_TETHER_STATE_CHANGED)
                    .putStringArrayListExtra(HotspotMonitor.EXTRA_TETHER_ARRAY, arrayListOf("ap0"))
            )
            context.sendBroadcast(
                Intent(HotspotMonitor.ACTION_TETHER_STATE_CHANGED)
                    .putStringArrayListExtra(HotspotMonitor.EXTRA_TETHER_ARRAY, arrayListOf())
            )
            context.sendBroadcast(Intent(HotspotMonitor.ACTION_TETHER_STATE_CHANGED))
            shadowOf(android.os.Looper.getMainLooper()).idle()
        } finally {
            receiver.unregister()
        }

        assertEquals(listOf(false, true), wifiEvents)
        assertEquals(listOf<Boolean?>(true, false, null), hotspotEvents)
    }

    @Test
    fun networkCallbackMonitor_ignoresLostWifiAndNonInternetNetworks() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val shadowCm = shadowOf(cm)

        val activeNetwork: Network = cm.activeNetwork ?: error("Expected default Robolectric network")
        val wifiInternetCaps: NetworkCapabilities = ShadowNetworkCapabilities.newInstance().also {
            shadowOf(it).addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            shadowOf(it).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        shadowCm.setNetworkCapabilities(activeNetwork, wifiInternetCaps)

        val monitor = NetworkCallbackMonitor(context)
        monitor.refreshCurrentNetwork()
        assertEquals(NetworkKind.WIFI, monitor.networkState.value.kind)

        // When WIFI_STATE_DISABLED arrives before CM drops activeNetwork, ignoreWifi must yield NONE
        monitor.refreshCurrentNetwork(ignoreWifi = true)
        assertEquals(NetworkKind.NONE, monitor.networkState.value.kind)

        // When onLost fires while activeNetwork still points to the lost network, must yield NONE
        monitor.refreshCurrentNetwork(lostNetwork = activeNetwork)
        assertEquals(NetworkKind.NONE, monitor.networkState.value.kind)

        // A cellular network WITHOUT NET_CAPABILITY_INTERNET (e.g. IMS/VoLTE) must NOT keep state connected
        val imsCaps: NetworkCapabilities = ShadowNetworkCapabilities.newInstance().also {
            shadowOf(it).addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
        }
        shadowCm.setNetworkCapabilities(activeNetwork, imsCaps)
        monitor.refreshCurrentNetwork()
        assertEquals(NetworkKind.NONE, monitor.networkState.value.kind)

        // A cellular network WITH NET_CAPABILITY_INTERNET must report MOBILE
        val mobileInternetCaps: NetworkCapabilities = ShadowNetworkCapabilities.newInstance().also {
            shadowOf(it).addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            shadowOf(it).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        shadowCm.setNetworkCapabilities(activeNetwork, mobileInternetCaps)
        monitor.refreshCurrentNetwork()
        assertEquals(NetworkKind.MOBILE, monitor.networkState.value.kind)
    }
}
