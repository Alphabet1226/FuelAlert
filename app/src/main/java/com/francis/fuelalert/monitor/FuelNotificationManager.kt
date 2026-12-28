package com.francis.fuelalert.monitor

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.francis.fuelalert.MainActivity
import com.francis.fuelalert.R
import com.francis.fuelalert.data.AdjustmentDirection
import com.francis.fuelalert.data.AlertSettings
import com.francis.fuelalert.data.FormatUtils
import com.francis.fuelalert.data.FuelSnapshot
import kotlin.math.max

object FuelNotificationManager {

    const val CHANNEL_WINDOW = "fuelalert_window_alerts"
    const val CHANNEL_TARGET = "fuelalert_target_alerts"

    private const val NOTIF_ID_WINDOW = 1001
    private const val NOTIF_ID_TARGET = 1002
    private const val NOTIF_ID_TEST = 1009

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val windowChannel = NotificationChannel(
            CHANNEL_WINDOW,
            "调价窗口提醒",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "国内油价调整前提前通知，助你把握加油时机"
        }
        val targetChannel = NotificationChannel(
            CHANNEL_TARGET,
            "目标低价提醒",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "当你关注的油品低于设定价格时立即推送"
        }
        manager.createNotificationChannel(windowChannel)
        manager.createNotificationChannel(targetChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun sendWindowAlert(
        context: Context,
        snapshot: FuelSnapshot,
        settings: AlertSettings,
        isTest: Boolean = false
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val provincePrices = snapshot.currentProvincePrices ?: return false
        val grade = snapshot.selectedGrade
        val currentPrice = provincePrices.priceOf(grade)
        val forecast = snapshot.forecast
        val hoursLeft = max(1L, (forecast.nextWindowEpochMillis - System.currentTimeMillis()) / 3_600_000L)
        val tankImpact = forecast.tankImpactYuan(settings.tankCapacityLiters)

        val title = when (forecast.direction) {
            AdjustmentDirection.UP ->
                if (isTest) "油价提醒预览 · 油价预计上涨" else "油价即将上涨 · 建议提前加满"
            AdjustmentDirection.DOWN ->
                if (isTest) "油价提醒预览 · 油价预计下调" else "油价即将下调 · 建议稍后再加"
            AdjustmentDirection.HOLD ->
                if (isTest) "油价提醒预览 · 本轮预计搁浅" else "本轮油价预计搁浅"
            AdjustmentDirection.UNKNOWN ->
                if (isTest) "油价提醒预览 · 调价窗口临近" else "调价窗口临近"
        }

        val deltaText = when (forecast.direction) {
            AdjustmentDirection.UP -> forecast.literRangeFormatted("预计上调 +")?.let { "$it 元/升" } ?: "预计上调"
            AdjustmentDirection.DOWN -> forecast.literRangeFormatted("预计下调 -")?.let { "$it 元/升" } ?: "预计下调"
            AdjustmentDirection.HOLD -> "幅度不足 50 元/吨，本轮预计不作调整"
            AdjustmentDirection.UNKNOWN -> "请关注 ${forecast.nextWindowLabel} 调价窗口"
        }

        val savingsClause = if (tankImpact != null && tankImpact >= 0.5) {
            val verb = if (forecast.direction == AdjustmentDirection.UP) "提前加满可省约" else "调价后再加可省约"
            "，${settings.tankCapacityLiters}L ${verb} ${FormatUtils.yuanOneDecimal(tankImpact)}"
        } else ""

        val timeClause = if (hoursLeft <= 72) {
            "距调价仅剩约 ${FormatUtils.leadTime(hoursLeft.toInt())}"
        } else {
            "窗口 ${forecast.nextWindowLabel}"
        }
        val body = "${provincePrices.province} ${grade.shortLabel} 现价 ¥${FormatUtils.price(currentPrice)}/L · $deltaText$savingsClause（$timeClause）"

        val accentColor = when (forecast.direction) {
            AdjustmentDirection.UP -> 0xFFD6453A.toInt()
            AdjustmentDirection.DOWN -> 0xFF1D8859.toInt()
            else -> 0xFF16171A.toInt()
        }

        postNotification(
            context = context,
            channelId = CHANNEL_WINDOW,
            notificationId = if (isTest) NOTIF_ID_TEST else NOTIF_ID_WINDOW,
            title = title,
            body = body,
            accentColor = accentColor
        )
        return true
    }

    fun sendTargetPriceAlert(
        context: Context,
        snapshot: FuelSnapshot,
        settings: AlertSettings
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val provincePrices = snapshot.currentProvincePrices ?: return false
        val grade = snapshot.selectedGrade
        val currentPrice = provincePrices.priceOf(grade)

        val title = "${provincePrices.province} ${grade.shortLabel} 已触达目标价"
        val body = "当前 ¥${FormatUtils.price(currentPrice)}/L，低于你设定的目标价 ¥${FormatUtils.price(settings.targetPrice)}/L，加满 ${settings.tankCapacityLiters}L 约 ${FormatUtils.tankTotal(currentPrice, settings.tankCapacityLiters)}。"

        postNotification(
            context = context,
            channelId = CHANNEL_TARGET,
            notificationId = NOTIF_ID_TARGET,
            title = title,
            body = body,
            accentColor = 0xFF1D8859.toInt()
        )
        return true
    }

    private fun postNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        accentColor: Int
    ) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_fuel)
            .setColor(accentColor)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
