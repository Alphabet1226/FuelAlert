package com.francis.fuelalert.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.francis.fuelalert.data.AdjustmentDirection
import com.francis.fuelalert.data.AlertSettings
import com.francis.fuelalert.data.FormatUtils
import com.francis.fuelalert.data.FuelGrade
import com.francis.fuelalert.data.PriceHistoryPoint
import com.francis.fuelalert.data.WindowForecast
import com.francis.fuelalert.ui.FuelUiState
import com.francis.fuelalert.ui.components.CycleTickGauge
import com.francis.fuelalert.ui.components.InteractivePriceTrendChart
import com.francis.fuelalert.ui.components.ProvincePickerSheet
import com.francis.fuelalert.ui.components.ReminderConfigSheet
import com.francis.fuelalert.ui.theme.YouxiTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FuelHomeScreen(
    state: FuelUiState,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onRefresh: () -> Unit,
    onSelectGrade: (FuelGrade) -> Unit,
    onSelectProvince: (String) -> Unit,
    onUpdateSettings: ((AlertSettings) -> AlertSettings) -> Unit,
    onSendTestAlert: () -> Unit,
    onConsumeToast: () -> Unit
) {
    val colors = YouxiTheme.colors
    var showProvinceSheet by remember { mutableStateOf(false) }
    var showReminderSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onConsumeToast()
        }
    }

    Scaffold(
        containerColor = colors.canvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding()
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                // 1. Symmetric Swiss Top Bar
                TopHeaderBar(
                    province = state.selectedProvince,
                    alertsEnabled = state.settings.enabled,
                    hasPermission = hasNotificationPermission,
                    onProvinceClick = { showProvinceSheet = true },
                    onReminderClick = { showReminderSheet = true }
                )

                Spacer(modifier = Modifier.height(22.dp))

                when {
                    state.isLoading && state.snapshot == null -> {
                        LoadingPlaceholder()
                    }
                    state.errorMessage != null && state.snapshot == null -> {
                        ErrorPlaceholder(
                            message = state.errorMessage,
                            onRetry = onRefresh
                        )
                    }
                    state.snapshot != null -> {
                        val snap = state.snapshot
                        val provincePrices = snap.currentProvincePrices
                        if (provincePrices != null) {
                            val currentPrice = provincePrices.priceOf(state.selectedGrade)

                            // 2. Editorial Hero Price Stage (selected grade only; switch in settings)
                            HeroPriceStage(
                                price = currentPrice,
                                lastDelta = provincePrices.deltaOf(state.selectedGrade),
                                grade = state.selectedGrade,
                                tankLiters = state.settings.tankCapacityLiters,
                                updatedDate = provincePrices.updatedDate,
                                onTankClick = { showReminderSheet = true }
                            )

                            Spacer(modifier = Modifier.height(24.dp))

                            // 3. The Crown Jewel: Next Adjustment Verdict & 10-Day Cycle Card
                            NextWindowVerdictCard(
                                forecast = snap.forecast,
                                currentPrice = currentPrice,
                                tankLiters = state.settings.tankCapacityLiters
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            // 4. Historical Trend Sparkline Card
                            val spread98 = (provincePrices.p98 ?: (provincePrices.p95 + 1.0)) - provincePrices.p95
                            HistoryTrendCard(
                                history = snap.history,
                                grade = state.selectedGrade,
                                currentPrice = currentPrice,
                                spread98Over95 = spread98,
                                isHistoryLoading = state.isHistoryLoading
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            // 5. Silent Guardian Reminder Bar
                            ReminderStatusCard(
                                settings = state.settings,
                                grade = state.selectedGrade,
                                hasPermission = hasNotificationPermission,
                                onClick = { showReminderSheet = true }
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            // Subtle Footer Timestamp
                            SyncFooter(
                                lastSyncMillis = snap.lastSyncMillis,
                                isFromCache = snap.isFromCache,
                                onRefresh = onRefresh
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                }
            }
        }
    }

    if (showProvinceSheet) {
        ProvincePickerSheet(
            provinces = state.snapshot?.provinces.orEmpty(),
            selectedProvince = state.selectedProvince,
            selectedGrade = state.selectedGrade,
            onSelect = onSelectProvince,
            onDismiss = { showProvinceSheet = false }
        )
    }

    if (showReminderSheet) {
        val currentPrice = state.snapshot?.currentProvincePrices?.priceOf(state.selectedGrade)
        ReminderConfigSheet(
            settings = state.settings,
            selectedGrade = state.selectedGrade,
            currentPrice = currentPrice,
            hasNotificationPermission = hasNotificationPermission,
            onRequestPermission = onRequestNotificationPermission,
            onSelectGrade = onSelectGrade,
            onUpdateSettings = onUpdateSettings,
            onSendTestAlert = onSendTestAlert,
            onDismiss = { showReminderSheet = false }
        )
    }
}

@Composable
private fun TopHeaderBar(
    province: String,
    alertsEnabled: Boolean,
    hasPermission: Boolean,
    onProvinceClick: () -> Unit,
    onReminderClick: () -> Unit
) {
    val colors = YouxiTheme.colors
    val dotColor = when {
        !alertsEnabled -> null
        hasPermission -> colors.drop
        else -> colors.hold
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
    ) {
        // Left: Province Selector Pill
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .height(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                .clickable(onClick = onProvinceClick)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.LocationOn,
                contentDescription = null,
                tint = colors.inkPrimary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = province,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "切换省份",
                tint = colors.inkSecondary,
                modifier = Modifier.size(16.dp)
            )
        }

        // Right: Alert Settings Button
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(36.dp)
                .clip(CircleShape)
                .background(colors.surface)
                .border(1.dp, colors.border, CircleShape)
                .clickable(onClick = onReminderClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (alertsEnabled) Icons.Rounded.NotificationsNone else Icons.Rounded.NotificationsOff,
                contentDescription = "油价提醒设置",
                tint = if (alertsEnabled) colors.inkPrimary else colors.inkTertiary,
                modifier = Modifier.size(18.dp)
            )
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 7.dp, end = 7.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }
    }
}

@Composable
private fun HeroPriceStage(
    price: Double,
    lastDelta: Double,
    grade: FuelGrade,
    tankLiters: Int,
    updatedDate: String,
    onTankClick: () -> Unit
) {
    val colors = YouxiTheme.colors
    val deltaBg = when {
        lastDelta > 0.001 -> colors.riseSoft
        lastDelta < -0.001 -> colors.dropSoft
        else -> colors.surfaceRecessed
    }
    val deltaInk = when {
        lastDelta > 0.001 -> colors.rise
        lastDelta < -0.001 -> colors.drop
        else -> colors.inkSecondary
    }
    val formattedDate = remember(updatedDate) {
        if (updatedDate.length >= 10) {
            val m = updatedDate.substring(5, 7).toIntOrNull()
            val d = updatedDate.substring(8, 10).toIntOrNull()
            if (m != null && d != null) "${m}月${d}日执行" else updatedDate
        } else updatedDate
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp)
    ) {
        // Micro header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = grade.fullLabel,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = colors.inkSecondary
            )
            if (formattedDate.isNotEmpty()) {
                Text(
                    text = formattedDate,
                    fontSize = 12.sp,
                    color = colors.inkTertiary,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Main Instrument Numeral (zero-padding tight Swiss baseline)
        AnimatedContent(
            targetState = FormatUtils.price(price),
            transitionSpec = {
                fadeIn(tween(180)) togetherWith fadeOut(tween(110))
            },
            label = "hero_price"
        ) { formatted ->
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "¥",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Normal,
                    color = colors.inkSecondary,
                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                    modifier = Modifier.padding(bottom = 10.dp, end = 4.dp)
                )
                Text(
                    text = formatted,
                    fontSize = 66.sp,
                    lineHeight = 66.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-2.8).sp,
                    color = colors.inkPrimary,
                    style = TextStyle(
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    )
                )
                Text(
                    text = "/升",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.inkTertiary,
                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                    modifier = Modifier.padding(bottom = 10.dp, start = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Balanced bottom metadata pair: Last Delta + Interactive Tank Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(deltaBg)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (lastDelta != 0.0) "较上轮 ${FormatUtils.signedDelta(lastDelta)} 元/升" else "现行执行价",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = deltaInk,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }

            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.surfaceRecessed)
                    .clickable(onClick = onTankClick)
                    .padding(start = 10.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${tankLiters}L 满箱 ${FormatUtils.tankTotal(price, tankLiters)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.inkSecondary,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "调整油箱容积",
                    tint = colors.inkTertiary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun NextWindowVerdictCard(
    forecast: WindowForecast,
    currentPrice: Double,
    tankLiters: Int
) {
    val colors = YouxiTheme.colors
    val semanticColor = when (forecast.direction) {
        AdjustmentDirection.UP -> colors.rise
        AdjustmentDirection.DOWN -> colors.drop
        AdjustmentDirection.HOLD -> colors.hold
        AdjustmentDirection.UNKNOWN -> colors.inkSecondary
    }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowMillis = System.currentTimeMillis()
        }
    }
    val remainingMillis = max(0L, forecast.nextWindowEpochMillis - nowMillis)
    val totalHours = remainingMillis / 3_600_000L
    val remDays = totalHours / 24L
    val remHours = totalHours % 24L
    val countdownValue = when {
        remainingMillis <= 0L -> "即将开启"
        remDays > 0 && remHours > 0 -> "${remDays} 天 ${remHours} 小时"
        remDays > 0 -> "${remDays} 天"
        else -> "${max(1L, remHours)} 小时"
    }
    val countdownSuffix = if (remainingMillis <= 0L) "" else "后调价"

    val tankImpact = forecast.tankImpactYuan(tankLiters)
    val projectedFullTank = remember(currentPrice, tankLiters, forecast) {
        val base = currentPrice * tankLiters
        val delta = tankImpact ?: 0.0
        when (forecast.direction) {
            AdjustmentDirection.UP -> (base + delta).roundToInt()
            AdjustmentDirection.DOWN -> (base - delta).roundToInt()
            else -> base.roundToInt()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(22.dp))
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        // Row 1: Actionable Verdict Headline
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(semanticColor)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = forecast.actionHeadline(),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.inkPrimary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Row 2: Prominent Countdown Numeral + Exact Date Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = countdownValue,
                    fontSize = 24.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = if (remainingMillis in 1L..24 * 3_600_000L) semanticColor else colors.inkPrimary,
                    maxLines = 1,
                    style = TextStyle(
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    )
                )
                if (countdownSuffix.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = countdownSuffix,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.inkSecondary,
                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .padding(bottom = 2.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.surfaceRecessed)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = forecast.nextWindowLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.inkPrimary,
                    style = TextStyle(
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(13.dp))

        // Row 3: 10-Working-Day Precision Chronometer Bar
        CycleTickGauge(
            currentDay = forecast.cycleDayIndex,
            totalDays = forecast.cycleTotalDays,
            direction = forecast.direction
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "本轮第 ${forecast.cycleDayIndex} / ${forecast.cycleTotalDays} 个工作日",
                fontSize = 12.sp,
                color = colors.inkSecondary,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Text(
                text = if (forecast.isEstimatedWindow) "按 10 工作日周期推算" else "发改委调价窗口",
                fontSize = 12.sp,
                color = colors.inkTertiary
            )
        }

        HorizontalDivider(
            color = colors.borderSubtle,
            thickness = 1.dp,
            modifier = Modifier.padding(vertical = 13.dp)
        )

        // Row 4: High-legibility quantitative readouts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1.1f)) {
                Text(
                    text = "下轮预计幅度",
                    fontSize = 12.sp,
                    color = colors.inkSecondary,
                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                )
                Spacer(modifier = Modifier.height(6.dp))
                val directionPrefix = when (forecast.direction) {
                    AdjustmentDirection.UP -> "上调 "
                    AdjustmentDirection.DOWN -> "下调 "
                    AdjustmentDirection.HOLD -> "预计搁浅"
                    AdjustmentDirection.UNKNOWN -> "测算中"
                }
                val literValue = when (forecast.direction) {
                    AdjustmentDirection.UP -> forecast.literRangeFormatted("+")
                    AdjustmentDirection.DOWN -> forecast.literRangeFormatted("-")
                    else -> null
                }
                val tonStr = forecast.tonDelta?.let { "${it} 元/吨" }
                if (literValue != null) {
                    val isRange = literValue.contains("~")
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = literValue,
                            fontSize = if (isRange) 18.5.sp else 21.sp,
                            lineHeight = 23.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            color = semanticColor,
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(
                                fontFeatureSettings = "tnum",
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            )
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "元/升",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = semanticColor,
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                } else {
                    Text(
                        text = if (tonStr != null) "$directionPrefix$tonStr" else directionPrefix,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = semanticColor,
                        style = TextStyle(
                            fontFeatureSettings = "tnum",
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        )
                    )
                }
                if (literValue != null && tonStr != null) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = "$directionPrefix$tonStr",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.inkSecondary,
                        style = TextStyle(
                            fontFeatureSettings = "tnum",
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        )
                    )
                }
            }

            VerticalDivider(
                color = colors.borderSubtle,
                thickness = 1.dp,
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 14.dp, vertical = 2.dp)
            )

            Column(
                modifier = Modifier.weight(0.95f),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "${tankLiters}L 满箱差价",
                    fontSize = 12.sp,
                    color = colors.inkSecondary,
                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                )
                Spacer(modifier = Modifier.height(6.dp))
                val impactText = when {
                    tankImpact == null || forecast.direction == AdjustmentDirection.UNKNOWN -> "待测算"
                    forecast.direction == AdjustmentDirection.HOLD -> "基本持平"
                    forecast.direction == AdjustmentDirection.UP -> "多花 ${FormatUtils.yuanOneDecimal(tankImpact)}"
                    else -> "少花 ${FormatUtils.yuanOneDecimal(tankImpact)}"
                }
                Text(
                    text = impactText,
                    fontSize = 20.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = colors.inkPrimary,
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    )
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = if (forecast.isEstimatedWindow) "按周期推算" else "调后满箱约 ¥$projectedFullTank",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.inkSecondary,
                    style = TextStyle(
                        fontFeatureSettings = "tnum",
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    )
                )
            }
        }
    }
}

@Composable
private fun HistoryTrendCard(
    history: List<PriceHistoryPoint>,
    grade: FuelGrade,
    currentPrice: Double,
    spread98Over95: Double,
    isHistoryLoading: Boolean
) {
    val colors = YouxiTheme.colors
    var scrubbedPoint by remember(history, grade) { mutableStateOf<PriceHistoryPoint?>(null) }

    val values = remember(history, grade, spread98Over95) {
        history.map { it.priceOf(grade, spread98Over95) }
    }
    val minPrice = values.minOrNull()
    val maxPrice = values.maxOrNull()

    val positionHint = remember(minPrice, maxPrice, currentPrice) {
        if (minPrice == null || maxPrice == null || maxPrice - minPrice < 0.05) null
        else {
            val ratio = (currentPrice - minPrice) / (maxPrice - minPrice)
            when {
                ratio <= 0.30 -> "处于近期低位"
                ratio >= 0.72 -> "处于近期高位"
                else -> "处于近期中位"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(22.dp))
            .padding(horizontal = 20.dp, vertical = 15.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (scrubbedPoint != null) {
                        scrubbedPoint!!.date
                    } else {
                        "近 ${history.size.coerceAtLeast(1)} 轮走势"
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.inkPrimary,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = if (scrubbedPoint != null) {
                        val d = scrubbedPoint!!.deltaOf(grade)
                        "当轮调价 ${FormatUtils.signedDelta(d)} 元/升"
                    } else if (grade == FuelGrade.GAS_98) {
                        "参考 95# 走势推演 · 滑动查看"
                    } else {
                        buildString {
                            if (positionHint != null) append("$positionHint · ")
                            append("滑动查看各轮")
                        }
                    },
                    fontSize = 11.sp,
                    color = colors.inkTertiary
                )
            }

            if (scrubbedPoint != null) {
                Text(
                    text = "¥${FormatUtils.price(scrubbedPoint!!.priceOf(grade, spread98Over95))}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.inkPrimary,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            } else if (minPrice != null && maxPrice != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("低", fontSize = 10.sp, color = colors.inkTertiary)
                        Text(
                            text = FormatUtils.price(minPrice),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.drop,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("高", fontSize = 10.sp, color = colors.inkTertiary)
                        Text(
                            text = FormatUtils.price(maxPrice),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.rise,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (isHistoryLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = colors.inkTertiary,
                    modifier = Modifier.size(22.dp)
                )
            }
        } else {
            InteractivePriceTrendChart(
                history = history,
                grade = grade,
                spread98Over95 = spread98Over95,
                onScrubPoint = { scrubbedPoint = it }
            )
        }

        if (history.size >= 2) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = history.first().date.takeLast(5),
                    fontSize = 10.sp,
                    color = colors.inkTertiary,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Text(
                    text = history[history.size / 2].date.takeLast(5),
                    fontSize = 10.sp,
                    color = colors.inkTertiary,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Text(
                    text = history.last().date.takeLast(5),
                    fontSize = 10.sp,
                    color = colors.inkTertiary,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

@Composable
private fun ReminderStatusCard(
    settings: AlertSettings,
    grade: FuelGrade,
    hasPermission: Boolean,
    onClick: () -> Unit
) {
    val colors = YouxiTheme.colors
    val active = settings.enabled && hasPermission
    val summary = when {
        !settings.enabled -> "已暂停后台监控 · 点击开启"
        !hasPermission -> "需允许通知权限才能推送提醒"
        else -> buildString {
            append(FormatUtils.leadTimeSummary(settings.leadHoursList))
            if (settings.onlyNotifyOnRise) append(" · 仅看涨")
            if (settings.targetPriceEnabled) {
                append(" · ${grade.shortLabel} ≤ ¥${FormatUtils.price(settings.targetPrice)}")
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (active) {
                    Box(
                        modifier = Modifier
                            .size(15.dp)
                            .clip(CircleShape)
                            .background(colors.drop.copy(alpha = 0.20f))
                    )
                }
                Box(
                    modifier = Modifier
                        .size(7.5.dp)
                        .clip(CircleShape)
                        .background(if (active) colors.drop else colors.inkTertiary)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = if (active) "后台静默监控中" else "油价提醒未就绪",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = summary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    color = colors.inkSecondary,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }

        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.inkTertiary,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun SyncFooter(
    lastSyncMillis: Long,
    isFromCache: Boolean,
    onRefresh: () -> Unit
) {
    val colors = YouxiTheme.colors
    val timeText = remember(lastSyncMillis) {
        if (lastSyncMillis <= 0L) "刚刚"
        else SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(lastSyncMillis))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onRefresh)
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            tint = colors.inkTertiary,
            modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = if (isFromCache) "已展示缓存 · 下拉获取实时油价" else "同步于 $timeText · 发改委调价监测",
            fontSize = 11.sp,
            color = colors.inkTertiary,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun LoadingPlaceholder() {
    val colors = YouxiTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 120.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(
            strokeWidth = 2.dp,
            color = colors.inkPrimary,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "正在同步全国实时油价",
            fontSize = 13.sp,
            color = colors.inkSecondary
        )
    }
}

@Composable
private fun ErrorPlaceholder(
    message: String,
    onRetry: () -> Unit
) {
    val colors = YouxiTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 110.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "暂无法获取实时油价",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.inkPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = message,
            fontSize = 13.sp,
            color = colors.inkSecondary
        )
        Spacer(modifier = Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(colors.accentPillBg)
                .clickable(onClick = onRetry)
                .padding(horizontal = 22.dp, vertical = 11.dp)
        ) {
            Text(
                text = "重新加载",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = colors.accentPillInk
            )
        }
    }
}
