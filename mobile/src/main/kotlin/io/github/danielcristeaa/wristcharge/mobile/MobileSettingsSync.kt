package io.github.danielcristeaa.wristcharge.mobile

import android.content.Context
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlinx.coroutines.tasks.await

object MobileSettingsSync {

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
     * Pushes the customized low-battery thresholds to the Wearable Data Layer `/thresholds` item.
     */
    suspend fun pushLowBatteryThresholds(context: Context, thresholds: List<Int>) {
        val normalized = AlertProtocol.normalizeThresholds(thresholds)
        val request = PutDataMapRequest.create(AlertProtocol.PATH_THRESHOLDS).apply {
            dataMap.putIntegerArrayList(
                AlertProtocol.KEY_LOW_BATTERY_THRESHOLDS,
                ArrayList(normalized),
            )
            dataMap.putLong(AlertProtocol.KEY_THRESHOLDS_UPDATED_AT, System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()

        Wearable.getDataClient(context).putDataItem(request).await()
    }
}
