package com.example.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.di.AppContainer
import com.example.domain.model.DailyTraffic
import com.example.domain.model.DashboardSummary
import com.example.domain.model.HistoryRange
import com.example.domain.model.LiveMonitorState
import com.example.domain.model.UserSettings
import com.example.domain.repository.Clock
import com.example.domain.repository.HotspotInspector
import com.example.domain.repository.SettingsRepository
import com.example.domain.repository.TrafficRepository
import com.example.domain.usecase.ExportCsvUseCase
import com.example.domain.usecase.FormatSpeedUseCase
import com.example.domain.usecase.LogicalDayUseCase
import com.example.domain.usecase.RollupStatsUseCase
import com.example.service.SpeedMonitorCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DashboardUiState(
    val live: LiveMonitorState = LiveMonitorState(),
    val settings: UserSettings = UserSettings(),
    val summary: DashboardSummary = DashboardSummary(),
    val displayedRows: List<DailyTraffic> = emptyList(),
    val allRows: List<DailyTraffic> = emptyList(),
    val todayEpochDay: Long = 0L
)

class DashboardViewModel(
    private val trafficRepository: TrafficRepository,
    private val settingsRepository: SettingsRepository,
    private val monitorCoordinator: SpeedMonitorCoordinator,
    private val hotspotInspector: HotspotInspector,
    private val rollupStats: RollupStatsUseCase,
    private val logicalDay: LogicalDayUseCase,
    private val exportCsv: ExportCsvUseCase,
    private val clock: Clock,
    val formatter: FormatSpeedUseCase
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        trafficRepository.observeAllDaily(),
        settingsRepository.settings
            .map { it.copy(totalPlaytimeMs = 0L) }
            .distinctUntilChanged(),
        monitorCoordinator.state
    ) { persisted, settings, live ->
        val today = logicalDay.epochDayFor(clock.currentTimeMillis(), settings.startingHourOfDay)
        val merged = rollupStats.mergePending(persisted, live.pendingFlush)
        val summary = rollupStats.compute(
            records = merged,
            todayEpochDay = today,
            session = live.session,
            monthlyLimitBytes = settings.monthlyLimitBytes
        )
        val visibleRows = when (val days = settings.historyRange.days) {
            null -> merged
            else -> {
                val minDay = today - (days - 1).toLong()
                merged.filter { it.epochDay >= minDay }
            }
        }
        DashboardUiState(
            live = live,
            settings = settings,
            summary = summary,
            displayedRows = visibleRows,
            allRows = merged,
            todayEpochDay = today
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )

    fun refreshHotspotState() {
        viewModelScope.launch {
            val activeTraffic = monitorCoordinator.state.value.hotspotTotalSpeedBps > 0L
            val snapshot = withContext(Dispatchers.Default) {
                hotspotInspector.inspect(activeTrafficDetected = activeTraffic)
            }
            monitorCoordinator.update {
                it.copy(
                    isHotspotActive = snapshot.isHotspotActive,
                    hasUsageAccessPermission = snapshot.hasUsageAccessPermission
                )
            }
        }
    }

    fun setHistoryRange(range: HistoryRange) {
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(historyRange = range) }
        }
    }

    fun buildCsvContent(): String = exportCsv.buildCsv(uiState.value.allRows)

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(
                trafficRepository = container.trafficRepository,
                settingsRepository = container.settingsRepository,
                monitorCoordinator = container.monitorCoordinator,
                hotspotInspector = container.hotspotInspector,
                rollupStats = container.rollupStatsUseCase,
                logicalDay = container.logicalDayUseCase,
                exportCsv = container.exportCsvUseCase,
                clock = container.clock,
                formatter = container.formatSpeedUseCase
            ) as T
        }
    }
}
