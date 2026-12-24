package com.example.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.di.AppContainer
import com.example.domain.model.DataDisplayUnit
import com.example.domain.model.NotificationTapAction
import com.example.domain.model.SessionResetPolicy
import com.example.domain.model.SpeedUnit
import com.example.domain.model.UserSettings
import com.example.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<UserSettings> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserSettings()
    )

    fun setSpeedUnit(unit: SpeedUnit) = update { it.copy(speedUnit = unit) }
    fun setDataDisplayUnit(unit: DataDisplayUnit) = update { it.copy(dataDisplayUnit = unit) }
    fun setNotificationIconScalePercent(percent: Int) = update {
        it.copy(
            notificationIconScalePercent = percent.coerceIn(
                UserSettings.MIN_ICON_SCALE_PERCENT,
                UserSettings.MAX_ICON_SCALE_PERCENT
            )
        )
    }
    fun setMonthlyLimitMb(limitMb: Long) = update { it.copy(monthlyLimitMb = limitMb.coerceAtLeast(0L)) }
    fun setStartingHour(hour: Int) = update { it.copy(startingHourOfDay = hour.coerceIn(0, 23)) }
    fun setHideLockscreen(hidden: Boolean) = update { it.copy(hideLockscreenNotification = hidden) }
    fun setShowOnlyWhenConnected(onlyConnected: Boolean) = update { it.copy(showOnlyWhenConnected = onlyConnected) }
    fun setTapAction(action: NotificationTapAction) = update { it.copy(tapAction = action) }
    fun setSessionResetPolicy(policy: SessionResetPolicy) = update { it.copy(sessionResetPolicy = policy) }
    fun setAutoStartOnBoot(enabled: Boolean) = update { it.copy(autoStartOnBoot = enabled) }

    fun setExcludedSsidsFromCsv(csv: String) {
        val parsed = csv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        update { it.copy(excludedWifiSsids = parsed) }
    }

    private fun update(transform: (UserSettings) -> UserSettings) {
        viewModelScope.launch {
            settingsRepository.updateSettings(transform)
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(container.settingsRepository) as T
        }
    }
}
