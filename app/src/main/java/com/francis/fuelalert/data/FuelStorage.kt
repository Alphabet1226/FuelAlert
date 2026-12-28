package com.francis.fuelalert.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class FuelStorage(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadProvince(): String = prefs.getString(KEY_PROVINCE, "北京") ?: "北京"

    fun saveProvince(province: String) {
        prefs.edit().putString(KEY_PROVINCE, province).apply()
    }

    fun loadGrade(): FuelGrade = FuelGrade.fromCode(prefs.getString(KEY_GRADE, FuelGrade.GAS_92.code))

    fun saveGrade(grade: FuelGrade) {
        prefs.edit().putString(KEY_GRADE, grade.code).apply()
    }

    fun loadSettings(): AlertSettings {
        val listRaw = prefs.getString(KEY_LEAD_HOURS_LIST, null)
        val leadHoursList = if (listRaw != null) {
            listRaw.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 1..240 }
                .distinct()
                .sortedDescending()
        } else if (prefs.contains(KEY_LEAD_HOURS)) {
            listOf(prefs.getInt(KEY_LEAD_HOURS, 24).coerceIn(1, 240))
        } else {
            listOf(24, 6)
        }
        return AlertSettings(
            enabled = prefs.getBoolean(KEY_ALERT_ENABLED, true),
            leadHoursList = leadHoursList,
            quietHoursShift = prefs.getBoolean(KEY_QUIET_HOURS_SHIFT, true),
            onlyNotifyOnRise = prefs.getBoolean(KEY_ONLY_RISE, false),
            targetPriceEnabled = prefs.getBoolean(KEY_TARGET_ENABLED, false),
            targetPrice = prefs.getFloat(KEY_TARGET_PRICE, 7.50f).toDouble(),
            tankCapacityLiters = prefs.getInt(KEY_TANK_LITERS, 50),
            themeMode = ThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.key))
        )
    }

    fun saveSettings(settings: AlertSettings) {
        val normalized = settings.leadHoursList
            .filter { it in 1..240 }
            .distinct()
            .sortedDescending()
        prefs.edit()
            .putBoolean(KEY_ALERT_ENABLED, settings.enabled)
            .putString(KEY_LEAD_HOURS_LIST, normalized.joinToString(","))
            .putBoolean(KEY_QUIET_HOURS_SHIFT, settings.quietHoursShift)
            .putBoolean(KEY_ONLY_RISE, settings.onlyNotifyOnRise)
            .putBoolean(KEY_TARGET_ENABLED, settings.targetPriceEnabled)
            .putFloat(KEY_TARGET_PRICE, settings.targetPrice.toFloat())
            .putInt(KEY_TANK_LITERS, settings.tankCapacityLiters)
            .putString(KEY_THEME_MODE, settings.themeMode.key)
            .apply()
    }

    fun saveSnapshot(snapshot: FuelSnapshot) {
        val root = JSONObject().apply {
            put("selectedProvince", snapshot.selectedProvince)
            put("selectedGrade", snapshot.selectedGrade.code)
            put("lastSyncMillis", snapshot.lastSyncMillis)
            put("provinces", JSONArray().apply {
                snapshot.provinces.forEach { p ->
                    put(JSONObject().apply {
                        put("province", p.province)
                        put("updatedDate", p.updatedDate)
                        put("p92", p.p92)
                        put("p95", p.p95)
                        if (p.p98 != null) put("p98", p.p98)
                        put("p0", p.p0)
                        put("d92", p.d92)
                        put("d95", p.d95)
                        put("d0", p.d0)
                    })
                }
            })
            put("history", JSONArray().apply {
                snapshot.history.forEach { h ->
                    put(JSONObject().apply {
                        put("date", h.date)
                        put("p92", h.p92)
                        put("p95", h.p95)
                        put("p0", h.p0)
                        put("d92", h.d92)
                        put("d95", h.d95)
                        put("d0", h.d0)
                    })
                }
            })
            put("forecast", JSONObject().apply {
                val f = snapshot.forecast
                put("nextWindowEpochMillis", f.nextWindowEpochMillis)
                put("nextWindowLabel", f.nextWindowLabel)
                put("direction", f.direction.name)
                if (f.tonDelta != null) put("tonDelta", f.tonDelta)
                if (f.literMin != null) put("literMin", f.literMin)
                if (f.literMax != null) put("literMax", f.literMax)
                put("rawSummary", f.rawSummary)
                put("cycleDayIndex", f.cycleDayIndex)
                put("cycleTotalDays", f.cycleTotalDays)
                put("isEstimatedWindow", f.isEstimatedWindow)
            })
        }
        prefs.edit().putString(KEY_SNAPSHOT_JSON, root.toString()).apply()
    }

    fun loadSnapshot(): FuelSnapshot? {
        val raw = prefs.getString(KEY_SNAPSHOT_JSON, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val provinces = mutableListOf<ProvincePrices>()
            val provArr = root.getJSONArray("provinces")
            for (i in 0 until provArr.length()) {
                val o = provArr.getJSONObject(i)
                provinces.add(
                    ProvincePrices(
                        province = o.getString("province"),
                        updatedDate = o.optString("updatedDate", ""),
                        p92 = o.getDouble("p92"),
                        p95 = o.getDouble("p95"),
                        p98 = if (o.has("p98") && !o.isNull("p98")) o.getDouble("p98") else null,
                        p0 = o.getDouble("p0"),
                        d92 = o.optDouble("d92", 0.0),
                        d95 = o.optDouble("d95", 0.0),
                        d0 = o.optDouble("d0", 0.0)
                    )
                )
            }
            val history = mutableListOf<PriceHistoryPoint>()
            val histArr = root.getJSONArray("history")
            for (i in 0 until histArr.length()) {
                val o = histArr.getJSONObject(i)
                history.add(
                    PriceHistoryPoint(
                        date = o.getString("date"),
                        p92 = o.getDouble("p92"),
                        p95 = o.getDouble("p95"),
                        p0 = o.getDouble("p0"),
                        d92 = o.optDouble("d92", 0.0),
                        d95 = o.optDouble("d95", 0.0),
                        d0 = o.optDouble("d0", 0.0)
                    )
                )
            }
            val f = root.getJSONObject("forecast")
            val forecast = WindowForecast(
                nextWindowEpochMillis = f.getLong("nextWindowEpochMillis"),
                nextWindowLabel = f.getString("nextWindowLabel"),
                direction = runCatching {
                    AdjustmentDirection.valueOf(f.getString("direction"))
                }.getOrDefault(AdjustmentDirection.UNKNOWN),
                tonDelta = if (f.has("tonDelta") && !f.isNull("tonDelta")) f.getInt("tonDelta") else null,
                literMin = if (f.has("literMin") && !f.isNull("literMin")) f.getDouble("literMin") else null,
                literMax = if (f.has("literMax") && !f.isNull("literMax")) f.getDouble("literMax") else null,
                rawSummary = f.optString("rawSummary", ""),
                cycleDayIndex = f.optInt("cycleDayIndex", 1),
                cycleTotalDays = f.optInt("cycleTotalDays", 10),
                isEstimatedWindow = f.optBoolean("isEstimatedWindow", false)
            )
            FuelSnapshot(
                selectedProvince = loadProvince(),
                selectedGrade = loadGrade(),
                provinces = provinces,
                history = history,
                forecast = forecast,
                lastSyncMillis = root.optLong("lastSyncMillis", 0L),
                isFromCache = true
            )
        }.getOrNull()
    }

    fun getNotifiedWindowKeys(): Set<String> {
        val stored = prefs.getStringSet(KEY_NOTIFIED_WINDOW_KEYS, null)?.toSet()
        if (stored != null) return stored
        val legacy = prefs.getString(KEY_LAST_WINDOW_NOTIFIED, null)
        return if (legacy != null) setOf(legacy) else emptySet()
    }

    fun addNotifiedWindowKeys(keys: Collection<String>) {
        if (keys.isEmpty()) return
        val updated = (getNotifiedWindowKeys() + keys).toList().takeLast(32).toSet()
        prefs.edit().putStringSet(KEY_NOTIFIED_WINDOW_KEYS, updated).apply()
    }

    fun getLastNotifiedTargetKey(): String? = prefs.getString(KEY_LAST_TARGET_NOTIFIED, null)

    fun setLastNotifiedTargetKey(key: String) {
        prefs.edit().putString(KEY_LAST_TARGET_NOTIFIED, key).apply()
    }

    companion object {
        private const val PREFS_NAME = "fuelalert_prefs"
        private const val KEY_PROVINCE = "selected_province"
        private const val KEY_GRADE = "selected_grade"
        private const val KEY_ALERT_ENABLED = "alert_enabled"
        private const val KEY_LEAD_HOURS = "alert_lead_hours"
        private const val KEY_LEAD_HOURS_LIST = "alert_lead_hours_list"
        private const val KEY_QUIET_HOURS_SHIFT = "alert_quiet_hours_shift"
        private const val KEY_ONLY_RISE = "alert_only_rise"
        private const val KEY_TARGET_ENABLED = "alert_target_enabled"
        private const val KEY_TARGET_PRICE = "alert_target_price"
        private const val KEY_TANK_LITERS = "tank_capacity_liters"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_SNAPSHOT_JSON = "cached_snapshot_json"
        private const val KEY_LAST_WINDOW_NOTIFIED = "last_window_notified_key"
        private const val KEY_NOTIFIED_WINDOW_KEYS = "notified_window_keys_set"
        private const val KEY_LAST_TARGET_NOTIFIED = "last_target_notified_key"
    }
}
