package com.example.di

import android.content.Context
import com.example.core.util.SystemClockImpl
import com.example.data.local.DataPulseDatabase
import com.example.data.network.TrafficStatsProvider
import com.example.data.prefs.SettingsRepositoryImpl
import com.example.data.repository.TrafficRepositoryImpl
import com.example.domain.repository.Clock
import com.example.domain.repository.SettingsRepository
import com.example.domain.repository.TrafficRepository
import com.example.domain.repository.TrafficStatsSource
import com.example.domain.usecase.CalculateSpeedUseCase
import com.example.domain.usecase.ExportCsvUseCase
import com.example.domain.usecase.FormatSpeedUseCase
import com.example.domain.usecase.LogicalDayUseCase
import com.example.domain.usecase.RollupStatsUseCase
import com.example.domain.usecase.SessionResetUseCase
import com.example.service.SpeedMonitorCoordinator

/**
 * Lightweight manual dependency injection container (zero heavy DI framework overhead).
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val clock: Clock = SystemClockImpl()
    val database: DataPulseDatabase by lazy { DataPulseDatabase.create(appContext) }
    val trafficRepository: TrafficRepository by lazy { TrafficRepositoryImpl(database.trafficDao()) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepositoryImpl(appContext) }
    val trafficStatsSource: TrafficStatsSource by lazy { TrafficStatsProvider() }
    val monitorCoordinator: SpeedMonitorCoordinator = SpeedMonitorCoordinator()

    val logicalDayUseCase = LogicalDayUseCase()
    val calculateSpeedUseCase = CalculateSpeedUseCase()
    val rollupStatsUseCase = RollupStatsUseCase(logicalDayUseCase)
    val formatSpeedUseCase = FormatSpeedUseCase()
    val exportCsvUseCase = ExportCsvUseCase(logicalDayUseCase)
    val sessionResetUseCase = SessionResetUseCase()
}
