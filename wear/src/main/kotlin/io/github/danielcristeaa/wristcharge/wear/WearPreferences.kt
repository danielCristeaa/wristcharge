package io.github.danielcristeaa.wristcharge.wear

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.wearDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "wristcharge_wear_prefs",
)

data class WearState(
    val monitoringEnabled: Boolean = true,
    val lastNotifiedThreshold: Int? = null,
    val lastCheckTimestampMs: Long? = null,
)

object WearPreferences {
    private val KEY_MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
    private val KEY_LAST_NOTIFIED_THRESHOLD = intPreferencesKey("last_notified_threshold")
    private val KEY_LAST_CHECK_TIMESTAMP_MS = longPreferencesKey("last_check_timestamp_ms")

    fun stateFlow(context: Context): Flow<WearState> =
        context.wearDataStore.data.map { prefs ->
            WearState(
                monitoringEnabled = prefs[KEY_MONITORING_ENABLED] ?: true,
                lastNotifiedThreshold = prefs[KEY_LAST_NOTIFIED_THRESHOLD],
                lastCheckTimestampMs = prefs[KEY_LAST_CHECK_TIMESTAMP_MS],
            )
        }

    suspend fun getState(context: Context): WearState = stateFlow(context).first()

    suspend fun setMonitoringEnabled(context: Context, enabled: Boolean) {
        context.wearDataStore.edit { prefs ->
            prefs[KEY_MONITORING_ENABLED] = enabled
        }
    }

    suspend fun updateCheckResult(
        context: Context,
        lastNotifiedThreshold: Int?,
        checkTimestampMs: Long,
        updateThreshold: Boolean = true,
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
        }
    }
}
