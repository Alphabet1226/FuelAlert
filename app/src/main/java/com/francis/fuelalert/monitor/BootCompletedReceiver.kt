package com.francis.fuelalert.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.francis.fuelalert.data.FuelStorage

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            val settings = FuelStorage(context).loadSettings()
            FuelMonitorWorker.syncSchedule(context, settings.enabled)
        }
    }
}
