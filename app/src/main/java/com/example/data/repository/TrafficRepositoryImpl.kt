package com.example.data.repository

import com.example.data.local.TrafficDao
import com.example.domain.model.DailyTraffic
import com.example.domain.repository.TrafficRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TrafficRepositoryImpl(
    private val dao: TrafficDao
) : TrafficRepository {

    override fun observeAllDaily(): Flow<List<DailyTraffic>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun addTrafficDelta(delta: DailyTraffic) {
        if (delta.totalBytes <= 0L) return
        dao.addDelta(
            epochDay = delta.epochDay,
            mobileRx = delta.mobileRxBytes,
            mobileTx = delta.mobileTxBytes,
            wifiRx = delta.wifiRxBytes,
            wifiTx = delta.wifiTxBytes,
            hotspotRx = delta.hotspotRxBytes,
            hotspotTx = delta.hotspotTxBytes
        )
    }

    override suspend fun clearAll() {
        dao.clearAll()
    }

    override suspend fun clearSelective(clearMobile: Boolean, clearWifi: Boolean, clearHotspot: Boolean) {
        if (!clearMobile && !clearWifi && !clearHotspot) return
        dao.clearSelective(clearMobile = clearMobile, clearWifi = clearWifi, clearHotspot = clearHotspot)
    }
}
