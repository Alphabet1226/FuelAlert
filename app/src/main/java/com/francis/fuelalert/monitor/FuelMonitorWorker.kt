package com.francis.fuelalert.monitor

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.francis.fuelalert.data.AdjustmentDirection
import com.francis.fuelalert.data.FuelRepository
import com.francis.fuelalert.data.FuelStorage
import java.time.Instant
import java.time.ZoneId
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

        // 3. Schedule the next single wake-up at the exact upcoming reminder node or daily calibration
        syncSchedule(
            context = applicationContext,
            enabled = true,
            nextWindowMillis = forecast.nextWindowEpochMillis,
            leadHoursList = settings.leadHoursList,
            quietHoursShift = settings.quietHoursShift
        )

        return Result.success()
    }

    companion object {
        private const val LEGACY_PERIODIC_WORK_NAME = "fuelalert_periodic_monitor"
        private const val WORK_NAME = "fuelalert_smart_node_monitor"
        private val CHINA_ZONE: ZoneId = ZoneId.of("Asia/Shanghai")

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

        /**
         * Shifts triggers falling inside 23:00–07:30 (China time) to 08:00 the morning of/after,
         * unless doing so would push the alert within 30 minutes of the adjustment window.
         */
        internal fun adjustForQuietHours(
            rawTriggerMillis: Long,
            windowMillis: Long,
            zone: ZoneId = CHINA_ZONE
        ): Long {
            val dt = Instant.ofEpochMilli(rawTriggerMillis).atZone(zone).toLocalDateTime()
            val inQuietHours = dt.hour >= 23 || dt.hour < 7 || (dt.hour == 7 && dt.minute < 30)
            if (!inQuietHours) return rawTriggerMillis

            val shiftedDate = if (dt.hour >= 23) dt.toLocalDate().plusDays(1) else dt.toLocalDate()
            val shiftedMillis = shiftedDate.atTime(8, 0).atZone(zone).toInstant().toEpochMilli()
            return if (shiftedMillis < windowMillis - 30 * 60_000L) shiftedMillis else rawTriggerMillis
        }

        /**
         * Computes the single optimal next wake-up timestamp:
         * earliest future reminder node (with optional quiet-hours shift), post-window sync (+30 min),
         * or daily daytime calibration (09:00, >= 12h away).
         */
        internal fun computeNextWakeupMillis(
            nowMillis: Long,
            nextWindowMillis: Long?,
            leadHoursList: List<Int>,
            quietHoursShift: Boolean,
            zone: ZoneId = CHINA_ZONE
        ): Long {
            val minFuture = nowMillis + 60_000L
            val candidates = mutableListOf<Long>()

            if (nextWindowMillis != null && nextWindowMillis > nowMillis) {
                for (hours in leadHoursList) {
                    if (hours <= 0) continue
                    val raw = nextWindowMillis - hours * 3_600_000L
                    val adjusted = if (quietHoursShift) {
                        adjustForQuietHours(raw, nextWindowMillis, zone)
                    } else {
                        raw
                    }
                    if (adjusted > minFuture) {
                        candidates.add(adjusted)
                    }
                }
                // Sync shortly after the window closes to pick up the new official prices & next date
                val postWindow = nextWindowMillis + 30 * 60_000L
                if (postWindow > minFuture) {
                    candidates.add(postWindow)
                }
            }

            // Daily daytime calibration at 09:00 (>= 12h from now) to catch holiday shifts & refresh widget
            val nowDt = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDateTime()
            var calDt = nowDt.toLocalDate().atTime(9, 0)
            if (calDt.atZone(zone).toInstant().toEpochMilli() < nowMillis + 12 * 3_600_000L) {
                calDt = calDt.plusDays(1)
            }
            candidates.add(calDt.atZone(zone).toInstant().toEpochMilli())

            return candidates.minOrNull() ?: (nowMillis + 24 * 3_600_000L)
        }

        fun syncSchedule(
            context: Context,
            enabled: Boolean,
            nextWindowMillis: Long? = FuelStorage(context).loadSnapshot()?.forecast?.nextWindowEpochMillis,
            leadHoursList: List<Int> = FuelStorage(context).loadSettings().leadHoursList,
            quietHoursShift: Boolean = FuelStorage(context).loadSettings().quietHoursShift
        ) {
            val wm = WorkManager.getInstance(context)
            // Always cancel the legacy periodic poller on upgrade
            wm.cancelUniqueWork(LEGACY_PERIODIC_WORK_NAME)

            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }

            val now = System.currentTimeMillis()
            val nextWakeup = computeNextWakeupMillis(
                nowMillis = now,
                nextWindowMillis = nextWindowMillis,
                leadHoursList = leadHoursList,
                quietHoursShift = quietHoursShift
            )
            val delayMillis = (nextWakeup - now).coerceAtLeast(60_000L)

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<FuelMonitorWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setConstraints(constraints)
                .build()

            wm.enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
