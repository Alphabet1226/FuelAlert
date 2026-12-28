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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderConfigSheet(
    settings: AlertSettings,
    selectedGrade: FuelGrade,
    currentPrice: Double?,
    hasNotificationPermission: Boolean,
    onRequestPermission: () -> Unit,
    onSelectGrade: (FuelGrade) -> Unit,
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

            // Vehicle Fuel Grade Selector (moved from home screen)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "常用油品",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.inkPrimary
                )
                Text(
                    text = "首页仅展示所选标号",
                    fontSize = 12.sp,
                    color = colors.inkTertiary
                )
            }
            Spacer(modifier = Modifier.height(9.dp))
            FuelGradeSelector(
                selectedGrade = selectedGrade,
                onSelect = onSelectGrade
            )

            HorizontalDivider(color = colors.borderSubtle, modifier = Modifier.padding(vertical = 13.dp))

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
                subtitle = "按提醒节点精准唤醒 · 每日最多静默校准 1 次",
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

                    // Multi-select Reminder Lead Time Nodes (e.g. 1天 + 6h simultaneously)
                    val presetLeadOptions = listOf(72 to "3天", 24 to "1天", 12 to "12h", 6 to "6h")
                    val presetLeadValues = remember { presetLeadOptions.map { it.first }.toSet() }
                    val selectedLeads = remember(settings.leadHoursList) {
                        settings.leadHoursList.filter { it in 1..240 }.distinct().sortedDescending()
                    }
                    val customLeads = remember(selectedLeads) {
                        selectedLeads.filterNot { it in presetLeadValues }
                    }
                    var customComposerExpanded by remember { mutableStateOf(false) }
                    var draftLeadHours by remember { mutableIntStateOf(48) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "调价窗口提前提醒",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = if (selectedLeads.isEmpty()) "未开启 · 可多选" else "已选 ${selectedLeads.size} 个 · 可多选",
                            fontSize = 12.sp,
                            color = colors.inkTertiary,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                    Spacer(modifier = Modifier.height(9.dp))

                    // Row of 4 toggleable preset chips + "+自定义" composer toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presetLeadOptions.forEach { (hours, label) ->
                            val isActive = hours in selectedLeads
                            LeadToggleChip(
                                label = label,
                                active = isActive,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val updated = if (isActive) {
                                        selectedLeads - hours
                                    } else {
                                        (selectedLeads + hours).sortedDescending()
                                    }
                                    onUpdateSettings { it.copy(leadHoursList = updated) }
                                }
                            )
                        }
                        val composerBg by animateColorAsState(
                            targetValue = if (customComposerExpanded) colors.segmentThumb else colors.segmentTrack,
                            animationSpec = tween(140),
                            label = "composer_bg"
                        )
                        val composerBorder = when {
                            customComposerExpanded -> colors.inkTertiary.copy(alpha = 0.55f)
                            colors.isDark -> colors.border
                            else -> Color.Transparent
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.18f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(composerBg)
                                .border(
                                    width = if (customComposerExpanded || colors.isDark) 0.9.dp else 0.dp,
                                    color = composerBorder,
                                    shape = RoundedCornerShape(11.dp)
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    customComposerExpanded = !customComposerExpanded
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (customComposerExpanded) "收起" else "+ 自定义",
                                fontSize = 12.sp,
                                fontWeight = if (customComposerExpanded) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (customComposerExpanded) colors.inkPrimary else colors.inkSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // Active custom lead-time chips (removable)
                    AnimatedVisibility(
                        visible = customLeads.isNotEmpty(),
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            customLeads.forEach { hours ->
                                Row(
                                    modifier = Modifier
                                        .height(32.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.accentPillBg)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onUpdateSettings {
                                                it.copy(leadHoursList = selectedLeads - hours)
                                            }
                                        }
                                        .padding(start = 11.dp, end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "提前 ${FormatUtils.leadTimeCompact(hours)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.accentPillInk,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "移除",
                                        tint = colors.accentPillInk.copy(alpha = 0.72f),
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Expandable custom node composer (days + hours dual stepper)
                    AnimatedVisibility(
                        visible = customComposerExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        val safeTotal = draftLeadHours.coerceIn(1, 240)
                        val days = safeTotal / 24
                        val remHours = safeTotal % 24
                        val alreadyAdded = safeTotal in selectedLeads
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(colors.segmentTrack)
                                    .border(
                                        width = if (colors.isDark) 1.dp else 0.dp,
                                        color = if (colors.isDark) colors.border else Color.Transparent,
                                        shape = RoundedCornerShape(15.dp)
                                    )
                                    .padding(horizontal = 14.dp, vertical = 11.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "新增提醒节点",
                                        fontSize = 11.sp,
                                        color = colors.inkSecondary
                                    )
                                    Text(
                                        text = "调价前 ${FormatUtils.leadTime(safeTotal)}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.inkPrimary,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Days stepper (0..10)
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StepperButton(
                                            icon = Icons.Rounded.Remove,
                                            contentDesc = "减少1天",
                                            enabled = safeTotal > 24
                                        ) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            draftLeadHours = (safeTotal - 24).coerceAtLeast(1)
                                        }
                                        Text(
                                            text = "$days 天",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.inkPrimary,
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                        StepperButton(
                                            icon = Icons.Rounded.Add,
                                            contentDesc = "增加1天",
                                            enabled = days < 10
                                        ) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            draftLeadHours = (safeTotal + 24).coerceAtMost(240)
                                        }
                                    }

                                    VerticalDivider(
                                        color = colors.borderSubtle,
                                        thickness = 1.dp,
                                        modifier = Modifier
                                            .height(26.dp)
                                            .padding(horizontal = 12.dp)
                                    )

                                    // Hours stepper (0..23, carries/borrows days cleanly)
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StepperButton(
                                            icon = Icons.Rounded.Remove,
                                            contentDesc = "减少1小时",
                                            enabled = safeTotal > 1
                                        ) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            draftLeadHours = (safeTotal - 1).coerceAtLeast(1)
                                        }
                                        Text(
                                            text = "$remHours 时",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.inkPrimary,
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                        StepperButton(
                                            icon = Icons.Rounded.Add,
                                            contentDesc = "增加1小时",
                                            enabled = safeTotal < 240
                                        ) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            draftLeadHours = (safeTotal + 1).coerceAtMost(240)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(11.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (alreadyAdded) colors.surfaceRecessed else colors.accentPillBg
                                        )
                                        .clickable(enabled = !alreadyAdded) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onUpdateSettings {
                                                it.copy(leadHoursList = (selectedLeads + safeTotal).distinct().sortedDescending())
                                            }
                                            customComposerExpanded = false
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (alreadyAdded) {
                                            "已在提醒列表中"
                                        } else {
                                            "添加「提前 ${FormatUtils.leadTimeCompact(safeTotal)}」"
                                        },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (alreadyAdded) colors.inkTertiary else colors.accentPillInk
                                    )
                                }
                            }
                        }
                    }

                    if (selectedLeads.isEmpty() && settings.targetPriceEnabled) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "当前仅启用目标低价提醒",
                            fontSize = 11.sp,
                            color = colors.inkTertiary
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    SettingSwitchRow(
                        title = "夜间免打扰顺延",
                        subtitle = "提醒落在 23:00–07:30 时自动顺延至次日 08:00",
                        checked = settings.quietHoursShift,
                        onCheckedChange = { shift ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateSettings { it.copy(quietHoursShift = shift) }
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
private fun LeadToggleChip(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = YouxiTheme.colors
    val bg by animateColorAsState(
        targetValue = if (active) colors.accentPillBg else colors.segmentTrack,
        animationSpec = tween(140),
        label = "lead_chip_bg"
    )
    val ink by animateColorAsState(
        targetValue = if (active) colors.accentPillInk else colors.inkSecondary,
        animationSpec = tween(140),
        label = "lead_chip_ink"
    )
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bg)
            .border(
                width = if (!active && colors.isDark) 0.9.dp else 0.dp,
                color = if (!active && colors.isDark) colors.border else Color.Transparent,
                shape = RoundedCornerShape(11.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = ink,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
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
                        fontSize = if (items.size >= 5) 12.sp else 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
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
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = YouxiTheme.colors
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (enabled) colors.segmentThumb else colors.segmentThumb.copy(alpha = 0.4f))
            .border(
                1.dp,
                if (enabled) colors.segmentThumbBorder else colors.borderSubtle,
                CircleShape
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = if (enabled) colors.inkPrimary else colors.inkTertiary.copy(alpha = 0.5f),
            modifier = Modifier.size(17.dp)
        )
    }
}
