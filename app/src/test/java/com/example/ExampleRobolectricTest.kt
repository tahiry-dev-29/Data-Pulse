package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DataPulseDatabase
import com.example.data.repository.TrafficRepositoryImpl
import com.example.domain.model.DailyTraffic
import com.example.domain.model.NetworkKind
import com.example.service.SpeedMonitorCoordinator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: DataPulseDatabase
    private lateinit var repository: TrafficRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, DataPulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = TrafficRepositoryImpl(db.trafficDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun repository_mergesDeltasAndClearsHistory() = runTest {
        repository.addTrafficDelta(DailyTraffic(epochDay = 20_000L, mobileRxBytes = 500L, wifiRxBytes = 1000L))
        repository.addTrafficDelta(DailyTraffic(epochDay = 20_000L, mobileRxBytes = 250L, wifiTxBytes = 500L))

        val rows = repository.observeAllDaily().first()
        assertEquals(1, rows.size)
        assertEquals(750L, rows[0].mobileRxBytes)
        assertEquals(1000L, rows[0].wifiRxBytes)
        assertEquals(500L, rows[0].wifiTxBytes)

        repository.clearAll()
        assertTrue(repository.observeAllDaily().first().isEmpty())
    }

    @Test
    fun coordinator_resetsSessionOnNetworkSwitch() {
        val coordinator = SpeedMonitorCoordinator()
        coordinator.update {
            it.copy(
                networkKind = NetworkKind.WIFI,
                session = it.session.copy(networkKind = NetworkKind.WIFI, rxBytes = 4096L)
            )
        }
        coordinator.resetSession(nowMs = 12345L, networkKind = NetworkKind.MOBILE)
        val after = coordinator.state.value
        assertEquals(NetworkKind.MOBILE, after.session.networkKind)
        assertEquals(0L, after.session.totalBytes)
        assertEquals(12345L, after.session.startedAtMs)
    }

    @Test
    fun repository_clearsSelectiveCountersAndPrunesEmptyDays() = runTest {
        repository.addTrafficDelta(DailyTraffic(epochDay = 20_001L, mobileRxBytes = 300L, wifiRxBytes = 700L, hotspotRxBytes = 200L))
        repository.addTrafficDelta(DailyTraffic(epochDay = 20_002L, mobileRxBytes = 400L, wifiRxBytes = 0L))

        repository.clearSelective(clearMobile = true, clearWifi = false, clearHotspot = false)
        val afterMobileClear = repository.observeAllDaily().first()
        assertEquals(1, afterMobileClear.size)
        assertEquals(20_001L, afterMobileClear[0].epochDay)
        assertEquals(0L, afterMobileClear[0].mobileRxBytes)
        assertEquals(700L, afterMobileClear[0].wifiRxBytes)
        assertEquals(200L, afterMobileClear[0].hotspotRxBytes)

        repository.clearSelective(clearMobile = false, clearWifi = true, clearHotspot = false)
        val afterWifiClear = repository.observeAllDaily().first()
        assertEquals(1, afterWifiClear.size)
        assertEquals(0L, afterWifiClear[0].wifiRxBytes)
        assertEquals(200L, afterWifiClear[0].hotspotRxBytes)

        repository.clearSelective(clearMobile = false, clearWifi = false, clearHotspot = true)
        assertTrue(repository.observeAllDaily().first().isEmpty())
    }

    @Test
    fun hotspotMonitor_detectsHotspotViaStickyBroadcastWithoutNetworkInterface() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val monitor = com.example.data.network.HotspotMonitor(context)
        val idleSnapshot = monitor.inspect(activeTrafficDetected = false)
        assertEquals(false, idleSnapshot.isHotspotActive)

        val activeSnapshot = monitor.inspect(activeTrafficDetected = true)
        assertTrue(activeSnapshot.isHotspotActive)
    }

    @Test
    fun playtime_accumulatesMonotonicallyAndSurvivesClearAllAndSettingsUpdates() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val settingsRepo = com.example.data.prefs.SettingsRepositoryImpl(context)
        var elapsedMs = 1_000L
        val fakeClock = object : com.example.domain.repository.Clock {
            override fun currentTimeMillis(): Long = 100_000L
            override fun elapsedRealtimeMillis(): Long = elapsedMs
        }
        val tracker = com.example.service.PlaytimeTracker(settingsRepo, fakeClock, this)

        tracker.onForegroundStarted()
        elapsedMs = 46_000L // +45s
        tracker.flushActiveInterval()

        assertEquals(45_000L, settingsRepo.settings.first().totalPlaytimeMs)

        // Updating another preference and wiping all traffic data must NOT reset playtime
        settingsRepo.updateSettings { it.copy(monthlyLimitMb = 500L) }
        repository.addTrafficDelta(DailyTraffic(epochDay = 20_003L, mobileRxBytes = 1000L))
        repository.clearAll()

        elapsedMs = 61_000L // +15s more
        tracker.flushActiveInterval()

        val updated = settingsRepo.settings.first()
        assertEquals(500L, updated.monthlyLimitMb)
        assertEquals(60_000L, updated.totalPlaytimeMs)
    }

    @Test
    fun settings_persistsCustomRefreshIntervalAndRendererStaysWithinBounds() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val settingsRepo = com.example.data.prefs.SettingsRepositoryImpl(context)

        assertEquals(1_000L, settingsRepo.settings.first().refreshIntervalMs)
        settingsRepo.updateSettings { it.copy(refreshIntervalMs = 5_000L) }
        assertEquals(5_000L, settingsRepo.settings.first().refreshIntervalMs)

        val renderer = com.example.core.notification.SpeedIconRenderer(sizePx = 128)
        val icon = renderer.render(valueText = "0", unitText = "KB/s", scalePercent = 120)
        val bmp = icon.loadDrawable(context)
        assertTrue(bmp != null)
        renderer.release()

        assertEquals(100, settingsRepo.settings.first().notificationIconScalePercent)
        settingsRepo.updateSettings { it.copy(notificationIconScalePercent = 200) }
        assertEquals(120, settingsRepo.settings.first().notificationIconScalePercent)
    }

    @Test
    fun hotspotNotificationDisplay_persistsAndInvalidatesDiffKey() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val settingsRepo = com.example.data.prefs.SettingsRepositoryImpl(context)

        assertEquals(
            com.example.domain.model.HotspotNotificationDisplay.TODAY_TOTAL,
            settingsRepo.settings.first().hotspotNotificationDisplay
        )

        settingsRepo.updateSettings {
            it.copy(hotspotNotificationDisplay = com.example.domain.model.HotspotNotificationDisplay.LIVE_SPEED)
        }
        val updated = settingsRepo.settings.first()
        assertEquals(
            com.example.domain.model.HotspotNotificationDisplay.LIVE_SPEED,
            updated.hotspotNotificationDisplay
        )

        val live = com.example.domain.model.LiveMonitorState(
            networkKind = NetworkKind.MOBILE,
            isHotspotActive = true,
            hotspotSessionBytes = 1024L,
            hotspotDownBytesPerSec = 512L,
            hotspotConnectedClients = 1
        )
        val keyToday = com.example.core.notification.DataPulseNotificationBuilder.buildDiffKey(
            live = live,
            todayMobileBytes = 100L,
            todayWifiBytes = 200L,
            todayHotspotBytes = 300L,
            settings = updated.copy(hotspotNotificationDisplay = com.example.domain.model.HotspotNotificationDisplay.TODAY_TOTAL)
        )
        val keySpeed = com.example.core.notification.DataPulseNotificationBuilder.buildDiffKey(
            live = live,
            todayMobileBytes = 100L,
            todayWifiBytes = 200L,
            todayHotspotBytes = 300L,
            settings = updated
        )
        val keyTwoClients = com.example.core.notification.DataPulseNotificationBuilder.buildDiffKey(
            live = live.copy(hotspotConnectedClients = 2),
            todayMobileBytes = 100L,
            todayWifiBytes = 200L,
            todayHotspotBytes = 300L,
            settings = updated
        )
        val keyZeroClients = com.example.core.notification.DataPulseNotificationBuilder.buildDiffKey(
            live = live.copy(hotspotConnectedClients = 0),
            todayMobileBytes = 100L,
            todayWifiBytes = 200L,
            todayHotspotBytes = 300L,
            settings = updated
        )
        val keyNullClients = com.example.core.notification.DataPulseNotificationBuilder.buildDiffKey(
            live = live.copy(hotspotConnectedClients = null),
            todayMobileBytes = 100L,
            todayWifiBytes = 200L,
            todayHotspotBytes = 300L,
            settings = updated
        )
        assertTrue(keyToday != keySpeed)
        assertTrue(keySpeed != keyTwoClients)
        assertEquals(keyNullClients, keyZeroClients)
        assertTrue(keyZeroClients != keySpeed)
        assertEquals("120 KB", com.example.core.notification.DataPulseNotificationBuilder.formatHotspotMetric("120 KB", null))
        assertEquals("120 KB", com.example.core.notification.DataPulseNotificationBuilder.formatHotspotMetric("120 KB", 0))
        assertEquals("120 KB (1)", com.example.core.notification.DataPulseNotificationBuilder.formatHotspotMetric("120 KB", 1))
        assertTrue(com.example.data.network.HotspotMonitor.isSoftApInterfaceName("swlan0"))
        assertTrue(com.example.data.network.HotspotMonitor.isSoftApInterfaceName("ap0"))
        assertEquals(false, com.example.data.network.HotspotMonitor.isSoftApInterfaceName("wlan0"))

        val arpLines = sequenceOf(
            "IP address       HW type     Flags       HW address            Mask     Device",
            "192.168.43.10    0x1         0x2         aa:bb:cc:dd:ee:01     *        ap0",
            "192.168.43.11    0x1         0x0         00:00:00:00:00:00     *        ap0",
            "192.168.43.12    0x1         0x2         aa:bb:cc:dd:ee:02     *        swlan0",
            "192.168.1.1      0x1         0x2         11:22:33:44:55:66     *        wlan0"
        )
        assertEquals(2, com.example.data.network.HotspotMonitor.parseArpClientCount(arpLines))
    }
}
