package com.example.domain.usecase

import com.example.domain.model.DailyTraffic

/**
 * Generates a portable CSV export of daily Mobile and Wi-Fi traffic history.
 */
class ExportCsvUseCase(
    private val logicalDay: LogicalDayUseCase = LogicalDayUseCase()
) {
    fun buildCsv(records: List<DailyTraffic>): String {
        val builder = StringBuilder()
        builder.appendLine("date,mobile_rx_bytes,mobile_tx_bytes,mobile_total_bytes,wifi_rx_bytes,wifi_tx_bytes,wifi_total_bytes,hotspot_rx_bytes,hotspot_tx_bytes,hotspot_total_bytes,grand_total_bytes")
        records.sortedByDescending { it.epochDay }.forEach { row ->
            val date = logicalDay.formatIsoDate(row.epochDay)
            builder.appendLine(
                "$date,${row.mobileRxBytes},${row.mobileTxBytes},${row.mobileBytes}," +
                    "${row.wifiRxBytes},${row.wifiTxBytes},${row.wifiBytes}," +
                    "${row.hotspotRxBytes},${row.hotspotTxBytes},${row.hotspotBytes},${row.totalBytes}"
            )
        }
        return builder.toString()
    }
}
