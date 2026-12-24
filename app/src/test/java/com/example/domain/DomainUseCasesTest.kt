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
import com.example.domain.usecase.FormatDurationUseCase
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
    fun calculateSpeed_separatesMobileAndHotspotWithoutPollutingWifi() {
        val prev = TrafficCounters(
            totalRxBytes = 1_000L,
            totalTxBytes = 500L,
            mobileRxBytes = 1_000L,
            mobileTxBytes = 500L,
            elapsedRealtimeMs = 10_000L,
            hotspotRxBytes = 200L,
            hotspotTxBytes = 100L,
            hasHotspotCounters = true,
            isHotspotActive = true
        )
        val curr = TrafficCounters(
            totalRxBytes = 21_000L, // doubled by AP forwarding on kernel total
            totalTxBytes = 8_500L,
            mobileRxBytes = 11_000L, // +10,000 mobile total (7,000 hotspot + 3,000 phone)
            mobileTxBytes = 4_500L,  // +4,000 mobile total (3,000 hotspot + 1,000 phone)
            elapsedRealtimeMs = 12_000L,
            hotspotRxBytes = 7_200L, // +7,000 hotspot rx
            hotspotTxBytes = 3_100L, // +3,000 hotspot tx
            hasHotspotCounters = true,
            isHotspotActive = true
        )
        val delta = speedUseCase.calculate(prev, curr, NetworkKind.MOBILE)
        assertEquals(0L, delta.wifiRxDelta)
        assertEquals(0L, delta.wifiTxDelta)
        assertEquals(7_000L, delta.hotspotRxDelta)
        assertEquals(3_000L, delta.hotspotTxDelta)
        assertEquals(3_000L, delta.mobileRxDelta)
        assertEquals(1_000L, delta.mobileTxDelta)
        assertEquals(3_500L, delta.hotspotDownBytesPerSec)
        assertEquals(1_500L, delta.hotspotUpBytesPerSec)
    }

    @Test
    fun calculateSpeed_withoutUsageAccessNeverCreditsWifiOnMobileHotspot() {
        val prev = TrafficCounters(
            totalRxBytes = 1_000L,
            totalTxBytes = 500L,
            mobileRxBytes = 1_000L,
            mobileTxBytes = 500L,
            elapsedRealtimeMs = 10_000L,
            hasHotspotCounters = false,
            isHotspotActive = true
        )
        val curr = TrafficCounters(
            totalRxBytes = 11_000L, // +10,000 total
            totalTxBytes = 4_500L,  // +4,000 total
            mobileRxBytes = 6_000L, // +5,000 mobile -> +5,000 AP forwarding excess
            mobileTxBytes = 2_500L, // +2,000 mobile -> +2,000 AP forwarding excess
            elapsedRealtimeMs = 12_000L,
            hasHotspotCounters = false,
            isHotspotActive = true
        )
        val delta = speedUseCase.calculate(prev, curr, NetworkKind.MOBILE)
        assertEquals(0L, delta.wifiRxDelta)
        assertEquals(0L, delta.wifiTxDelta)
        assertEquals(5_000L, delta.mobileRxDelta)
        assertEquals(5_000L, delta.hotspotRxDelta)
        assertEquals(2_000L, delta.hotspotTxDelta)
    }

    @Test
    fun calculateSpeed_infersLiveSoftApExcessWhenNetworkStatsManagerLagsAtZero() {
        val prev = TrafficCounters(
            totalRxBytes = 2_000L,
            totalTxBytes = 1_000L,
            mobileRxBytes = 2_000L,
            mobileTxBytes = 1_000L,
            elapsedRealtimeMs = 10_000L,
            hotspotRxBytes = 500L,
            hotspotTxBytes = 200L,
            hasHotspotCounters = true,
            isHotspotActive = false
        )
        val curr = TrafficCounters(
            totalRxBytes = 14_000L, // +12,000 total (mobile + SoftAP forwarding)
            totalTxBytes = 5_000L,  // +4,000 total
            mobileRxBytes = 8_000L, // +6,000 mobile -> +6,000 live SoftAP excess
            mobileTxBytes = 3_000L, // +2,000 mobile -> +2,000 live SoftAP excess
            elapsedRealtimeMs = 12_000L,
            hotspotRxBytes = 500L,  // NetworkStatsManager bucket hasn't flushed yet (+0)
            hotspotTxBytes = 200L,
            hasHotspotCounters = true,
            isHotspotActive = false
        )
        val delta = speedUseCase.calculate(prev, curr, NetworkKind.MOBILE, isVpnActive = false)
        assertEquals(0L, delta.wifiRxDelta)
        assertEquals(0L, delta.wifiTxDelta)
        assertEquals(6_000L, delta.mobileRxDelta)
        assertEquals(2_000L, delta.mobileTxDelta)
        assertEquals(6_000L, delta.hotspotRxDelta)
        assertEquals(2_000L, delta.hotspotTxDelta)
        assertEquals(3_000L, delta.hotspotDownBytesPerSec)
        assertEquals(1_000L, delta.hotspotUpBytesPerSec)
    }

    @Test
    fun calculateSpeed_doesNotMisattributeVpnExcessToHotspot() {
        val prev = TrafficCounters(
            totalRxBytes = 1_000L,
            totalTxBytes = 500L,
            mobileRxBytes = 1_000L,
            mobileTxBytes = 500L,
            elapsedRealtimeMs = 10_000L,
            hasHotspotCounters = false,
            isHotspotActive = false
        )
        val curr = TrafficCounters(
            totalRxBytes = 11_000L, // +10,000 (tun0 + rmnet double-count)
            totalTxBytes = 4_500L,
            mobileRxBytes = 6_000L, // +5,000 mobile
            mobileTxBytes = 2_500L,
            elapsedRealtimeMs = 12_000L,
            hasHotspotCounters = false,
            isHotspotActive = false
        )
        val delta = speedUseCase.calculate(prev, curr, NetworkKind.MOBILE, isVpnActive = true)
        assertEquals(0L, delta.wifiRxDelta)
        assertEquals(0L, delta.hotspotRxDelta)
        assertEquals(0L, delta.hotspotTxDelta)
        assertEquals(5_000L, delta.mobileRxDelta)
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
        assertEquals("124" to "KB/s", formatter.formatIconParts(124L * 1024L, SpeedUnit.BYTES_PER_SEC))
        assertEquals("1.0" to "MB/s", formatter.formatIconParts(1000L * 1024L, SpeedUnit.BYTES_PER_SEC))
        assertEquals("1.5" to "MB/s", formatter.formatIconParts((1.5 * 1024 * 1024).toLong(), SpeedUnit.BYTES_PER_SEC))
        assertEquals("1.0" to "GB/s", formatter.formatIconParts(1000L * 1024L * 1024L, SpeedUnit.BYTES_PER_SEC))
        assertEquals("124" to "Kb/s", formatter.formatIconParts(124L * 125L, SpeedUnit.BITS_PER_SEC))
        assertEquals("0.98 MB", formatter.formatBytes(1000L * 1024L, DataDisplayUnit.AUTO))
        assertEquals("0.98 GB", formatter.formatBytes(1000L * 1024L * 1024L, DataDisplayUnit.AUTO))
        assertEquals("1.00 MB/s", formatter.formatSpeed(1024L * 1024L, SpeedUnit.BYTES_PER_SEC, DataDisplayUnit.AUTO))
        assertEquals("1.0M", formatter.formatBytesCompact(1000L * 1024L, DataDisplayUnit.AUTO))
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
        assertEquals("1.00" to "KB/s", formatter.formatSpeedParts(1024L, SpeedUnit.BYTES_PER_SEC))
        assertEquals("8.19" to "Kbps", formatter.formatSpeedParts(1024L, SpeedUnit.BITS_PER_SEC))
        assertEquals("0" to "B/s", formatter.formatSpeedParts(0L, SpeedUnit.BYTES_PER_SEC))
        assertEquals("10.0" to "KB", formatter.formatBytesParts(10L * 1024L, DataDisplayUnit.KB))
    }

    @Test
    fun formatPlaytime_formatsCompactTabularDurations() {
        val dur = FormatDurationUseCase()
        assertEquals("0h 00m", dur.formatPlaytime(-500L))
        assertEquals("0h 01m", dur.formatPlaytime(65_000L))
        assertEquals("1h 23m", dur.formatPlaytime(((1 * 3600 + 23 * 60 + 45) * 1000L)))
        assertEquals("40h 12m", dur.formatPlaytime(((40 * 3600 + 12 * 60 + 30) * 1000L)))
    }

    @Test
    fun exportCsv_includesHeaderAndSortedRows() {
        val output = csv.buildCsv(
            listOf(
                DailyTraffic(epochDay = 10L, mobileRxBytes = 100L, wifiRxBytes = 200L),
                DailyTraffic(epochDay = 12L, mobileRxBytes = 300L, wifiRxBytes = 400L, hotspotRxBytes = 500L)
            )
        )
        val lines = output.trim().lines()
        assertEquals(3, lines.size)
        assertTrue(lines[0].contains("hotspot_rx_bytes"))
        assertTrue(lines[1].contains(",300,0,300,400,0,400,500,0,500,1200"))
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
