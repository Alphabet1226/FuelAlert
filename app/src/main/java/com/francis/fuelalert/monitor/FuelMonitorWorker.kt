package com.francis.fuelalert.monitor

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.francis.fuelalert.data.AdjustmentDirection
import com.francis.fuelalert.data.FuelRepository
import com.francis.fuelalert.data.FuelStorage
import java.util.concurrent.TimeUnit

class FuelMonitorWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = FuelRepository(applicationContext)
        val settings = repo.getSettings()
        if (!settings.enabled) return Result.success()

        val refreshResult = repo.refreshLive()
        val snapshot = refreshResult.getOrNull() ?: return Result.retry()
        val storage = repo.getStorage()
        val now = System.currentTimeMillis()

        // 1. Check Adjustment Window Alert
        val forecast = snapshot.forecast
        val millisUntilWindow = forecast.nextWindowEpochMillis - now
        val leadMillis = settings.leadHours * 3_600_000L
        val shouldNotifyDirection = when (forecast.direction) {
            AdjustmentDirection.UP -> true
            AdjustmentDirection.DOWN -> !settings.onlyNotifyOnRise
            AdjustmentDirection.HOLD, AdjustmentDirection.UNKNOWN -> false
        }

        if (millisUntilWindow in 1L..leadMillis && shouldNotifyDirection) {
            val windowKey = "${forecast.nextWindowLabel}_${forecast.direction.name}_${settings.leadHours}"
            if (storage.getLastNotifiedWindowKey() != windowKey) {
                if (FuelNotificationManager.sendWindowAlert(applicationContext, snapshot, settings)) {
                    storage.setLastNotifiedWindowKey(windowKey)
                }
            }
        }

        // 2. Check Target Low-Price Alert
        if (settings.targetPriceEnabled) {
            val currentPrice = snapshot.currentProvincePrices?.priceOf(snapshot.selectedGrade)
            if (currentPrice != null && currentPrice <= settings.targetPrice + 0.001) {
                val updatedDate = snapshot.currentProvincePrices?.updatedDate ?: ""
                val targetKey = "${snapshot.selectedProvince}_${snapshot.selectedGrade.code}_${updatedDate}_${settings.targetPrice}"
                if (storage.getLastNotifiedTargetKey() != targetKey) {
                    if (FuelNotificationManager.sendTargetPriceAlert(applicationContext, snapshot, settings)) {
                        storage.setLastNotifiedTargetKey(targetKey)
                    }
                }
            }
        }

        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "fuelalert_periodic_monitor"

        fun syncSchedule(
            context: Context,
            enabled: Boolean,
            leadHours: Int = FuelStorage(context).loadSettings().leadHours
        ) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val (intervalHours, flexMinutes) = when {
                leadHours <= 6 -> 1L to 15L
                leadHours <= 12 -> 2L to 20L
                leadHours <= 24 -> 4L to 30L
                else -> 6L to 45L
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<FuelMonitorWorker>(
                intervalHours, TimeUnit.HOURS,
                flexMinutes, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
