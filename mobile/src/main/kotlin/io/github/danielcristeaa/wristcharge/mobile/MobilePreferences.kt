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
import kotlinx.coroutines.flow.Flow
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
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

object MobilePreferences {
    private val KEY_LAST_ALERT_TIMESTAMP_MS = longPreferencesKey("last_alert_timestamp_ms")
    private val KEY_LAST_ALERT_PERCENT = intPreferencesKey("last_alert_percent")
    private val KEY_LAST_ALERT_THRESHOLD = intPreferencesKey("last_alert_threshold")
    private val KEY_LAST_ALERT_IS_TEST = booleanPreferencesKey("last_alert_is_test")
    private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")

    fun stateFlow(context: Context): Flow<MobileState> =
        context.mobileDataStore.data.map { prefs ->
            val themeMode = prefs[KEY_THEME_MODE]
                ?.let { raw -> runCatching { ThemeMode.valueOf(raw) }.getOrNull() }
                ?: ThemeMode.SYSTEM

            MobileState(
                lastAlertTimestampMs = prefs[KEY_LAST_ALERT_TIMESTAMP_MS],
                lastAlertPercent = prefs[KEY_LAST_ALERT_PERCENT],
                lastAlertThreshold = prefs[KEY_LAST_ALERT_THRESHOLD],
                lastAlertIsTest = prefs[KEY_LAST_ALERT_IS_TEST] ?: false,
                themeMode = themeMode,
            )
        }

    suspend fun setThemeMode(context: Context, mode: ThemeMode) {
        context.mobileDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun recordAlert(
        context: Context,
        timestampMs: Long,
        currentPercent: Int,
        triggeredThreshold: Int,
        isTest: Boolean,
    ) {
        context.mobileDataStore.edit { prefs ->
            prefs[KEY_LAST_ALERT_TIMESTAMP_MS] = timestampMs
            prefs[KEY_LAST_ALERT_PERCENT] = currentPercent
            prefs[KEY_LAST_ALERT_THRESHOLD] = triggeredThreshold
            prefs[KEY_LAST_ALERT_IS_TEST] = isTest
        }
    }
}
