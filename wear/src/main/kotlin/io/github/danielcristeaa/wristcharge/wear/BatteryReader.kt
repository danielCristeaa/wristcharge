package io.github.danielcristeaa.wristcharge.wear

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

data class BatterySnapshot(
    val percent: Int,
    val isCharging: Boolean,
)

object BatteryReader {

    fun read(context: Context): BatterySnapshot? {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

        val capacity = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0

        return parseSnapshot(
            capacityProperty = capacity,
            intentLevel = level,
            intentScale = scale,
            intentStatus = status,
            intentPlugged = plugged,
        )
    }

    internal fun parseSnapshot(
        capacityProperty: Int,
        intentLevel: Int,
        intentScale: Int,
        intentStatus: Int,
        intentPlugged: Int,
    ): BatterySnapshot? {
        val percent = when {
            capacityProperty in 0..100 -> capacityProperty
            intentLevel >= 0 && intentScale > 0 ->
                ((intentLevel * 100f) / intentScale).toInt().coerceIn(0, 100)
            else -> return null
        }

        val isCharging = intentPlugged != 0 ||
            intentStatus == BatteryManager.BATTERY_STATUS_CHARGING

        return BatterySnapshot(
            percent = percent,
            isCharging = isCharging,
        )
    }
}
