package io.github.danielcristeaa.wristcharge.mobile

import android.content.Context
import android.net.Uri
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlinx.coroutines.CancellationException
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

    /**
     * Pulls the latest `/watch_health` DataItem from the Wearable Data Layer and persists it.
     */
    suspend fun syncWatchHealthFromDataLayer(context: Context) {
        val buffer = Wearable.getDataClient(context)
            .getDataItems(Uri.parse("wear://*${AlertProtocol.PATH_WATCH_HEALTH}"))
            .await()

        var latestUpdatedAt = Long.MIN_VALUE
        var latestLastCheckAt: Long? = null
        var latestUnrestricted = true
        var latestMonitoringEnabled = true
        var latestManufacturer: String? = null

        buffer.use { items ->
            for (item in items) {
                val dataMap = DataMapItem.fromDataItem(item).dataMap
                val updatedAt = dataMap.getLong(AlertProtocol.KEY_WATCH_HEALTH_UPDATED_AT, 0L)
                if (updatedAt >= latestUpdatedAt) {
                    latestUpdatedAt = updatedAt
                    latestLastCheckAt = dataMap.getLong(AlertProtocol.KEY_WATCH_LAST_CHECK_AT, updatedAt)
                    latestUnrestricted = dataMap.getBoolean(
                        AlertProtocol.KEY_WATCH_BATTERY_UNRESTRICTED,
                        true,
                    )
                    latestMonitoringEnabled = dataMap.getBoolean(
                        AlertProtocol.KEY_WATCH_MONITORING_ENABLED,
                        true,
                    )
                    latestManufacturer = dataMap.getString(AlertProtocol.KEY_WATCH_MANUFACTURER)
                }
            }
        }

        val lastCheckAt = latestLastCheckAt ?: return
        val existingLastCheck = MobilePreferences.getState(context).watchLastCheckTimestampMs ?: 0L
        MobilePreferences.recordWatchHealth(
            context = context,
            lastCheckTimestampMs = lastCheckAt,
            batteryUnrestricted = latestUnrestricted,
            monitoringEnabled = latestMonitoringEnabled,
            manufacturer = latestManufacturer,
        )
        if (lastCheckAt > existingLastCheck) {
            NotificationHelper.cancelWatchStaleNotification(context)
        }
    }

    /**
     * Pings connected watches with `/battery_ping` so Play Services wakes the watch listener.
     */
    suspend fun pingWatch(context: Context): List<Node> {
        val nodes = Wearable.getCapabilityClient(context)
            .getCapability(
                AlertProtocol.CAPABILITY_WEAR_APP,
                CapabilityClient.FILTER_REACHABLE,
            )
            .await()
            .nodes
            .sortedByDescending { it.isNearby }
        if (nodes.isEmpty()) return emptyList()

        val messageClient = Wearable.getMessageClient(context)
        for (node in nodes) {
            try {
                messageClient.sendMessage(node.id, AlertProtocol.PATH_BATTERY_PING, ByteArray(0)).await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Best-effort per node; WatchHealthPingWorker evaluates staleness if no health arrives.
            }
        }
        return nodes
    }
}
