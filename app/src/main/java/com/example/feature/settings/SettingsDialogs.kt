package com.example.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.domain.model.NotificationTapAction
import com.example.domain.model.SessionResetPolicy
import java.util.Locale

@Composable
private fun SettingsDialogCard(
    title: String,
    onDismiss: () -> Unit,
    confirmButton: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                content()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(stringResource(R.string.dialog_cancel), style = MaterialTheme.typography.labelLarge)
                    }
                    confirmButton?.invoke()
                }
            }
        }
    }
}

@Composable
fun MonthlyLimitDialog(
    currentLimitMb: Long,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    var text by remember { mutableStateOf(currentLimitMb.toString()) }
    SettingsDialogCard(
        title = stringResource(R.string.settings_monthly_limit),
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = { onSave(text.toLongOrNull() ?: 0L) },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(stringResource(R.string.settings_save), style = MaterialTheme.typography.labelLarge)
            }
        }
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { input -> text = input.filter { it.isDigit() } },
            label = { Text(stringResource(R.string.settings_monthly_limit_hint)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("limit_input")
        )
    }
}

@Composable
fun StartingHourDialog(
    currentHour: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var selectedHour by remember { mutableIntStateOf(currentHour) }
    SettingsDialogCard(
        title = stringResource(R.string.settings_starting_hour),
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = { onSave(selectedHour) },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(stringResource(R.string.settings_save), style = MaterialTheme.typography.labelLarge)
            }
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(0, 4, 6, 8, 12).forEach { hour ->
                FilterChip(
                    selected = selectedHour == hour,
                    onClick = { selectedHour = hour },
                    label = { Text(String.format(Locale.US, "%02d:00", hour)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }
    }
}

@Composable
fun TapActionDialog(
    currentAction: NotificationTapAction,
    onDismiss: () -> Unit,
    onSelect: (NotificationTapAction) -> Unit
) {
    SettingsDialogCard(
        title = stringResource(R.string.settings_tap_action),
        onDismiss = onDismiss
    ) {
        Column {
            listOf(
                NotificationTapAction.OPEN_APP to R.string.tap_open_app,
                NotificationTapAction.QUICK_DIALOG to R.string.tap_quick_dialog,
                NotificationTapAction.TOGGLE_PAUSE to R.string.tap_toggle_pause
            ).forEach { (action, labelRes) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(action) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = currentAction == action,
                        onClick = { onSelect(action) }
                    )
                    Text(
                        stringResource(labelRes),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun ExcludedSsidsDialog(
    currentSsids: Set<String>,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember { mutableStateOf(currentSsids.joinToString(", ")) }
    SettingsDialogCard(
        title = stringResource(R.string.settings_excluded_ssids),
        onDismiss = onDismiss,
        confirmButton = {
            Button(
                onClick = { onSave(text) },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(stringResource(R.string.settings_save), style = MaterialTheme.typography.labelLarge)
            }
        }
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text(stringResource(R.string.settings_excluded_ssids_hint)) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ssid_input")
        )
    }
}

@Composable
fun SessionResetPolicyDialog(
    currentPolicy: SessionResetPolicy,
    onDismiss: () -> Unit,
    onSelect: (SessionResetPolicy) -> Unit
) {
    SettingsDialogCard(
        title = stringResource(R.string.settings_session_reset),
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                Triple(
                    SessionResetPolicy.NETWORK_CHANGE,
                    R.string.session_reset_network_change,
                    R.string.session_reset_network_change_desc
                ),
                Triple(
                    SessionResetPolicy.WIFI_MOBILE_SWITCH,
                    R.string.session_reset_wifi_mobile,
                    R.string.session_reset_wifi_mobile_desc
                ),
                Triple(
                    SessionResetPolicy.MANUAL_ONLY,
                    R.string.session_reset_manual,
                    R.string.session_reset_manual_desc
                )
            ).forEach { (policy, titleRes, descRes) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(policy) }
                        .padding(vertical = 6.dp)
                        .testTag("session_reset_option_${policy.name.lowercase(Locale.US)}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = currentPolicy == policy,
                        onClick = { onSelect(policy) }
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(titleRes),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(descRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
