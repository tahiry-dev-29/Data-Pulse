package com.example.feature.dashboard

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.LocalDataPulseAccents
import com.example.core.designsystem.PulseSparkline
import com.example.domain.model.SpeedUnit
import com.example.domain.usecase.FormatSpeedUseCase

@Composable
fun LiveSpeedHeroCard(
    uiState: DashboardUiState,
    formatter: FormatSpeedUseCase,
    modifier: Modifier = Modifier
) {
    val accents = LocalDataPulseAccents.current
    val unit: SpeedUnit = uiState.settings.speedUnit
    val displayUnit = uiState.settings.dataDisplayUnit
    val (totalNum, totalUnit) = formatter.formatSpeedParts(uiState.live.totalSpeedBps, unit, displayUnit)
    val (downNum, downUnit) = formatter.formatSpeedParts(uiState.live.downBytesPerSec, unit, displayUnit)
    val (upNum, upUnit) = formatter.formatSpeedParts(uiState.live.upBytesPerSec, unit, displayUnit)
    val shape = RoundedCornerShape(16.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(0.62f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.speed_total).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = totalNum,
                            style = accents.mono.monoDisplay,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.widthIn(min = 90.dp)
                        )
                        Text(
                            text = totalUnit,
                            style = accents.mono.monoMd,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .widthIn(min = 44.dp)
                                .padding(bottom = 4.dp)
                        )
                    }
                }

                PulseSparkline(
                    samples = uiState.live.speedHistory,
                    lineColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(0.38f)
                        .height(48.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpeedSplitPill(
                    label = stringResource(R.string.speed_download),
                    number = downNum,
                    unitLabel = downUnit,
                    accent = MaterialTheme.colorScheme.primary,
                    isDownload = true,
                    modifier = Modifier.weight(1f)
                )
                SpeedSplitPill(
                    label = stringResource(R.string.speed_upload),
                    number = upNum,
                    unitLabel = upUnit,
                    accent = MaterialTheme.colorScheme.secondary,
                    isDownload = false,
                    modifier = Modifier.weight(1f)
                )
            }

            if (uiState.live.isHotspotActive || uiState.live.hotspotTotalSpeedBps > 0L) {
                HotspotLiveBadgeRow(
                    speedLabel = formatter.formatSpeed(uiState.live.hotspotTotalSpeedBps, unit, displayUnit),
                    totalTodayLabel = formatter.formatBytes(uiState.summary.today.hotspotBytes, displayUnit)
                )
            }
        }
    }
}

@Composable
private fun HotspotLiveBadgeRow(
    speedLabel: String,
    totalTodayLabel: String
) {
    val accents = LocalDataPulseAccents.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.25f), shape)
            .border(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f), shape)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.WifiTethering,
            contentDescription = stringResource(R.string.network_hotspot),
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = stringResource(R.string.hotspot_live_speed_label, speedLabel),
            style = accents.mono.monoSm,
            color = MaterialTheme.colorScheme.tertiary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = totalTodayLabel,
            style = accents.mono.monoXs,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 68.dp)
        )
    }
}

@Composable
private fun SpeedSplitPill(
    label: String,
    number: String,
    unitLabel: String,
    accent: Color,
    isDownload: Boolean,
    modifier: Modifier = Modifier
) {
    val accents = LocalDataPulseAccents.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .height(36.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerLow, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = if (isDownload) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = number,
            style = accents.mono.monoMd,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = unitLabel,
            style = accents.mono.monoXs,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Start,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 34.dp)
        )
    }
}
