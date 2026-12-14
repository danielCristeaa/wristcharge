package io.github.danielcristeaa.wristcharge.wear

import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BatteryCheckWorkerTest {

    @Test
    fun `skips evaluation and does not send alert when battery read is null`() = runBlocking {
        var sent = false
        val update = executeBatteryCheck(
            state = WearState(monitoringEnabled = true),
            battery = null,
            sendAlert = { _, _, _ ->
                sent = true
                1
            },
        )

        assertNull(update)
        assertFalse(sent)
    }

    @Test
    fun `skips evaluation when monitoring is disabled`() = runBlocking {
        var sent = false
        val update = executeBatteryCheck(
            state = WearState(monitoringEnabled = false),
            battery = BatterySnapshot(percent = 10, isCharging = false),
            sendAlert = { _, _, _ ->
                sent = true
                1
            },
        )

        assertNull(update)
        assertFalse(sent)
    }

    @Test
    fun `advances lastNotifiedThreshold when low-battery alert sends`() = runBlocking {
        var sentPath: String? = null
        val update = executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                lowBatteryThresholds = listOf(50, 30, 15),
                lastNotifiedThreshold = null,
            ),
            battery = BatterySnapshot(percent = 28, isCharging = false),
            sendAlert = { path, _, _ ->
                sentPath = path
                1
            },
        )

        assertEquals(AlertProtocol.PATH_BATTERY_ALERT, sentPath)
        assertEquals(30, update?.lastNotifiedThreshold)
        assertTrue(update?.updateThreshold == true)
    }

    @Test
    fun `does not advance lastNotifiedThreshold when sentCount is zero or sender throws`() = runBlocking {
        val zeroSent = executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                lowBatteryThresholds = listOf(50, 30, 15),
                lastNotifiedThreshold = null,
            ),
            battery = BatterySnapshot(percent = 28, isCharging = false),
            sendAlert = { _, _, _ -> 0 },
        )
        assertEquals(30, zeroSent?.lastNotifiedThreshold)
        assertFalse(zeroSent?.updateThreshold ?: true)

        val threw = executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                lowBatteryThresholds = listOf(50, 30, 15),
                lastNotifiedThreshold = null,
            ),
            battery = BatterySnapshot(percent = 28, isCharging = false),
            sendAlert = { _, _, _ -> throw IllegalStateException("offline") },
        )
        assertEquals(30, threw?.lastNotifiedThreshold)
        assertFalse(threw?.updateThreshold ?: true)
    }

    @Test
    fun `advances lastNotifiedHighThreshold only when high-charge alert sends`() = runBlocking {
        val sent = executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = true,
                lastNotifiedHighThreshold = null,
            ),
            battery = BatterySnapshot(percent = 82, isCharging = true),
            sendAlert = { path, _, _ ->
                assertEquals(AlertProtocol.PATH_HIGH_CHARGE_ALERT, path)
                1
            },
        )
        assertEquals(80, sent?.lastNotifiedHighThreshold)
        assertTrue(sent?.updateHighThreshold == true)

        val notSent = executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = true,
                lastNotifiedHighThreshold = null,
            ),
            battery = BatterySnapshot(percent = 82, isCharging = true),
            sendAlert = { _, _, _ -> 0 },
        )
        assertEquals(80, notSent?.lastNotifiedHighThreshold)
        assertFalse(notSent?.updateHighThreshold ?: true)
    }

    @Test
    fun `propagates CancellationException from sendAlert`() {
        assertThrows(CancellationException::class.java) {
            runBlocking {
                executeBatteryCheck(
                    state = WearState(
                        monitoringEnabled = true,
                        lowBatteryThresholds = listOf(50, 30, 15),
                        lastNotifiedThreshold = null,
                    ),
                    battery = BatterySnapshot(percent = 14, isCharging = false),
                    sendAlert = { _, _, _ -> throw CancellationException("cancelled") },
                )
            }
        }
    }
}
