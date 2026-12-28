package com.francis.fuelalert.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.francis.fuelalert.MainActivity
import com.francis.fuelalert.R
import com.francis.fuelalert.data.AdjustmentDirection
import com.francis.fuelalert.data.FormatUtils
import com.francis.fuelalert.data.FuelStorage

class FuelWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, FuelWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            for (id in ids) {
                updateSingleWidget(context, manager, id)
            }
        }

        private fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ) {
            val storage = FuelStorage(context)
            val snapshot = storage.loadSnapshot()
            val views = RemoteViews(context.packageName, R.layout.widget_fuel_price)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                widgetId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            if (snapshot != null && snapshot.currentProvincePrices != null) {
                val p = snapshot.currentProvincePrices!!
                val grade = snapshot.selectedGrade
                val price = p.priceOf(grade)
                val forecast = snapshot.forecast

                views.setTextViewText(R.id.widget_location_grade, "${p.province} · ${grade.shortLabel}")
                views.setTextViewText(R.id.widget_price, FormatUtils.price(price))
                views.setTextViewText(
                    R.id.widget_window,
                    forecast.nextWindowLabel.substringBefore(" ") + " 调价"
                )
                views.setTextViewText(R.id.widget_verdict, forecast.shortVerdict())

                when (forecast.direction) {
                    AdjustmentDirection.UP -> {
                        views.setInt(R.id.widget_verdict, "setBackgroundResource", R.drawable.widget_badge_up)
                        views.setTextColor(R.id.widget_verdict, androidx.core.content.ContextCompat.getColor(context, R.color.widget_rise))
                    }
                    AdjustmentDirection.DOWN -> {
                        views.setInt(R.id.widget_verdict, "setBackgroundResource", R.drawable.widget_badge_down)
                        views.setTextColor(R.id.widget_verdict, androidx.core.content.ContextCompat.getColor(context, R.color.widget_drop))
                    }
                    else -> {
                        views.setInt(R.id.widget_verdict, "setBackgroundResource", R.drawable.widget_badge_hold)
                        views.setTextColor(R.id.widget_verdict, androidx.core.content.ContextCompat.getColor(context, R.color.widget_ink_secondary))
                    }
                }
            }

            manager.updateAppWidget(widgetId, views)
        }
    }
}
