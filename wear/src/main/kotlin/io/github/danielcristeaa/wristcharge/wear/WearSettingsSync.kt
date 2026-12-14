package io.github.danielcristeaa.wristcharge.wear

import android.content.Context
import android.net.Uri
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlinx.coroutines.tasks.await

object WearSettingsSync {

    /**
     * Pushes the 80% high-charge alert preference to the Wearable Data Layer `/settings` item.
     */
    suspend fun pushHighChargeAlertEnabled(
        context: Context,
        enabled: Boolean,
        updatedAtMs: Long = System.currentTimeMillis(),
    ) {
        val request = PutDataMapRequest.create(AlertProtocol.PATH_SETTINGS).apply {
            dataMap.putBoolean(AlertProtocol.KEY_HIGH_CHARGE_ALERT_ENABLED, enabled)
            dataMap.putLong(AlertProtocol.KEY_SETTINGS_UPDATED_AT, updatedAtMs)
        }.asPutDataRequest().setUrgent()

        Wearable.getDataClient(context).putDataItem(request).await()
    }

    /**
     * Pulls the latest `/thresholds` DataItem from the Wearable Data Layer as a catch-up sync.
     */
    suspend fun syncThresholdsFromDataLayer(context: Context) {
        val buffer = Wearable.getDataClient(context)
            .getDataItems(Uri.parse("wear://*${AlertProtocol.PATH_THRESHOLDS}"))
            .await()

        var latestTimestamp = Long.MIN_VALUE
        var latestThresholds: List<Int>? = null

        buffer.use { items ->
            for (item in items) {
                val dataMap = DataMapItem.fromDataItem(item).dataMap
                val raw = dataMap.getIntegerArrayList(AlertProtocol.KEY_LOW_BATTERY_THRESHOLDS)
                    ?: continue
                val updatedAt = dataMap.getLong(AlertProtocol.KEY_THRESHOLDS_UPDATED_AT, 0L)
                if (updatedAt >= latestTimestamp) {
                    latestTimestamp = updatedAt
                    latestThresholds = AlertProtocol.normalizeThresholds(raw)
                }
            }
        }

        latestThresholds?.let { thresholds ->
            WearPreferences.setLowBatteryThresholds(context, thresholds)
        }
    }
}
