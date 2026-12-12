package io.github.danielcristeaa.wristcharge.mobile

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol

class SnoozeAlertReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_SNOOZE_ALERT) return

        val option = SnoozeOption.fromDelayMinutes(
            intent.getLongExtra(EXTRA_DELAY_MINUTES, -1L),
        ) ?: return

        val payload = SnoozePayload.fromValues(
            currentPercent = intent.getIntExtra(EXTRA_CURRENT_PERCENT, -1),
            triggeredThreshold = intent.getIntExtra(EXTRA_TRIGGERED_THRESHOLD, -1),
            watchName = intent.getStringExtra(EXTRA_WATCH_NAME),
        ) ?: return

        NotificationHelper.cancelBatteryAlert(context)
        SnoozeScheduler.schedule(context, option, payload)
    }

    companion object {
        const val ACTION_SNOOZE_ALERT = "io.github.danielcristeaa.wristcharge.action.SNOOZE_ALERT"
        const val EXTRA_DELAY_MINUTES = "extra_delay_minutes"
        const val EXTRA_CURRENT_PERCENT = "extra_current_percent"
        const val EXTRA_TRIGGERED_THRESHOLD = "extra_triggered_threshold"
        const val EXTRA_WATCH_NAME = "extra_watch_name"

        fun createIntent(
            context: Context,
            option: SnoozeOption,
            payload: AlertProtocol.BatteryAlertPayload,
            watchName: String?,
        ): Intent = Intent(context, SnoozeAlertReceiver::class.java).apply {
            action = ACTION_SNOOZE_ALERT
            putExtra(EXTRA_DELAY_MINUTES, option.delayMinutes)
            putExtra(EXTRA_CURRENT_PERCENT, payload.currentPercent)
            putExtra(EXTRA_TRIGGERED_THRESHOLD, payload.triggeredThreshold)
            putExtra(EXTRA_WATCH_NAME, watchName)
        }
    }
}
