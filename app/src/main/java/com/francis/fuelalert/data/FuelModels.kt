package com.francis.fuelalert.data

import kotlin.math.abs
import kotlin.math.roundToInt

enum class FuelGrade(
    val code: String,
    val shortLabel: String,
    val fullLabel: String
) {
    GAS_92("92", "92#", "92号汽油"),
    GAS_95("95", "95#", "95号汽油"),
    GAS_98("98", "98#", "98号汽油"),
    DIESEL_0("0", "0#", "0号柴油");

    companion object {
        fun fromCode(code: String?): FuelGrade =
            entries.firstOrNull { it.code == code } ?: GAS_92
    }
}

enum class AdjustmentDirection {
    UP,
    DOWN,
    HOLD,
    UNKNOWN
}

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "跟随系统"),
    LIGHT("light", "浅色纸感"),
    DARK("dark", "深色仪表");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

data class ProvincePrices(
    val province: String,
    val updatedDate: String,
    val p92: Double,
    val p95: Double,
    val p98: Double?,
    val p0: Double,
    val d92: Double,
    val d95: Double,
    val d0: Double
) {
    fun priceOf(grade: FuelGrade): Double = when (grade) {
        FuelGrade.GAS_92 -> p92
        FuelGrade.GAS_95 -> p95
        FuelGrade.GAS_98 -> p98 ?: (p95 + 1.00)
        FuelGrade.DIESEL_0 -> p0
    }

    fun hasExact98(): Boolean = p98 != null && p98 > 0.0

    fun deltaOf(grade: FuelGrade): Double = when (grade) {
        FuelGrade.GAS_92 -> d92
        FuelGrade.GAS_95 -> d95
        FuelGrade.GAS_98 -> d95
        FuelGrade.DIESEL_0 -> d0
    }
}

data class PriceHistoryPoint(
    val date: String,
    val p92: Double,
    val p95: Double,
    val p0: Double,
    val d92: Double,
    val d95: Double,
    val d0: Double
) {
    fun priceOf(grade: FuelGrade, spread98Over95: Double = 1.0): Double = when (grade) {
        FuelGrade.GAS_92 -> p92
        FuelGrade.GAS_95 -> p95
        FuelGrade.GAS_98 -> p95 + spread98Over95
        FuelGrade.DIESEL_0 -> p0
    }

    fun deltaOf(grade: FuelGrade): Double = when (grade) {
        FuelGrade.GAS_92 -> d92
        FuelGrade.GAS_95 -> d95
        FuelGrade.GAS_98 -> d95
        FuelGrade.DIESEL_0 -> d0
    }
}

data class WindowForecast(
    val nextWindowEpochMillis: Long,
    val nextWindowLabel: String,
    val direction: AdjustmentDirection,
    val tonDelta: Int?,
    val literMin: Double?,
    val literMax: Double?,
    val rawSummary: String,
    val cycleDayIndex: Int,
    val cycleTotalDays: Int = 10,
    val isEstimatedWindow: Boolean = false
) {
    val averageLiterDelta: Double?
        get() = when {
            literMin != null && literMax != null -> (literMin + literMax) / 2.0
            literMin != null -> literMin
            tonDelta != null -> abs(tonDelta) * 0.00078
            else -> null
        }

    fun tankImpactYuan(tankLiters: Int): Double? {
        if (direction == AdjustmentDirection.HOLD) return 0.0
        if (direction == AdjustmentDirection.UNKNOWN) return null
        val avg = averageLiterDelta ?: return null
        return avg * tankLiters
    }

    fun actionHeadline(): String = when (direction) {
        AdjustmentDirection.UP -> "建议调价前加满"
        AdjustmentDirection.DOWN -> "建议等调价后再加"
        AdjustmentDirection.HOLD -> "本轮预计搁浅 · 按需加油"
        AdjustmentDirection.UNKNOWN -> "持续监测本轮原油走势"
    }

    fun shortVerdict(): String = when (direction) {
        AdjustmentDirection.UP -> {
            val delta = literRangeFormatted("+")
            if (delta != null) "预计上调 $delta · 提前加油" else "预计上调 · 建议提前加满"
        }
        AdjustmentDirection.DOWN -> {
            val delta = literRangeFormatted("-")
            if (delta != null) "预计下调 $delta · 稍后再加" else "预计下调 · 建议稍后再加"
        }
        AdjustmentDirection.HOLD -> "预计搁浅 · 价格平稳"
        AdjustmentDirection.UNKNOWN -> "调价周期监测中"
    }

    fun literRangeFormatted(sign: String = ""): String? {
        val min = literMin
        val max = literMax
        return when {
            min != null && max != null && abs(max - min) >= 0.005 ->
                "${sign}%.2f~%.2f".format(min, max)
            min != null ->
                "${sign}%.2f".format(min)
            else -> null
        }
    }
}

data class AlertSettings(
    val enabled: Boolean = true,
    val leadHoursList: List<Int> = listOf(24, 6),
    val quietHoursShift: Boolean = true,
    val onlyNotifyOnRise: Boolean = false,
    val targetPriceEnabled: Boolean = false,
    val targetPrice: Double = 7.50,
    val tankCapacityLiters: Int = 50,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
) {
    val minLeadHours: Int
        get() = leadHoursList.minOrNull() ?: 24
}

data class FuelSnapshot(
    val selectedProvince: String,
    val selectedGrade: FuelGrade,
    val provinces: List<ProvincePrices>,
    val history: List<PriceHistoryPoint>,
    val forecast: WindowForecast,
    val lastSyncMillis: Long,
    val isFromCache: Boolean = false
) {
    val currentProvincePrices: ProvincePrices?
        get() = provinces.firstOrNull { it.province == selectedProvince } ?: provinces.firstOrNull()
}

object FormatUtils {
    fun price(value: Double): String = "%.2f".format((value * 100.0).roundToInt() / 100.0)

    fun signedDelta(value: Double): String {
        val rounded = (value * 100.0).roundToInt() / 100.0
        return when {
            rounded > 0.001 -> "+%.2f".format(rounded)
            rounded < -0.001 -> "%.2f".format(rounded)
            else -> "0.00"
        }
    }

    fun tankTotal(pricePerLiter: Double, liters: Int): String {
        val total = (pricePerLiter * liters).roundToInt()
        return "¥$total"
    }

    fun yuanOneDecimal(value: Double): String = "¥%.1f".format(value)

    fun leadTime(hours: Int): String {
        val safe = hours.coerceAtLeast(1)
        val days = safe / 24
        val remHours = safe % 24
        return when {
            days > 0 && remHours == 0 -> "$days 天"
            days > 0 -> "$days 天 $remHours 小时"
            else -> "$safe 小时"
        }
    }

    fun leadTimeCompact(hours: Int): String {
        val safe = hours.coerceAtLeast(1)
        val days = safe / 24
        val remHours = safe % 24
        return when {
            days > 0 && remHours == 0 -> "${days}天"
            days > 0 -> "${days}天${remHours}h"
            else -> "${safe}h"
        }
    }

    fun leadTimeSummary(hoursList: List<Int>): String {
        val sorted = hoursList.filter { it > 0 }.distinct().sortedDescending()
        return when (sorted.size) {
            0 -> "未设窗口提醒"
            1 -> "调价前 ${leadTime(sorted.first())}通知"
            else -> "调价前 ${sorted.joinToString(" · ") { leadTimeCompact(it) }} 提醒"
        }
    }
}

object ProvinceDirectory {
    val popular: List<String> = listOf("北京", "上海", "广东", "浙江", "江苏", "河南", "四川", "湖北")

    val allProvinces: List<String> = listOf(
        "北京", "上海", "天津", "重庆",
        "广东", "浙江", "江苏", "山东", "河南", "河北", "四川", "湖北", "湖南",
        "福建", "安徽", "陕西", "辽宁", "江西", "广西", "云南", "山西", "贵州",
        "黑龙江", "吉林", "内蒙古", "新疆", "甘肃", "海南", "宁夏", "青海", "西藏"
    )

    val pinyinMap: Map<String, String> = mapOf(
        "北京" to "beijing bj",
        "上海" to "shanghai sh",
        "天津" to "tianjin tj",
        "重庆" to "chongqing cq",
        "广东" to "guangdong gd",
        "浙江" to "zhejiang zj",
        "江苏" to "jiangsu js",
        "山东" to "shandong sd",
        "河南" to "henan hn",
        "河北" to "hebei hb",
        "四川" to "sichuan sc",
        "湖北" to "hubei hb",
        "湖南" to "hunan hn",
        "福建" to "fujian fj",
        "安徽" to "anhui ah",
        "陕西" to "shanxi shaanxi sx",
        "辽宁" to "liaoning ln",
        "江西" to "jiangxi jx",
        "广西" to "guangxi gx",
        "云南" to "yunnan yn",
        "山西" to "shanxi sx",
        "贵州" to "guizhou gz",
        "黑龙江" to "heilongjiang hlj",
        "吉林" to "jilin jl",
        "内蒙古" to "neimenggu nmg",
        "新疆" to "xinjiang xj",
        "甘肃" to "gansu gs",
        "海南" to "hainan hn",
        "宁夏" to "ningxia nx",
        "青海" to "qinghai qh",
        "西藏" to "xizang xz"
    )
}
