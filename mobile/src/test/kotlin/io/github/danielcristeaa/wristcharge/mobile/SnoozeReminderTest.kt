package io.github.danielcristeaa.wristcharge.mobile

import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SnoozeReminderTest {

    @Test
    fun `snooze options expose 30m and 1h with distinct request codes`() {
        val options = SnoozeOption.entries

        assertEquals(2, options.size)
        assertEquals(30L, SnoozeOption.THIRTY_MINUTES.delayMinutes)
        assertEquals("Snooze 30m", SnoozeOption.THIRTY_MINUTES.actionLabel)
        assertEquals(60L, SnoozeOption.SIXTY_MINUTES.delayMinutes)
        assertEquals("Snooze 1h", SnoozeOption.SIXTY_MINUTES.actionLabel)
        assertEquals(options.size, options.map { it.requestCode }.toSet().size)
    }

    @Test
    fun `fromDelayMinutes resolves supported options and rejects others`() {
        assertEquals(SnoozeOption.THIRTY_MINUTES, SnoozeOption.fromDelayMinutes(30L))
        assertEquals(SnoozeOption.SIXTY_MINUTES, SnoozeOption.fromDelayMinutes(60L))
        assertNull(SnoozeOption.fromDelayMinutes(0L))
        assertNull(SnoozeOption.fromDelayMinutes(-1L))
        assertNull(SnoozeOption.fromDelayMinutes(15L))
        assertNull(SnoozeOption.fromDelayMinutes(90L))
    }

    @Test
    fun `snooze payload accepts valid values and normalizes blank watch name`() {
        assertEquals(
            SnoozePayload(currentPercent = 28, triggeredThreshold = 30, watchName = "Pixel Watch"),
            SnoozePayload.fromValues(currentPercent = 28, triggeredThreshold = 30, watchName = "Pixel Watch"),
        )
        assertEquals(
            SnoozePayload(currentPercent = 0, triggeredThreshold = 100, watchName = null),
            SnoozePayload.fromValues(currentPercent = 0, triggeredThreshold = 100, watchName = null),
        )
        assertEquals(
            SnoozePayload(currentPercent = 50, triggeredThreshold = 50, watchName = null),
            SnoozePayload.fromValues(currentPercent = 50, triggeredThreshold = 50, watchName = ""),
        )
        assertEquals(
            SnoozePayload(currentPercent = 50, triggeredThreshold = 50, watchName = null),
            SnoozePayload.fromValues(currentPercent = 50, triggeredThreshold = 50, watchName = "   "),
        )
    }

    @Test
    fun `snooze payload rejects out of range values`() {
        assertNull(SnoozePayload.fromValues(currentPercent = -1, triggeredThreshold = 30, watchName = null))
        assertNull(SnoozePayload.fromValues(currentPercent = 101, triggeredThreshold = 30, watchName = null))
        assertNull(SnoozePayload.fromValues(currentPercent = 30, triggeredThreshold = -1, watchName = null))
        assertNull(SnoozePayload.fromValues(currentPercent = 30, triggeredThreshold = 101, watchName = null))
    }

    @Test
    fun `buildNotificationContent formats real alert with snooze actions`() {
        val content = NotificationHelper.buildNotificationContent(
            payload = AlertProtocol.BatteryAlertPayload(
                currentPercent = 28,
                triggeredThreshold = 30,
                isTest = false,
            ),
            watchName = null,
            isReminder = false,
        )

        assertEquals("Watch Battery Low (30%)", content.title)
        assertEquals("Watch battery is at 28%. Time to charge.", content.body)
        assertTrue(content.showSnoozeActions)
    }

    @Test
    fun `buildNotificationContent formats snoozed reminder with snooze actions`() {
        val content = NotificationHelper.buildNotificationContent(
            payload = AlertProtocol.BatteryAlertPayload(
                currentPercent = 28,
                triggeredThreshold = 30,
                isTest = false,
            ),
            watchName = "Pixel Watch",
            isReminder = true,
        )

        assertEquals("Pixel Watch Battery Reminder (30%)", content.title)
        assertEquals("Reminder: Pixel Watch battery was at 28%. Time to charge.", content.body)
        assertTrue(content.showSnoozeActions)
    }

    @Test
    fun `buildNotificationContent formats test alert without snooze actions`() {
        val content = NotificationHelper.buildNotificationContent(
            payload = AlertProtocol.BatteryAlertPayload(
                currentPercent = 85,
                triggeredThreshold = 85,
                isTest = true,
            ),
            watchName = null,
            isReminder = false,
        )

        assertEquals("WristCharge Test Alert", content.title)
        assertEquals("Connection verified! Watch battery is currently at 85%.", content.body)
        assertFalse(content.showSnoozeActions)
    }

    @Test
    fun `buildNotificationContent falls back to Watch when watch name is blank`() {
        val content = NotificationHelper.buildNotificationContent(
            payload = AlertProtocol.BatteryAlertPayload(
                currentPercent = 20,
                triggeredThreshold = 20,
                isTest = false,
            ),
            watchName = "  ",
            isReminder = false,
        )

        assertEquals("Watch Battery Low (20%)", content.title)
        assertEquals("Watch battery is at 20%. Time to charge.", content.body)
        assertTrue(content.showSnoozeActions)
    }

    @Test
    fun `buildNotificationContent formats high charge alert without snooze actions`() {
        val content = NotificationHelper.buildNotificationContent(
            payload = AlertProtocol.BatteryAlertPayload(
                currentPercent = 82,
                triggeredThreshold = 80,
                isTest = false,
                type = AlertProtocol.AlertType.HIGH_CHARGE,
            ),
            watchName = null,
            isReminder = false,
        )

        assertEquals("Watch Charged (80%)", content.title)
        assertEquals("Watch battery is at 82%. Unplug to protect battery health.", content.body)
        assertFalse(content.showSnoozeActions)
    }

    @Test
    fun `buildNotificationContent formats high charge alert with watch name`() {
        val content = NotificationHelper.buildNotificationContent(
            payload = AlertProtocol.BatteryAlertPayload(
                currentPercent = 80,
                triggeredThreshold = 80,
                isTest = false,
                type = AlertProtocol.AlertType.HIGH_CHARGE,
            ),
            watchName = "Galaxy Watch",
            isReminder = false,
        )

        assertEquals("Galaxy Watch Charged (80%)", content.title)
        assertEquals("Galaxy Watch battery is at 80%. Unplug to protect battery health.", content.body)
        assertFalse(content.showSnoozeActions)
    }

    @Test
    fun `resolveNotificationId assigns distinct IDs for low battery, high charge, and test alerts`() {
        val lowId = NotificationHelper.resolveNotificationId(
            AlertProtocol.BatteryAlertPayload(
                currentPercent = 28,
                triggeredThreshold = 30,
                type = AlertProtocol.AlertType.LOW_BATTERY,
            ),
        )
        val highId = NotificationHelper.resolveNotificationId(
            AlertProtocol.BatteryAlertPayload(
                currentPercent = 82,
                triggeredThreshold = 80,
                type = AlertProtocol.AlertType.HIGH_CHARGE,
            ),
        )
        val testId = NotificationHelper.resolveNotificationId(
            AlertProtocol.BatteryAlertPayload(
                currentPercent = 65,
                triggeredThreshold = 65,
                isTest = true,
                type = AlertProtocol.AlertType.TEST,
            ),
        )

        assertEquals(NotificationHelper.NOTIFICATION_ID_ALERT, lowId)
        assertEquals(3, setOf(lowId, highId, testId).size)
    }
}
