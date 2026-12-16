package io.github.danielcristeaa.wristcharge.wear

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import io.github.danielcristeaa.wristcharge.shared.ThresholdEvaluator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

internal data class BatteryCheckUpdate(
    val lastNotifiedThreshold: Int?,
    val updateThreshold: Boolean,
    val lastNotifiedHighThreshold: Int?,
    val updateHighThreshold: Boolean,
    val chargingNotified: Boolean = false,
    val updateChargingNotified: Boolean = false,
    val scheduleFastChargingCheck: Boolean = false,
)

internal suspend fun executeBatteryCheck(
    state: WearState,
    battery: BatterySnapshot?,
    sendAlert: suspend (path: String, currentPercent: Int, triggeredThreshold: Int) -> Int,
): BatteryCheckUpdate? {
    if (!state.monitoringEnabled || battery == null) {
        return null
    }

    val lowEvaluation = ThresholdEvaluator.evaluate(
        currentPercent = battery.percent,
        isCharging = battery.isCharging,
        lastNotifiedThreshold = state.lastNotifiedThreshold,
        thresholds = state.lowBatteryThresholds,
    )
    val highEvaluation = if (state.highChargeAlertEnabled) {
        ThresholdEvaluator.evaluateHighCharge(
            currentPercent = battery.percent,
            isCharging = battery.isCharging,
            lastNotifiedHighThreshold = state.lastNotifiedHighThreshold,
        )
    } else {
        ThresholdEvaluator.EvaluationResult(
            alertThreshold = null,
            newLastNotifiedThreshold = null,
        )
    }

    val lowTriggered = lowEvaluation.alertThreshold
    val highTriggered = highEvaluation.alertThreshold
    val lowChanged = lowEvaluation.newLastNotifiedThreshold != state.lastNotifiedThreshold
    val highChanged = highEvaluation.newLastNotifiedThreshold != state.lastNotifiedHighThreshold

    suspend fun sendAlertBestEffort(path: String, threshold: Int): Int = try {
        sendAlert(path, battery.percent, threshold)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        0
    }

    val targetHighThreshold = AlertProtocol.DEFAULT_HIGH_THRESHOLDS.maxOrNull()
    fun shouldScheduleFastChargingCheck(effectiveHighLast: Int?): Boolean =
        state.highChargeAlertEnabled &&
            battery.isCharging &&
            targetHighThreshold != null &&
            (battery.percent < targetHighThreshold ||
                effectiveHighLast == null ||
                effectiveHighLast < targetHighThreshold)

    val update = when {
        lowTriggered != null -> {
            val sentCount = sendAlertBestEffort(
                path = AlertProtocol.PATH_BATTERY_ALERT,
                threshold = lowTriggered,
            )
            // Do not advance lastNotifiedThreshold if the phone wasn't reachable so we retry on the next run.
            BatteryCheckUpdate(
                lastNotifiedThreshold = lowEvaluation.newLastNotifiedThreshold,
                updateThreshold = sentCount > 0,
                lastNotifiedHighThreshold = highEvaluation.newLastNotifiedThreshold,
                updateHighThreshold = highChanged,
                chargingNotified = false,
                updateChargingNotified = state.chargingNotified,
            )
        }
        highTriggered != null -> {
            val sentCount = sendAlertBestEffort(
                path = AlertProtocol.PATH_HIGH_CHARGE_ALERT,
                threshold = highTriggered,
            )
            // Do not advance lastNotifiedHighThreshold if the phone wasn't reachable so we retry on the next run.
            BatteryCheckUpdate(
                lastNotifiedThreshold = lowEvaluation.newLastNotifiedThreshold,
                updateThreshold = lowChanged,
                lastNotifiedHighThreshold = highEvaluation.newLastNotifiedThreshold,
                updateHighThreshold = sentCount > 0,
                chargingNotified = true,
                updateChargingNotified = sentCount > 0 && !state.chargingNotified,
            )
        }
        else -> {
            val (nextChargingNotified, shouldUpdateChargingNotified) = if (!battery.isCharging) {
                false to state.chargingNotified
            } else if (state.lastNotifiedThreshold != null && !state.chargingNotified) {
                val sentCount = sendAlertBestEffort(
                    path = AlertProtocol.PATH_CHARGING_STARTED,
                    threshold = 0,
                )
                (sentCount > 0) to (sentCount > 0)
            } else {
                state.chargingNotified to false
            }
            BatteryCheckUpdate(
                lastNotifiedThreshold = lowEvaluation.newLastNotifiedThreshold,
                updateThreshold = lowChanged,
                lastNotifiedHighThreshold = highEvaluation.newLastNotifiedThreshold,
                updateHighThreshold = highChanged,
                chargingNotified = nextChargingNotified,
                updateChargingNotified = shouldUpdateChargingNotified,
            )
        }
    }

    val effectiveHighLast = if (update.updateHighThreshold) {
        update.lastNotifiedHighThreshold
    } else {
        state.lastNotifiedHighThreshold
    }
    return update.copy(
        scheduleFastChargingCheck = shouldScheduleFastChargingCheck(effectiveHighLast),
    )
}

private val batteryCheckMutex = Mutex()

internal enum class ChargingFollowUpAction {
    SCHEDULE_REPLACE,
    SCHEDULE_APPEND,
    CANCEL,
    NONE,
}

internal fun resolveChargingFollowUpAction(
    scheduleFastChargingCheck: Boolean,
    isChargingFollowUpWorker: Boolean,
): ChargingFollowUpAction = when {
    scheduleFastChargingCheck && isChargingFollowUpWorker -> ChargingFollowUpAction.SCHEDULE_APPEND
    scheduleFastChargingCheck -> ChargingFollowUpAction.SCHEDULE_REPLACE
    isChargingFollowUpWorker -> ChargingFollowUpAction.NONE
    else -> ChargingFollowUpAction.CANCEL
}

internal suspend fun runSerializedBatteryCheck(
    readState: suspend () -> WearState,
    readBattery: suspend () -> BatterySnapshot?,
    sendAlert: suspend (path: String, currentPercent: Int, triggeredThreshold: Int) -> Int,
    persistUpdate: suspend (BatteryCheckUpdate, Long) -> Unit,
    onScheduleFastChargingCheck: (Boolean) -> Unit,
    pushWatchHealth: suspend (WearState, BatterySnapshot?) -> Unit,
    nowMs: () -> Long = System::currentTimeMillis,
) {
    batteryCheckMutex.withLock {
        val state = readState()
        if (!state.monitoringEnabled) {
            runCatching { pushWatchHealth(state, null) }
            onScheduleFastChargingCheck(false)
            return@withLock
        }

        val battery = readBattery() ?: return@withLock
        val update = executeBatteryCheck(
            state = state,
            battery = battery,
            sendAlert = sendAlert,
        ) ?: return@withLock

        val checkTimestampMs = nowMs()
        persistUpdate(update, checkTimestampMs)

        val updatedState = readState()
        runCatching {
            pushWatchHealth(updatedState, battery)
        }
        onScheduleFastChargingCheck(update.scheduleFastChargingCheck)
    }
}

class BatteryCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        runCheckNow(
            context = applicationContext,
            isChargingFollowUpWorker = tags.contains(TAG_CHARGING_CHECK),
        )
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "wristcharge_battery_check"
        private const val CHARGING_CHECK_WORK_NAME = "wristcharge_charging_check"
        private const val TAG_CHARGING_CHECK = "wristcharge_charging_check"
        private const val CHARGING_CHECK_DELAY_MINUTES = 3L

        suspend fun runCheckNow(
            context: Context,
            isChargingFollowUpWorker: Boolean = false,
        ) {
            runSerializedBatteryCheck(
                readState = { WearPreferences.getState(context) },
                readBattery = { BatteryReader.read(context) },
                sendAlert = { path, currentPercent, triggeredThreshold ->
                    WearMessageSender.sendAlert(
                        context = context,
                        path = path,
                        currentPercent = currentPercent,
                        triggeredThreshold = triggeredThreshold,
                    )
                },
                persistUpdate = { update, checkTimestampMs ->
                    WearPreferences.updateCheckResult(
                        context = context,
                        lastNotifiedThreshold = update.lastNotifiedThreshold,
                        checkTimestampMs = checkTimestampMs,
                        updateThreshold = update.updateThreshold,
                        lastNotifiedHighThreshold = update.lastNotifiedHighThreshold,
                        updateHighThreshold = update.updateHighThreshold,
                        chargingNotified = update.chargingNotified,
                        updateChargingNotified = update.updateChargingNotified,
                    )
                },
                onScheduleFastChargingCheck = { scheduleFast ->
                    when (resolveChargingFollowUpAction(scheduleFast, isChargingFollowUpWorker)) {
                        ChargingFollowUpAction.SCHEDULE_REPLACE ->
                            scheduleChargingFollowUp(context, ExistingWorkPolicy.REPLACE)
                        ChargingFollowUpAction.SCHEDULE_APPEND ->
                            scheduleChargingFollowUp(context, ExistingWorkPolicy.APPEND_OR_REPLACE)
                        ChargingFollowUpAction.CANCEL -> cancelChargingFollowUp(context)
                        ChargingFollowUpAction.NONE -> Unit
                    }
                },
                pushWatchHealth = { state, battery ->
                    WatchHealthSync.pushWatchHealth(
                        context = context,
                        state = state,
                        battery = battery,
                    )
                },
            )
        }

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<BatteryCheckWorker>(
                15,
                TimeUnit.MINUTES,
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        fun scheduleChargingFollowUp(
            context: Context,
            policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE,
        ) {
            val request = OneTimeWorkRequestBuilder<BatteryCheckWorker>()
                .setInitialDelay(CHARGING_CHECK_DELAY_MINUTES, TimeUnit.MINUTES)
                .addTag(TAG_CHARGING_CHECK)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                CHARGING_CHECK_WORK_NAME,
                policy,
                request,
            )
        }

        fun cancelChargingFollowUp(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(CHARGING_CHECK_WORK_NAME)
        }

        fun cancel(context: Context) {
            val workManager = WorkManager.getInstance(context)
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            workManager.cancelUniqueWork(CHARGING_CHECK_WORK_NAME)
        }
    }
}
