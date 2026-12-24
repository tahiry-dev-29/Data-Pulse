package com.example.feature.settings

import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.designsystem.LocalDataPulseAccents
import com.example.domain.model.DataDisplayUnit
import com.example.domain.model.HotspotNotificationDisplay
import com.example.domain.model.NotificationTapAction
import com.example.domain.model.SessionResetPolicy
import com.example.domain.model.SpeedUnit
import com.example.domain.model.UserSettings
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: UserSettings,
    totalPlaytimeText: String = "0h 00m",
    onBack: () -> Unit,
    onSpeedUnitChange: (SpeedUnit) -> Unit,
    onDataDisplayUnitChange: (DataDisplayUnit) -> Unit,
    onNotificationIconScaleChange: (Int) -> Unit,
    onMonthlyLimitChange: (Long) -> Unit,
    onStartingHourChange: (Int) -> Unit,
    onHideLockscreenChange: (Boolean) -> Unit,
    onOnlyConnectedChange: (Boolean) -> Unit,
    onTapActionChange: (NotificationTapAction) -> Unit,
    onHotspotDisplayChange: (HotspotNotificationDisplay) -> Unit = {},
    hotspotClientAccessEnabled: Boolean = false,
    onSessionResetPolicyChange: (SessionResetPolicy) -> Unit,
    onRefreshIntervalChange: (Long) -> Unit = {},
    onAutoBootChange: (Boolean) -> Unit,
    onExcludedSsidsChange: (String) -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val accents = LocalDataPulseAccents.current

    var showLimitDialog by remember { mutableStateOf(false) }
    var showHourDialog by remember { mutableStateOf(false) }
    var showTapDialog by remember { mutableStateOf(false) }
    var showHotspotDisplayDialog by remember { mutableStateOf(false) }
    var showHotspotAccessDialog by remember { mutableStateOf(false) }
    var showSessionResetDialog by remember { mutableStateOf(false) }
    var showSsidDialog by remember { mutableStateOf(false) }

    val pm = remember(context) { context.getSystemService(Context.POWER_SERVICE) as PowerManager }
    val isIgnoringBatteryOpt = remember(pm, context) { pm.isIgnoringBatteryOptimizations(context.packageName) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SettingsTopBar(onBack = onBack)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item(key = "notification") {
                    val tapLabel = when (settings.tapAction) {
                        NotificationTapAction.OPEN_APP -> stringResource(R.string.tap_open_app)
                        NotificationTapAction.QUICK_DIALOG -> stringResource(R.string.tap_quick_dialog)
                        NotificationTapAction.TOGGLE_PAUSE -> stringResource(R.string.tap_toggle_pause)
                    }
                    val hotspotLabel = when (settings.hotspotNotificationDisplay) {
                        HotspotNotificationDisplay.TODAY_TOTAL -> stringResource(R.string.hotspot_display_today)
                        HotspotNotificationDisplay.SESSION_TOTAL -> stringResource(R.string.hotspot_display_session)
                        HotspotNotificationDisplay.LIVE_SPEED -> stringResource(R.string.hotspot_display_speed)
                    }
                    SettingsSectionCard(title = stringResource(R.string.settings_section_notification)) {
                        SettingsIconSizeSliderRow(
                            title = stringResource(R.string.settings_notif_font_size),
                            scalePercent = settings.notificationIconScalePercent,
                            onScaleChange = onNotificationIconScaleChange
                        )
                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_show_lockscreen),
                            description = stringResource(
                                if (settings.hideLockscreenNotification) R.string.settings_lockscreen_hidden
                                else R.string.settings_lockscreen_visible
                            ),
                            checked = !settings.hideLockscreenNotification,
                            tag = "switch_hide_lockscreen",
                            onCheckedChange = { show -> onHideLockscreenChange(!show) }
                        )
                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_only_connected),
                            description = stringResource(
                                if (settings.showOnlyWhenConnected) R.string.settings_only_connected_on
                                else R.string.settings_only_connected_off
                            ),
                            checked = settings.showOnlyWhenConnected,
                            tag = "switch_only_connected",
                            onCheckedChange = onOnlyConnectedChange
                        )
                        SettingsLabelRow(
                            title = stringResource(R.string.settings_tap_action),
                            valueText = tapLabel,
                            valueColor = MaterialTheme.colorScheme.primary,
                            tag = "row_tap_action",
                            onClick = { showTapDialog = true }
                        )
                        SettingsLabelRow(
                            title = stringResource(R.string.settings_hotspot_display),
                            valueText = hotspotLabel,
                            valueColor = MaterialTheme.colorScheme.primary,
                            tag = "row_hotspot_display",
                            onClick = { showHotspotDisplayDialog = true }
                        )
                        SettingsLabelRow(
                            title = stringResource(R.string.settings_hotspot_client_access),
                            valueText = stringResource(if (hotspotClientAccessEnabled) R.string.status_enabled else R.string.status_off),
                            valueColor = if (hotspotClientAccessEnabled) accents.success else MaterialTheme.colorScheme.onSurfaceVariant,
                            tag = "row_hotspot_client_access",
                            onClick = { showHotspotAccessDialog = true }
                        )
                    }
                }

                item(key = "units_limits") {
                    val limitEnabled = settings.monthlyLimitMb > 0L
                    val limitLabel = when {
                        !limitEnabled -> stringResource(R.string.settings_monthly_limit_none)
                        settings.monthlyLimitMb >= 1024L && settings.monthlyLimitMb % 1024L == 0L ->
                            "${settings.monthlyLimitMb / 1024L} GB"
                        else -> "${settings.monthlyLimitMb} MB"
                    }
                    SettingsSectionCard(title = stringResource(R.string.settings_section_units_limits)) {
                        SettingsUnitRow(
                            title = stringResource(R.string.settings_speed_unit),
                            selectedUnit = settings.speedUnit,
                            onSelectUnit = onSpeedUnitChange
                        )
                        SettingsSegmentedRow(
                            title = stringResource(R.string.settings_data_unit),
                            options = listOf(
                                DataDisplayUnit.AUTO to stringResource(R.string.unit_auto),
                                DataDisplayUnit.KB to "KB",
                                DataDisplayUnit.MB to "MB",
                                DataDisplayUnit.GB to "GB"
                            ),
                            selected = settings.dataDisplayUnit,
                            tagPrefix = "data_unit",
                            onSelect = onDataDisplayUnitChange
                        )
                        SettingsBadgeRow(
                            title = stringResource(R.string.settings_monthly_limit),
                            description = if (limitEnabled) stringResource(R.string.settings_monthly_limit_alert) else null,
                            badgeText = limitLabel,
                            badgeColor = if (limitEnabled) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            tag = "row_monthly_limit",
                            onClick = { showLimitDialog = true }
                        )
                        SettingsBadgeRow(
                            title = stringResource(R.string.settings_starting_hour),
                            badgeText = String.format(Locale.US, "%02d:00", settings.startingHourOfDay),
                            badgeColor = MaterialTheme.colorScheme.onSurface,
                            tag = "row_starting_hour",
                            onClick = { showHourDialog = true }
                        )
                    }
                }

                item(key = "system") {
                    val ssidValue = if (settings.excludedWifiSsids.isEmpty()) {
                        stringResource(R.string.settings_none)
                    } else {
                        settings.excludedWifiSsids.joinToString(", ")
                    }
                    val sessionResetLabel = when (settings.sessionResetPolicy) {
                        SessionResetPolicy.NETWORK_CHANGE -> stringResource(R.string.session_reset_network_change)
                        SessionResetPolicy.WIFI_MOBILE_SWITCH -> stringResource(R.string.session_reset_wifi_mobile)
                        SessionResetPolicy.MANUAL_ONLY -> stringResource(R.string.session_reset_manual)
                    }
                    SettingsSectionCard(title = stringResource(R.string.settings_section_advanced)) {
                        SettingsSegmentedRow(
                            title = stringResource(R.string.settings_refresh_interval),
                            options = UserSettings.REFRESH_INTERVAL_OPTIONS_MS.map { ms ->
                                ms to stringResource(R.string.refresh_interval_seconds, (ms / 1000L).toInt())
                            },
                            selected = settings.refreshIntervalMs,
                            tagPrefix = "refresh_interval",
                            onSelect = onRefreshIntervalChange
                        )
                        SettingsLabelRow(
                            title = stringResource(R.string.settings_session_reset),
                            valueText = sessionResetLabel,
                            valueColor = MaterialTheme.colorScheme.primary,
                            tag = "row_session_reset",
                            onClick = { showSessionResetDialog = true }
                        )
                        SettingsLabelRow(
                            title = stringResource(R.string.settings_excluded_ssids),
                            valueText = ssidValue,
                            valueColor = if (settings.excludedWifiSsids.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurface,
                            tag = "row_excluded_ssids",
                            onClick = { showSsidDialog = true }
                        )
                        SettingsLabelRow(
                            title = stringResource(R.string.settings_battery_opt),
                            valueText = stringResource(
                                if (isIgnoringBatteryOpt) R.string.settings_battery_unrestricted
                                else R.string.settings_battery_restricted
                            ),
                            valueColor = if (isIgnoringBatteryOpt) accents.success
                            else MaterialTheme.colorScheme.secondary,
                            tag = "row_battery_opt",
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                }
                            }
                        )
                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_auto_boot),
                            checked = settings.autoStartOnBoot,
                            tag = "switch_auto_boot",
                            onCheckedChange = onAutoBootChange
                        )
                    }
                }

                item(key = "playtime") {
                    SettingsSectionCard(title = stringResource(R.string.settings_section_playtime)) {
                        SettingsBadgeRow(
                            title = stringResource(R.string.settings_total_playtime),
                            badgeText = totalPlaytimeText,
                            badgeColor = MaterialTheme.colorScheme.primary,
                            badgeMinWidth = 88.dp,
                            tag = "row_total_playtime"
                        )
                    }
                }

                item(key = "about") {
                    SettingsSectionCard(title = stringResource(R.string.about_title)) {
                        SettingsLabelRow(
                            title = stringResource(R.string.about_row_title),
                            valueText = "v${BuildConfig.VERSION_NAME}",
                            valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            tag = "row_about",
                            onClick = onOpenAbout
                        )
                    }
                }
            }
        }
    }

    if (showLimitDialog) {
        MonthlyLimitDialog(
            currentLimitMb = settings.monthlyLimitMb,
            onDismiss = { showLimitDialog = false },
            onSave = {
                onMonthlyLimitChange(it)
                showLimitDialog = false
            }
        )
    }
    if (showHourDialog) {
        StartingHourDialog(
            currentHour = settings.startingHourOfDay,
            onDismiss = { showHourDialog = false },
            onSave = {
                onStartingHourChange(it)
                showHourDialog = false
            }
        )
    }
    if (showTapDialog) {
        TapActionDialog(currentAction = settings.tapAction, onDismiss = { showTapDialog = false }, onSelect = { onTapActionChange(it); showTapDialog = false })
    }
    if (showHotspotDisplayDialog) {
        HotspotDisplayDialog(currentDisplay = settings.hotspotNotificationDisplay, onDismiss = { showHotspotDisplayDialog = false }, onSelect = { onHotspotDisplayChange(it); showHotspotDisplayDialog = false })
    }
    if (showHotspotAccessDialog) {
        HotspotClientAccessDialog(
            isEnabled = hotspotClientAccessEnabled,
            onDismiss = { showHotspotAccessDialog = false },
            onOpenSettings = {
                showHotspotAccessDialog = false
                runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            }
        )
    }
    if (showSessionResetDialog) {
        SessionResetPolicyDialog(
            currentPolicy = settings.sessionResetPolicy,
            onDismiss = { showSessionResetDialog = false },
            onSelect = {
                onSessionResetPolicyChange(it)
                showSessionResetDialog = false
            }
        )
    }
    if (showSsidDialog) {
        ExcludedSsidsDialog(
            currentSsids = settings.excludedWifiSsids,
            onDismiss = { showSsidDialog = false },
            onSave = {
                onExcludedSsidsChange(it)
                showSsidDialog = false
            }
        )
    }
}
