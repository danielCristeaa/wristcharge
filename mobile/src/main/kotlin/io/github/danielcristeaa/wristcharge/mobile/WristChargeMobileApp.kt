package io.github.danielcristeaa.wristcharge.mobile

import android.app.Application

class WristChargeMobileApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannel(this)
        WatchHealthPingWorker.schedule(this)
    }
}
