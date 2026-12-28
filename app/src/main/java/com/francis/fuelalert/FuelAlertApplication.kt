package com.francis.fuelalert

import android.app.Application
import com.francis.fuelalert.data.FuelStorage
import com.francis.fuelalert.monitor.FuelMonitorWorker
import com.francis.fuelalert.monitor.FuelNotificationManager

class FuelAlertApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FuelNotificationManager.ensureChannels(this)
        val settings = FuelStorage(this).loadSettings()
        FuelMonitorWorker.syncSchedule(this, settings.enabled)
    }
}
