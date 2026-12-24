package com.example.service

import com.example.domain.model.DailyTraffic
import com.example.domain.model.LiveMonitorState
import com.example.domain.model.MonitorStatus
import com.example.domain.model.NetworkKind
import com.example.domain.model.SessionStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-memory reactive state hub shared between [SpeedMonitorService] and UI ViewModels.
 * Keeps UI completely decoupled from Service binding leaks.
 */
class SpeedMonitorCoordinator {
    private val _state = MutableStateFlow(LiveMonitorState())
    val state: StateFlow<LiveMonitorState> = _state.asStateFlow()

    fun update(transform: (LiveMonitorState) -> LiveMonitorState) {
        _state.update(transform)
    }

    fun resetSession(nowMs: Long, networkKind: NetworkKind) {
        _state.update {
            it.copy(
                session = SessionStats(
                    networkKind = networkKind,
                    rxBytes = 0L,
                    txBytes = 0L,
                    startedAtMs = nowMs
                )
            )
        }
    }

    fun clearPendingFlush(newEpochDay: Long) {
        _state.update {
            it.copy(pendingFlush = DailyTraffic(epochDay = newEpochDay))
        }
    }

    fun clearPendingSelective(
        clearMobile: Boolean,
        clearWifi: Boolean,
        clearHotspot: Boolean = false,
        newEpochDay: Long
    ) {
        _state.update { current ->
            val p = current.pendingFlush
            val updated = DailyTraffic(
                epochDay = if (p.epochDay > 0L) p.epochDay else newEpochDay,
                mobileRxBytes = if (clearMobile) 0L else p.mobileRxBytes,
                mobileTxBytes = if (clearMobile) 0L else p.mobileTxBytes,
                wifiRxBytes = if (clearWifi) 0L else p.wifiRxBytes,
                wifiTxBytes = if (clearWifi) 0L else p.wifiTxBytes,
                hotspotRxBytes = if (clearHotspot) 0L else p.hotspotRxBytes,
                hotspotTxBytes = if (clearHotspot) 0L else p.hotspotTxBytes
            )
            current.copy(pendingFlush = updated)
        }
    }

    fun markStopped() {
        _state.update {
            it.copy(
                status = MonitorStatus.STOPPED,
                downBytesPerSec = 0L,
                upBytesPerSec = 0L,
                hotspotDownBytesPerSec = 0L,
                hotspotUpBytesPerSec = 0L,
                hotspotSessionBytes = 0L,
                hotspotConnectedClients = null,
                pendingFlush = DailyTraffic(epochDay = 0L)
            )
        }
    }
}
