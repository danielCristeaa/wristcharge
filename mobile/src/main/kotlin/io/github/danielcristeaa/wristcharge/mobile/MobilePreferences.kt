package io.github.danielcristeaa.wristcharge.mobile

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

private val Context.mobileDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "wristcharge_mobile_prefs",
)

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

data class MobileState(
    val lastAlertTimestampMs: Long? = null,
    val lastAlertPercent: Int? = null,
    val lastAlertThreshold: Int? = null,
    val lastAlertIsTest: Boolean = false,
    val lastAlertType: AlertProtocol.AlertType = AlertProtocol.AlertType.LOW_BATTERY,
    val lowBatteryThresholds: List<Int> = AlertProtocol.DEFAULT_THRESHOLDS,
    val highChargeAlertEnabled: Boolean = true,
    val criticalDndBypassEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val watchBatteryUnrestricted: Boolean? = null,
    val watchLastCheckTimestampMs: Long? = null,
    val watchMonitoringEnabled: Boolean = true,
    val watchManufacturer: String? = null,
    val firstUnansweredPingAtMs: Long? = null,
    val lastStalenessNotifiedAtMs: Long? = null,
)

object MobilePreferences {
    private val KEY_LAST_ALERT_TIMESTAMP_MS = longPreferencesKey("last_alert_timestamp_ms")
    private val KEY_LAST_ALERT_PERCENT = intPreferencesKey("last_alert_percent")
    private val KEY_LAST_ALERT_THRESHOLD = intPreferencesKey("last_alert_threshold")
    private val KEY_LAST_ALERT_IS_TEST = booleanPreferencesKey("last_alert_is_test")
    private val KEY_LAST_ALERT_TYPE = stringPreferencesKey("last_alert_type")
    private val KEY_LOW_BATTERY_THRESHOLDS = stringPreferencesKey("low_battery_thresholds")
    private val KEY_HIGH_CHARGE_ALERT_ENABLED = booleanPreferencesKey("high_charge_alert_enabled")
    private val KEY_SETTINGS_UPDATED_AT_MS = longPreferencesKey("settings_updated_at_ms")
    private val KEY_CRITICAL_DND_BYPASS_ENABLED = booleanPreferencesKey("critical_dnd_bypass_enabled")
    private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
    private val KEY_WATCH_BATTERY_UNRESTRICTED = booleanPreferencesKey("watch_battery_unrestricted")
    private val KEY_WATCH_LAST_CHECK_TIMESTAMP_MS = longPreferencesKey("watch_last_check_timestamp_ms")
    private val KEY_WATCH_MONITORING_ENABLED = booleanPreferencesKey("watch_monitoring_enabled")
    private val KEY_WATCH_MANUFACTURER = stringPreferencesKey("watch_manufacturer")
    private val KEY_FIRST_UNANSWERED_PING_AT_MS = longPreferencesKey("first_unanswered_ping_at_ms")
    private val KEY_LAST_STALENESS_NOTIFIED_AT_MS = longPreferencesKey("last_staleness_notified_at_ms")

    fun stateFlow(context: Context): Flow<MobileState> =
        context.mobileDataStore.data.map { prefs ->
            val themeMode = prefs[KEY_THEME_MODE]
                ?.let { raw -> runCatching { ThemeMode.valueOf(raw) }.getOrNull() }
                ?: ThemeMode.SYSTEM
            val lastAlertIsTest = prefs[KEY_LAST_ALERT_IS_TEST] ?: false
            val lastAlertType = prefs[KEY_LAST_ALERT_TYPE]
                ?.let { raw -> runCatching { AlertProtocol.AlertType.valueOf(raw) }.getOrNull() }
                ?: if (lastAlertIsTest) {
                    AlertProtocol.AlertType.TEST
                } else {
                    AlertProtocol.AlertType.LOW_BATTERY
                }

            MobileState(
                lastAlertTimestampMs = prefs[KEY_LAST_ALERT_TIMESTAMP_MS],
                lastAlertPercent = prefs[KEY_LAST_ALERT_PERCENT],
                lastAlertThreshold = prefs[KEY_LAST_ALERT_THRESHOLD],
                lastAlertIsTest = lastAlertIsTest,
                lastAlertType = lastAlertType,
                lowBatteryThresholds = AlertProtocol.decodeThresholds(prefs[KEY_LOW_BATTERY_THRESHOLDS]),
                highChargeAlertEnabled = prefs[KEY_HIGH_CHARGE_ALERT_ENABLED] ?: true,
                criticalDndBypassEnabled = prefs[KEY_CRITICAL_DND_BYPASS_ENABLED] ?: false,
                themeMode = themeMode,
                watchBatteryUnrestricted = prefs[KEY_WATCH_BATTERY_UNRESTRICTED],
                watchLastCheckTimestampMs = prefs[KEY_WATCH_LAST_CHECK_TIMESTAMP_MS],
                watchMonitoringEnabled = prefs[KEY_WATCH_MONITORING_ENABLED] ?: true,
                watchManufacturer = prefs[KEY_WATCH_MANUFACTURER],
                firstUnansweredPingAtMs = prefs[KEY_FIRST_UNANSWERED_PING_AT_MS],
                lastStalenessNotifiedAtMs = prefs[KEY_LAST_STALENESS_NOTIFIED_AT_MS],
            )
        }

    suspend fun getState(context: Context): MobileState = stateFlow(context).first()

    suspend fun setThemeMode(context: Context, mode: ThemeMode) {
        context.mobileDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setLowBatteryThresholds(context: Context, thresholds: List<Int>) {
        context.mobileDataStore.edit { prefs ->
            prefs[KEY_LOW_BATTERY_THRESHOLDS] = AlertProtocol.encodeThresholds(thresholds)
        }
    }

    suspend fun setHighChargeAlertEnabled(
        context: Context,
        enabled: Boolean,
        updatedAtMs: Long = System.currentTimeMillis(),
    ) {
        context.mobileDataStore.edit { prefs ->
            prefs[KEY_HIGH_CHARGE_ALERT_ENABLED] = enabled
            prefs[KEY_SETTINGS_UPDATED_AT_MS] = updatedAtMs
        }
    }

    suspend fun applySyncedHighChargeAlertEnabled(
        context: Context,
        enabled: Boolean,
        updatedAtMs: Long,
    ): Boolean {
        var applied = false
        context.mobileDataStore.edit { prefs ->
            val currentUpdatedAt = prefs[KEY_SETTINGS_UPDATED_AT_MS] ?: 0L
            if (AlertProtocol.shouldApplySyncedSetting(updatedAtMs, currentUpdatedAt)) {
                prefs[KEY_HIGH_CHARGE_ALERT_ENABLED] = enabled
                prefs[KEY_SETTINGS_UPDATED_AT_MS] = updatedAtMs
                applied = true
            }
        }
        return applied
    }

    suspend fun setCriticalDndBypassEnabled(context: Context, enabled: Boolean) {
        context.mobileDataStore.edit { prefs ->
            prefs[KEY_CRITICAL_DND_BYPASS_ENABLED] = enabled
        }
    }

    suspend fun isCriticalDndBypassEnabled(context: Context): Boolean =
        context.mobileDataStore.data
            .map { prefs -> prefs[KEY_CRITICAL_DND_BYPASS_ENABLED] ?: false }
            .first()

    suspend fun recordAlert(
        context: Context,
        timestampMs: Long,
        currentPercent: Int,
        triggeredThreshold: Int,
        isTest: Boolean,
        alertType: AlertProtocol.AlertType = if (isTest) {
            AlertProtocol.AlertType.TEST
        } else {
            AlertProtocol.AlertType.LOW_BATTERY
        },
    ) {
        context.mobileDataStore.edit { prefs ->
            prefs[KEY_LAST_ALERT_TIMESTAMP_MS] = timestampMs
            prefs[KEY_LAST_ALERT_PERCENT] = currentPercent
            prefs[KEY_LAST_ALERT_THRESHOLD] = triggeredThreshold
            prefs[KEY_LAST_ALERT_IS_TEST] = isTest
            prefs[KEY_LAST_ALERT_TYPE] = alertType.name
        }
    }

    suspend fun recordWatchHealth(
        context: Context,
        lastCheckTimestampMs: Long,
        batteryUnrestricted: Boolean,
        monitoringEnabled: Boolean,
        manufacturer: String?,
    ) {
        context.mobileDataStore.edit { prefs ->
            prefs[KEY_WATCH_LAST_CHECK_TIMESTAMP_MS] = lastCheckTimestampMs
            prefs[KEY_WATCH_BATTERY_UNRESTRICTED] = batteryUnrestricted
            prefs[KEY_WATCH_MONITORING_ENABLED] = monitoringEnabled
            val trimmedManufacturer = manufacturer?.trim()?.takeIf { it.isNotEmpty() }
            if (trimmedManufacturer != null) {
                prefs[KEY_WATCH_MANUFACTURER] = trimmedManufacturer
            }
            prefs.remove(KEY_FIRST_UNANSWERED_PING_AT_MS)
        }
    }

    suspend fun recordWatchActivity(context: Context, timestampMs: Long) {
        context.mobileDataStore.edit { prefs ->
            val current = prefs[KEY_WATCH_LAST_CHECK_TIMESTAMP_MS] ?: 0L
            if (timestampMs > current) {
                prefs[KEY_WATCH_LAST_CHECK_TIMESTAMP_MS] = timestampMs
            }
            prefs.remove(KEY_FIRST_UNANSWERED_PING_AT_MS)
        }
    }

    suspend fun recordUnansweredPingIfAbsent(context: Context, timestampMs: Long) {
        context.mobileDataStore.edit { prefs ->
            if (prefs[KEY_FIRST_UNANSWERED_PING_AT_MS] == null) {
                prefs[KEY_FIRST_UNANSWERED_PING_AT_MS] = timestampMs
            }
        }
    }

    suspend fun recordStalenessNotified(context: Context, timestampMs: Long) {
        context.mobileDataStore.edit { prefs ->
            prefs[KEY_LAST_STALENESS_NOTIFIED_AT_MS] = timestampMs
        }
    }
}
