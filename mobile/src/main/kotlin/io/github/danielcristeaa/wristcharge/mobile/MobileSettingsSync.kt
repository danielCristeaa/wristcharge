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
    suspend fun pushHighChargeAlertEnabled(context: Context, enabled: Boolean) {
        val request = PutDataMapRequest.create(AlertProtocol.PATH_SETTINGS).apply {
            dataMap.putBoolean(AlertProtocol.KEY_HIGH_CHARGE_ALERT_ENABLED, enabled)
            dataMap.putLong(AlertProtocol.KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()

        Wearable.getDataClient(context).putDataItem(request).await()
    }
}
