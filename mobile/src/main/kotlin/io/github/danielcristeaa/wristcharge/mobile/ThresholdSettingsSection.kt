package io.github.danielcristeaa.wristcharge.mobile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LowBatteryThresholdsSection(
    thresholds: List<Int>,
    onUpdateThresholds: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val normalized = remember(thresholds) { AlertProtocol.normalizeThresholds(thresholds) }
    val canRemove = ThresholdEditor.canRemove(normalized)
    val canAdd = ThresholdEditor.canAdd(normalized)
    val isDefault = ThresholdEditor.isDefault(normalized)

    var showAddDialog by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableIntStateOf(ThresholdEditor.suggestedNextValue(normalized)) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            ) {
                Text(
                    text = "Low Battery Thresholds",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = "Alert when watch drops to these levels",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(
                onClick = { onUpdateThresholds(AlertProtocol.DEFAULT_THRESHOLDS) },
                enabled = !isDefault,
            ) {
                Text("Reset")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            normalized.forEach { threshold ->
                InputChip(
                    selected = false,
                    onClick = {
                        if (canRemove) {
                            onUpdateThresholds(ThresholdEditor.removeThreshold(normalized, threshold))
                        }
                    },
                    label = { Text("$threshold%") },
                    trailingIcon = if (canRemove) {
                        { Text("×") }
                    } else {
                        null
                    },
                )
            }

            if (canAdd) {
                AssistChip(
                    onClick = {
                        sliderValue = ThresholdEditor.suggestedNextValue(normalized)
                        showAddDialog = true
                    },
                    label = { Text("+ Add") },
                )
            }
        }
    }

    if (showAddDialog) {
        val isDuplicate = ThresholdEditor.isDuplicate(normalized, sliderValue)
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Battery Threshold") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "$sliderValue%",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Slider(
                        value = sliderValue.toFloat(),
                        onValueChange = { raw ->
                            sliderValue = raw.roundToInt().coerceIn(
                                AlertProtocol.MIN_THRESHOLD_PERCENT,
                                AlertProtocol.MAX_THRESHOLD_PERCENT,
                            )
                        },
                        valueRange = AlertProtocol.MIN_THRESHOLD_PERCENT.toFloat()..AlertProtocol.MAX_THRESHOLD_PERCENT.toFloat(),
                    )
                    if (isDuplicate) {
                        Text(
                            text = "Already in your thresholds",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isDuplicate,
                    onClick = {
                        onUpdateThresholds(ThresholdEditor.addThreshold(normalized, sliderValue))
                        showAddDialog = false
                    },
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}
