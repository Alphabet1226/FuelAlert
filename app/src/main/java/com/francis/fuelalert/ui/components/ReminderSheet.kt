package com.francis.fuelalert.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.francis.fuelalert.data.AlertSettings
import com.francis.fuelalert.data.FormatUtils
import com.francis.fuelalert.data.FuelGrade
import com.francis.fuelalert.data.ThemeMode
import com.francis.fuelalert.ui.theme.YouxiTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderConfigSheet(
    settings: AlertSettings,
    selectedGrade: FuelGrade,
    currentPrice: Double?,
    hasNotificationPermission: Boolean,
    onRequestPermission: () -> Unit,
    onUpdateSettings: ((AlertSettings) -> AlertSettings) -> Unit,
    onSendTestAlert: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = YouxiTheme.colors
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.inkPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.border)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 22.dp)
        ) {
            Text(
                text = "监控与偏好",
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "静默跟踪发改委调价周期，只在关键节点轻声提醒",
                fontSize = 13.sp,
                color = colors.inkSecondary
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Permission callout if denied
            if (!hasNotificationPermission) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(colors.riseSoft)
                        .clickable { onRequestPermission() }
                        .padding(horizontal = 15.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "尚未开启系统通知权限",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.rise
                        )
                        Text(
                            text = "点此授权，确保调价前准时收到提醒",
                            fontSize = 12.sp,
                            color = colors.inkSecondary
                        )
                    }
                    Text(
                        text = "去授权",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.rise
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Master monitoring switch
            SettingSwitchRow(
                title = "开启后台油价监控",
                subtitle = "每 6 小时自动核验发改委最新窗口预测",
                checked = settings.enabled,
                onCheckedChange = { enabled ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (enabled && !hasNotificationPermission) {
                        onRequestPermission()
                    }
                    onUpdateSettings { it.copy(enabled = enabled) }
                }
            )

            AnimatedVisibility(
                visible = settings.enabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    HorizontalDivider(color = colors.borderSubtle, modifier = Modifier.padding(vertical = 13.dp))

                    // Unified Braun Segmented Track: Lead Time
                    Text(
                        text = "调价窗口提前提醒",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.inkPrimary
                    )
                    Spacer(modifier = Modifier.height(9.dp))
                    val leadOptions = listOf(24 to "提前 24h", 12 to "提前 12h", 6 to "提前 6h")
                    TactileSegmentedControl(
                        items = leadOptions.map { it.second },
                        selectedIndex = leadOptions.indexOfFirst { it.first == settings.leadHours }.coerceAtLeast(0),
                        onSelect = { idx ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateSettings { it.copy(leadHours = leadOptions[idx].first) }
                        }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    SettingSwitchRow(
                        title = "仅预计上涨时提醒",
                        subtitle = "零打扰模式：油价要涨才催你提前加满",
                        checked = settings.onlyNotifyOnRise,
                        onCheckedChange = { onlyRise ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateSettings { it.copy(onlyNotifyOnRise = onlyRise) }
                        }
                    )

                    HorizontalDivider(color = colors.borderSubtle, modifier = Modifier.padding(vertical = 13.dp))

                    // Target Low-Price Alert
                    SettingSwitchRow(
                        title = "目标低价提醒",
                        subtitle = "${selectedGrade.shortLabel} 低于设定单价时立即推送",
                        checked = settings.targetPriceEnabled,
                        onCheckedChange = { on ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val initialTarget = if (on && currentPrice != null && settings.targetPrice >= currentPrice) {
                                ((currentPrice - 0.25) * 20.0).roundToInt() / 20.0
                            } else {
                                settings.targetPrice
                            }
                            onUpdateSettings { it.copy(targetPriceEnabled = on, targetPrice = initialTarget) }
                        }
                    )

                    AnimatedVisibility(
                        visible = settings.targetPriceEnabled,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(colors.segmentTrack)
                                    .border(
                                        width = if (colors.isDark) 1.dp else 0.dp,
                                        color = if (colors.isDark) colors.border else Color.Transparent,
                                        shape = RoundedCornerShape(15.dp)
                                    )
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "目标触发单价",
                                        fontSize = 11.sp,
                                        color = colors.inkSecondary
                                    )
                                    Text(
                                        text = "≤ ¥${FormatUtils.price(settings.targetPrice)} /升",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.inkPrimary,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StepperButton(icon = Icons.Rounded.Remove, contentDesc = "降低0.05元") {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val next = ((settings.targetPrice - 0.05).coerceAtLeast(4.0) * 100).roundToInt() / 100.0
                                        onUpdateSettings { it.copy(targetPrice = next) }
                                    }
                                    StepperButton(icon = Icons.Rounded.Add, contentDesc = "提高0.05元") {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val next = ((settings.targetPrice + 0.05).coerceAtMost(13.0) * 100).roundToInt() / 100.0
                                        onUpdateSettings { it.copy(targetPrice = next) }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.borderSubtle, modifier = Modifier.padding(vertical = 13.dp))

            // Unified Braun Segmented Track: Tank Capacity
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "油箱容积",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.inkPrimary
                )
                Text(
                    text = "换算满箱花费与差价",
                    fontSize = 12.sp,
                    color = colors.inkTertiary
                )
            }
            Spacer(modifier = Modifier.height(9.dp))
            val tankOptions = listOf(40, 50, 55, 60, 70)
            TactileSegmentedControl(
                items = tankOptions.map { "${it}L" },
                selectedIndex = tankOptions.indexOf(settings.tankCapacityLiters).coerceAtLeast(1),
                onSelect = { idx ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdateSettings { it.copy(tankCapacityLiters = tankOptions[idx]) }
                }
            )

            HorizontalDivider(color = colors.borderSubtle, modifier = Modifier.padding(vertical = 13.dp))

            // Unified Braun Segmented Track: Appearance
            Text(
                text = "界面外观",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(9.dp))
            val themeModes = ThemeMode.entries
            TactileSegmentedControl(
                items = themeModes.map { it.label },
                selectedIndex = themeModes.indexOf(settings.themeMode).coerceAtLeast(0),
                onSelect = { idx ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onUpdateSettings { it.copy(themeMode = themeModes[idx]) }
                }
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Send live test notification CTA
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (colors.isDark) colors.surfaceRecessed else colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (!hasNotificationPermission) {
                            onRequestPermission()
                        } else {
                            onSendTestAlert()
                        }
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = colors.inkPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "发送一条实时提醒预览",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.inkPrimary
                )
            }
        }
    }
}

@Composable
private fun TactileSegmentedControl(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val colors = YouxiTheme.colors
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.segmentTrack)
            .border(
                width = if (colors.isDark) 1.dp else 0.dp,
                color = if (colors.isDark) colors.border else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / items.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
            label = "sheet_segment"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(9.dp))
                .background(colors.segmentThumb)
                .border(0.75.dp, colors.segmentThumbBorder, RoundedCornerShape(9.dp))
        )

        Row(modifier = Modifier.fillMaxSize()) {
            items.forEachIndexed { index, label ->
                val isSelected = index == selectedIndex
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) colors.inkPrimary else colors.inkSecondary,
                    animationSpec = tween(150),
                    label = "sheet_seg_text"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = YouxiTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = colors.inkSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.drop,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = colors.inkSecondary,
                uncheckedTrackColor = colors.segmentTrack,
                uncheckedBorderColor = colors.border
            )
        )
    }
}

@Composable
private fun StepperButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    onClick: () -> Unit
) {
    val colors = YouxiTheme.colors
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(colors.segmentThumb)
            .border(1.dp, colors.segmentThumbBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = colors.inkPrimary,
            modifier = Modifier.size(17.dp)
        )
    }
}
