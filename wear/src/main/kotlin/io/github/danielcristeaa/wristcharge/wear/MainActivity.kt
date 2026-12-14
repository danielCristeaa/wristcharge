package io.github.danielcristeaa.wristcharge.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.CurvedDirection
import androidx.wear.compose.foundation.CurvedLayout
import androidx.wear.compose.foundation.CurvedTextStyle
import androidx.wear.compose.foundation.basicCurvedText
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.SwitchButtonDefaults
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            WearTheme {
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

    LaunchedEffect(testStatus, sending) {
        if (testStatus != null && !sending) {
            delay(3_000L)
            testStatus = null
        }
    }

    AppScaffold {
        val listState = rememberTransformingLazyColumnState()
        val transformationSpec = rememberTransformationSpec()

        ScreenScaffold(scrollState = listState) { contentPadding ->
            val listContentPadding = PaddingValues(
                top = 0.dp,
                bottom = maxOf(contentPadding.calculateBottomPadding(), 52.dp),
            )

            TransformingLazyColumn(
                state = listState,
                contentPadding = listContentPadding,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .background(WearPalette.Background),
            ) {
                item {
                    BatteryHeroCard(
                        battery = battery,
                        monitoringEnabled = wearState.monitoringEnabled,
                        thresholds = wearState.lowBatteryThresholds,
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
                        icon = {
                            Icon(
                                imageVector = WearIcons.Pulse,
                                contentDescription = null,
                                tint = WearPalette.Mint,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        label = { Text("Monitoring") },
                        secondaryLabel = {
                            Text(if (wearState.monitoringEnabled) "Active (15m)" else "Paused")
                        },
                        colors = SwitchButtonDefaults.switchButtonColors(
                            checkedContainerColor = WearPalette.SurfaceContainer,
                            uncheckedContainerColor = WearPalette.SurfaceContainer,
                            checkedContentColor = WearPalette.OnSurface,
                            checkedSecondaryContentColor = WearPalette.OnSurfaceVariant,
                            uncheckedContentColor = WearPalette.OnSurface,
                            uncheckedSecondaryContentColor = WearPalette.OnSurfaceVariant,
                        ),
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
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
                        icon = {
                            Icon(
                                imageVector = WearIcons.Bolt,
                                contentDescription = null,
                                tint = if (wearState.monitoringEnabled) {
                                    WearPalette.Mint
                                } else {
                                    WearPalette.OnSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        label = { Text("80% Charge Alert") },
                        secondaryLabel = {
                            Text(
                                when {
                                    !wearState.monitoringEnabled -> "Monitoring paused"
                                    wearState.highChargeAlertEnabled -> "While charging"
                                    else -> "Off"
                                },
                            )
                        },
                        colors = SwitchButtonDefaults.switchButtonColors(
                            checkedContainerColor = WearPalette.SurfaceContainer,
                            uncheckedContainerColor = WearPalette.SurfaceContainer,
                            checkedContentColor = WearPalette.OnSurface,
                            checkedSecondaryContentColor = WearPalette.OnSurfaceVariant,
                            uncheckedContentColor = WearPalette.OnSurface,
                            uncheckedSecondaryContentColor = WearPalette.OnSurfaceVariant,
                        ),
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .transformedHeight(this, transformationSpec),
                    )
                }

                item {
                    Button(
                        enabled = !sending,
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
                                        "Test alert sent"
                                    } else {
                                        "No phone connected"
                                    }
                                } catch (e: Exception) {
                                    "Failed: ${e.message ?: "error"}"
                                } finally {
                                    sending = false
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WearPalette.TonalContainer,
                            contentColor = WearPalette.MintSoft,
                        ),
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .transformedHeight(this, transformationSpec),
                    ) {
                        Text(
                            text = if (sending) "Sending…" else "Send Test Alert",
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                val statusMessage = testStatus
                if (statusMessage != null) {
                    item {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = WearPalette.OnSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(top = 2.dp, bottom = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryHeroCard(
    battery: BatterySnapshot,
    monitoringEnabled: Boolean,
    thresholds: List<Int>,
    modifier: Modifier = Modifier,
) {
    val arcColor = batteryArcColor(battery.percent)
    val clampedPercent = battery.percent.coerceIn(0, 100)
    val thresholdSummary = remember(thresholds) {
        val normalized = AlertProtocol.normalizeThresholds(thresholds)
        if (normalized.size <= 3) {
            normalized.joinToString(" · ") { "$it%" }
        } else {
            normalized.take(3).joinToString(" · ") { "$it%" } + " +${normalized.size - 3}"
        }
    }
    val config = LocalConfiguration.current
    val screenDiameter = minOf(config.screenWidthDp, config.screenHeightDp).dp

    Box(
        modifier = modifier.size(screenDiameter),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 7.dp.toPx()
            val inset = 8.dp.toPx() + strokePx / 2f
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Symmetrical dual-gap outer rim:
            // 48° top gap around 12 o'clock (-90°) for TimeText,
            // 72° bottom gap around 6 o'clock (90°) for curved thresholds.
            val rightStart = -66f
            val leftStart = 126f
            val sideSweep = 120f
            val totalArcSweep = sideSweep * 2f

            drawArc(
                color = WearPalette.ArcTrack,
                startAngle = rightStart,
                sweepAngle = sideSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            drawArc(
                color = WearPalette.ArcTrack,
                startAngle = leftStart,
                sweepAngle = sideSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            val totalProgress = totalArcSweep * (clampedPercent / 100f)
            val rightProgress = totalProgress.coerceIn(0f, sideSweep)
            val leftProgress = (totalProgress - sideSweep).coerceIn(0f, sideSweep)

            if (rightProgress > 0f) {
                drawArc(
                    color = arcColor,
                    startAngle = rightStart,
                    sweepAngle = rightProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
            if (leftProgress > 0f) {
                drawArc(
                    color = arcColor,
                    startAngle = leftStart,
                    sweepAngle = leftProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            Text(
                text = "$clampedPercent%",
                fontSize = 44.sp,
                fontWeight = FontWeight.ExtraBold,
                color = WearPalette.OnSurface,
                lineHeight = 46.sp,
            )
            Text(
                text = if (battery.isCharging) "⚡ Charging" else "On battery",
                fontSize = 13.sp,
                color = WearPalette.OnSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (monitoringEnabled) WearPalette.StatusPillBg else WearPalette.PausedPillBg,
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (monitoringEnabled) WearPalette.Mint else WearPalette.OnSurfaceVariant,
                        ),
                )
                Text(
                    text = if (monitoringEnabled) "Active · 15m" else "Paused",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (monitoringEnabled) WearPalette.MintSoft else WearPalette.OnSurfaceVariant,
                )
            }
        }

        CurvedLayout(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            anchor = 90f,
            angularDirection = CurvedDirection.Angular.CounterClockwise,
        ) {
            basicCurvedText(
                text = thresholdSummary,
                style = CurvedTextStyle(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = WearPalette.OnSurfaceVariant,
                ),
            )
        }
    }
}
