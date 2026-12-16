package io.github.danielcristeaa.wristcharge.wear

import android.os.Build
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import io.github.danielcristeaa.wristcharge.shared.WatchStalenessEvaluator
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
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val wearStateFlow = remember(context) { WearPreferences.stateFlow(context) }
    val wearState by wearStateFlow.collectAsState(initial = WearState())
    var battery by remember { mutableStateOf(BatteryReader.read(context)) }
    var batteryUnrestricted by remember {
        mutableStateOf(WatchHealthSync.isIgnoringBatteryOptimizations(context))
    }
    var testStatus by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        BatteryReader.read(context)?.let { battery = it }
        batteryUnrestricted = WatchHealthSync.isIgnoringBatteryOptimizations(context)
        runCatching {
            WearSettingsSync.syncThresholdsFromDataLayer(context)
        }
        runCatching {
            WatchHealthSync.pushWatchHealth(context)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                batteryUnrestricted = WatchHealthSync.isIgnoringBatteryOptimizations(context)
                scope.launch {
                    runCatching { WatchHealthSync.pushWatchHealth(context) }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(testStatus, sending) {
        if (testStatus != null && !sending) {
            delay(3_000L)
            testStatus = null
        }
    }

    val canConfigureBatteryOnWatch = remember {
        !WatchStalenessEvaluator.isSamsungManufacturer(Build.MANUFACTURER)
    }

    WearHomeContent(
        battery = battery,
        wearState = wearState,
        testStatus = testStatus,
        sending = sending,
        batteryUnrestricted = batteryUnrestricted || !canConfigureBatteryOnWatch,
        onMonitoringChange = { enabled ->
            scope.launch {
                WearPreferences.setMonitoringEnabled(context, enabled)
                if (enabled) {
                    BatteryCheckWorker.schedule(context)
                } else {
                    BatteryCheckWorker.cancel(context)
                }
                runCatching { WatchHealthSync.pushWatchHealth(context) }
            }
        },
        onHighChargeAlertChange = { enabled ->
            scope.launch {
                val updatedAt = System.currentTimeMillis()
                WearPreferences.setHighChargeAlertEnabled(context, enabled, updatedAtMs = updatedAt)
                if (!enabled) {
                    BatteryCheckWorker.cancelChargingFollowUp(context)
                }
                runCatching {
                    WearSettingsSync.pushHighChargeAlertEnabled(context, enabled, updatedAtMs = updatedAt)
                }
            }
        },
        onSendTestAlert = {
            val latestBattery = BatteryReader.read(context)
            if (latestBattery != null) {
                battery = latestBattery
            }
            val activeBattery = latestBattery ?: battery
            if (activeBattery == null) {
                testStatus = "Battery unavailable"
                sending = false
            } else {
                sending = true
                testStatus = "Sending…"
                scope.launch {
                    testStatus = try {
                        val sentCount = WearMessageSender.sendAlert(
                            context = context,
                            path = AlertProtocol.PATH_TEST_ALERT,
                            currentPercent = activeBattery.percent,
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
            }
        },
        onOpenBatterySettings = {
            WatchHealthSync.openAppDetailsSettings(context)
        },
    )
}

@Composable
internal fun WearHomeContent(
    battery: BatterySnapshot?,
    wearState: WearState,
    testStatus: String?,
    sending: Boolean,
    onMonitoringChange: (Boolean) -> Unit,
    onHighChargeAlertChange: (Boolean) -> Unit,
    onSendTestAlert: () -> Unit,
    batteryUnrestricted: Boolean = true,
    onOpenBatterySettings: () -> Unit = {},
) {
    val config = LocalConfiguration.current
    val metrics = remember(config.screenWidthDp, config.screenHeightDp) {
        wearLayoutMetrics(config.screenWidthDp, config.screenHeightDp)
    }
    val horizontalPadding = metrics.listHorizontalPaddingDp.dp

    AppScaffold {
        val listState = rememberTransformingLazyColumnState()
        val transformationSpec = rememberTransformationSpec()

        ScreenScaffold(scrollState = listState) { contentPadding ->
            val listContentPadding = PaddingValues(
                top = 0.dp,
                bottom = maxOf(contentPadding.calculateBottomPadding(), metrics.listBottomPaddingDp.dp),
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
                        metrics = metrics,
                    )
                }

                item {
                    SwitchButton(
                        checked = wearState.monitoringEnabled,
                        onCheckedChange = onMonitoringChange,
                        icon = {
                            Icon(
                                imageVector = WearIcons.Pulse,
                                contentDescription = null,
                                tint = WearPalette.Mint,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        label = {
                            Text(
                                text = "Monitoring",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = if (wearState.monitoringEnabled) "Active (15m)" else "Paused",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                            .padding(horizontal = horizontalPadding)
                            .transformedHeight(this, transformationSpec),
                    )
                }

                item {
                    SwitchButton(
                        checked = wearState.highChargeAlertEnabled,
                        enabled = wearState.monitoringEnabled,
                        onCheckedChange = onHighChargeAlertChange,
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
                        label = {
                            Text(
                                text = "80% Alert",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = when {
                                    !wearState.monitoringEnabled -> "Monitoring paused"
                                    wearState.highChargeAlertEnabled -> "While charging"
                                    else -> "Off"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                            .padding(horizontal = horizontalPadding)
                            .transformedHeight(this, transformationSpec),
                    )
                }

                item {
                    Button(
                        enabled = !sending,
                        onClick = onSendTestAlert,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WearPalette.TonalContainer,
                            contentColor = WearPalette.MintSoft,
                        ),
                        transformation = SurfaceTransformation(transformationSpec),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPadding)
                            .transformedHeight(this, transformationSpec),
                    ) {
                        Text(
                            text = if (sending) "Sending…" else "Send Test Alert",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (!batteryUnrestricted) {
                    item {
                        Button(
                            onClick = onOpenBatterySettings,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WearPalette.SurfaceContainer,
                                contentColor = WearPalette.Amber,
                            ),
                            transformation = SurfaceTransformation(transformationSpec),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = horizontalPadding)
                                .transformedHeight(this, transformationSpec),
                        ) {
                            Text(
                                text = "Allow Background",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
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
                                .padding(horizontal = horizontalPadding)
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
    battery: BatterySnapshot?,
    monitoringEnabled: Boolean,
    thresholds: List<Int>,
    metrics: WearLayoutMetrics,
    modifier: Modifier = Modifier,
) {
    val clampedPercent = battery?.percent?.coerceIn(0, 100)
    val arcColor = batteryArcColor(clampedPercent ?: 0)
    val thresholdSummary = remember(thresholds, metrics.maxVisibleThresholds) {
        formatThresholdSummary(thresholds, metrics.maxVisibleThresholds)
    }

    Box(
        modifier = modifier.size(metrics.screenDiameterDp.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = metrics.arcStrokeDp.dp.toPx()
            val inset = metrics.arcInsetDp.dp.toPx() + strokePx / 2f
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Symmetrical dual-gap outer rim:
            // 52° top gap around 12 o'clock (-90°) for TimeText,
            // 80° bottom gap around 6 o'clock (90°) for curved thresholds.
            val rightStart = HERO_ARC_RIGHT_START_DEG
            val leftStart = HERO_ARC_LEFT_START_DEG
            val sideSweep = HERO_ARC_SIDE_SWEEP_DEG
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

            val totalProgress = totalArcSweep * ((clampedPercent ?: 0) / 100f)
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
            modifier = Modifier.padding(horizontal = metrics.heroCenterHorizontalPaddingDp.dp),
        ) {
            Text(
                text = clampedPercent?.let { "$it%" } ?: "--%",
                fontSize = metrics.percentFontSp.sp,
                fontWeight = FontWeight.ExtraBold,
                color = WearPalette.OnSurface,
                lineHeight = metrics.percentLineHeightSp.sp,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = when {
                    battery == null -> "Reading…"
                    battery.isCharging -> "⚡ Charging"
                    else -> "On battery"
                },
                fontSize = metrics.subtitleFontSp.sp,
                color = WearPalette.OnSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(metrics.statusPillSpacerDp.dp))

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
                    fontSize = metrics.statusPillFontSp.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (monitoringEnabled) WearPalette.MintSoft else WearPalette.OnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        CurvedLayout(
            modifier = Modifier
                .fillMaxSize()
                .padding(metrics.curvedTextPaddingDp.dp),
            anchor = 90f,
            angularDirection = CurvedDirection.Angular.CounterClockwise,
        ) {
            basicCurvedText(
                text = thresholdSummary,
                style = CurvedTextStyle(
                    fontSize = metrics.curvedThresholdFontSp.sp,
                    fontWeight = FontWeight.Medium,
                    color = WearPalette.OnSurfaceVariant,
                ),
            )
        }
    }
}
