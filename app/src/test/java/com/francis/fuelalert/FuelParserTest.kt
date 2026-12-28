package com.francis.fuelalert

import com.francis.fuelalert.data.AdjustmentDirection
import com.francis.fuelalert.data.FormatUtils
import com.francis.fuelalert.data.FuelApiClient
import com.francis.fuelalert.monitor.FuelMonitorWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class FuelParserTest {

    @Test
    fun parseQiyoujiageForecastAndProvinces_handlesYearRollover() {
        val sampleHtml = """
            <div>下次油价1月8日24时调整， <span style="color:#F00;">目前预计预计上调90元/吨(0.07元/升-0.08元/升),大家相互转告油价或重新上涨。</span></div>
            <ul class="ylist">
                <li class="t"><a href="/beijing.shtml">北京</a></li><li>7.80</li><li>8.30</li><li>9.80</li><li>7.50</li>
                <li class="t"><a href="/henan.shtml">河南</a></li><li>7.80</li><li>8.33</li><li>9.58</li><li>7.44</li>
            </ul>
        """.trimIndent()

        val now = LocalDateTime.of(2026, 12, 27, 1, 0)
        val lastAdj = LocalDate.of(2026, 12, 25)
        val (rows, forecast) = FuelApiClient.parseQiyoujiageHtml(sampleHtml, lastAdj, now)

        assertEquals(2, rows.size)
        assertEquals(9.58, rows["河南"]?.p98 ?: 0.0, 0.001)
        assertNotNull(forecast)
        assertEquals(AdjustmentDirection.UP, forecast!!.direction)
        assertEquals(90, forecast.tonDelta)
        assertEquals(0.07, forecast.literMin ?: 0.0, 0.001)
        assertEquals(0.08, forecast.literMax ?: 0.0, 0.001)
        assertEquals("1月8日 24:00", forecast.nextWindowLabel)
        assertEquals(1, forecast.cycleDayIndex)
        assertEquals(3.75, forecast.tankImpactYuan(50) ?: 0.0, 0.01)
    }

    @Test
    fun parseQiyoujiageForecast_handlesDownAndHold() {
        val downHtml = "下次油价2月5日24时调整，预计下调180元/吨(0.14元/升-0.16元/升)"
        val (_, downForecast) = FuelApiClient.parseQiyoujiageHtml(
            downHtml,
            LocalDate.of(2027, 1, 22),
            LocalDateTime.of(2027, 1, 28, 10, 0)
        )
        assertEquals(AdjustmentDirection.DOWN, downForecast!!.direction)
        assertEquals(180, downForecast.tonDelta)
        assertEquals(7.5, downForecast.tankImpactYuan(50) ?: 0.0, 0.01)
        assertEquals("建议等调价后再加", downForecast.actionHeadline())

        val holdHtml = "下次油价3月4日24时调整，目前预计搁浅，暂不作调整"
        val (_, holdForecast) = FuelApiClient.parseQiyoujiageHtml(
            holdHtml,
            LocalDate.of(2027, 2, 18),
            LocalDateTime.of(2027, 2, 24, 10, 0)
        )
        assertEquals(AdjustmentDirection.HOLD, holdForecast!!.direction)
        assertEquals(0.0, holdForecast.tankImpactYuan(50) ?: -1.0, 0.001)
    }

    @Test
    fun buildFallbackForecast_advancesTenWorkingDays() {
        val fallback = FuelApiClient.buildFallbackForecast(
            lastAdjustDate = LocalDate.of(2026, 12, 25),
            now = LocalDateTime.of(2026, 12, 27, 12, 0)
        )
        assertTrue(fallback.isEstimatedWindow)
        assertEquals("1月8日 24:00", fallback.nextWindowLabel)
    }

    @Test
    fun computeWorkingDayIndex_countsWeekdaysAccurately() {
        val lastAdj = LocalDate.of(2026, 12, 25) // Friday
        assertEquals(1, FuelApiClient.computeWorkingDayIndex(lastAdj, LocalDate.of(2026, 12, 26)))
        assertEquals(1, FuelApiClient.computeWorkingDayIndex(lastAdj, LocalDate.of(2026, 12, 28)))
        assertEquals(5, FuelApiClient.computeWorkingDayIndex(lastAdj, LocalDate.of(2027, 1, 1)))
        assertEquals(10, FuelApiClient.computeWorkingDayIndex(lastAdj, LocalDate.of(2027, 1, 8)))
    }

    @Test
    fun parseEastmoneyLatest_roundsRawFloatsCleanly() {
        val json = """
            {
              "result": {
                "data": [
                  {"DIM_DATE":"2026-12-25 00:00:00","CITYNAME":"湖南","V92":7.745236309,"V95":8.233056604,"V0":7.523727351,"ZDE92":-0.21867967,"ZDE95":-0.23245283,"ZDE0":-0.22}
                ]
              }
            }
        """.trimIndent()
        val (date, list) = FuelApiClient.parseEastmoneyLatest(json)
        assertEquals(LocalDate.of(2026, 12, 25), date)
        assertEquals(1, list.size)
        assertEquals(7.75, list[0].p92, 0.0001)
        assertEquals(-0.22, list[0].d92, 0.0001)
        assertEquals("7.75", FormatUtils.price(list[0].p92))
        assertEquals("-0.22", FormatUtils.signedDelta(list[0].d92))
    }

    @Test
    fun formatLeadTime_handlesDaysAndHoursCleanly() {
        assertEquals("12 小时", FormatUtils.leadTime(12))
        assertEquals("1 天", FormatUtils.leadTime(24))
        assertEquals("3 天", FormatUtils.leadTime(72))
        assertEquals("1 天 12 小时", FormatUtils.leadTime(36))
        assertEquals("2 天 6 小时", FormatUtils.leadTime(54))
        assertEquals("1 小时", FormatUtils.leadTime(0))
        assertEquals("调价前 1天 · 6h 提醒", FormatUtils.leadTimeSummary(listOf(6, 24)))
        assertEquals("调价前 3 天通知", FormatUtils.leadTimeSummary(listOf(72)))
        assertEquals("未设窗口提醒", FormatUtils.leadTimeSummary(emptyList()))
    }

    @Test
    fun selectWindowKeysToNotify_firesEachNodeOnceWithoutRepeats() {
        val h = 3_600_000L
        val notified = mutableSetOf<String>()

        // At 23h left with [24, 6]: only 24h node triggers
        val first = FuelMonitorWorker.selectWindowKeysToNotify(
            windowLabel = "1月8日 24:00",
            direction = AdjustmentDirection.UP,
            millisUntilWindow = 23 * h,
            leadHoursList = listOf(24, 6),
            alreadyNotifiedKeys = notified
        )
        assertEquals(listOf("1月8日 24:00_UP_24"), first)
        notified.addAll(first)

        // At 18h left: already notified 24h, 6h not due yet -> silent
        val second = FuelMonitorWorker.selectWindowKeysToNotify(
            windowLabel = "1月8日 24:00",
            direction = AdjustmentDirection.UP,
            millisUntilWindow = 18 * h,
            leadHoursList = listOf(24, 6),
            alreadyNotifiedKeys = notified
        )
        assertTrue(second.isEmpty())

        // At 5h left: 6h node triggers independently (24h does NOT re-fire!)
        val third = FuelMonitorWorker.selectWindowKeysToNotify(
            windowLabel = "1月8日 24:00",
            direction = AdjustmentDirection.UP,
            millisUntilWindow = 5 * h,
            leadHoursList = listOf(24, 6),
            alreadyNotifiedKeys = notified
        )
        assertEquals(listOf("1月8日 24:00_UP_6"), third)
        notified.addAll(third)

        // At 2h left: both notified -> silent
        val fourth = FuelMonitorWorker.selectWindowKeysToNotify(
            windowLabel = "1月8日 24:00",
            direction = AdjustmentDirection.UP,
            millisUntilWindow = 2 * h,
            leadHoursList = listOf(24, 6),
            alreadyNotifiedKeys = notified
        )
        assertTrue(fourth.isEmpty())
    }

    @Test
    fun smartWakeupAndQuietHoursShift_behavesAccurately() {
        val zone = ZoneId.of("Asia/Shanghai")
        val windowMillis = LocalDateTime.of(2027, 1, 9, 0, 0).atZone(zone).toInstant().toEpochMilli()

        // 24h before Jan 9 00:00 -> Jan 8 00:00 -> shifts to Jan 8 08:00
        val raw24h = windowMillis - 24 * 3_600_000L
        val shifted24h = FuelMonitorWorker.adjustForQuietHours(raw24h, windowMillis, zone)
        assertEquals(
            LocalDateTime.of(2027, 1, 8, 8, 0).atZone(zone).toInstant().toEpochMilli(),
            shifted24h
        )

        // 1h before Jan 9 00:00 -> Jan 8 23:00 -> would pass deadline if shifted, so kept
        val raw1h = windowMillis - 1 * 3_600_000L
        assertEquals(raw1h, FuelMonitorWorker.adjustForQuietHours(raw1h, windowMillis, zone))

        // On Jan 8 10:00 with [24, 6]: next wakeup should be exact 6h node (Jan 8 18:00)
        val nowOnDay = LocalDateTime.of(2027, 1, 8, 10, 0).atZone(zone).toInstant().toEpochMilli()
        val wakeup = FuelMonitorWorker.computeNextWakeupMillis(
            nowMillis = nowOnDay,
            nextWindowMillis = windowMillis,
            leadHoursList = listOf(24, 6),
            quietHoursShift = true,
            zone = zone
        )
        assertEquals(
            LocalDateTime.of(2027, 1, 8, 18, 0).atZone(zone).toInstant().toEpochMilli(),
            wakeup
        )

        // Far away (Dec 28 17:30): next wakeup is next day 09:00 calibration (1x/day max)
        val farNow = LocalDateTime.of(2026, 12, 28, 17, 30).atZone(zone).toInstant().toEpochMilli()
        val farWakeup = FuelMonitorWorker.computeNextWakeupMillis(
            nowMillis = farNow,
            nextWindowMillis = windowMillis,
            leadHoursList = listOf(24, 6),
            quietHoursShift = true,
            zone = zone
        )
        assertEquals(
            LocalDateTime.of(2026, 12, 29, 9, 0).atZone(zone).toInstant().toEpochMilli(),
            farWakeup
        )
    }
}
