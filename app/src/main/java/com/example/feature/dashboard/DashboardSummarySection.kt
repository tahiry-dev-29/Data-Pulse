package com.example.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.PeriodStatCard
import com.example.domain.usecase.FormatSpeedUseCase

@Composable
fun SummaryGrid(
    uiState: DashboardUiState,
    formatter: FormatSpeedUseCase,
    modifier: Modifier = Modifier
) {
    val s = uiState.summary
    val displayUnit = uiState.settings.dataDisplayUnit
    val cellularMonthBytes = s.thisMonth.mobileBytes + s.thisMonth.hotspotBytes
    val mobShare = s.quotaProgress?.let { (it * 100f).toInt() }
        ?: if (s.thisMonth.totalBytes > 0L) {
            ((cellularMonthBytes * 100L) / s.thisMonth.totalBytes).toInt()
        } else {
            0
        }
    val monthBadge = stringResource(R.string.mob_share_label, mobShare)
    val monthBarProgress = s.quotaProgress
        ?: if (s.thisMonth.totalBytes > 0L) {
            (cellularMonthBytes.toFloat() / s.thisMonth.totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.End),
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
            LegendItem(
                icon = Icons.Rounded.WifiTethering,
                label = stringResource(R.string.legend_hotspot),
                tint = MaterialTheme.colorScheme.tertiary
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
                hotspotLabel = formatter.formatBytesCompact(s.session.hotspotBytes, displayUnit),
                headerIcon = Icons.Rounded.Bolt,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            PeriodStatCard(
                title = stringResource(R.string.card_today),
                totalLabel = formatter.formatBytes(s.today.totalBytes, displayUnit),
                mobileLabel = formatter.formatBytesCompact(s.today.mobileBytes, displayUnit),
                wifiLabel = formatter.formatBytesCompact(s.today.wifiBytes, displayUnit),
                hotspotLabel = formatter.formatBytesCompact(s.today.hotspotBytes, displayUnit),
                headerIcon = Icons.Rounded.Today,
                modifier = Modifier.weight(1f).fillMaxHeight()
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
                hotspotLabel = formatter.formatBytesCompact(s.thisWeek.hotspotBytes, displayUnit),
                headerIcon = Icons.Rounded.DateRange,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            PeriodStatCard(
                title = stringResource(R.string.card_month),
                totalLabel = formatter.formatBytes(s.thisMonth.totalBytes, displayUnit),
                mobileLabel = formatter.formatBytesCompact(s.thisMonth.mobileBytes, displayUnit),
                wifiLabel = formatter.formatBytesCompact(s.thisMonth.wifiBytes, displayUnit),
                hotspotLabel = formatter.formatBytesCompact(s.thisMonth.hotspotBytes, displayUnit),
                headerBadge = monthBadge,
                quotaProgress = monthBarProgress,
                isQuotaExceeded = s.isQuotaExceeded,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
    }
}

@Composable
private fun LegendItem(
    icon: ImageVector,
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
