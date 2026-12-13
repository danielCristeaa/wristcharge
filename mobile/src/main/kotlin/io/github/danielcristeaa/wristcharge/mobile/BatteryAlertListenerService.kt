package io.github.danielcristeaa.wristcharge.mobile

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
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

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        var latestEnabled: Boolean? = null
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED &&
                event.dataItem.uri.path == AlertProtocol.PATH_SETTINGS
            ) {
                val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                if (dataMap.containsKey(AlertProtocol.KEY_HIGH_CHARGE_ALERT_ENABLED)) {
                    latestEnabled = dataMap.getBoolean(
                        AlertProtocol.KEY_HIGH_CHARGE_ALERT_ENABLED,
                        true,
                    )
                }
            }
        }

        val enabled = latestEnabled ?: return
        serviceScope.launch {
            MobilePreferences.setHighChargeAlertEnabled(applicationContext, enabled)
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        val alertType = when (messageEvent.path) {
            AlertProtocol.PATH_BATTERY_ALERT -> AlertProtocol.AlertType.LOW_BATTERY
            AlertProtocol.PATH_HIGH_CHARGE_ALERT -> AlertProtocol.AlertType.HIGH_CHARGE
            AlertProtocol.PATH_TEST_ALERT -> AlertProtocol.AlertType.TEST
            else -> return
        }

        val payload = AlertProtocol.decodePayload(messageEvent.data, type = alertType) ?: return
        if (alertType != AlertProtocol.AlertType.TEST) {
            SnoozeScheduler.cancel(applicationContext)
        }

        val timestampMs = System.currentTimeMillis()
        serviceScope.launch {
            val bypassDndEnabled = MobilePreferences.isCriticalDndBypassEnabled(applicationContext)
            NotificationHelper.showBatteryAlert(
                context = applicationContext,
                payload = payload,
                bypassDndEnabled = bypassDndEnabled,
            )
            MobilePreferences.recordAlert(
                context = applicationContext,
                timestampMs = timestampMs,
                currentPercent = payload.currentPercent,
                triggeredThreshold = payload.triggeredThreshold,
                isTest = payload.isTest,
                alertType = payload.type,
            )
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
