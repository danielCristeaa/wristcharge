package io.github.danielcristeaa.wristcharge.wear

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class WearSettingsListenerService : WearableListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        var latestHighChargeEnabled: Boolean? = null
        var latestThresholds: List<Int>? = null

        for (event in dataEvents) {
            if (event.type != DataEvent.TYPE_CHANGED) continue
            when (event.dataItem.uri.path) {
                AlertProtocol.PATH_SETTINGS -> {
                    val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                    if (dataMap.containsKey(AlertProtocol.KEY_HIGH_CHARGE_ALERT_ENABLED)) {
                        latestHighChargeEnabled = dataMap.getBoolean(
                            AlertProtocol.KEY_HIGH_CHARGE_ALERT_ENABLED,
                            true,
                        )
                    }
                }
                AlertProtocol.PATH_THRESHOLDS -> {
                    val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                    dataMap.getIntegerArrayList(AlertProtocol.KEY_LOW_BATTERY_THRESHOLDS)?.let { raw ->
                        latestThresholds = AlertProtocol.normalizeThresholds(raw)
                    }
                }
            }
        }

        if (latestHighChargeEnabled == null && latestThresholds == null) return
        serviceScope.launch {
            latestHighChargeEnabled?.let { enabled ->
                WearPreferences.setHighChargeAlertEnabled(applicationContext, enabled)
            }
            latestThresholds?.let { thresholds ->
                WearPreferences.setLowBatteryThresholds(applicationContext, thresholds)
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
