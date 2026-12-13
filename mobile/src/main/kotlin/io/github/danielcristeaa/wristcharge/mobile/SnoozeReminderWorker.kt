package io.github.danielcristeaa.wristcharge.mobile

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol

class SnoozeReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val payload = SnoozePayload.fromValues(
            currentPercent = inputData.getInt(SnoozeScheduler.KEY_CURRENT_PERCENT, -1),
            triggeredThreshold = inputData.getInt(SnoozeScheduler.KEY_TRIGGERED_THRESHOLD, -1),
            watchName = inputData.getString(SnoozeScheduler.KEY_WATCH_NAME),
        ) ?: return Result.failure()

        val bypassDndEnabled = MobilePreferences.isCriticalDndBypassEnabled(applicationContext)
        NotificationHelper.showBatteryAlert(
            context = applicationContext,
            payload = AlertProtocol.BatteryAlertPayload(
                currentPercent = payload.currentPercent,
                triggeredThreshold = payload.triggeredThreshold,
                isTest = false,
            ),
            watchName = payload.watchName,
            isReminder = true,
            bypassDndEnabled = bypassDndEnabled,
        )
        return Result.success()
    }
}
