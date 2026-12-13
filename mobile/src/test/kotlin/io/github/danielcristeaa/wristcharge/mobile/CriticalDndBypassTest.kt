package io.github.danielcristeaa.wristcharge.mobile

import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CriticalDndBypassTest {

    @Test
    fun `critical channel constants match specification`() {
        assertEquals("watch_battery_critical", NotificationHelper.CRITICAL_CHANNEL_ID)
        assertEquals(15, NotificationHelper.CRITICAL_THRESHOLD_PERCENT)
    }

    @Test
    fun `isCriticalAlert returns true for low battery at or below 15 percent`() {
        assertTrue(
            NotificationHelper.isCriticalAlert(
                AlertProtocol.BatteryAlertPayload(
                    currentPercent = 15,
                    triggeredThreshold = 15,
                    type = AlertProtocol.AlertType.LOW_BATTERY,
                ),
            ),
        )
        assertTrue(
            NotificationHelper.isCriticalAlert(
                AlertProtocol.BatteryAlertPayload(
                    currentPercent = 9,
                    triggeredThreshold = 10,
                    type = AlertProtocol.AlertType.LOW_BATTERY,
                ),
            ),
        )
    }

    @Test
    fun `isCriticalAlert returns false for higher thresholds and non-low-battery types`() {
        listOf(16, 30, 50).forEach { threshold ->
            assertFalse(
                NotificationHelper.isCriticalAlert(
                    AlertProtocol.BatteryAlertPayload(
                        currentPercent = threshold,
                        triggeredThreshold = threshold,
                        type = AlertProtocol.AlertType.LOW_BATTERY,
                    ),
                ),
            )
        }
        assertFalse(
            NotificationHelper.isCriticalAlert(
                AlertProtocol.BatteryAlertPayload(
                    currentPercent = 15,
                    triggeredThreshold = 15,
                    type = AlertProtocol.AlertType.HIGH_CHARGE,
                ),
            ),
        )
        assertFalse(
            NotificationHelper.isCriticalAlert(
                AlertProtocol.BatteryAlertPayload(
                    currentPercent = 15,
                    triggeredThreshold = 15,
                    isTest = true,
                    type = AlertProtocol.AlertType.TEST,
                ),
            ),
        )
    }

    @Test
    fun `resolveChannelId routes critical low battery alerts when enabled and permitted`() {
        val threshold15 = AlertProtocol.BatteryAlertPayload(
            currentPercent = 14,
            triggeredThreshold = 15,
            type = AlertProtocol.AlertType.LOW_BATTERY,
        )
        val threshold10 = AlertProtocol.BatteryAlertPayload(
            currentPercent = 8,
            triggeredThreshold = 10,
            type = AlertProtocol.AlertType.LOW_BATTERY,
        )

        assertEquals(
            NotificationHelper.CRITICAL_CHANNEL_ID,
            NotificationHelper.resolveChannelId(
                payload = threshold15,
                bypassDndEnabled = true,
                dndAccessGranted = true,
            ),
        )
        assertEquals(
            NotificationHelper.CRITICAL_CHANNEL_ID,
            NotificationHelper.resolveChannelId(
                payload = threshold10,
                bypassDndEnabled = true,
                dndAccessGranted = true,
            ),
        )
    }

    @Test
    fun `resolveChannelId falls back to normal channel unless critical enabled and permitted`() {
        val criticalLow = AlertProtocol.BatteryAlertPayload(
            currentPercent = 15,
            triggeredThreshold = 15,
            type = AlertProtocol.AlertType.LOW_BATTERY,
        )
        val normalLow = AlertProtocol.BatteryAlertPayload(
            currentPercent = 30,
            triggeredThreshold = 30,
            type = AlertProtocol.AlertType.LOW_BATTERY,
        )
        val highCharge = AlertProtocol.BatteryAlertPayload(
            currentPercent = 80,
            triggeredThreshold = 80,
            type = AlertProtocol.AlertType.HIGH_CHARGE,
        )
        val testAlert = AlertProtocol.BatteryAlertPayload(
            currentPercent = 15,
            triggeredThreshold = 15,
            isTest = true,
            type = AlertProtocol.AlertType.TEST,
        )

        assertEquals(
            NotificationHelper.CHANNEL_ID,
            NotificationHelper.resolveChannelId(
                payload = criticalLow,
                bypassDndEnabled = false,
                dndAccessGranted = true,
            ),
        )
        assertEquals(
            NotificationHelper.CHANNEL_ID,
            NotificationHelper.resolveChannelId(
                payload = criticalLow,
                bypassDndEnabled = true,
                dndAccessGranted = false,
            ),
        )
        assertEquals(
            NotificationHelper.CHANNEL_ID,
            NotificationHelper.resolveChannelId(
                payload = normalLow,
                bypassDndEnabled = true,
                dndAccessGranted = true,
            ),
        )
        assertEquals(
            NotificationHelper.CHANNEL_ID,
            NotificationHelper.resolveChannelId(
                payload = highCharge,
                bypassDndEnabled = true,
                dndAccessGranted = true,
            ),
        )
        assertEquals(
            NotificationHelper.CHANNEL_ID,
            NotificationHelper.resolveChannelId(
                payload = testAlert,
                bypassDndEnabled = true,
                dndAccessGranted = true,
            ),
        )
    }
}
