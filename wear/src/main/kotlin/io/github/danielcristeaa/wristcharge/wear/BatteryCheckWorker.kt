package io.github.danielcristeaa.wristcharge.wear

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import io.github.danielcristeaa.wristcharge.shared.ThresholdEvaluator
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

internal data class BatteryCheckUpdate(
    val lastNotifiedThreshold: Int?,
    val updateThreshold: Boolean,
    val lastNotifiedHighThreshold: Int?,
    val updateHighThreshold: Boolean,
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

    return when {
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
            )
        }
        else -> {
            if (battery.isCharging && state.lastNotifiedThreshold != null) {
                sendAlertBestEffort(
                    path = AlertProtocol.PATH_CHARGING_STARTED,
                    threshold = 0,
                )
            }
            BatteryCheckUpdate(
                lastNotifiedThreshold = lowEvaluation.newLastNotifiedThreshold,
                updateThreshold = lowChanged,
                lastNotifiedHighThreshold = highEvaluation.newLastNotifiedThreshold,
                updateHighThreshold = highChanged,
            )
        }
    }
}

class BatteryCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val state = WearPreferences.getState(applicationContext)
        if (!state.monitoringEnabled) {
            return Result.success()
        }

        val battery = BatteryReader.read(applicationContext) ?: return Result.success()
        val update = executeBatteryCheck(
            state = state,
            battery = battery,
            sendAlert = { path, currentPercent, triggeredThreshold ->
                WearMessageSender.sendAlert(
                    context = applicationContext,
                    path = path,
                    currentPercent = currentPercent,
                    triggeredThreshold = triggeredThreshold,
                )
            },
        ) ?: return Result.success()

        WearPreferences.updateCheckResult(
            context = applicationContext,
            lastNotifiedThreshold = update.lastNotifiedThreshold,
            checkTimestampMs = System.currentTimeMillis(),
            updateThreshold = update.updateThreshold,
            lastNotifiedHighThreshold = update.lastNotifiedHighThreshold,
            updateHighThreshold = update.updateHighThreshold,
        )

        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "wristcharge_battery_check"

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

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
