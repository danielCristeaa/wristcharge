package io.github.danielcristeaa.wristcharge.wear

import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max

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

    @Test
    fun `sends charging started when charging after a low-battery notification`() = runBlocking {
        val sentPaths = mutableListOf<String>()
        val update = executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = false,
                lowBatteryThresholds = listOf(50, 30, 15),
                lastNotifiedThreshold = 30,
            ),
            battery = BatterySnapshot(percent = 32, isCharging = true),
            sendAlert = { path, _, _ ->
                sentPaths += path
                1
            },
        )

        assertEquals(listOf(AlertProtocol.PATH_CHARGING_STARTED), sentPaths)
        assertEquals(50, update?.lastNotifiedThreshold)
        assertTrue(update?.updateThreshold == true)
        assertTrue(update?.chargingNotified == true)
        assertTrue(update?.updateChargingNotified == true)
    }

    @Test
    fun `sends charging started even when still below lowest threshold while charging`() = runBlocking {
        val sentPaths = mutableListOf<String>()
        val update = executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = false,
                lowBatteryThresholds = listOf(50, 30, 15),
                lastNotifiedThreshold = 15,
            ),
            battery = BatterySnapshot(percent = 14, isCharging = true),
            sendAlert = { path, _, _ ->
                sentPaths += path
                1
            },
        )

        assertEquals(listOf(AlertProtocol.PATH_CHARGING_STARTED), sentPaths)
        assertEquals(15, update?.lastNotifiedThreshold)
        assertFalse(update?.updateThreshold ?: true)
    }

    @Test
    fun `does not repeat charging started on subsequent checks while charging`() = runBlocking {
        val sentPaths = mutableListOf<String>()
        executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = false,
                lowBatteryThresholds = listOf(50, 30, 15),
                lastNotifiedThreshold = 15,
                chargingNotified = true,
            ),
            battery = BatterySnapshot(percent = 14, isCharging = true),
            sendAlert = { path, _, _ ->
                sentPaths += path
                1
            },
        )

        assertTrue(sentPaths.isEmpty())
    }

    @Test
    fun `does not mark chargingNotified when charging started send fails`() = runBlocking {
        val update = executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = false,
                lowBatteryThresholds = listOf(50, 30, 15),
                lastNotifiedThreshold = 15,
                chargingNotified = false,
            ),
            battery = BatterySnapshot(percent = 14, isCharging = true),
            sendAlert = { _, _, _ -> 0 },
        )

        assertFalse(update?.updateChargingNotified ?: true)
    }

    @Test
    fun `resets chargingNotified when unplugged`() = runBlocking {
        val update = executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = false,
                lowBatteryThresholds = listOf(50, 30, 15),
                lastNotifiedThreshold = null,
                chargingNotified = true,
            ),
            battery = BatterySnapshot(percent = 60, isCharging = false),
            sendAlert = { _, _, _ -> 1 },
        )

        assertFalse(update?.chargingNotified ?: true)
        assertTrue(update?.updateChargingNotified == true)
    }

    @Test
    fun `does not send charging started when no low-battery notification was active`() = runBlocking {
        val sentPaths = mutableListOf<String>()
        executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = false,
                lowBatteryThresholds = listOf(50, 30, 15),
                lastNotifiedThreshold = null,
            ),
            battery = BatterySnapshot(percent = 45, isCharging = true),
            sendAlert = { path, _, _ ->
                sentPaths += path
                1
            },
        )

        assertTrue(sentPaths.isEmpty())
    }

    @Test
    fun `sends high charge alert instead of charging started when threshold is already reached`() = runBlocking {
        val sentPaths = mutableListOf<String>()
        val update = executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = true,
                lowBatteryThresholds = listOf(50, 30, 15),
                lastNotifiedThreshold = 30,
                lastNotifiedHighThreshold = null,
            ),
            battery = BatterySnapshot(percent = 80, isCharging = true),
            sendAlert = { path, _, _ ->
                sentPaths += path
                1
            },
        )

        assertEquals(listOf(AlertProtocol.PATH_HIGH_CHARGE_ALERT), sentPaths)
        assertEquals(80, update?.lastNotifiedHighThreshold)
        assertTrue(update?.updateHighThreshold == true)
    }

    @Test
    fun `schedules fast charging check while charging below 80 with high charge enabled`() = runBlocking {
        val update = executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = true,
                lastNotifiedHighThreshold = null,
            ),
            battery = BatterySnapshot(percent = 65, isCharging = true),
            sendAlert = { _, _, _ -> 1 },
        )

        assertTrue(update?.scheduleFastChargingCheck == true)
    }

    @Test
    fun `stops fast charging check once 80 percent alert is delivered`() = runBlocking {
        val update = executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = true,
                lastNotifiedHighThreshold = null,
            ),
            battery = BatterySnapshot(percent = 80, isCharging = true),
            sendAlert = { _, _, _ -> 1 },
        )

        assertFalse(update?.scheduleFastChargingCheck ?: true)
    }

    @Test
    fun `keeps fast charging check when 80 percent alert fails to send`() = runBlocking {
        val update = executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = true,
                lastNotifiedHighThreshold = null,
            ),
            battery = BatterySnapshot(percent = 81, isCharging = true),
            sendAlert = { _, _, _ -> 0 },
        )

        assertTrue(update?.scheduleFastChargingCheck == true)
    }

    @Test
    fun `does not schedule fast charging check when high charge alert is disabled or unplugged`() = runBlocking {
        val disabled = executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = false,
            ),
            battery = BatterySnapshot(percent = 65, isCharging = true),
            sendAlert = { _, _, _ -> 1 },
        )
        assertFalse(disabled?.scheduleFastChargingCheck ?: true)

        val unplugged = executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = true,
            ),
            battery = BatterySnapshot(percent = 65, isCharging = false),
            sendAlert = { _, _, _ -> 1 },
        )
        assertFalse(unplugged?.scheduleFastChargingCheck ?: true)

        val alreadyNotified = executeBatteryCheck(
            state = WearState(
                monitoringEnabled = true,
                highChargeAlertEnabled = true,
                lastNotifiedHighThreshold = 80,
            ),
            battery = BatterySnapshot(percent = 95, isCharging = true),
            sendAlert = { _, _, _ -> 1 },
        )
        assertFalse(alreadyNotified?.scheduleFastChargingCheck ?: true)
    }

    @Test
    fun `serializes concurrent battery checks so duplicate alerts are not sent`() = runBlocking {
        var state = WearState(
            monitoringEnabled = true,
            highChargeAlertEnabled = true,
            lastNotifiedHighThreshold = null,
        )
        val firstEnteredSend = CompletableDeferred<Unit>()
        val releaseFirstSend = CompletableDeferred<Unit>()
        val inFlight = AtomicInteger(0)
        val maxInFlight = AtomicInteger(0)
        val sendCount = AtomicInteger(0)

        suspend fun runOne() {
            runSerializedBatteryCheck(
                readState = { state },
                readBattery = {
                    val active = inFlight.incrementAndGet()
                    maxInFlight.updateAndGet { current -> max(current, active) }
                    BatterySnapshot(percent = 80, isCharging = true)
                },
                sendAlert = { _, _, _ ->
                    if (sendCount.incrementAndGet() == 1) {
                        firstEnteredSend.complete(Unit)
                        releaseFirstSend.await()
                    }
                    1
                },
                persistUpdate = { update, checkTimestampMs ->
                    state = state.copy(
                        lastNotifiedThreshold = if (update.updateThreshold) {
                            update.lastNotifiedThreshold
                        } else {
                            state.lastNotifiedThreshold
                        },
                        lastNotifiedHighThreshold = if (update.updateHighThreshold) {
                            update.lastNotifiedHighThreshold
                        } else {
                            state.lastNotifiedHighThreshold
                        },
                        lastCheckTimestampMs = checkTimestampMs,
                    )
                },
                onScheduleFastChargingCheck = {},
                pushWatchHealth = { _, _ ->
                    inFlight.decrementAndGet()
                },
            )
        }

        val job1 = launch(Dispatchers.Default) { runOne() }
        firstEnteredSend.await()
        val job2 = launch(Dispatchers.Default) { runOne() }
        delay(50)
        releaseFirstSend.complete(Unit)
        job1.join()
        job2.join()

        assertEquals(1, maxInFlight.get())
        assertEquals(1, sendCount.get())
        assertEquals(80, state.lastNotifiedHighThreshold)
    }

    @Test
    fun `releases lock and allows subsequent check after a cancelled check`() = runBlocking {
        var persistedThreshold: Int? = null
        var sentCount = 0

        assertThrows(CancellationException::class.java) {
            runBlocking {
                runSerializedBatteryCheck(
                    readState = {
                        WearState(
                            monitoringEnabled = true,
                            lowBatteryThresholds = listOf(50, 30, 15),
                            lastNotifiedThreshold = null,
                        )
                    },
                    readBattery = { BatterySnapshot(percent = 28, isCharging = false) },
                    sendAlert = { _, _, _ -> throw CancellationException("cancelled") },
                    persistUpdate = { _, _ -> },
                    onScheduleFastChargingCheck = {},
                    pushWatchHealth = { _, _ -> },
                )
            }
        }

        runSerializedBatteryCheck(
            readState = {
                WearState(
                    monitoringEnabled = true,
                    lowBatteryThresholds = listOf(50, 30, 15),
                    lastNotifiedThreshold = persistedThreshold,
                )
            },
            readBattery = { BatterySnapshot(percent = 28, isCharging = false) },
            sendAlert = { _, _, _ ->
                sentCount++
                1
            },
            persistUpdate = { update, _ ->
                if (update.updateThreshold) {
                    persistedThreshold = update.lastNotifiedThreshold
                }
            },
            onScheduleFastChargingCheck = {},
            pushWatchHealth = { _, _ -> },
        )

        assertEquals(1, sentCount)
        assertEquals(30, persistedThreshold)
    }

    @Test
    fun `pushes watch health before scheduling or cancelling fast charging follow-up`() = runBlocking {
        val events = mutableListOf<String>()

        runSerializedBatteryCheck(
            readState = {
                WearState(
                    monitoringEnabled = true,
                    highChargeAlertEnabled = true,
                    lastNotifiedHighThreshold = null,
                )
            },
            readBattery = { BatterySnapshot(percent = 65, isCharging = true) },
            sendAlert = { _, _, _ -> 1 },
            persistUpdate = { _, _ -> events += "persist" },
            onScheduleFastChargingCheck = { scheduleFast -> events += "schedule:$scheduleFast" },
            pushWatchHealth = { _, _ -> events += "health" },
        )

        assertEquals(listOf("persist", "health", "schedule:true"), events)
    }

    @Test
    fun `pushes watch health before cancelling follow-up when monitoring is disabled`() = runBlocking {
        val events = mutableListOf<String>()

        runSerializedBatteryCheck(
            readState = { WearState(monitoringEnabled = false) },
            readBattery = { BatterySnapshot(percent = 65, isCharging = true) },
            sendAlert = { _, _, _ -> 1 },
            persistUpdate = { _, _ -> events += "persist" },
            onScheduleFastChargingCheck = { scheduleFast -> events += "schedule:$scheduleFast" },
            pushWatchHealth = { _, _ -> events += "health" },
        )

        assertEquals(listOf("health", "schedule:false"), events)
    }

    @Test
    fun `resolves non-self-cancelling follow-up actions for charging follow-up worker`() {
        assertEquals(
            ChargingFollowUpAction.SCHEDULE_REPLACE,
            resolveChargingFollowUpAction(
                scheduleFastChargingCheck = true,
                isChargingFollowUpWorker = false,
            ),
        )
        assertEquals(
            ChargingFollowUpAction.SCHEDULE_APPEND,
            resolveChargingFollowUpAction(
                scheduleFastChargingCheck = true,
                isChargingFollowUpWorker = true,
            ),
        )
        assertEquals(
            ChargingFollowUpAction.CANCEL,
            resolveChargingFollowUpAction(
                scheduleFastChargingCheck = false,
                isChargingFollowUpWorker = false,
            ),
        )
        assertEquals(
            ChargingFollowUpAction.NONE,
            resolveChargingFollowUpAction(
                scheduleFastChargingCheck = false,
                isChargingFollowUpWorker = true,
            ),
        )
    }
}
