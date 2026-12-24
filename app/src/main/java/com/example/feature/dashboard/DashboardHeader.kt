package com.example.feature.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.CircularBorderedIconButton
import com.example.core.designsystem.ProPillBadge
import com.example.domain.model.LiveMonitorState
import com.example.domain.model.MonitorStatus
import com.example.domain.model.NetworkKind

@Composable
fun DashboardHeader(
    live: LiveMonitorState,
    onTogglePause: () -> Unit,
    onStartService: () -> Unit,
    onOpenSettings: () -> Unit,
    onClearSession: () -> Unit,
    onRequestClearStats: () -> Unit,
    onExportCsv: () -> Unit,
    onStopAndExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val statusIcon = when {
        live.status == MonitorStatus.STOPPED || (live.networkKind == NetworkKind.NONE && !live.isHotspotActive) ->
            Icons.Rounded.WifiOff
        live.isHotspotActive -> Icons.Rounded.WifiTethering
        live.networkKind == NetworkKind.MOBILE -> Icons.Rounded.SignalCellularAlt
        else -> Icons.Rounded.Wifi
    }
    val statusTint = when {
        live.status == MonitorStatus.RUNNING && live.isHotspotActive && !live.isSsidExcluded ->
            MaterialTheme.colorScheme.tertiary
        live.status == MonitorStatus.RUNNING && live.networkKind == NetworkKind.WIFI && !live.isSsidExcluded ->
            MaterialTheme.colorScheme.primary
        live.status == MonitorStatus.RUNNING && live.networkKind == NetworkKind.MOBILE ->
            MaterialTheme.colorScheme.secondary
        live.status == MonitorStatus.PAUSED || live.isSsidExcluded ->
            MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when {
        live.status == MonitorStatus.STOPPED -> stringResource(R.string.status_service_stopped)
        live.status == MonitorStatus.PAUSED -> stringResource(R.string.status_service_paused)
        live.isSsidExcluded -> stringResource(R.string.status_wifi_excluded)
        live.isHotspotActive -> {
            val base = when (live.networkKind) {
                NetworkKind.MOBILE -> "${stringResource(R.string.network_hotspot)} · ${stringResource(R.string.network_mobile)}"
                NetworkKind.WIFI -> "${stringResource(R.string.network_hotspot)} · ${live.currentSsid ?: stringResource(R.string.network_wifi)}"
                NetworkKind.NONE -> stringResource(R.string.network_hotspot)
            }
            "$base · ${stringResource(R.string.status_service_active)}"
        }
        live.networkKind == NetworkKind.NONE -> stringResource(R.string.status_offline)
        live.networkKind == NetworkKind.WIFI -> {
            val ssid = live.currentSsid ?: stringResource(R.string.network_wifi)
            "$ssid · ${stringResource(R.string.status_service_active)}"
        }
        else -> "${stringResource(R.string.network_mobile)} · ${stringResource(R.string.status_service_active)}"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.datapulse_logo),
                        contentDescription = stringResource(R.string.cd_app_logo),
                        modifier = Modifier.size(30.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        ProPillBadge(label = stringResource(R.string.badge_pro))
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = statusTint,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                val isRunning = live.status == MonitorStatus.RUNNING
                CircularBorderedIconButton(
                    icon = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isRunning) {
                        stringResource(R.string.cd_pause)
                    } else {
                        stringResource(R.string.cd_resume)
                    },
                    iconTint = if (isRunning) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.secondary,
                    onClick = {
                        if (live.status == MonitorStatus.STOPPED) onStartService() else onTogglePause()
                    },
                    modifier = Modifier.testTag("toggle_monitor_button")
                )

                Box {
                    CircularBorderedIconButton(
                        icon = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.cd_menu),
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("dashboard_menu_button")
                    )

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        shape = RoundedCornerShape(16.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        HoverAccentMenuItem(
                            label = stringResource(R.string.menu_settings),
                            icon = Icons.Outlined.Tune,
                            hoverAccent = MaterialTheme.colorScheme.primary,
                            hoverContainer = MaterialTheme.colorScheme.surfaceContainerLow,
                            tag = "menu_settings",
                            onClick = {
                                menuExpanded = false
                                onOpenSettings()
                            }
                        )
                        HoverAccentMenuItem(
                            label = stringResource(R.string.menu_clear_session),
                            icon = Icons.Outlined.RestartAlt,
                            hoverAccent = MaterialTheme.colorScheme.primary,
                            hoverContainer = MaterialTheme.colorScheme.surfaceContainerLow,
                            tag = "menu_clear_session",
                            onClick = {
                                menuExpanded = false
                                onClearSession()
                            }
                        )
                        HoverAccentMenuItem(
                            label = stringResource(R.string.menu_clear_stats),
                            icon = Icons.Outlined.DeleteSweep,
                            hoverAccent = MaterialTheme.colorScheme.secondary,
                            hoverContainer = MaterialTheme.colorScheme.surfaceContainerLow,
                            tag = "menu_clear_stats",
                            onClick = {
                                menuExpanded = false
                                onRequestClearStats()
                            }
                        )
                        HoverAccentMenuItem(
                            label = stringResource(R.string.menu_export_csv),
                            icon = Icons.Outlined.FileDownload,
                            hoverAccent = MaterialTheme.colorScheme.primary,
                            hoverContainer = MaterialTheme.colorScheme.surfaceContainerLow,
                            tag = "menu_export_csv",
                            onClick = {
                                menuExpanded = false
                                onExportCsv()
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        if (live.status == MonitorStatus.STOPPED) {
                            HoverAccentMenuItem(
                                label = stringResource(R.string.menu_start_service),
                                icon = Icons.Rounded.PlayArrow,
                                hoverAccent = MaterialTheme.colorScheme.primary,
                                hoverContainer = MaterialTheme.colorScheme.surfaceContainerLow,
                                tag = "menu_start_service",
                                onClick = {
                                    menuExpanded = false
                                    onStartService()
                                }
                            )
                        } else {
                            HoverAccentMenuItem(
                                label = stringResource(R.string.menu_stop_exit),
                                icon = Icons.Outlined.PowerSettingsNew,
                                hoverAccent = MaterialTheme.colorScheme.error,
                                hoverContainer = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                tag = "menu_stop_exit",
                                onClick = {
                                    menuExpanded = false
                                    onStopAndExit()
                                }
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/**
 * Menu item that stays strictly neutral at rest and only shows accent color on hover or press.
 */
@Composable
private fun HoverAccentMenuItem(
    label: String,
    icon: ImageVector,
    hoverAccent: Color,
    hoverContainer: Color,
    tag: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val active = hovered || pressed

    DropdownMenuItem(
        text = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (active) hoverAccent else MaterialTheme.colorScheme.onSurface
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) hoverAccent else MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
            .background(if (active) hoverContainer else Color.Transparent)
            .testTag(tag)
    )
}
