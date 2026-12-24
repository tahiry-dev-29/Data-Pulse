package com.example.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.LocalDataPulseAccents
import com.example.core.designsystem.PeriodStatCard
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.speed_total).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatter.formatSpeed(uiState.live.totalSpeedBps, unit, displayUnit),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }

                PulseSparkline(
                    samples = uiState.live.speedHistory,
                    lineColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 16.dp)
                        .height(48.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpeedSplitPill(
                    label = stringResource(R.string.speed_download),
                    value = formatter.formatSpeed(uiState.live.downBytesPerSec, unit, displayUnit),
                    accent = MaterialTheme.colorScheme.primary,
                    isDownload = true,
                    modifier = Modifier.weight(1f)
                )
                SpeedSplitPill(
                    label = stringResource(R.string.speed_upload),
                    value = formatter.formatSpeed(uiState.live.upBytesPerSec, unit, displayUnit),
                    accent = MaterialTheme.colorScheme.secondary,
                    isDownload = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SpeedSplitPill(
    label: String,
    value: String,
    accent: Color,
    isDownload: Boolean,
    modifier: Modifier = Modifier
) {
    val accents = LocalDataPulseAccents.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLow, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = if (isDownload) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = value,
            style = accents.mono.monoMd,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun SummaryGrid(
    uiState: DashboardUiState,
    formatter: FormatSpeedUseCase,
    modifier: Modifier = Modifier
) {
    val s = uiState.summary
    val displayUnit = uiState.settings.dataDisplayUnit
    val mobShare = s.quotaProgress?.let { (it * 100f).toInt() }
        ?: if (s.thisMonth.totalBytes > 0L) {
            ((s.thisMonth.mobileBytes * 100L) / s.thisMonth.totalBytes).toInt()
        } else {
            0
        }
    val monthBadge = stringResource(R.string.mob_share_label, mobShare)
    val monthBarProgress = s.quotaProgress
        ?: if (s.thisMonth.totalBytes > 0L) {
            (s.thisMonth.mobileBytes.toFloat() / s.thisMonth.totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.section_summary_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.section_summary_realtime),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PeriodStatCard(
                title = stringResource(R.string.card_session),
                totalLabel = formatter.formatBytes(s.session.totalBytes, displayUnit),
                mobileLabel = formatter.formatBytesCompact(s.session.mobileBytes, displayUnit),
                wifiLabel = formatter.formatBytesCompact(s.session.wifiBytes, displayUnit),
                headerIcon = Icons.Rounded.Bolt,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            PeriodStatCard(
                title = stringResource(R.string.card_today),
                totalLabel = formatter.formatBytes(s.today.totalBytes, displayUnit),
                mobileLabel = formatter.formatBytesCompact(s.today.mobileBytes, displayUnit),
                wifiLabel = formatter.formatBytesCompact(s.today.wifiBytes, displayUnit),
                headerIcon = Icons.Rounded.Today,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PeriodStatCard(
                title = stringResource(R.string.card_week),
                totalLabel = formatter.formatBytes(s.thisWeek.totalBytes, displayUnit),
                mobileLabel = formatter.formatBytesCompact(s.thisWeek.mobileBytes, displayUnit),
                wifiLabel = formatter.formatBytesCompact(s.thisWeek.wifiBytes, displayUnit),
                headerIcon = Icons.Rounded.DateRange,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            PeriodStatCard(
                title = stringResource(R.string.card_month),
                totalLabel = formatter.formatBytes(s.thisMonth.totalBytes, displayUnit),
                mobileLabel = formatter.formatBytesCompact(s.thisMonth.mobileBytes, displayUnit),
                wifiLabel = formatter.formatBytesCompact(s.thisMonth.wifiBytes, displayUnit),
                headerBadge = monthBadge,
                quotaProgress = monthBarProgress,
                isQuotaExceeded = s.isQuotaExceeded,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendItem(
                icon = Icons.Rounded.SignalCellularAlt,
                label = stringResource(R.string.legend_mobile),
                tint = MaterialTheme.colorScheme.secondary
            )
            LegendItem(
                icon = Icons.Rounded.Wifi,
                label = stringResource(R.string.legend_wifi),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun LegendItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
