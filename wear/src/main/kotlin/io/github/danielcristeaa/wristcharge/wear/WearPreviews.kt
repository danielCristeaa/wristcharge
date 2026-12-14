package io.github.danielcristeaa.wristcharge.wear

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

@Preview(
    name = "Small Round (192dp)",
    device = "id:wearos_small_round",
    showSystemUi = true,
)
@Composable
private fun SmallRoundPreview() {
    WearTheme {
        WearHomeContent(
            battery = BatterySnapshot(percent = 78, isCharging = true),
            wearState = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = true,
                lowBatteryThresholds = listOf(50, 30, 15),
            ),
            testStatus = null,
            sending = false,
            onMonitoringChange = {},
            onHighChargeAlertChange = {},
            onSendTestAlert = {},
        )
    }
}

@Preview(
    name = "Large Round (227dp)",
    device = "id:wearos_large_round",
    showSystemUi = true,
)
@Composable
private fun LargeRoundPreview() {
    WearTheme {
        WearHomeContent(
            battery = BatterySnapshot(percent = 78, isCharging = true),
            wearState = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = true,
                lowBatteryThresholds = listOf(50, 30, 15),
            ),
            testStatus = null,
            sending = false,
            onMonitoringChange = {},
            onHighChargeAlertChange = {},
            onSendTestAlert = {},
        )
    }
}

@Preview(
    name = "Small Round + Large Font",
    device = "id:wearos_small_round",
    fontScale = 1.24f,
    showSystemUi = true,
)
@Composable
private fun SmallRoundLargeFontPreview() {
    WearTheme {
        WearHomeContent(
            battery = BatterySnapshot(percent = 78, isCharging = true),
            wearState = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = true,
                lowBatteryThresholds = listOf(50, 30, 15),
            ),
            testStatus = null,
            sending = false,
            onMonitoringChange = {},
            onHighChargeAlertChange = {},
            onSendTestAlert = {},
        )
    }
}

@Preview(
    name = "Large Round - Low Battery & Paused",
    device = "id:wearos_large_round",
    showSystemUi = true,
)
@Composable
private fun LowBatteryPausedPreview() {
    WearTheme {
        WearHomeContent(
            battery = BatterySnapshot(percent = 12, isCharging = false),
            wearState = WearState(
                monitoringEnabled = false,
                highChargeAlertEnabled = false,
                lowBatteryThresholds = listOf(25, 20, 15, 10),
            ),
            testStatus = "Test alert sent",
            sending = false,
            onMonitoringChange = {},
            onHighChargeAlertChange = {},
            onSendTestAlert = {},
        )
    }
}
