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
            WearPreferences.setHighChargeAlertEnabled(applicationContext, enabled)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
