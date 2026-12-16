package io.github.danielcristeaa.wristcharge.wear

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlinx.coroutines.tasks.await

object WatchHealthSync {

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    /**
     * Publishes the watch's current monitoring & battery-optimization health snapshot to `/watch_health`.
     */
    suspend fun pushWatchHealth(
        context: Context,
        state: WearState? = null,
        battery: BatterySnapshot? = null,
    ) {
        val effectiveState = state ?: WearPreferences.getState(context)
        val effectiveBattery = battery ?: BatteryReader.read(context)
        val nowMs = System.currentTimeMillis()
        val request = PutDataMapRequest.create(AlertProtocol.PATH_WATCH_HEALTH).apply {
            dataMap.putLong(
                AlertProtocol.KEY_WATCH_LAST_CHECK_AT,
                effectiveState.lastCheckTimestampMs ?: nowMs,
            )
            dataMap.putBoolean(
                AlertProtocol.KEY_WATCH_BATTERY_UNRESTRICTED,
                isIgnoringBatteryOptimizations(context),
            )
            dataMap.putBoolean(
                AlertProtocol.KEY_WATCH_MONITORING_ENABLED,
                effectiveState.monitoringEnabled,
            )
            dataMap.putInt(
                AlertProtocol.KEY_WATCH_BATTERY_PERCENT,
                effectiveBattery?.percent ?: -1,
            )
            dataMap.putBoolean(
                AlertProtocol.KEY_WATCH_IS_CHARGING,
                effectiveBattery?.isCharging ?: false,
            )
            dataMap.putString(
                AlertProtocol.KEY_WATCH_MANUFACTURER,
                Build.MANUFACTURER.orEmpty(),
            )
            dataMap.putLong(
                AlertProtocol.KEY_WATCH_HEALTH_UPDATED_AT,
                nowMs,
            )
        }.asPutDataRequest().setUrgent()

        Wearable.getDataClient(context).putDataItem(request).await()
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // Settings activity unavailable on this build.
        }
    }
}
