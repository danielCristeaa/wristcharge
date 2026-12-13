package io.github.danielcristeaa.wristcharge.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                WearHomeScreen()
            }
        }
    }
}

@Composable
private fun WearHomeScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val wearState by WearPreferences.stateFlow(context).collectAsState(initial = WearState())
    var battery by remember { mutableStateOf(BatteryReader.read(context)) }
    var testStatus by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        battery = BatteryReader.read(context)
        runCatching {
            WearSettingsSync.syncThresholdsFromDataLayer(context)
        }
    }

    AppScaffold {
        val listState = rememberTransformingLazyColumnState()
        val transformationSpec = rememberTransformationSpec()

        ScreenScaffold(scrollState = listState) { contentPadding ->
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    ListHeader(
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec),
                    ) {
                        Text(
                            text = "WristCharge",
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                item {
                    val statusLabel = if (battery.isCharging) "Charging" else "On battery"
                    Text(
                        text = "${battery.percent}% · $statusLabel",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                item {
                    Text(
                        text = "Alerts: ${AlertProtocol.formatThresholds(wearState.lowBatteryThresholds)}",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                item {
                    SwitchButton(
                        checked = wearState.monitoringEnabled,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                WearPreferences.setMonitoringEnabled(context, enabled)
                                if (enabled) {
                                    BatteryCheckWorker.schedule(context)
                                } else {
                                    BatteryCheckWorker.cancel(context)
                                }
                            }
                        },
                        label = { Text("Monitoring") },
                        secondaryLabel = {
                            Text(if (wearState.monitoringEnabled) "Active (15m)" else "Paused")
                        },
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                    )
                }

                item {
                    SwitchButton(
                        checked = wearState.highChargeAlertEnabled,
                        enabled = wearState.monitoringEnabled,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                WearPreferences.setHighChargeAlertEnabled(context, enabled)
                                runCatching {
                                    WearSettingsSync.pushHighChargeAlertEnabled(context, enabled)
                                }
                            }
                        },
                        label = { Text("80% Charge Alert") },
                        secondaryLabel = {
                            Text(
                                when {
                                    !wearState.monitoringEnabled -> "Monitoring paused"
                                    wearState.highChargeAlertEnabled -> "On while charging"
                                    else -> "Off"
                                },
                            )
                        },
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                    )
                }

                item {
                    Button(
                        enabled = !sending,
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        onClick = {
                            sending = true
                            testStatus = "Sending…"
                            battery = BatteryReader.read(context)
                            scope.launch {
                                testStatus = try {
                                    val sentCount = WearMessageSender.sendAlert(
                                        context = context,
                                        path = AlertProtocol.PATH_TEST_ALERT,
                                        currentPercent = battery.percent,
                                        triggeredThreshold = wearState.lowBatteryThresholds.firstOrNull()
                                            ?: AlertProtocol.DEFAULT_THRESHOLDS.first(),
                                    )
                                    if (sentCount > 0) {
                                        "Sent to phone"
                                    } else {
                                        "No phone connected"
                                    }
                                } catch (_: Exception) {
                                    "Couldn't reach phone"
                                } finally {
                                    sending = false
                                }
                            }
                        },
                        label = { Text("Send Test Alert") },
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                    )
                }

                val statusMessage = testStatus
                if (statusMessage != null) {
                    item {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
