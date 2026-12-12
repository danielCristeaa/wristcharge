package io.github.danielcristeaa.wristcharge.mobile

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol

class SnoozeReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : Worker(appContext, params) {

    override fun doWork(): Result {
        val payload = SnoozePayload.fromValues(
            currentPercent = inputData.getInt(SnoozeScheduler.KEY_CURRENT_PERCENT, -1),
            triggeredThreshold = inputData.getInt(SnoozeScheduler.KEY_TRIGGERED_THRESHOLD, -1),
            watchName = inputData.getString(SnoozeScheduler.KEY_WATCH_NAME),
        ) ?: return Result.failure()

        NotificationHelper.showBatteryAlert(
            context = applicationContext,
            payload = AlertProtocol.BatteryAlertPayload(
                currentPercent = payload.currentPercent,
                triggeredThreshold = payload.triggeredThreshold,
                isTest = false,
            ),
            watchName = payload.watchName,
            isReminder = true,
        )
        return Result.success()
    }
}
