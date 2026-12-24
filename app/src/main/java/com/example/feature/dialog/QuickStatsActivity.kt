package com.example.feature.dialog

import android.content.Intent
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.DataPulseApp
import com.example.MainActivity
import com.example.R
import com.example.core.designsystem.DataPulseTheme
import com.example.core.designsystem.LocalDataPulseAccents
import com.example.core.designsystem.ProPillBadge
import com.example.feature.dashboard.DashboardViewModel
import com.example.service.SpeedMonitorService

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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.quick_dialog_title),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            ProPillBadge(label = stringResource(R.string.badge_pro))
                        }
                        val displayUnit = state.settings.dataDisplayUnit
                        Text(
                            text = "${fmt.formatSpeed(state.live.totalSpeedBps, state.settings.speedUnit, displayUnit)}  " +
                                "↓${fmt.formatSpeed(state.live.downBytesPerSec, state.settings.speedUnit, displayUnit)}  " +
                                "↑${fmt.formatSpeed(state.live.upBytesPerSec, state.settings.speedUnit, displayUnit)}",
                            style = accents.mono.monoMd,
                            color = MaterialTheme.colorScheme.primary
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        QuickRow(stringResource(R.string.card_session), fmt.formatBytes(state.summary.session.totalBytes, displayUnit))
                        QuickRow(stringResource(R.string.card_today), fmt.formatBytes(state.summary.today.totalBytes, displayUnit))
                        QuickRow(stringResource(R.string.card_week), fmt.formatBytes(state.summary.thisWeek.totalBytes, displayUnit))
                        QuickRow(stringResource(R.string.card_month), fmt.formatBytes(state.summary.thisMonth.totalBytes, displayUnit))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    SpeedMonitorService.sendAction(this@QuickStatsActivity, SpeedMonitorService.ACTION_CLEAR_SESSION)
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.menu_clear_session), maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    startActivity(Intent(this@QuickStatsActivity, MainActivity::class.java))
                                    finish()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.quick_open_app), maxLines = 1)
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = {
                                SpeedMonitorService.sendAction(this@QuickStatsActivity, SpeedMonitorService.ACTION_STOP_AND_EXIT)
                                finish()
                            }) {
                                Text(stringResource(R.string.menu_stop_exit), color = MaterialTheme.colorScheme.error)
                            }
                            TextButton(onClick = { finish() }) {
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
        Text(value, style = accents.mono.monoMd, color = MaterialTheme.colorScheme.onSurface)
    }
}
