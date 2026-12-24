package com.example.feature.dialog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.DataPulseApp
import com.example.R
import com.example.core.designsystem.DataPulseTheme
import com.example.core.designsystem.LocalDataPulseAccents
import com.example.feature.dashboard.DashboardViewModel

/**
 * Lightweight translucent dialog opened when tapping the persistent notification
 * (when Tap Action = Quick summary dialog).
 */
class QuickStatsActivity : ComponentActivity() {

    private val viewModel: DashboardViewModel by viewModels {
        DashboardViewModel.Factory((application as DataPulseApp).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DataPulseTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val fmt = viewModel.formatter
                val accents = LocalDataPulseAccents.current

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.quick_dialog_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val displayUnit = state.settings.dataDisplayUnit
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = fmt.formatSpeed(state.live.totalSpeedBps, state.settings.speedUnit, displayUnit),
                                style = accents.mono.monoMd,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "↓${fmt.formatSpeed(state.live.downBytesPerSec, state.settings.speedUnit, displayUnit)}",
                                style = accents.mono.monoXs,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "↑${fmt.formatSpeed(state.live.upBytesPerSec, state.settings.speedUnit, displayUnit)}",
                                style = accents.mono.monoXs,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        QuickRow(stringResource(R.string.card_session), fmt.formatBytes(state.summary.session.totalBytes, displayUnit))
                        QuickRow(stringResource(R.string.card_today), fmt.formatBytes(state.summary.today.totalBytes, displayUnit))
                        if (state.live.isHotspotActive || state.summary.today.hotspotBytes > 0L) {
                            QuickRow(
                                stringResource(R.string.network_hotspot),
                                fmt.formatBytes(state.summary.today.hotspotBytes, displayUnit)
                            )
                        }
                        QuickRow(stringResource(R.string.card_week), fmt.formatBytes(state.summary.thisWeek.totalBytes, displayUnit))
                        QuickRow(stringResource(R.string.card_month), fmt.formatBytes(state.summary.thisMonth.totalBytes, displayUnit))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(
                                onClick = { finish() },
                                modifier = Modifier.testTag("quick_close_button")
                            ) {
                                Text(stringResource(R.string.about_close))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickRow(label: String, value: String) {
    val accents = LocalDataPulseAccents.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = accents.mono.monoMd,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false
        )
    }
}
