package com.francis.fuelalert.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.francis.fuelalert.data.FormatUtils
import com.francis.fuelalert.data.FuelGrade
import com.francis.fuelalert.data.ProvinceDirectory
import com.francis.fuelalert.data.ProvincePrices
import com.francis.fuelalert.ui.theme.YouxiTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProvincePickerSheet(
    provinces: List<ProvincePrices>,
    selectedProvince: String,
    selectedGrade: FuelGrade,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = YouxiTheme.colors
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }

    val priceMap = remember(provinces) { provinces.associateBy { it.province } }
    val allNames = remember(provinces) {
        if (provinces.isNotEmpty()) provinces.map { it.province } else ProvinceDirectory.allProvinces
    }
    val filtered = remember(query, allNames) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allNames
        else allNames.filter { name ->
            name.contains(q) || (ProvinceDirectory.pinyinMap[name]?.contains(q) == true)
        }
    }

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
                .padding(horizontal = 20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "选择省份",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.inkPrimary
                )
                Text(
                    text = "当前展示 ${selectedGrade.shortLabel}",
                    fontSize = 12.sp,
                    color = colors.inkTertiary
                )
            }

            // Minimalist recessed search field
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(colors.segmentTrack)
                    .border(
                        width = if (colors.isDark) 1.dp else 0.dp,
                        color = if (colors.isDark) colors.border else androidx.compose.ui.graphics.Color.Transparent,
                        shape = RoundedCornerShape(13.dp)
                    )
                    .padding(horizontal = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = colors.inkTertiary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(9.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "搜索省份或拼音（如 hn / 河南）",
                            fontSize = 14.sp,
                            color = colors.inkTertiary
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = colors.inkPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(colors.inkPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清除",
                        tint = colors.inkSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { query = "" }
                    )
                }
            }

            if (query.isEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                // Strict 4x2 Swiss Grid for Popular Regions
                val rows = ProvinceDirectory.popular.chunked(4)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { rowCities ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowCities.forEach { city ->
                                val active = city == selectedProvince
                                val chipBg = when {
                                    active && !colors.isDark -> colors.accentPillBg
                                    active && colors.isDark -> colors.segmentThumb
                                    !colors.isDark -> colors.segmentTrack
                                    else -> colors.surfaceRecessed
                                }
                                val chipBorder = when {
                                    active && colors.isDark -> colors.segmentThumbBorder
                                    colors.isDark -> colors.border
                                    else -> androidx.compose.ui.graphics.Color.Transparent
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(chipBg)
                                        .border(
                                            width = if (colors.isDark) 0.85.dp else 0.dp,
                                            color = chipBorder,
                                            shape = RoundedCornerShape(11.dp)
                                        )
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelect(city)
                                            onDismiss()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = city,
                                        fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        color = when {
                                            active && !colors.isDark -> colors.accentPillInk
                                            active && colors.isDark -> colors.inkPrimary
                                            else -> colors.inkSecondary
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "全部 31 省区",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.inkTertiary,
                    letterSpacing = 0.5.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
            ) {
                items(filtered, key = { it }) { name ->
                    val isSelected = name == selectedProvince
                    val price = priceMap[name]?.priceOf(selectedGrade)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) colors.surfaceRecessed.copy(alpha = 0.65f)
                                else androidx.compose.ui.graphics.Color.Transparent
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(name)
                                onDismiss()
                            }
                            .padding(vertical = 12.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = name,
                                fontSize = 15.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = colors.inkPrimary
                            )
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.drop,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        if (price != null) {
                            Text(
                                text = "¥${FormatUtils.price(price)}",
                                fontSize = 15.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) colors.inkPrimary else colors.inkSecondary,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                    if (!isSelected) {
                        HorizontalDivider(
                            color = colors.borderSubtle,
                            thickness = 0.6.dp,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
