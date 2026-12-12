package io.github.danielcristeaa.wristcharge.mobile

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class BatteryAlertListenerService : WearableListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(messageEvent: MessageEvent) {
        val isTest = when (messageEvent.path) {
            AlertProtocol.PATH_BATTERY_ALERT -> false
            AlertProtocol.PATH_TEST_ALERT -> true
            else -> return
        }

        val payload = AlertProtocol.decodePayload(messageEvent.data, isTest = isTest) ?: return
        if (!isTest) {
            SnoozeScheduler.cancel(applicationContext)
        }
        NotificationHelper.showBatteryAlert(applicationContext, payload)

        val timestampMs = System.currentTimeMillis()
        serviceScope.launch {
            MobilePreferences.recordAlert(
                context = applicationContext,
                timestampMs = timestampMs,
                currentPercent = payload.currentPercent,
                triggeredThreshold = payload.triggeredThreshold,
                isTest = payload.isTest,
            )
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
