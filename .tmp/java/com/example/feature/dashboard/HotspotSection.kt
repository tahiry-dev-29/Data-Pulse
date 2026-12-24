package com.example.feature.dashboard

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.LocalDataPulseAccents
import com.example.domain.usecase.FormatSpeedUseCase

@Composable
fun HotspotSection(
    uiState: DashboardUiState,
    formatter: FormatSpeedUseCase,
    onRequestUsageAccess: () -> Unit,
    onRefreshHotspot: () -> Unit,
    modifier: Modifier = Modifier
) {
    val live = uiState.live
    val summary = uiState.summary
    val unit = uiState.settings.speedUnit
    val displayUnit = uiState.settings.dataDisplayUnit
    val accents = LocalDataPulseAccents.current
    val shape = RoundedCornerShape(16.dp)
    var showInfoDialog by remember { mutableStateOf(false) }

    val (totalNum, totalUnit) = formatter.formatSpeedParts(live.hotspotTotalSpeedBps, unit, displayUnit)
    val (downNum, downUnit) = formatter.formatSpeedParts(live.hotspotDownBytesPerSec, unit, displayUnit)
    val (upNum, upUnit) = formatter.formatSpeedParts(live.hotspotUpBytesPerSec, unit, displayUnit)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WifiTethering,
                    contentDescription = null,
                    tint = if (live.isHotspotActive) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.hotspot_section_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (live.isHotspotActive) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .widthIn(min = 68.dp)
                        .border(
                            1.dp,
                            if (live.isHotspotActive) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(8.dp)
                        )
                ) {
                    Text(
                        text = stringResource(
                            if (live.isHotspotActive) R.string.hotspot_status_active
                            else R.string.hotspot_status_inactive
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (live.isHotspotActive) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                IconButton(
                    onClick = { showInfoDialog = true },
                    modifier = Modifier.testTag("hotspot_info_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = stringResource(R.string.hotspot_info_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onRefreshHotspot,
                    modifier = Modifier.testTag("refresh_hotspot_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.hotspot_refresh_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                .testTag("hotspot_section_card"),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!live.hasUsageAccessPermission) {
                    UsageAccessCompactBar(onGrant = onRequestUsageAccess)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.hotspot_throughput_title).uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = totalNum,
                                style = accents.mono.monoLg,
                                color = MaterialTheme.colorScheme.tertiary,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.widthIn(min = 66.dp)
                            )
                            Text(
                                text = totalUnit,
                                style = accents.mono.monoXs,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .widthIn(min = 34.dp)
                                    .padding(bottom = 3.dp)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.widthIn(min = 104.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        HotspotSplitDirectionRow(
                            arrow = "↓",
                            number = downNum,
                            unitLabel = downUnit,
                            numberColor = MaterialTheme.colorScheme.onSurface
                        )
                        HotspotSplitDirectionRow(
                            arrow = "↑",
                            number = upNum,
                            unitLabel = upUnit,
                            numberColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HotspotStatMiniTile(
                        label = stringResource(R.string.card_session),
                        value = formatter.formatBytes(summary.session.hotspotBytes, displayUnit),
                        modifier = Modifier.weight(1f)
                    )
                    HotspotStatMiniTile(
                        label = stringResource(R.string.card_today),
                        value = formatter.formatBytes(summary.today.hotspotBytes, displayUnit),
                        modifier = Modifier.weight(1f)
                    )
                    HotspotStatMiniTile(
                        label = stringResource(R.string.card_month),
                        value = formatter.formatBytes(summary.thisMonth.hotspotBytes, displayUnit),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (live.isHotspotActive || live.hotspotClients.isNotEmpty()) {
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    HotspotClientsBlock(
                        accessState = live.hotspotClientAccessState,
                        clients = live.hotspotClients,
                        onOpenInfo = { showInfoDialog = true }
                    )
                }
            }
        }
    }

    if (showInfoDialog) {
        HotspotInfoDialog(
            hasUsageAccessPermission = live.hasUsageAccessPermission,
            onRequestUsageAccess = {
                showInfoDialog = false
                onRequestUsageAccess()
            },
            onDismiss = { showInfoDialog = false }
        )
    }
}
