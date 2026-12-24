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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.designsystem.CircularBorderedIconButton
import com.example.core.designsystem.LocalDataPulseAccents
import com.example.domain.model.DataDisplayUnit
import com.example.domain.model.NotificationTapAction
import com.example.domain.model.SessionResetPolicy
import com.example.domain.model.SpeedUnit
import com.example.domain.model.UserSettings
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: UserSettings,
    onBack: () -> Unit,
    onSpeedUnitChange: (SpeedUnit) -> Unit,
    onDataDisplayUnitChange: (DataDisplayUnit) -> Unit,
    onNotificationIconScaleChange: (Int) -> Unit,
    onMonthlyLimitChange: (Long) -> Unit,
    onStartingHourChange: (Int) -> Unit,
    onHideLockscreenChange: (Boolean) -> Unit,
    onOnlyConnectedChange: (Boolean) -> Unit,
    onTapActionChange: (NotificationTapAction) -> Unit,
    onSessionResetPolicyChange: (SessionResetPolicy) -> Unit,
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
    var showSessionResetDialog by remember { mutableStateOf(false) }
    var showSsidDialog by remember { mutableStateOf(false) }

    val pm = remember(context) { context.getSystemService(Context.POWER_SERVICE) as PowerManager }
    val isIgnoringBatteryOpt = remember(pm, context) { pm.isIgnoringBatteryOptimizations(context.packageName) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularBorderedIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button")
                )
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }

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
                    SettingsSectionCard(title = stringResource(R.string.settings_section_notification)) {
                        SettingsIconSizeSliderRow(
                            title = stringResource(R.string.settings_notif_font_size),
                            scalePercent = settings.notificationIconScalePercent,
                            onScaleChange = onNotificationIconScaleChange
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsLabelRow(
                            title = stringResource(R.string.settings_tap_action),
                            valueText = tapLabel,
                            valueColor = MaterialTheme.colorScheme.primary,
                            tag = "row_tap_action",
                            onClick = { showTapDialog = true }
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
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsBadgeRow(
                            title = stringResource(R.string.settings_monthly_limit),
                            description = if (limitEnabled) stringResource(R.string.settings_monthly_limit_alert) else null,
                            badgeText = limitLabel,
                            badgeColor = if (limitEnabled) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            tag = "row_monthly_limit",
                            onClick = { showLimitDialog = true }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                        SettingsLabelRow(
                            title = stringResource(R.string.settings_session_reset),
                            valueText = sessionResetLabel,
                            valueColor = MaterialTheme.colorScheme.primary,
                            tag = "row_session_reset",
                            onClick = { showSessionResetDialog = true }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsLabelRow(
                            title = stringResource(R.string.settings_excluded_ssids),
                            valueText = ssidValue,
                            valueColor = if (settings.excludedWifiSsids.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurface,
                            tag = "row_excluded_ssids",
                            onClick = { showSsidDialog = true }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_auto_boot),
                            checked = settings.autoStartOnBoot,
                            tag = "switch_auto_boot",
                            onCheckedChange = onAutoBootChange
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
        TapActionDialog(
            currentAction = settings.tapAction,
            onDismiss = { showTapDialog = false },
            onSelect = {
                onTapActionChange(it)
                showTapDialog = false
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
