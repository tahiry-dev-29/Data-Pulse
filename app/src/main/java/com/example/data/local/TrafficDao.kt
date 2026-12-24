package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TrafficDao {
    @Query("SELECT * FROM daily_traffic ORDER BY epochDay DESC")
    fun observeAll(): Flow<List<DailyTrafficEntity>>

    @Query("SELECT * FROM daily_traffic WHERE epochDay = :epochDay LIMIT 1")
    suspend fun getByDay(epochDay: Long): DailyTrafficEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DailyTrafficEntity)

    @Query("DELETE FROM daily_traffic")
    suspend fun clearAll()

    @Query("UPDATE daily_traffic SET mobileRxBytes = 0, mobileTxBytes = 0")
    suspend fun clearMobile()

    @Query("UPDATE daily_traffic SET wifiRxBytes = 0, wifiTxBytes = 0")
    suspend fun clearWifi()

    @Query("UPDATE daily_traffic SET hotspotRxBytes = 0, hotspotTxBytes = 0")
    suspend fun clearHotspot()

    @Query(
        "DELETE FROM daily_traffic WHERE mobileRxBytes = 0 AND mobileTxBytes = 0 " +
            "AND wifiRxBytes = 0 AND wifiTxBytes = 0 AND hotspotRxBytes = 0 AND hotspotTxBytes = 0"
    )
    suspend fun pruneEmptyDays()

    @Transaction
    suspend fun clearSelective(clearMobile: Boolean, clearWifi: Boolean, clearHotspot: Boolean = false) {
        if (clearMobile && clearWifi && clearHotspot) {
            clearAll()
            return
        }
        var changed = false
        if (clearMobile) {
            clearMobile()
            changed = true
        }
        if (clearWifi) {
            clearWifi()
            changed = true
        }
        if (clearHotspot) {
            clearHotspot()
            changed = true
        }
        if (changed) pruneEmptyDays()
    }

    @Transaction
    suspend fun addDelta(
        epochDay: Long,
        mobileRx: Long,
        mobileTx: Long,
        wifiRx: Long,
        wifiTx: Long,
        hotspotRx: Long = 0L,
        hotspotTx: Long = 0L
    ) {
        val current = getByDay(epochDay)
        val merged = if (current == null) {
            DailyTrafficEntity(epochDay, mobileRx, mobileTx, wifiRx, wifiTx, hotspotRx, hotspotTx)
        } else {
            current.copy(
                mobileRxBytes = current.mobileRxBytes + mobileRx,
                mobileTxBytes = current.mobileTxBytes + mobileTx,
                wifiRxBytes = current.wifiRxBytes + wifiRx,
                wifiTxBytes = current.wifiTxBytes + wifiTx,
                hotspotRxBytes = current.hotspotRxBytes + hotspotRx,
                hotspotTxBytes = current.hotspotTxBytes + hotspotTx
            )
        }
        upsert(merged)
    }
}
