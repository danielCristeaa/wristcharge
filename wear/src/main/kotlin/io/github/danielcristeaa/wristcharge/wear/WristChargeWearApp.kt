package io.github.danielcristeaa.wristcharge.wear

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WristChargeWearApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            if (WearPreferences.getState(this@WristChargeWearApp).monitoringEnabled) {
                BatteryCheckWorker.schedule(this@WristChargeWearApp)
            }
        }
    }
}
