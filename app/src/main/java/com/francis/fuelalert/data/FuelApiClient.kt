package com.francis.fuelalert.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class FuelApiClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    companion object {
        private const val EASTMONEY_BASE =
            "https://datacenter-web.eastmoney.com/api/data/v1/get?reportName=RPTA_WEB_YJ_JH&columns=ALL"
        private const val QIYOUJIAGE_URL = "http://www.qiyoujiage.com/"
        private val CHINA_ZONE: ZoneId = ZoneId.of("Asia/Shanghai")

        private val NEXT_WINDOW_REGEX = Regex("""下次油价\s*(\d{1,2})月(\d{1,2})日\s*(\d{1,2})时调整""")
        private val DIRECTION_REGEX = Regex("""预计[^<]{0,24}?(上调|上涨|下调|下跌|搁浅)""")
        private val TON_DELTA_REGEX = Regex("""(\d+)\s*元/吨""")
        private val LITER_RANGE_REGEX = Regex("""(\d+\.\d+)\s*元/升\s*[-~至到]\s*(\d+\.\d+)\s*元/升""")
        private val LITER_SINGLE_REGEX = Regex("""(\d+\.\d+)\s*元/升""")
        private val QIYOU_ROW_REGEX = Regex(
            """<li class="t"><a[^>]*>([^<]+)</a></li><li>([^<]+)</li><li>([^<]+)</li><li>([^<]+)</li><li>([^<]+)</li>"""
        )

        fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0

        fun parseQiyoujiageHtml(
            html: String,
            latestAdjustmentDate: LocalDate?,
            now: LocalDateTime = LocalDateTime.now(CHINA_ZONE)
        ): Pair<Map<String, QiyouRow>, WindowForecast?> {
            val rows = mutableMapOf<String, QiyouRow>()
            QIYOU_ROW_REGEX.findAll(html).forEach { match ->
                val prov = match.groupValues[1].trim()
                val p92 = match.groupValues[2].trim().toDoubleOrNull()
                val p95 = match.groupValues[3].trim().toDoubleOrNull()
                val p98 = match.groupValues[4].trim().toDoubleOrNull()
                val p0 = match.groupValues[5].trim().toDoubleOrNull()
                if (prov.isNotEmpty() && p92 != null && p95 != null && p0 != null) {
                    rows[prov] = QiyouRow(
                        province = prov,
                        p92 = round2(p92),
                        p95 = round2(p95),
                        p98 = p98?.let { round2(it) },
                        p0 = round2(p0)
                    )
                }
            }

            val windowMatch = NEXT_WINDOW_REGEX.find(html)
            val forecast = if (windowMatch != null) {
                val month = windowMatch.groupValues[1].toInt()
                val day = windowMatch.groupValues[2].toInt()
                val hour = windowMatch.groupValues[3].toInt()
                val targetYear = resolveNextWindowYear(now.toLocalDate(), month, day)
                val targetDateTime = if (hour == 24) {
                    LocalDate.of(targetYear, month, day).atTime(23, 59, 59)
                } else {
                    LocalDate.of(targetYear, month, day).atTime(hour.coerceIn(0, 23), 0, 0)
                }
                val epochMillis = targetDateTime.atZone(CHINA_ZONE).toInstant().toEpochMilli()

                val snippetStart = (windowMatch.range.first - 20).coerceAtLeast(0)
                val snippetEnd = (windowMatch.range.last + 220).coerceAtMost(html.length)
                val snippetRaw = html.substring(snippetStart, snippetEnd)
                val snippetText = snippetRaw
                    .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("<[^>]+>"), "")
                    .replace(Regex("\\s+"), " ")
                    .trim()

                val direction = when (DIRECTION_REGEX.find(snippetText)?.groupValues?.get(1)) {
                    "上调", "上涨" -> AdjustmentDirection.UP
                    "下调", "下跌" -> AdjustmentDirection.DOWN
                    "搁浅" -> AdjustmentDirection.HOLD
                    else -> AdjustmentDirection.UNKNOWN
                }
                val tonDelta = TON_DELTA_REGEX.find(snippetText)?.groupValues?.get(1)?.toIntOrNull()
                val rangeMatch = LITER_RANGE_REGEX.find(snippetText)
                val singleMatch = LITER_SINGLE_REGEX.find(snippetText)
                val literMin = rangeMatch?.groupValues?.get(1)?.toDoubleOrNull()
                    ?: singleMatch?.groupValues?.get(1)?.toDoubleOrNull()
                val literMax = rangeMatch?.groupValues?.get(2)?.toDoubleOrNull()

                val cycleDay = computeWorkingDayIndex(latestAdjustmentDate, now.toLocalDate())

                WindowForecast(
                    nextWindowEpochMillis = epochMillis,
                    nextWindowLabel = "${month}月${day}日 ${hour}:00",
                    direction = direction,
                    tonDelta = tonDelta,
                    literMin = literMin,
                    literMax = literMax,
                    rawSummary = snippetText.take(100),
                    cycleDayIndex = cycleDay,
                    cycleTotalDays = 10,
                    isEstimatedWindow = false
                )
            } else null

            return rows to forecast
        }

        fun resolveNextWindowYear(today: LocalDate, month: Int, day: Int): Int {
            val candidateThisYear = runCatching { LocalDate.of(today.year, month, day) }.getOrNull()
            return if (candidateThisYear != null && !candidateThisYear.isBefore(today.minusDays(2))) {
                today.year
            } else {
                today.year + 1
            }
        }

        fun computeWorkingDayIndex(lastAdjustDate: LocalDate?, today: LocalDate): Int {
            if (lastAdjustDate == null) return 1
            if (!today.isAfter(lastAdjustDate)) return 1
            var count = 0
            var cursor = lastAdjustDate.plusDays(1)
            while (!cursor.isAfter(today) && count < 10) {
                if (cursor.dayOfWeek != DayOfWeek.SATURDAY && cursor.dayOfWeek != DayOfWeek.SUNDAY) {
                    count++
                }
                cursor = cursor.plusDays(1)
            }
            return count.coerceIn(1, 10)
        }

        fun buildFallbackForecast(
            lastAdjustDate: LocalDate?,
            now: LocalDateTime = LocalDateTime.now(CHINA_ZONE)
        ): WindowForecast {
            val base = lastAdjustDate ?: now.toLocalDate()
            var workingDays = 0
            var cursor = base
            while (workingDays < 10) {
                cursor = cursor.plusDays(1)
                if (cursor.dayOfWeek != DayOfWeek.SATURDAY && cursor.dayOfWeek != DayOfWeek.SUNDAY) {
                    workingDays++
                }
            }
            val targetDateTime = cursor.atTime(23, 59, 59)
            val epochMillis = targetDateTime.atZone(CHINA_ZONE).toInstant().toEpochMilli()
            return WindowForecast(
                nextWindowEpochMillis = epochMillis,
                nextWindowLabel = "${cursor.monthValue}月${cursor.dayOfMonth}日 24:00",
                direction = AdjustmentDirection.UNKNOWN,
                tonDelta = null,
                literMin = null,
                literMax = null,
                rawSummary = "按 10 个工作日周期推算下一调价窗口",
                cycleDayIndex = computeWorkingDayIndex(lastAdjustDate, now.toLocalDate()),
                cycleTotalDays = 10,
                isEstimatedWindow = true
            )
        }

        fun parseEastmoneyLatest(jsonStr: String): Pair<LocalDate?, List<ProvincePrices>> {
            val root = JSONObject(jsonStr)
            val result = root.optJSONObject("result") ?: return null to emptyList()
            val arr = result.optJSONArray("data") ?: return null to emptyList()
            if (arr.length() == 0) return null to emptyList()

            val latestDateStr = arr.getJSONObject(0).optString("DIM_DATE", "").take(10)
            val latestDate = runCatching { LocalDate.parse(latestDateStr) }.getOrNull()
            val map = linkedMapOf<String, ProvincePrices>()

            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val dateStr = obj.optString("DIM_DATE", "").take(10)
                val city = obj.optString("CITYNAME", "").trim()
                if (city.isEmpty() || map.containsKey(city)) continue
                if (latestDateStr.isNotEmpty() && dateStr != latestDateStr && map.size >= 31) continue

                val p92 = obj.optDouble("V92", Double.NaN)
                val p95 = obj.optDouble("V95", Double.NaN)
                val p0 = obj.optDouble("V0", Double.NaN)
                if (p92.isNaN() || p95.isNaN() || p0.isNaN()) continue

                map[city] = ProvincePrices(
                    province = city,
                    updatedDate = dateStr,
                    p92 = round2(p92),
                    p95 = round2(p95),
                    p98 = null,
                    p0 = round2(p0),
                    d92 = round2(obj.optDouble("ZDE92", 0.0).takeIf { !it.isNaN() } ?: 0.0),
                    d95 = round2(obj.optDouble("ZDE95", 0.0).takeIf { !it.isNaN() } ?: 0.0),
                    d0 = round2(obj.optDouble("ZDE0", 0.0).takeIf { !it.isNaN() } ?: 0.0)
                )
            }
            return latestDate to map.values.toList()
        }

        fun parseEastmoneyHistory(jsonStr: String): List<PriceHistoryPoint> {
            val root = JSONObject(jsonStr)
            val result = root.optJSONObject("result") ?: return emptyList()
            val arr = result.optJSONArray("data") ?: return emptyList()
            val list = mutableListOf<PriceHistoryPoint>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val dateStr = obj.optString("DIM_DATE", "").take(10)
                val p92 = obj.optDouble("V92", Double.NaN)
                val p95 = obj.optDouble("V95", Double.NaN)
                val p0 = obj.optDouble("V0", Double.NaN)
                if (dateStr.isEmpty() || p92.isNaN() || p95.isNaN() || p0.isNaN()) continue
                list.add(
                    PriceHistoryPoint(
                        date = dateStr,
                        p92 = round2(p92),
                        p95 = round2(p95),
                        p0 = round2(p0),
                        d92 = round2(obj.optDouble("ZDE92", 0.0).takeIf { !it.isNaN() } ?: 0.0),
                        d95 = round2(obj.optDouble("ZDE95", 0.0).takeIf { !it.isNaN() } ?: 0.0),
                        d0 = round2(obj.optDouble("ZDE0", 0.0).takeIf { !it.isNaN() } ?: 0.0)
                    )
                )
            }
            // Chronological order (oldest -> newest) for chart plotting
            return list.sortedBy { it.date }
        }
    }

    data class QiyouRow(
        val province: String,
        val p92: Double,
        val p95: Double,
        val p98: Double?,
        val p0: Double
    )

    suspend fun fetchLiveFuelData(
        selectedProvince: String,
        selectedGrade: FuelGrade
    ): Result<FuelSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            coroutineScope {
                val latestDeferred = async { runCatching { fetchEastmoneyLatestRaw() }.getOrNull() }
                val historyDeferred = async { runCatching { fetchEastmoneyHistoryRaw(selectedProvince) }.getOrNull() }
                val qiyouDeferred = async { runCatching { fetchQiyoujiageRaw() }.getOrNull() }

                val latestParsed = latestDeferred.await()?.let { parseEastmoneyLatest(it) }
                val historyParsed = historyDeferred.await()?.let { parseEastmoneyHistory(it) } ?: emptyList()
                val latestDate = latestParsed?.first
                val qiyouParsed = qiyouDeferred.await()?.let { parseQiyoujiageHtml(it, latestDate) }

                val qiyouMap = qiyouParsed?.first.orEmpty()
                val baseProvinces = latestParsed?.second.orEmpty()

                val mergedProvinces: List<ProvincePrices> = if (baseProvinces.isNotEmpty()) {
                    baseProvinces.map { em ->
                        val qy = qiyouMap[em.province]
                        em.copy(p98 = qy?.p98)
                    }
                } else if (qiyouMap.isNotEmpty()) {
                    val todayStr = LocalDate.now(CHINA_ZONE).toString()
                    qiyouMap.values.map { qy ->
                        ProvincePrices(
                            province = qy.province,
                            updatedDate = todayStr,
                            p92 = qy.p92,
                            p95 = qy.p95,
                            p98 = qy.p98,
                            p0 = qy.p0,
                            d92 = 0.0,
                            d95 = 0.0,
                            d0 = 0.0
                        )
                    }
                } else {
                    throw IllegalStateException("无法连接油价数据源，请检查网络连接")
                }

                // Order provinces cleanly according to directory order
                val orderIndex = ProvinceDirectory.allProvinces.withIndex().associate { it.value to it.index }
                val sortedProvinces = mergedProvinces.sortedBy { orderIndex[it.province] ?: 99 }

                val forecast = qiyouParsed?.second ?: buildFallbackForecast(latestDate)

                FuelSnapshot(
                    selectedProvince = selectedProvince,
                    selectedGrade = selectedGrade,
                    provinces = sortedProvinces,
                    history = historyParsed,
                    forecast = forecast,
                    lastSyncMillis = System.currentTimeMillis(),
                    isFromCache = false
                )
            }
        }
    }

    suspend fun fetchProvinceHistory(province: String): Result<List<PriceHistoryPoint>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = fetchEastmoneyHistoryRaw(province)
                parseEastmoneyHistory(raw)
            }
        }

    private fun fetchEastmoneyLatestRaw(): String {
        val url = "$EASTMONEY_BASE&pageSize=35&sortColumns=DIM_DATE&sortTypes=-1"
        return executeGet(url)
    }

    private fun fetchEastmoneyHistoryRaw(province: String): String {
        val filter = URLEncoder.encode("(CITYNAME=\"$province\")", "UTF-8")
        val url = "$EASTMONEY_BASE&pageSize=12&sortColumns=DIM_DATE&sortTypes=-1&filter=$filter"
        return executeGet(url)
    }

    private fun fetchQiyoujiageRaw(): String = executeGet(QIYOUJIAGE_URL)

    private fun executeGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/131.0")
            .header("Accept", "application/json, text/html;q=0.9,*/*;q=0.8")
            .build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}")
            }
            return resp.body?.string() ?: throw IllegalStateException("Empty response")
        }
    }
}
