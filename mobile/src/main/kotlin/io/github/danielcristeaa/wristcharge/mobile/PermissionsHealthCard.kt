package io.github.danielcristeaa.wristcharge.mobile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol

private enum class HealthActionStyle {
    PRIMARY,
    TONAL,
    OUTLINED,
}

@Composable
fun PermissionsHealthCard(
    health: PermissionsHealthState,
    lowBatteryThresholds: List<Int> = AlertProtocol.DEFAULT_THRESHOLDS,
    onFixNotifications: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenDndSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (badgeLabel, containerColor, contentColor) = when (health.overallHealth) {
        OverallHealth.HEALTHY -> Triple(
            "Healthy",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        OverallHealth.ATTENTION_RECOMMENDED -> Triple(
            "Recommended",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
        )
        OverallHealth.ACTION_NEEDED -> Triple(
            "Action Needed",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Permissions Health",
                    style = MaterialTheme.typography.titleMedium,
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = containerColor,
                    contentColor = contentColor,
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider()

            PermissionHealthRow(
                title = "Notifications · Required",
                description = if (health.notificationsGranted) {
                    "Allowed — alerts for ${AlertProtocol.formatThresholds(lowBatteryThresholds)}."
                } else {
                    "Blocked — required to show watch battery alerts."
                },
                actionLabel = if (health.notificationsGranted) "Settings" else "Allow",
                actionStyle = if (health.notificationsGranted) HealthActionStyle.OUTLINED else HealthActionStyle.PRIMARY,
                onAction = onFixNotifications,
            )

            HorizontalDivider()

            PermissionHealthRow(
                title = "Background Battery · Recommended",
                description = if (health.batteryUnrestricted) {
                    "Unrestricted — Samsung One UI will not sleep the listener."
                } else {
                    "Optimized — open App Info → Battery → Unrestricted."
                },
                actionLabel = "App Info",
                actionStyle = if (health.batteryUnrestricted) HealthActionStyle.OUTLINED else HealthActionStyle.TONAL,
                onAction = onOpenBatterySettings,
            )

            HorizontalDivider()

            PermissionHealthRow(
                title = "Do Not Disturb · Optional",
                description = if (health.dndAccessGranted) {
                    "Granted — critical alerts (≤ ${NotificationHelper.CRITICAL_THRESHOLD_PERCENT}%) can bypass Do Not Disturb."
                } else {
                    "Not granted — optional, required for critical alerts (≤ ${NotificationHelper.CRITICAL_THRESHOLD_PERCENT}%) to bypass Do Not Disturb."
                },
                actionLabel = "Settings",
                actionStyle = HealthActionStyle.OUTLINED,
                onAction = onOpenDndSettings,
            )
        }
    }
}

@Composable
private fun PermissionHealthRow(
    title: String,
    description: String,
    actionLabel: String,
    actionStyle: HealthActionStyle,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        when (actionStyle) {
            HealthActionStyle.PRIMARY -> Button(onClick = onAction) {
                Text(actionLabel)
            }
            HealthActionStyle.TONAL -> FilledTonalButton(onClick = onAction) {
                Text(actionLabel)
            }
            HealthActionStyle.OUTLINED -> OutlinedButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
