package io.github.danielcristeaa.wristcharge.wear

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import io.github.danielcristeaa.wristcharge.shared.ThresholdEvaluator
import java.util.concurrent.TimeUnit

class BatteryCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val state = WearPreferences.getState(applicationContext)
        if (!state.monitoringEnabled) {
            return Result.success()
        }

        val battery = BatteryReader.read(applicationContext)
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

        val now = System.currentTimeMillis()
        val lowTriggered = lowEvaluation.alertThreshold
        val highTriggered = highEvaluation.alertThreshold
        val lowChanged = lowEvaluation.newLastNotifiedThreshold != state.lastNotifiedThreshold
        val highChanged = highEvaluation.newLastNotifiedThreshold != state.lastNotifiedHighThreshold

        suspend fun sendAlertBestEffort(path: String, threshold: Int): Int = try {
            WearMessageSender.sendAlert(
                context = applicationContext,
                path = path,
                currentPercent = battery.percent,
                triggeredThreshold = threshold,
            )
        } catch (_: Exception) {
            0
        }

        when {
            lowTriggered != null -> {
                val sentCount = sendAlertBestEffort(
                    path = AlertProtocol.PATH_BATTERY_ALERT,
                    threshold = lowTriggered,
                )
                // Do not advance lastNotifiedThreshold if the phone wasn't reachable so we retry on the next run.
                WearPreferences.updateCheckResult(
                    context = applicationContext,
                    lastNotifiedThreshold = lowEvaluation.newLastNotifiedThreshold,
                    checkTimestampMs = now,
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
                WearPreferences.updateCheckResult(
                    context = applicationContext,
                    lastNotifiedThreshold = lowEvaluation.newLastNotifiedThreshold,
                    checkTimestampMs = now,
                    updateThreshold = lowChanged,
                    lastNotifiedHighThreshold = highEvaluation.newLastNotifiedThreshold,
                    updateHighThreshold = sentCount > 0,
                )
            }
            else -> {
                WearPreferences.updateCheckResult(
                    context = applicationContext,
                    lastNotifiedThreshold = lowEvaluation.newLastNotifiedThreshold,
                    checkTimestampMs = now,
                    updateThreshold = lowChanged,
                    lastNotifiedHighThreshold = highEvaluation.newLastNotifiedThreshold,
                    updateHighThreshold = highChanged,
                )
            }
        }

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
