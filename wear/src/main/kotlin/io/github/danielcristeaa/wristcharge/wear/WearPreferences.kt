package io.github.danielcristeaa.wristcharge.wear

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.danielcristeaa.wristcharge.shared.AlertProtocol
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.wearDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "wristcharge_wear_prefs",
)

data class WearState(
    val monitoringEnabled: Boolean = true,
    val highChargeAlertEnabled: Boolean = true,
    val lowBatteryThresholds: List<Int> = AlertProtocol.DEFAULT_THRESHOLDS,
    val lastNotifiedThreshold: Int? = null,
    val lastNotifiedHighThreshold: Int? = null,
    val chargingNotified: Boolean = false,
    val lastCheckTimestampMs: Long? = null,
)

object WearPreferences {
    private val KEY_MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
    private val KEY_HIGH_CHARGE_ALERT_ENABLED = booleanPreferencesKey("high_charge_alert_enabled")
    private val KEY_SETTINGS_UPDATED_AT_MS = longPreferencesKey("settings_updated_at_ms")
    private val KEY_LOW_BATTERY_THRESHOLDS = stringPreferencesKey("low_battery_thresholds")
    private val KEY_LAST_NOTIFIED_THRESHOLD = intPreferencesKey("last_notified_threshold")
    private val KEY_LAST_NOTIFIED_HIGH_THRESHOLD = intPreferencesKey("last_notified_high_threshold")
    private val KEY_CHARGING_NOTIFIED = booleanPreferencesKey("charging_notified")
    private val KEY_LAST_CHECK_TIMESTAMP_MS = longPreferencesKey("last_check_timestamp_ms")

    fun stateFlow(context: Context): Flow<WearState> =
        context.wearDataStore.data.map { prefs ->
            WearState(
                monitoringEnabled = prefs[KEY_MONITORING_ENABLED] ?: true,
                highChargeAlertEnabled = prefs[KEY_HIGH_CHARGE_ALERT_ENABLED] ?: true,
                lowBatteryThresholds = AlertProtocol.decodeThresholds(prefs[KEY_LOW_BATTERY_THRESHOLDS]),
                lastNotifiedThreshold = prefs[KEY_LAST_NOTIFIED_THRESHOLD],
                lastNotifiedHighThreshold = prefs[KEY_LAST_NOTIFIED_HIGH_THRESHOLD],
                chargingNotified = prefs[KEY_CHARGING_NOTIFIED] ?: false,
                lastCheckTimestampMs = prefs[KEY_LAST_CHECK_TIMESTAMP_MS],
            )
        }

    suspend fun getState(context: Context): WearState = stateFlow(context).first()

    suspend fun setMonitoringEnabled(context: Context, enabled: Boolean) {
        context.wearDataStore.edit { prefs ->
            prefs[KEY_MONITORING_ENABLED] = enabled
        }
    }

    suspend fun setHighChargeAlertEnabled(
        context: Context,
        enabled: Boolean,
        updatedAtMs: Long = System.currentTimeMillis(),
    ) {
        context.wearDataStore.edit { prefs ->
            prefs[KEY_HIGH_CHARGE_ALERT_ENABLED] = enabled
            prefs[KEY_SETTINGS_UPDATED_AT_MS] = updatedAtMs
            if (!enabled) {
                prefs.remove(KEY_LAST_NOTIFIED_HIGH_THRESHOLD)
            }
        }
    }

    suspend fun applySyncedHighChargeAlertEnabled(
        context: Context,
        enabled: Boolean,
        updatedAtMs: Long,
    ): Boolean {
        var applied = false
        context.wearDataStore.edit { prefs ->
            val currentUpdatedAt = prefs[KEY_SETTINGS_UPDATED_AT_MS] ?: 0L
            if (AlertProtocol.shouldApplySyncedSetting(updatedAtMs, currentUpdatedAt)) {
                prefs[KEY_HIGH_CHARGE_ALERT_ENABLED] = enabled
                prefs[KEY_SETTINGS_UPDATED_AT_MS] = updatedAtMs
                if (!enabled) {
                    prefs.remove(KEY_LAST_NOTIFIED_HIGH_THRESHOLD)
                }
                applied = true
            }
        }
        return applied
    }

    suspend fun setLowBatteryThresholds(context: Context, thresholds: List<Int>) {
        context.wearDataStore.edit { prefs ->
            prefs[KEY_LOW_BATTERY_THRESHOLDS] = AlertProtocol.encodeThresholds(thresholds)
        }
    }

    suspend fun updateCheckResult(
        context: Context,
        lastNotifiedThreshold: Int?,
        checkTimestampMs: Long,
        updateThreshold: Boolean = true,
        lastNotifiedHighThreshold: Int? = null,
        updateHighThreshold: Boolean = false,
        chargingNotified: Boolean = false,
        updateChargingNotified: Boolean = false,
    ) {
        context.wearDataStore.edit { prefs ->
            prefs[KEY_LAST_CHECK_TIMESTAMP_MS] = checkTimestampMs
            if (updateThreshold) {
                if (lastNotifiedThreshold != null) {
                    prefs[KEY_LAST_NOTIFIED_THRESHOLD] = lastNotifiedThreshold
                } else {
                    prefs.remove(KEY_LAST_NOTIFIED_THRESHOLD)
                }
            }
            if (updateHighThreshold) {
                if (lastNotifiedHighThreshold != null) {
                    prefs[KEY_LAST_NOTIFIED_HIGH_THRESHOLD] = lastNotifiedHighThreshold
                } else {
                    prefs.remove(KEY_LAST_NOTIFIED_HIGH_THRESHOLD)
                }
            }
            if (updateChargingNotified) {
                prefs[KEY_CHARGING_NOTIFIED] = chargingNotified
            }
        }
    }
}
