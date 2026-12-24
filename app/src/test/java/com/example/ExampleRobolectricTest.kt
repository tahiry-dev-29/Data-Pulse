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

@RunWith(RobolectricTestRunner::class)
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
        repository.addTrafficDelta(DailyTraffic(epochDay = 20_001L, mobileRxBytes = 300L, wifiRxBytes = 700L))
        repository.addTrafficDelta(DailyTraffic(epochDay = 20_002L, mobileRxBytes = 400L, wifiRxBytes = 0L))

        repository.clearSelective(clearMobile = true, clearWifi = false)
        val afterMobileClear = repository.observeAllDaily().first()
        assertEquals(1, afterMobileClear.size)
        assertEquals(20_001L, afterMobileClear[0].epochDay)
        assertEquals(0L, afterMobileClear[0].mobileRxBytes)
        assertEquals(700L, afterMobileClear[0].wifiRxBytes)

        repository.clearSelective(clearMobile = false, clearWifi = true)
        assertTrue(repository.observeAllDaily().first().isEmpty())
    }
}
