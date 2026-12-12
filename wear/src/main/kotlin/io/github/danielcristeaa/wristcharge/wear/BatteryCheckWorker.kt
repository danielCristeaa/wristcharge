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
        val evaluation = ThresholdEvaluator.evaluate(
            currentPercent = battery.percent,
            isCharging = battery.isCharging,
            lastNotifiedThreshold = state.lastNotifiedThreshold,
        )

        val now = System.currentTimeMillis()
        val triggered = evaluation.alertThreshold

        if (triggered != null) {
            val sentCount = try {
                WearMessageSender.sendAlert(
                    context = applicationContext,
                    path = AlertProtocol.PATH_BATTERY_ALERT,
                    currentPercent = battery.percent,
                    triggeredThreshold = triggered,
                )
            } catch (_: Exception) {
                0
            }

            // Do not advance lastNotifiedThreshold if the phone wasn't reachable so we retry on the next run.
            WearPreferences.updateCheckResult(
                context = applicationContext,
                lastNotifiedThreshold = evaluation.newLastNotifiedThreshold,
                checkTimestampMs = now,
                updateThreshold = sentCount > 0,
            )
        } else {
            val thresholdChanged = evaluation.newLastNotifiedThreshold != state.lastNotifiedThreshold
            WearPreferences.updateCheckResult(
                context = applicationContext,
                lastNotifiedThreshold = evaluation.newLastNotifiedThreshold,
                checkTimestampMs = now,
                updateThreshold = thresholdChanged,
            )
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
