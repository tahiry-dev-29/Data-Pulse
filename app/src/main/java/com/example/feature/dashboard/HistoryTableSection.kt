package com.example.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.LocalDataPulseAccents
import com.example.core.util.DateLabelFormatter
import com.example.domain.model.DailyTraffic
import com.example.domain.model.DashboardSummary
import com.example.domain.model.DataDisplayUnit
import com.example.domain.model.HistoryRange
import com.example.domain.usecase.FormatSpeedUseCase

@Composable
fun HistoryTableCard(
    rows: List<DailyTraffic>,
    todayEpochDay: Long,
    summary: DashboardSummary,
    selectedRange: HistoryRange,
    displayUnit: DataDisplayUnit,
    formatter: FormatSpeedUseCase,
    onSelectRange: (HistoryRange) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalDataPulseAccents.current
    val tableShape = RoundedCornerShape(16.dp)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.history_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            SegmentedRangeControl(
                selectedRange = selectedRange,
                onSelectRange = onSelectRange
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, tableShape),
            shape = tableShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Table header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.col_date).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1.45f)
                    )
                    Text(
                        text = stringResource(R.string.col_mobile).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.95f)
                    )
                    Text(
                        text = stringResource(R.string.col_wifi).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.95f)
                    )
                    Text(
                        text = stringResource(R.string.col_total).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.95f)
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

                if (rows.isEmpty()) {
                    EmptyHistoryState()
                } else {
                    rows.forEachIndexed { idx, row ->
                        val isToday = row.epochDay == todayEpochDay
                        HistoryDataRow(
                            dateLabel = if (isToday) stringResource(R.string.history_today)
                            else DateLabelFormatter.formatShortDate(row.epochDay),
                            mobileLabel = formatter.formatBytesCompact(row.mobileBytes, displayUnit),
                            wifiLabel = formatter.formatBytesCompact(row.wifiBytes, displayUnit),
                            totalLabel = formatter.formatBytesCompact(row.totalBytes, displayUnit),
                            isToday = isToday,
                            isFooter = false
                        )
                        if (idx < rows.lastIndex) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                }

                // Pinned summary footer
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    HistoryDataRow(
                        dateLabel = stringResource(R.string.summary_this_week),
                        mobileLabel = formatter.formatBytesCompact(summary.thisWeek.mobileBytes, displayUnit),
                        wifiLabel = formatter.formatBytesCompact(summary.thisWeek.wifiBytes, displayUnit),
                        totalLabel = formatter.formatBytesCompact(summary.thisWeek.totalBytes, displayUnit),
                        isToday = false,
                        isFooter = true
                    )
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    HistoryDataRow(
                        dateLabel = stringResource(R.string.summary_last_7),
                        mobileLabel = formatter.formatBytesCompact(summary.last7Days.mobileBytes, displayUnit),
                        wifiLabel = formatter.formatBytesCompact(summary.last7Days.wifiBytes, displayUnit),
                        totalLabel = formatter.formatBytesCompact(summary.last7Days.totalBytes, displayUnit),
                        isToday = false,
                        isFooter = true
                    )
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    HistoryDataRow(
                        dateLabel = stringResource(R.string.summary_last_30),
                        mobileLabel = formatter.formatBytesCompact(summary.last30Days.mobileBytes, displayUnit),
                        wifiLabel = formatter.formatBytesCompact(summary.last30Days.wifiBytes, displayUnit),
                        totalLabel = formatter.formatBytesCompact(summary.last30Days.totalBytes, displayUnit),
                        isToday = false,
                        isFooter = true
                    )
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    HistoryDataRow(
                        dateLabel = stringResource(R.string.summary_this_month),
                        mobileLabel = formatter.formatBytesCompact(summary.thisMonth.mobileBytes, displayUnit),
                        wifiLabel = formatter.formatBytesCompact(summary.thisMonth.wifiBytes, displayUnit),
                        totalLabel = formatter.formatBytesCompact(summary.thisMonth.totalBytes, displayUnit),
                        isToday = false,
                        isFooter = true
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentedRangeControl(
    selectedRange: HistoryRange,
    onSelectRange: (HistoryRange) -> Unit
) {
    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(10.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RangeSegmentButton(
            label = stringResource(R.string.range_30d_short),
            selected = selectedRange == HistoryRange.DAYS_30,
            tag = "range_30d_chip",
            onClick = { onSelectRange(HistoryRange.DAYS_30) }
        )
        RangeSegmentButton(
            label = stringResource(R.string.range_90d_short),
            selected = selectedRange == HistoryRange.DAYS_90,
            tag = "range_90d_chip",
            onClick = { onSelectRange(HistoryRange.DAYS_90) }
        )
        RangeSegmentButton(
            label = stringResource(R.string.range_all),
            selected = selectedRange == HistoryRange.ALL,
            tag = "range_all_chip",
            onClick = { onSelectRange(HistoryRange.ALL) }
        )
    }
}

@Composable
private fun RangeSegmentButton(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainerLow
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun HistoryDataRow(
    dateLabel: String,
    mobileLabel: String,
    wifiLabel: String,
    totalLabel: String,
    isToday: Boolean,
    isFooter: Boolean
) {
    val accents = LocalDataPulseAccents.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = dateLabel,
            style = if (isFooter) MaterialTheme.typography.labelMedium
            else MaterialTheme.typography.bodySmall.copy(
                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.45f)
        )
        Text(
            text = mobileLabel,
            style = accents.mono.monoSm,
            color = if (isFooter) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.95f)
        )
        Text(
            text = wifiLabel,
            style = accents.mono.monoSm,
            color = if (isFooter) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.95f)
        )
        Text(
            text = totalLabel,
            style = accents.mono.monoSm.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.95f)
        )
    }
}

@Composable
private fun EmptyHistoryState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.DataUsage,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(32.dp)
        )
        Text(
            text = stringResource(R.string.empty_history_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
