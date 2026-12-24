package com.example.domain

import com.example.domain.model.DailyTraffic
import com.example.domain.model.DataDisplayUnit
import com.example.domain.model.NetworkKind
import com.example.domain.model.SessionResetPolicy
import com.example.domain.model.SessionStats
import com.example.domain.model.SpeedUnit
import com.example.domain.model.TrafficCounters
import com.example.domain.usecase.CalculateSpeedUseCase
import com.example.domain.usecase.ExportCsvUseCase
import com.example.domain.usecase.FormatSpeedUseCase
import com.example.domain.usecase.LogicalDayUseCase
import com.example.domain.usecase.NetworkConnectionSnapshot
import com.example.domain.usecase.RollupStatsUseCase
import com.example.domain.usecase.SessionResetUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class DomainUseCasesTest {

    private val speedUseCase = CalculateSpeedUseCase()
    private val logicalDay = LogicalDayUseCase(TimeZone.getTimeZone("UTC"))
    private val rollup = RollupStatsUseCase(logicalDay)
    private val formatter = FormatSpeedUseCase()
    private val csv = ExportCsvUseCase(logicalDay)

    @Test
    fun calculateSpeed_separatesWifiAndMobileDeltas() {
        val prev = TrafficCounters(
            totalRxBytes = 1000L,
            totalTxBytes = 500L,
            mobileRxBytes = 200L,
            mobileTxBytes = 100L,
            elapsedRealtimeMs = 10_000L
        )
        val curr = TrafficCounters(
            totalRxBytes = 11_000L, // +10,000 total rx
            totalTxBytes = 4_500L,  // +4,000 total tx
            mobileRxBytes = 3_200L, // +3,000 mobile rx -> 7,000 wifi rx
            mobileTxBytes = 1_100L, // +1,000 mobile tx -> 3,000 wifi tx
            elapsedRealtimeMs = 12_000L // 2 s
        )
        val delta = speedUseCase.calculate(prev, curr, NetworkKind.WIFI)
        assertEquals(5_000L, delta.downBytesPerSec)
        assertEquals(2_000L, delta.upBytesPerSec)
        assertEquals(3_000L, delta.mobileRxDelta)
        assertEquals(1_000L, delta.mobileTxDelta)
        assertEquals(7_000L, delta.wifiRxDelta)
        assertEquals(3_000L, delta.wifiTxDelta)
    }

    @Test
    fun calculateSpeed_handlesRebootResetSafely() {
        val prev = TrafficCounters(50_000L, 20_000L, 10_000L, 5_000L, 10_000L)
        val curr = TrafficCounters(500L, 200L, 100L, 50L, 11_000L)
        val delta = speedUseCase.calculate(prev, curr, NetworkKind.MOBILE)
        assertEquals(0L, delta.downBytesPerSec)
        assertEquals(0L, delta.upBytesPerSec)
        assertEquals(0L, delta.totalDeltaBytes)
    }

    @Test
    fun logicalDay_honorsStartingHourOfDay() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.DECEMBER, 23, 5, 30)
        }
        val dayAt0530Start0 = logicalDay.epochDayFor(cal.timeInMillis, startingHourOfDay = 0)
        val dayAt0530Start6 = logicalDay.epochDayFor(cal.timeInMillis, startingHourOfDay = 6)
        assertEquals(dayAt0530Start0 - 1L, dayAt0530Start6)

        cal.set(Calendar.HOUR_OF_DAY, 6)
        cal.set(Calendar.MINUTE, 0)
        val dayAt0600Start6 = logicalDay.epochDayFor(cal.timeInMillis, startingHourOfDay = 6)
        assertEquals(dayAt0530Start0, dayAt0600Start6)
    }

    @Test
    fun weekStartMonday_handlesSundayAndMondayProperly() {
        // 2026-12-23 is Wednesday
        val wedCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.DECEMBER, 23, 12, 0)
        }
        val wedDay = logicalDay.epochDayFor(wedCal.timeInMillis, 0)
        val monStart = logicalDay.weekStartMonday(wedDay)
        assertEquals("2026-12-21", logicalDay.formatIsoDate(monStart))

        // Sunday 2026-12-27 must still belong to week starting 2026-12-21
        val sunDay = wedDay + 4L
        assertEquals("2026-12-21", logicalDay.formatIsoDate(logicalDay.weekStartMonday(sunDay)))
    }

    @Test
    fun rollup_distinguishesCalendarWeekFromRolling7DaysAndQuota() {
        // 2026-12-23 Wednesday -> Monday is 2026-12-21 (wedDay - 2)
        val wedCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.DECEMBER, 23, 12, 0)
        }
        val today = logicalDay.epochDayFor(wedCal.timeInMillis, 0)
        val records = listOf(
            DailyTraffic(today, mobileRxBytes = 300L, wifiRxBytes = 700L),
            DailyTraffic(today - 2L, mobileRxBytes = 200L, wifiRxBytes = 300L), // Monday
            DailyTraffic(today - 3L, mobileRxBytes = 500L, wifiRxBytes = 500L)  // Previous Sunday
        )
        val summary = rollup.compute(
            records = records,
            todayEpochDay = today,
            session = SessionStats(NetworkKind.MOBILE, rxBytes = 100L),
            monthlyLimitBytes = 800L
        )
        assertEquals(1_000L, summary.today.totalBytes)
        // Mon-Sun = Mon (500) + Wed (1000) = 1500
        assertEquals(1_500L, summary.thisWeek.totalBytes)
        // Rolling 7d = prev Sun (1000) + Mon (500) + Wed (1000) = 2500
        assertEquals(2_500L, summary.last7Days.totalBytes)
        assertEquals(1_000L, summary.thisMonth.mobileBytes)
        assertTrue(summary.isQuotaExceeded)
        assertFalse(summary.session.totalBytes == 0L)
    }

    @Test
    fun formatSpeed_supportsBytesAndBitsAndCompactIcon() {
        assertEquals("1.00 KB/s", formatter.formatSpeed(1024L, SpeedUnit.BYTES_PER_SEC))
        assertEquals("8.19 Kbps", formatter.formatSpeed(1024L, SpeedUnit.BITS_PER_SEC))
        assertEquals("1.5M", formatter.formatBytesCompact((1.5 * 1024 * 1024).toLong()))
        assertEquals("124" to "KB", formatter.formatIconParts(124L * 1024L, SpeedUnit.BYTES_PER_SEC))
    }

    @Test
    fun formatSpeed_supportsFixedDisplayUnits() {
        assertEquals("0 KB", formatter.formatBytes(0L, DataDisplayUnit.KB))
        assertEquals("10.0 KB", formatter.formatBytes(10L * 1024L, DataDisplayUnit.KB))
        assertEquals("0.50 MB", formatter.formatBytes(512L * 1024L, DataDisplayUnit.MB))
        assertEquals("0.001 GB", formatter.formatBytes(1024L * 1024L, DataDisplayUnit.GB))
        assertEquals("0.50 MB/s", formatter.formatSpeed(512L * 1024L, SpeedUnit.BYTES_PER_SEC, DataDisplayUnit.MB))
        assertEquals("4.19 Mbps", formatter.formatSpeed(512L * 1024L, SpeedUnit.BITS_PER_SEC, DataDisplayUnit.MB))
        assertEquals("2.00 MB", formatter.formatBytesCompact(2L * 1024L * 1024L, DataDisplayUnit.MB))
        assertEquals("0" to "KB/s", formatter.formatIconParts(0L, SpeedUnit.BYTES_PER_SEC, DataDisplayUnit.KB))
        assertEquals("0.5" to "MB/s", formatter.formatIconParts(512L * 1024L, SpeedUnit.BYTES_PER_SEC, DataDisplayUnit.MB))
        assertEquals("4.2" to "Mbps", formatter.formatIconParts(512L * 1024L, SpeedUnit.BITS_PER_SEC, DataDisplayUnit.MB))
    }

    @Test
    fun exportCsv_includesHeaderAndSortedRows() {
        val output = csv.buildCsv(
            listOf(
                DailyTraffic(epochDay = 10L, mobileRxBytes = 100L, wifiRxBytes = 200L),
                DailyTraffic(epochDay = 12L, mobileRxBytes = 300L, wifiRxBytes = 400L)
            )
        )
        val lines = output.trim().lines()
        assertEquals(3, lines.size)
        assertTrue(lines[0].startsWith("date,mobile_rx_bytes"))
        assertTrue(lines[1].contains(",300,0,300,400,0,400,700"))
    }

    @Test
    fun sessionReset_networkChangeResetsOnWifiSwitchAndOfflineGapButNotSameWifi() {
        val policy = SessionResetUseCase()
        val homeWifi = NetworkConnectionSnapshot(NetworkKind.WIFI, ssid = "Home", networkId = "101")
        val officeWifi = NetworkConnectionSnapshot(NetworkKind.WIFI, ssid = "Office", networkId = "102")
        val hiddenOtherWifi = NetworkConnectionSnapshot(NetworkKind.WIFI, ssid = null, networkId = "103")
        val mobile = NetworkConnectionSnapshot(NetworkKind.MOBILE, ssid = null, networkId = "201")
        val mobileHandoff = NetworkConnectionSnapshot(NetworkKind.MOBILE, ssid = null, networkId = "202")
        val offline = NetworkConnectionSnapshot(NetworkKind.NONE)

        // Going offline does not reset by itself
        assertFalse(policy.shouldResetSession(SessionResetPolicy.NETWORK_CHANGE, homeWifi, offline))
        // Signal change on same Wi-Fi handle & SSID does not reset
        assertFalse(policy.shouldResetSession(SessionResetPolicy.NETWORK_CHANGE, homeWifi, homeWifi))
        // Switching Wi-Fi networks resets even when SSID is hidden
        assertTrue(policy.shouldResetSession(SessionResetPolicy.NETWORK_CHANGE, homeWifi, officeWifi))
        assertTrue(policy.shouldResetSession(SessionResetPolicy.NETWORK_CHANGE, homeWifi, hiddenOtherWifi))
        // Switching Wi-Fi <-> Mobile resets (remembering lastActive across offline gap)
        assertTrue(policy.shouldResetSession(SessionResetPolicy.NETWORK_CHANGE, homeWifi, mobile))
        // Mobile carrier handoff does not falsely reset session
        assertFalse(policy.shouldResetSession(SessionResetPolicy.NETWORK_CHANGE, mobile, mobileHandoff))
    }

    @Test
    fun sessionReset_wifiMobileOnlyAndManualOnlyRespectPolicy() {
        val policy = SessionResetUseCase()
        val homeWifi = NetworkConnectionSnapshot(NetworkKind.WIFI, ssid = "Home", networkId = "101")
        val officeWifi = NetworkConnectionSnapshot(NetworkKind.WIFI, ssid = "Office", networkId = "102")
        val mobile = NetworkConnectionSnapshot(NetworkKind.MOBILE, ssid = null, networkId = "201")

        // WIFI_MOBILE_SWITCH ignores Wi-Fi -> Wi-Fi but resets on Wi-Fi -> Mobile
        assertFalse(policy.shouldResetSession(SessionResetPolicy.WIFI_MOBILE_SWITCH, homeWifi, officeWifi))
        assertTrue(policy.shouldResetSession(SessionResetPolicy.WIFI_MOBILE_SWITCH, homeWifi, mobile))

        // MANUAL_ONLY never auto-resets
        assertFalse(policy.shouldResetSession(SessionResetPolicy.MANUAL_ONLY, homeWifi, officeWifi))
        assertFalse(policy.shouldResetSession(SessionResetPolicy.MANUAL_ONLY, homeWifi, mobile))
    }

    @Test
    fun sessionStats_preservesIndependentMobileAndWifiTotals() {
        val session = SessionStats(
            networkKind = NetworkKind.MOBILE,
            rxBytes = 300L,
            txBytes = 100L,
            mobileBytes = 150L,
            wifiBytes = 250L
        )
        assertEquals(400L, session.totalBytes)
        assertEquals(150L, session.mobileBytes)
        assertEquals(250L, session.wifiBytes)
    }
}
