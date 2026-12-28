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

        // 1. Check Adjustment Window Alert (supports multiple simultaneous lead-time nodes)
        val forecast = snapshot.forecast
        val millisUntilWindow = forecast.nextWindowEpochMillis - now
        val shouldNotifyDirection = when (forecast.direction) {
            AdjustmentDirection.UP -> true
            AdjustmentDirection.DOWN -> !settings.onlyNotifyOnRise
            AdjustmentDirection.HOLD, AdjustmentDirection.UNKNOWN -> false
        }

        if (shouldNotifyDirection) {
            val keysToMark = selectWindowKeysToNotify(
                windowLabel = forecast.nextWindowLabel,
                direction = forecast.direction,
                millisUntilWindow = millisUntilWindow,
                leadHoursList = settings.leadHoursList,
                alreadyNotifiedKeys = storage.getNotifiedWindowKeys()
            )
            if (keysToMark.isNotEmpty()) {
                if (FuelNotificationManager.sendWindowAlert(applicationContext, snapshot, settings)) {
                    storage.addNotifiedWindowKeys(keysToMark)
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

        internal fun selectWindowKeysToNotify(
            windowLabel: String,
            direction: AdjustmentDirection,
            millisUntilWindow: Long,
            leadHoursList: List<Int>,
            alreadyNotifiedKeys: Set<String>
        ): List<String> {
            if (millisUntilWindow <= 0L) return emptyList()
            val dueKeys = leadHoursList
                .filter { it > 0 && millisUntilWindow <= it * 3_600_000L }
                .distinct()
                .map { hours -> "${windowLabel}_${direction.name}_$hours" }
            return dueKeys.filterNot { it in alreadyNotifiedKeys }
        }

        fun syncSchedule(
            context: Context,
            enabled: Boolean,
            minLeadHours: Int = FuelStorage(context).loadSettings().minLeadHours
        ) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val (intervalHours, flexMinutes) = when {
                minLeadHours <= 6 -> 1L to 15L
                minLeadHours <= 12 -> 2L to 20L
                minLeadHours <= 24 -> 4L to 30L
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
