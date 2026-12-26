package com.youxi.fuel

import android.app.Application
import com.youxi.fuel.data.FuelStorage
import com.youxi.fuel.monitor.FuelMonitorWorker
import com.youxi.fuel.monitor.FuelNotificationManager

class YouxiApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FuelNotificationManager.ensureChannels(this)
        val settings = FuelStorage(this).loadSettings()
        FuelMonitorWorker.syncSchedule(this, settings.enabled)
    }
}
