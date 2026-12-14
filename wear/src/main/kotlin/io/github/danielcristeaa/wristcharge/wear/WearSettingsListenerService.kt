package io.github.danielcristeaa.wristcharge.wear

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

class WearSettingsListenerService : WearableListenerService() {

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
        // WearableListenerService callbacks run on a Play Services background thread and must finish
        // before returning so the bound service isn't torn down mid-flight.
        runBlocking(Dispatchers.IO) {
            latestHighChargeEnabled?.let { enabled ->
                WearPreferences.setHighChargeAlertEnabled(applicationContext, enabled)
            }
            latestThresholds?.let { thresholds ->
                WearPreferences.setLowBatteryThresholds(applicationContext, thresholds)
            }
        }
    }
}
