package com.example.feature.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalDataPulseAccents
import com.example.domain.model.UserSettings
import kotlin.math.roundToInt

/**
 * Clean range slider (40% to 200%, step 5%, 80% = previous 200% scale) for the real status-bar icon.
 * No fake preview badge: every change applies automatically in real time on the live notification.
 */
@Composable
fun SettingsIconSizeSliderRow(
    title: String,
    scalePercent: Int,
    onScaleChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null
) {
    val accents = LocalDataPulseAccents.current
    val clamped = scalePercent.coerceIn(
        UserSettings.MIN_ICON_SCALE_PERCENT,
        UserSettings.MAX_ICON_SCALE_PERCENT
    )
    val stepsCount =
        ((UserSettings.MAX_ICON_SCALE_PERCENT - UserSettings.MIN_ICON_SCALE_PERCENT) /
            UserSettings.ICON_SCALE_STEP_PERCENT) - 1

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!description.isNullOrBlank()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(8.dp)
                )
            ) {
                Text(
                    text = "$clamped%",
                    style = accents.mono.monoMd,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("icon_scale_value")
                )
            }
        }

        Slider(
            value = clamped.toFloat(),
            onValueChange = { raw ->
                val snapped = (raw / UserSettings.ICON_SCALE_STEP_PERCENT).roundToInt() *
                    UserSettings.ICON_SCALE_STEP_PERCENT
                onScaleChange(
                    snapped.coerceIn(
                        UserSettings.MIN_ICON_SCALE_PERCENT,
                        UserSettings.MAX_ICON_SCALE_PERCENT
                    )
                )
            },
            valueRange = UserSettings.MIN_ICON_SCALE_PERCENT.toFloat()..
                UserSettings.MAX_ICON_SCALE_PERCENT.toFloat(),
            steps = stepsCount,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                activeTickColor = MaterialTheme.colorScheme.primary.copy(alpha = 0f),
                inactiveTickColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("icon_scale_slider")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${UserSettings.MIN_ICON_SCALE_PERCENT}%",
                style = accents.mono.monoXs,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${UserSettings.DEFAULT_ICON_SCALE_PERCENT}%",
                style = accents.mono.monoXs,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "${UserSettings.MAX_ICON_SCALE_PERCENT}%",
                style = accents.mono.monoXs,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
