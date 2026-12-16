package io.github.danielcristeaa.wristcharge.mobile

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

internal const val WATCH_NAME_LOOKUP_TIMEOUT_MS = 2_000L

internal suspend fun resolveWatchNameWithTimeout(
    timeoutMs: Long = WATCH_NAME_LOOKUP_TIMEOUT_MS,
    lookup: suspend () -> String?,
): String? = try {
    withTimeoutOrNull(timeoutMs) {
        lookup()?.takeIf { it.isNotBlank() }
    }
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

class BatteryAlertListenerService : WearableListenerService() {

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        var latestEnabled: Boolean? = null
        var latestUpdatedAt = Long.MIN_VALUE

        var latestHealthUpdatedAt = Long.MIN_VALUE
        var latestHealthLastCheckAt: Long? = null
        var latestHealthUnrestricted = true
        var latestHealthMonitoringEnabled = true
        var latestHealthManufacturer: String? = null

        for (event in dataEvents) {
            if (event.type != DataEvent.TYPE_CHANGED) continue
            when (event.dataItem.uri.path) {
                AlertProtocol.PATH_SETTINGS -> {
                    val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                    if (dataMap.containsKey(AlertProtocol.KEY_HIGH_CHARGE_ALERT_ENABLED)) {
                        val updatedAt = dataMap.getLong(AlertProtocol.KEY_SETTINGS_UPDATED_AT, 0L)
                        if (updatedAt >= latestUpdatedAt) {
                            latestUpdatedAt = updatedAt
                            latestEnabled = dataMap.getBoolean(
                                AlertProtocol.KEY_HIGH_CHARGE_ALERT_ENABLED,
                                true,
                            )
                        }
                    }
                }
                AlertProtocol.PATH_WATCH_HEALTH -> {
                    val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                    val updatedAt = dataMap.getLong(AlertProtocol.KEY_WATCH_HEALTH_UPDATED_AT, 0L)
                    if (updatedAt >= latestHealthUpdatedAt) {
                        latestHealthUpdatedAt = updatedAt
                        latestHealthLastCheckAt = dataMap.getLong(
                            AlertProtocol.KEY_WATCH_LAST_CHECK_AT,
                            updatedAt,
                        )
                        latestHealthUnrestricted = dataMap.getBoolean(
                            AlertProtocol.KEY_WATCH_BATTERY_UNRESTRICTED,
                            true,
                        )
                        latestHealthMonitoringEnabled = dataMap.getBoolean(
                            AlertProtocol.KEY_WATCH_MONITORING_ENABLED,
                            true,
                        )
                        latestHealthManufacturer = dataMap.getString(
                            AlertProtocol.KEY_WATCH_MANUFACTURER,
                        )
                    }
                }
            }
        }

        if (latestEnabled == null && latestHealthLastCheckAt == null) return
        // WearableListenerService callbacks run on a Play Services background thread and must finish
        // before returning so the bound service isn't torn down mid-flight.
        runBlocking(Dispatchers.IO) {
            latestEnabled?.let { enabled ->
                MobilePreferences.applySyncedHighChargeAlertEnabled(
                    context = applicationContext,
                    enabled = enabled,
                    updatedAtMs = latestUpdatedAt,
                )
            }
            latestHealthLastCheckAt?.let { lastCheckAt ->
                MobilePreferences.recordWatchHealth(
                    context = applicationContext,
                    lastCheckTimestampMs = lastCheckAt,
                    batteryUnrestricted = latestHealthUnrestricted,
                    monitoringEnabled = latestHealthMonitoringEnabled,
                    manufacturer = latestHealthManufacturer,
                )
                NotificationHelper.cancelWatchStaleNotification(applicationContext)
            }
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        val timestampMs = System.currentTimeMillis()
        if (messageEvent.path == AlertProtocol.PATH_CHARGING_STARTED) {
            SnoozeScheduler.cancel(applicationContext)
            NotificationHelper.cancelBatteryAlert(applicationContext)
            NotificationHelper.cancelWatchStaleNotification(applicationContext)
            runBlocking(Dispatchers.IO) {
                MobilePreferences.recordWatchActivity(applicationContext, timestampMs)
            }
            return
        }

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
        NotificationHelper.cancelWatchStaleNotification(applicationContext)

        // Complete DataStore read/write and notification posting synchronously on the listener thread.
        runBlocking(Dispatchers.IO) {
            val watchName = resolveWatchName(messageEvent.sourceNodeId)
            val bypassDndEnabled = MobilePreferences.isCriticalDndBypassEnabled(applicationContext)
            NotificationHelper.showBatteryAlert(
                context = applicationContext,
                payload = payload,
                watchName = watchName,
                bypassDndEnabled = bypassDndEnabled,
            )
            MobilePreferences.recordWatchActivity(applicationContext, timestampMs)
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

    private suspend fun resolveWatchName(sourceNodeId: String): String? =
        resolveWatchNameWithTimeout {
            Wearable.getNodeClient(applicationContext)
                .connectedNodes
                .await()
                .firstOrNull { it.id == sourceNodeId }
                ?.displayName
        }
}
