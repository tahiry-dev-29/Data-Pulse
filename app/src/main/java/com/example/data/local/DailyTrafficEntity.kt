package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.DailyTraffic

@Entity(tableName = "daily_traffic")
data class DailyTrafficEntity(
    @PrimaryKey val epochDay: Long,
    val mobileRxBytes: Long,
    val mobileTxBytes: Long,
    val wifiRxBytes: Long,
    val wifiTxBytes: Long
) {
    fun toDomain(): DailyTraffic = DailyTraffic(
        epochDay = epochDay,
        mobileRxBytes = mobileRxBytes,
        mobileTxBytes = mobileTxBytes,
        wifiRxBytes = wifiRxBytes,
        wifiTxBytes = wifiTxBytes
    )
}
