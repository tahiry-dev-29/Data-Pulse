package com.example.domain.usecase

import com.example.domain.model.DailyTraffic
import com.example.domain.model.DashboardSummary
import com.example.domain.model.SessionStats
import com.example.domain.model.TrafficPeriodTotals

/**
 * Aggregates persisted daily buckets + unflushed RAM delta into Session / Today / Week (Mon–Sun)
 * / Last 7 days / Last 30 days / Month totals.
 */
class RollupStatsUseCase(
    private val logicalDay: LogicalDayUseCase = LogicalDayUseCase()
) {
    fun mergePending(
        persisted: List<DailyTraffic>,
        pending: DailyTraffic
    ): List<DailyTraffic> {
        if (pending.totalBytes == 0L || pending.epochDay <= 0L) {
            return persisted.sortedByDescending { it.epochDay }
        }
        val byDay = persisted.associateBy { it.epochDay }.toMutableMap()
        val existing = byDay[pending.epochDay]
        byDay[pending.epochDay] = if (existing != null) existing + pending else pending
        return byDay.values.sortedByDescending { it.epochDay }
    }

    fun compute(
        records: List<DailyTraffic>,
        todayEpochDay: Long,
        session: SessionStats,
        monthlyLimitBytes: Long
    ): DashboardSummary {
        val weekStart = logicalDay.weekStartMonday(todayEpochDay)
        val monthStart = logicalDay.monthStart(todayEpochDay)
        val last7Start = todayEpochDay - 6L
        val last30Start = todayEpochDay - 29L

        var todayMobile = 0L
        var todayWifi = 0L
        var weekMobile = 0L
        var weekWifi = 0L
        var last7Mobile = 0L
        var last7Wifi = 0L
        var last30Mobile = 0L
        var last30Wifi = 0L
        var monthMobile = 0L
        var monthWifi = 0L

        for (day in records) {
            val d = day.epochDay
            if (d == todayEpochDay) {
                todayMobile += day.mobileBytes
                todayWifi += day.wifiBytes
            }
            if (d in weekStart..todayEpochDay) {
                weekMobile += day.mobileBytes
                weekWifi += day.wifiBytes
            }
            if (d in last7Start..todayEpochDay) {
                last7Mobile += day.mobileBytes
                last7Wifi += day.wifiBytes
            }
            if (d in last30Start..todayEpochDay) {
                last30Mobile += day.mobileBytes
                last30Wifi += day.wifiBytes
            }
            if (d in monthStart..todayEpochDay) {
                monthMobile += day.mobileBytes
                monthWifi += day.wifiBytes
            }
        }

        return DashboardSummary(
            session = session,
            today = TrafficPeriodTotals(todayMobile, todayWifi),
            thisWeek = TrafficPeriodTotals(weekMobile, weekWifi),
            last7Days = TrafficPeriodTotals(last7Mobile, last7Wifi),
            last30Days = TrafficPeriodTotals(last30Mobile, last30Wifi),
            thisMonth = TrafficPeriodTotals(monthMobile, monthWifi),
            monthlyMobileLimitBytes = monthlyLimitBytes
        )
    }
}
