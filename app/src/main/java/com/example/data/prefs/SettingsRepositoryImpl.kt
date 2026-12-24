package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.DataDisplayUnit
import com.example.domain.model.HistoryRange
import com.example.domain.model.HotspotNotificationDisplay
import com.example.domain.model.NotificationTapAction
import com.example.domain.model.SessionResetPolicy
import com.example.domain.model.SpeedUnit
import com.example.domain.model.UserSettings
import com.example.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataPulseDataStore: DataStore<Preferences> by preferencesDataStore(name = "datapulse_prefs")

class SettingsRepositoryImpl(
    private val context: Context
) : SettingsRepository {

    override val settings: Flow<UserSettings> = context.dataPulseDataStore.data
        .catch { err -> if (err is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw err }
        .map { prefs -> prefs.toUserSettings() }

    override suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        context.dataPulseDataStore.edit { mutable ->
            val updated = transform(mutable.toUserSettings())
            mutable[KEY_SPEED_UNIT] = updated.speedUnit.name
            mutable[KEY_DATA_DISPLAY_UNIT] = updated.dataDisplayUnit.name
            mutable[KEY_NOTIF_ICON_SCALE_V3_PCT] = updated.notificationIconScalePercent.coerceIn(
                UserSettings.MIN_ICON_SCALE_PERCENT,
                UserSettings.MAX_ICON_SCALE_PERCENT
            )
            mutable[KEY_MONTHLY_LIMIT_MB] = updated.monthlyLimitMb.coerceAtLeast(0L)
            mutable[KEY_STARTING_HOUR] = updated.startingHourOfDay.coerceIn(0, 23)
            mutable[KEY_HIDE_LOCKSCREEN] = updated.hideLockscreenNotification
            mutable[KEY_ONLY_CONNECTED] = updated.showOnlyWhenConnected
            mutable[KEY_TAP_ACTION] = updated.tapAction.name
            mutable[KEY_AUTO_BOOT] = updated.autoStartOnBoot
            mutable[KEY_EXCLUDED_SSIDS] = updated.excludedWifiSsids
            mutable[KEY_HISTORY_RANGE] = updated.historyRange.name
            mutable[KEY_SESSION_RESET_POLICY] = updated.sessionResetPolicy.name
            mutable[KEY_REFRESH_INTERVAL_MS] = updated.refreshIntervalMs.coerceIn(
                UserSettings.MIN_REFRESH_INTERVAL_MS,
                UserSettings.MAX_REFRESH_INTERVAL_MS
            )
            mutable[KEY_HOTSPOT_NOTIF_DISPLAY] = updated.hotspotNotificationDisplay.name
        }
    }

    override suspend fun addPlaytimeDelta(deltaMs: Long) {
        if (deltaMs <= 0L) return
        context.dataPulseDataStore.edit { mutable ->
            val current = (mutable[KEY_TOTAL_PLAYTIME_MS] ?: 0L).coerceAtLeast(0L)
            mutable[KEY_TOTAL_PLAYTIME_MS] = current + deltaMs
        }
    }

    private fun Preferences.toUserSettings(): UserSettings {
        val migratedScale = this[KEY_NOTIF_ICON_SCALE_V3_PCT]
            ?: this[KEY_NOTIF_ICON_SCALE_V2_PCT]?.let { oldV2 ->
                // Old 200% corresponds to new 100% standard status-bar size.
                if (oldV2 == 80 || oldV2 >= 180) UserSettings.DEFAULT_ICON_SCALE_PERCENT
                else ((oldV2.toFloat() / 200f) * 100f).toInt().coerceIn(
                    UserSettings.MIN_ICON_SCALE_PERCENT,
                    UserSettings.MAX_ICON_SCALE_PERCENT
                )
            }
            ?: UserSettings.DEFAULT_ICON_SCALE_PERCENT
        return UserSettings(
            speedUnit = runCatching {
                SpeedUnit.valueOf(this[KEY_SPEED_UNIT] ?: SpeedUnit.BYTES_PER_SEC.name)
            }.getOrDefault(SpeedUnit.BYTES_PER_SEC),
            dataDisplayUnit = runCatching {
                DataDisplayUnit.valueOf(this[KEY_DATA_DISPLAY_UNIT] ?: DataDisplayUnit.AUTO.name)
            }.getOrDefault(DataDisplayUnit.AUTO),
            notificationIconScalePercent = migratedScale.coerceIn(
                UserSettings.MIN_ICON_SCALE_PERCENT,
                UserSettings.MAX_ICON_SCALE_PERCENT
            ),
            monthlyLimitMb = (this[KEY_MONTHLY_LIMIT_MB] ?: 0L).coerceAtLeast(0L),
            startingHourOfDay = (this[KEY_STARTING_HOUR] ?: 0).coerceIn(0, 23),
            hideLockscreenNotification = this[KEY_HIDE_LOCKSCREEN] ?: false,
            showOnlyWhenConnected = this[KEY_ONLY_CONNECTED] ?: false,
            tapAction = runCatching {
                NotificationTapAction.valueOf(this[KEY_TAP_ACTION] ?: NotificationTapAction.OPEN_APP.name)
            }.getOrDefault(NotificationTapAction.OPEN_APP),
            autoStartOnBoot = this[KEY_AUTO_BOOT] ?: true,
            excludedWifiSsids = this[KEY_EXCLUDED_SSIDS] ?: emptySet(),
            historyRange = runCatching {
                HistoryRange.valueOf(this[KEY_HISTORY_RANGE] ?: HistoryRange.DAYS_30.name)
            }.getOrDefault(HistoryRange.DAYS_30),
            sessionResetPolicy = runCatching {
                SessionResetPolicy.valueOf(
                    this[KEY_SESSION_RESET_POLICY] ?: SessionResetPolicy.NETWORK_CHANGE.name
                )
            }.getOrDefault(SessionResetPolicy.NETWORK_CHANGE),
            refreshIntervalMs = (this[KEY_REFRESH_INTERVAL_MS] ?: UserSettings.DEFAULT_REFRESH_INTERVAL_MS)
                .coerceIn(UserSettings.MIN_REFRESH_INTERVAL_MS, UserSettings.MAX_REFRESH_INTERVAL_MS),
            hotspotNotificationDisplay = runCatching {
                HotspotNotificationDisplay.valueOf(
                    this[KEY_HOTSPOT_NOTIF_DISPLAY] ?: HotspotNotificationDisplay.TODAY_TOTAL.name
                )
            }.getOrDefault(HotspotNotificationDisplay.TODAY_TOTAL),
            totalPlaytimeMs = (this[KEY_TOTAL_PLAYTIME_MS] ?: 0L).coerceAtLeast(0L)
        )
    }

    companion object {
        private val KEY_SPEED_UNIT = stringPreferencesKey("speed_unit")
        private val KEY_DATA_DISPLAY_UNIT = stringPreferencesKey("data_display_unit")
        private val KEY_NOTIF_ICON_SCALE_V2_PCT = intPreferencesKey("notif_icon_scale_v2_pct")
        private val KEY_NOTIF_ICON_SCALE_V3_PCT = intPreferencesKey("notif_icon_scale_v3_pct")
        private val KEY_MONTHLY_LIMIT_MB = longPreferencesKey("monthly_limit_mb")
        private val KEY_STARTING_HOUR = intPreferencesKey("starting_hour")
        private val KEY_HIDE_LOCKSCREEN = booleanPreferencesKey("hide_lockscreen")
        private val KEY_ONLY_CONNECTED = booleanPreferencesKey("only_connected")
        private val KEY_TAP_ACTION = stringPreferencesKey("tap_action")
        private val KEY_AUTO_BOOT = booleanPreferencesKey("auto_boot")
        private val KEY_EXCLUDED_SSIDS = stringSetPreferencesKey("excluded_ssids")
        private val KEY_HISTORY_RANGE = stringPreferencesKey("history_range")
        private val KEY_SESSION_RESET_POLICY = stringPreferencesKey("session_reset_policy")
        private val KEY_REFRESH_INTERVAL_MS = longPreferencesKey("refresh_interval_ms")
        private val KEY_HOTSPOT_NOTIF_DISPLAY = stringPreferencesKey("hotspot_notif_display")
        private val KEY_TOTAL_PLAYTIME_MS = longPreferencesKey("total_playtime_ms")
    }
}
