package io.github.danielcristeaa.wristcharge.wear

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Responds immediately to OS-exempt power and low-battery broadcasts without waiting on WorkManager.
 */
class BatteryEventReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BATTERY_LOW &&
            action != Intent.ACTION_POWER_CONNECTED &&
            action != Intent.ACTION_POWER_DISCONNECTED
        ) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                BatteryCheckWorker.runCheckNow(appContext)
                if (WearPreferences.getState(appContext).monitoringEnabled) {
                    BatteryCheckWorker.schedule(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
