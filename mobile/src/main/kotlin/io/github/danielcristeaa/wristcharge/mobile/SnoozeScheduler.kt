package io.github.danielcristeaa.wristcharge.mobile

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

enum class SnoozeOption(
    val delayMinutes: Long,
    val actionLabel: String,
    val requestCode: Int,
) {
    THIRTY_MINUTES(delayMinutes = 30L, actionLabel = "Snooze 30m", requestCode = 2001),
    SIXTY_MINUTES(delayMinutes = 60L, actionLabel = "Snooze 1h", requestCode = 2002);

    companion object {
        fun fromDelayMinutes(minutes: Long): SnoozeOption? =
            entries.firstOrNull { it.delayMinutes == minutes }
    }
}

data class SnoozePayload(
    val currentPercent: Int,
    val triggeredThreshold: Int,
    val watchName: String?,
) {
    companion object {
        fun fromValues(
            currentPercent: Int,
            triggeredThreshold: Int,
            watchName: String?,
        ): SnoozePayload? {
            if (currentPercent !in 0..100 || triggeredThreshold !in 0..100) return null
            return SnoozePayload(
                currentPercent = currentPercent,
                triggeredThreshold = triggeredThreshold,
                watchName = watchName?.takeIf { it.isNotBlank() },
            )
        }
    }
}

object SnoozeScheduler {
    const val UNIQUE_WORK_NAME = "watch_battery_snooze"
    const val KEY_CURRENT_PERCENT = "current_percent"
    const val KEY_TRIGGERED_THRESHOLD = "triggered_threshold"
    const val KEY_WATCH_NAME = "watch_name"

    fun schedule(context: Context, option: SnoozeOption, payload: SnoozePayload) {
        val data = workDataOf(
            KEY_CURRENT_PERCENT to payload.currentPercent,
            KEY_TRIGGERED_THRESHOLD to payload.triggeredThreshold,
            KEY_WATCH_NAME to payload.watchName,
        )

        val request = OneTimeWorkRequestBuilder<SnoozeReminderWorker>()
            .setInitialDelay(option.delayMinutes, TimeUnit.MINUTES)
            .setInputData(data)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
    }
}
