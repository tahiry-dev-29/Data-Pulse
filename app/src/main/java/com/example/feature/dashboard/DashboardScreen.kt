package com.example.feature.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.HistoryRange
import com.example.domain.usecase.FormatSpeedUseCase

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    formatter: FormatSpeedUseCase,
    showNotificationPermissionBanner: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onTogglePause: () -> Unit,
    onStartService: () -> Unit,
    onOpenSettings: () -> Unit,
    onClearSession: () -> Unit,
    onConfirmClearStats: (clearSession: Boolean, clearMobile: Boolean, clearWifi: Boolean, clearHotspot: Boolean) -> Unit,
    onExportCsv: () -> Unit,
    onStopAndExit: () -> Unit,
    onExitWindow: () -> Unit,
    onSelectRange: (HistoryRange) -> Unit,
    modifier: Modifier = Modifier
) {
    var showResetDialog by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }

    BackHandler { showExitDialog = true }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        DashboardHeader(
            live = uiState.live,
            onTogglePause = onTogglePause,
            onStartService = onStartService,
            onOpenSettings = onOpenSettings,
            onClearSession = onClearSession,
            onRequestClearStats = { showResetDialog = true },
            onExportCsv = onExportCsv,
            onStopAndExit = onStopAndExit
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            val isWide = maxWidth >= 800.dp

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = if (isWide) 1100.dp else 600.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                if (showNotificationPermissionBanner) {
                    item(key = "notif_banner") {
                        NotificationPermissionBanner(onEnable = onRequestNotificationPermission)
                    }
                }

                if (isWide) {
                    item(key = "wide_content") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(0.95f),
                                verticalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                LiveSpeedHeroCard(uiState = uiState, formatter = formatter)
                                SummaryGrid(uiState = uiState, formatter = formatter)
                            }
                            Column(
                                modifier = Modifier.weight(1.1f),
                                verticalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                HistoryTableCard(
                                    rows = uiState.displayedRows,
                                    todayEpochDay = uiState.todayEpochDay,
                                    summary = uiState.summary,
                                    selectedRange = uiState.settings.historyRange,
                                    displayUnit = uiState.settings.dataDisplayUnit,
                                    formatter = formatter,
                                    onSelectRange = onSelectRange
                                )
                            }
                        }
                    }
                } else {
                    item(key = "hero") {
                        LiveSpeedHeroCard(uiState = uiState, formatter = formatter)
                    }
                    item(key = "summary_grid") {
                        SummaryGrid(uiState = uiState, formatter = formatter)
                    }
                    item(key = "history_table") {
                        HistoryTableCard(
                            rows = uiState.displayedRows,
                            todayEpochDay = uiState.todayEpochDay,
                            summary = uiState.summary,
                            selectedRange = uiState.settings.historyRange,
                            displayUnit = uiState.settings.dataDisplayUnit,
                            formatter = formatter,
                            onSelectRange = onSelectRange
                        )
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        ResetStatsDialog(
            onDismiss = { showResetDialog = false },
            onConfirm = { clearSession, clearMobile, clearWifi, clearHotspot ->
                showResetDialog = false
                onConfirmClearStats(clearSession, clearMobile, clearWifi, clearHotspot)
            }
        )
    }

    if (showExitDialog) {
        ExitConfirmDialog(
            onDismiss = { showExitDialog = false },
            onConfirmExit = {
                showExitDialog = false
                onExitWindow()
            }
        )
    }
}

@Composable
private fun NotificationPermissionBanner(onEnable: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(R.string.notif_perm_rationale),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onEnable,
                modifier = Modifier.testTag("enable_notification_button")
            ) {
                Text(stringResource(R.string.action_enable), color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
