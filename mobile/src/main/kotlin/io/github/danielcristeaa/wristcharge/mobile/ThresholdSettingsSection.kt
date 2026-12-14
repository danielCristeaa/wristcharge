package io.github.danielcristeaa.wristcharge.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlin.math.abs
import kotlin.math.roundToInt

private val PRESET_THRESHOLDS = listOf(50, 40, 30, 20, 15, 10, 5)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LowBatteryThresholdsSection(
    thresholds: List<Int>,
    onUpdateThresholds: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = WristChargeTheme.semanticColors
    val normalized = remember(thresholds) { AlertProtocol.normalizeThresholds(thresholds) }
    val canRemove = ThresholdEditor.canRemove(normalized)
    val canAdd = ThresholdEditor.canAdd(normalized)
    val isDefault = ThresholdEditor.isDefault(normalized)

    var showAddSheet by remember { mutableStateOf(false) }
    var selectedThresholdForRemove by remember { mutableStateOf<Int?>(null) }
    var sliderValue by remember { mutableIntStateOf(ThresholdEditor.suggestedNextValue(normalized)) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "LOW BATTERY ALERTS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(enabled = canAdd) {
                        sliderValue = ThresholdEditor.suggestedNextValue(normalized)
                        showAddSheet = true
                    },
                shape = RoundedCornerShape(50),
                color = if (canAdd) {
                    MaterialTheme.colorScheme.primary
                } else {
                    semantic.trackBackground
                },
                contentColor = if (canAdd) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            ) {
                Text(
                    text = if (canAdd) "+ Add" else "Max ${AlertProtocol.MAX_THRESHOLD_COUNT}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        BatteryThresholdScaleBar(
            thresholds = normalized,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                normalized.forEach { threshold ->
                    val (pillBg, pillFg) = thresholdPillColors(threshold, semantic)
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = canRemove) { selectedThresholdForRemove = threshold },
                        shape = RoundedCornerShape(50),
                        color = pillBg,
                        contentColor = pillFg,
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                start = 12.dp,
                                end = if (canRemove) 10.dp else 12.dp,
                                top = 6.dp,
                                bottom = 6.dp,
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = "$threshold%",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                            if (canRemove) {
                                Text(
                                    text = "×",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = pillFg.copy(alpha = 0.65f),
                                )
                            }
                        }
                    }
                }
            }

            TextButton(
                onClick = { onUpdateThresholds(AlertProtocol.DEFAULT_THRESHOLDS) },
                enabled = !isDefault,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "Reset",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }

    if (showAddSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val isDuplicate = ThresholdEditor.isDuplicate(normalized, sliderValue)
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    text = "Add Low Battery Alert",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tap a quick preset or pick a custom percentage",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(16.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PRESET_THRESHOLDS.forEach { preset ->
                        val active = preset in normalized
                        val (activeBg, activeFg) = thresholdPillColors(preset, semantic)
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !active && canAdd) {
                                    onUpdateThresholds(ThresholdEditor.addThreshold(normalized, preset))
                                    showAddSheet = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) activeBg.copy(alpha = 0.25f) else semantic.neutralContainer,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (active) activeBg else semantic.cardBorder,
                            ),
                        ) {
                            Text(
                                text = if (active) "✓ $preset%" else "$preset%",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (active) {
                                    if (semantic.isDark) activeBg else activeFg.takeIf { it != Color.White } ?: activeBg
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Custom level",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val (valueAccent, _) = thresholdPillColors(sliderValue, semantic)
                    Text(
                        text = "$sliderValue%",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = valueAccent,
                    )
                }

                Slider(
                    value = sliderValue.toFloat(),
                    onValueChange = { raw ->
                        sliderValue = raw.roundToInt().coerceIn(
                            AlertProtocol.MIN_THRESHOLD_PERCENT,
                            AlertProtocol.MAX_THRESHOLD_PERCENT,
                        )
                    },
                    valueRange = AlertProtocol.MIN_THRESHOLD_PERCENT.toFloat()..AlertProtocol.MAX_THRESHOLD_PERCENT.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = semantic.trackBackground,
                    ),
                )

                if (isDuplicate) {
                    Text(
                        text = "Already in your active alerts",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.error,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                } else {
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { showAddSheet = false },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        enabled = !isDuplicate && canAdd,
                        onClick = {
                            onUpdateThresholds(ThresholdEditor.addThreshold(normalized, sliderValue))
                            showAddSheet = false
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Add $sliderValue%")
                    }
                }
            }
        }
    }

    val targetThreshold = selectedThresholdForRemove
    if (targetThreshold != null && canRemove) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedThresholdForRemove = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    text = "Remove $targetThreshold% alert?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "You won't be notified when watch battery drops to $targetThreshold%.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = {
                        onUpdateThresholds(
                            ThresholdEditor.removeThreshold(normalized, targetThreshold),
                        )
                        selectedThresholdForRemove = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semantic.error,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Remove $targetThreshold%")
                }
            }
        }
    }
}

@Composable
private fun BatteryThresholdScaleBar(
    thresholds: List<Int>,
    modifier: Modifier = Modifier,
) {
    val semantic = WristChargeTheme.semanticColors
    val maxThreshold = (thresholds.maxOrNull() ?: 50).coerceIn(1, 100)
    val sortedAsc = remember(thresholds) { thresholds.sorted() }

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp),
        ) {
            val w = size.width
            val h = size.height
            val radius = h / 2f
            val clip = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = 0f,
                        top = 0f,
                        right = w,
                        bottom = h,
                        cornerRadius = CornerRadius(radius, radius),
                    ),
                )
            }

            clipPath(clip) {
                drawRect(
                    color = semantic.trackBackground,
                    size = size,
                )

                val redEnd = maxThreshold.coerceAtMost(15)
                if (redEnd > 0) {
                    drawRect(
                        color = semantic.error,
                        topLeft = Offset.Zero,
                        size = Size(w * (redEnd / 100f), h),
                    )
                }

                if (maxThreshold > 15) {
                    val amberEnd = maxThreshold.coerceAtMost(30)
                    val startX = w * 0.15f
                    val endX = w * (amberEnd / 100f)
                    drawRect(
                        color = semantic.warning,
                        topLeft = Offset(startX, 0f),
                        size = Size((endX - startX).coerceAtLeast(0f), h),
                    )
                }

                if (maxThreshold > 30) {
                    val startX = w * 0.30f
                    val endX = w * (maxThreshold / 100f)
                    drawRect(
                        color = semantic.good,
                        topLeft = Offset(startX, 0f),
                        size = Size((endX - startX).coerceAtLeast(0f), h),
                    )
                }

                val tickWidth = 2.dp.toPx()
                sortedAsc.forEach { pct ->
                    val x = (w * (pct / 100f) - tickWidth / 2f).coerceIn(0f, w - tickWidth)
                    drawRect(
                        color = Color.White,
                        topLeft = Offset(x, 0f),
                        size = Size(tickWidth, h),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp),
        ) {
            val totalWidthPx = constraints.maxWidth
            val labelPositions = remember(sortedAsc) {
                buildVisibleScaleLabels(sortedAsc)
            }

            labelPositions.forEach { (pct, label) ->
                val fraction = pct / 100f
                val alignment = when {
                    pct == 0 -> Alignment.CenterStart
                    pct == 100 -> Alignment.CenterEnd
                    else -> Alignment.Center
                }
                Box(
                    modifier = Modifier
                        .offset {
                            val x = when (pct) {
                                0 -> 0
                                100 -> totalWidthPx
                                else -> (totalWidthPx * fraction).roundToInt()
                            }
                            IntOffset(x = 0, y = 0)
                        }
                        .fillMaxWidth(),
                ) {
                    if (pct == 0 || pct == 100) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(alignment),
                        )
                    } else {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.offset {
                                val approxTextHalf = 14.dp.roundToPx()
                                val x = (totalWidthPx * fraction).roundToInt() - approxTextHalf
                                IntOffset(x = x.coerceIn(18.dp.roundToPx(), totalWidthPx - 44.dp.roundToPx()), y = 0)
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun buildVisibleScaleLabels(sortedAsc: List<Int>): List<Pair<Int, String>> {
    val result = mutableListOf(0 to "0%")
    var lastShown = 0
    for (pct in sortedAsc) {
        if (pct - lastShown >= 9 && 100 - pct >= 9) {
            result += pct to "$pct%"
            lastShown = pct
        }
    }
    if (abs(100 - lastShown) >= 1) {
        result += 100 to "100%"
    }
    return result
}

private fun thresholdPillColors(
    threshold: Int,
    semantic: WristChargeSemanticColors,
): Pair<Color, Color> = when {
    threshold <= NotificationHelper.CRITICAL_THRESHOLD_PERCENT -> {
        semantic.error to if (semantic.isDark) Color(0xFF450A0A) else Color.White
    }
    threshold <= 30 -> {
        semantic.warning to Color(0xFF451A03)
    }
    else -> {
        semantic.good to if (semantic.isDark) Color(0xFF052E16) else Color.White
    }
}
