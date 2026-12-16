package io.github.danielcristeaa.wristcharge.mobile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol

@Composable
fun PermissionsHealthCard(
    health: PermissionsHealthState,
    criticalDndBypassEnabled: Boolean = false,
    lowBatteryThresholds: List<Int> = AlertProtocol.DEFAULT_THRESHOLDS,
    forceExpanded: Boolean = false,
    onFixNotifications: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onCheckWatchHealth: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val semantic = WristChargeTheme.semanticColors
    val issuesCount = health.issuesToFixCount(criticalDndBypassEnabled)
    val (readyCount, totalCount) = health.readySummary(criticalDndBypassEnabled)
    val allReady = issuesCount == 0

    var expanded by remember(allReady, forceExpanded) { mutableStateOf(!allReady || forceExpanded) }

    if (allReady && !expanded) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { expanded = true },
            shape = RoundedCornerShape(16.dp),
            color = semantic.goodContainer,
            border = BorderStroke(1.dp, semantic.good.copy(alpha = 0.28f)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = WristChargeIcons.CheckCircle,
                        contentDescription = null,
                        tint = semantic.good,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "All permissions ready · $readyCount/$totalCount",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = semantic.onGood,
                    )
                }
                Icon(
                    imageVector = WristChargeIcons.ChevronDown,
                    contentDescription = "Expand permissions",
                    tint = semantic.onGood,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        return
    }

    val notifStatus = health.notificationsStatus
    val batteryStatus = health.batteryStatus
    val dndStatus = health.dndStatus(criticalDndBypassEnabled)
    val hasError = notifStatus == PermissionStatus.ERROR || dndStatus == PermissionStatus.ERROR

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (allReady) {
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { expanded = false }
                        } else {
                            Modifier
                        },
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "PERMISSIONS HEALTH",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                val badgeBg = when {
                    allReady -> semantic.goodContainer
                    hasError -> semantic.errorContainer
                    else -> semantic.warningContainer
                }
                val badgeFg = when {
                    allReady -> semantic.onGood
                    hasError -> semantic.onError
                    else -> semantic.onWarning
                }
                val badgeLabel = if (allReady) {
                    "All ready"
                } else {
                    "$issuesCount to fix"
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeBg,
                    contentColor = badgeFg,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        if (allReady) {
                            Icon(
                                imageVector = WristChargeIcons.ChevronUp,
                                contentDescription = "Collapse permissions",
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            AnimatedVisibility(
                visible = true,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PermissionStatusRow(
                        title = "Notifications",
                        description = if (health.notificationsGranted) {
                            "Allowed (${AlertProtocol.formatThresholds(lowBatteryThresholds)})"
                        } else {
                            "Blocked — required to show battery alerts"
                        },
                        status = notifStatus,
                        pillLabel = if (health.notificationsGranted) "OK" else "Allow",
                        onClick = onFixNotifications,
                    )

                    PermissionStatusRow(
                        title = "Background Battery",
                        description = if (health.batteryUnrestricted) {
                            "Unrestricted — listener stays awake"
                        } else {
                            "Optimized — open App Info → Battery → Unrestricted"
                        },
                        status = batteryStatus,
                        pillLabel = if (health.batteryUnrestricted) "OK" else "Fix",
                        onClick = onOpenBatterySettings,
                    )

                    PermissionStatusRow(
                        title = "Do Not Disturb",
                        description = when (dndStatus) {
                            PermissionStatus.GOOD -> "Granted — ≤${NotificationHelper.CRITICAL_THRESHOLD_PERCENT}% bypass ready"
                            PermissionStatus.ERROR -> "Required for critical ≤${NotificationHelper.CRITICAL_THRESHOLD_PERCENT}% bypass"
                            else -> "Optional — needed only for DND bypass"
                        },
                        status = dndStatus,
                        pillLabel = when (dndStatus) {
                            PermissionStatus.GOOD -> "OK"
                            PermissionStatus.ERROR -> "Allow"
                            else -> "Optional"
                        },
                        onClick = onOpenDndSettings,
                    )

                    if (health.watchBackgroundStatus != PermissionStatus.OPTIONAL) {
                        val watchStatus = health.watchBackgroundStatus
                        PermissionStatusRow(
                            title = "Watch Background",
                            description = if (watchStatus == PermissionStatus.GOOD) {
                                if (health.watchBatteryUnrestricted == true) {
                                    "Unrestricted — checking in normally"
                                } else {
                                    "Checking in normally"
                                }
                            } else {
                                PermissionsHealthChecker.watchBatteryGuidance(
                                    manufacturer = health.watchManufacturer,
                                    isStale = health.isWatchStale,
                                )
                            },
                            status = watchStatus,
                            pillLabel = if (watchStatus == PermissionStatus.GOOD) "OK" else "Check",
                            onClick = onCheckWatchHealth,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionStatusRow(
    title: String,
    description: String,
    status: PermissionStatus,
    pillLabel: String,
    onClick: () -> Unit,
) {
    val semantic = WristChargeTheme.semanticColors

    val rowBg: Color
    val rowFg: Color
    val iconColor: Color
    val icon: ImageVector
    val pillBg: Color
    val pillFg: Color

    when (status) {
        PermissionStatus.GOOD -> {
            rowBg = semantic.goodContainer
            rowFg = semantic.onGood
            iconColor = semantic.good
            icon = WristChargeIcons.CheckCircle
            pillBg = semantic.goodBadgeContainer
            pillFg = semantic.onGood
        }
        PermissionStatus.WARNING -> {
            rowBg = semantic.warningContainer
            rowFg = semantic.onWarning
            iconColor = semantic.warning
            icon = WristChargeIcons.WarningTriangle
            pillBg = semantic.warningBadgeContainer
            pillFg = if (semantic.isDark) Color(0xFF1C1917) else Color(0xFF78350F)
        }
        PermissionStatus.ERROR -> {
            rowBg = semantic.errorContainer
            rowFg = semantic.onError
            iconColor = semantic.error
            icon = WristChargeIcons.ErrorCircle
            pillBg = semantic.errorBadgeContainer
            pillFg = Color.White
        }
        PermissionStatus.OPTIONAL -> {
            rowBg = semantic.neutralContainer
            rowFg = semantic.onNeutral
            iconColor = semantic.neutral
            icon = WristChargeIcons.Bell
            pillBg = semantic.neutral.copy(alpha = 0.16f)
            pillFg = semantic.onNeutral
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = rowBg,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(iconColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(16.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = rowFg,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = rowFg.copy(alpha = 0.82f),
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = pillBg,
                contentColor = pillFg,
            ) {
                Text(
                    text = pillLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}
