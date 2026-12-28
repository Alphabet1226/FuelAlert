package com.francis.fuelalert.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.francis.fuelalert.data.AdjustmentDirection
import com.francis.fuelalert.data.FuelGrade
import com.francis.fuelalert.data.PriceHistoryPoint
import com.francis.fuelalert.ui.theme.YouxiTheme
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun FuelGradeSelector(
    selectedGrade: FuelGrade,
    onSelect: (FuelGrade) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YouxiTheme.colors
    val haptic = LocalHapticFeedback.current
    val grades = FuelGrade.entries
    val selectedIndex = grades.indexOf(selectedGrade).coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.segmentTrack)
            .border(
                width = if (colors.isDark) 1.dp else 0.dp,
                color = if (colors.isDark) colors.border else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / grades.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = spring(
                dampingRatio = 0.84f,
                stiffness = Spring.StiffnessMedium
            ),
            label = "grade_indicator"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(11.dp))
                .background(colors.segmentThumb)
                .border(0.75.dp, colors.segmentThumbBorder, RoundedCornerShape(11.dp))
        )

        Row(modifier = Modifier.fillMaxSize()) {
            grades.forEach { grade ->
                val isSelected = grade == selectedGrade
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) colors.inkPrimary else colors.inkSecondary,
                    animationSpec = tween(160),
                    label = "grade_text"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (!isSelected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(grade)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = grade.shortLabel,
                        color = textColor,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        letterSpacing = 0.2.sp
                    )
                }
            }
        }
    }
}

/**
 * Braun / Swiss chronometer inspired 10-working-day NDRC cycle progress gauge.
 * Uniform precision cells with crisp active highlight and subtle outer halo on the current day.
 */
@Composable
fun CycleTickGauge(
    currentDay: Int,
    totalDays: Int,
    direction: AdjustmentDirection,
    modifier: Modifier = Modifier
) {
    val colors = YouxiTheme.colors
    val activeColor = when (direction) {
        AdjustmentDirection.UP -> colors.rise
        AdjustmentDirection.DOWN -> colors.drop
        AdjustmentDirection.HOLD -> colors.hold
        AdjustmentDirection.UNKNOWN -> colors.inkPrimary
    }
    val inactiveColor = if (colors.isDark) Color(0xFF252932) else Color(0xFFE7E4DC)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
    ) {
        val count = totalDays.coerceAtLeast(1)
        val gap = 5.dp.toPx()
        val cellWidth = (size.width - gap * (count - 1)) / count
        val barHeight = 5.5.dp.toPx()
        val y = (size.height - barHeight) / 2f
        val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())

        for (i in 0 until count) {
            val x = i * (cellWidth + gap)
            val isCompleted = i < currentDay
            val isCurrent = i == currentDay - 1

            if (isCurrent) {
                // Soft precision glow behind current working day
                val haloPad = 2.2.dp.toPx()
                drawRoundRect(
                    color = activeColor.copy(alpha = if (colors.isDark) 0.28f else 0.18f),
                    topLeft = Offset(x - haloPad, y - haloPad),
                    size = Size(cellWidth + haloPad * 2, barHeight + haloPad * 2),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                )
            }

            drawRoundRect(
                color = if (isCompleted) activeColor else inactiveColor,
                topLeft = Offset(x, y),
                size = Size(cellWidth, barHeight),
                cornerRadius = radius,
                alpha = when {
                    isCurrent -> 1f
                    isCompleted -> 0.45f
                    else -> 1f
                }
            )
        }
    }
}

/**
 * Interactive historical trend chart using Fritsch-Carlson Monotone Cubic Hermite Spline.
 * Mathematically guaranteed zero overshoot at local extrema, with tactile scrubbing and
 * subtle min/max inflection markers.
 */
@Composable
fun InteractivePriceTrendChart(
    history: List<PriceHistoryPoint>,
    grade: FuelGrade,
    spread98Over95: Double,
    onScrubPoint: (PriceHistoryPoint?) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YouxiTheme.colors
    val haptic = LocalHapticFeedback.current
    var scrubbedIndex by remember(history, grade) { mutableStateOf<Int?>(null) }

    val points = remember(history, grade, spread98Over95) {
        history.map { it.priceOf(grade, spread98Over95) }
    }

    LaunchedEffect(scrubbedIndex, history) {
        val idx = scrubbedIndex
        onScrubPoint(if (idx != null && idx in history.indices) history[idx] else null)
    }

    if (points.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(104.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "暂无足够历史调价数据",
                color = colors.inkTertiary,
                fontSize = 13.sp
            )
        }
        return
    }

    val progress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(480, easing = FastOutSlowInEasing),
        label = "chart_reveal"
    )

    val minVal = points.min()
    val maxVal = points.max()
    val minIdx = points.indexOfFirst { it == minVal }
    val maxIdx = points.indexOfFirst { it == maxVal }
    val range = (maxVal - minVal).coerceAtLeast(0.15)
    val lineColor = colors.inkPrimary
    val gridColor = colors.borderSubtle
    val markerRingColor = colors.surface
    val latestDelta = history.last().deltaOf(grade)
    val dotAccent = when {
        latestDelta > 0.001 -> colors.rise
        latestDelta < -0.001 -> colors.drop
        else -> colors.inkPrimary
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .pointerInput(points) {
                    detectTapGestures(
                        onPress = { offset ->
                            val idx = ((offset.x / size.width) * (points.size - 1))
                                .roundToInt()
                                .coerceIn(0, points.lastIndex)
                            if (scrubbedIndex != idx) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scrubbedIndex = idx
                            }
                            tryAwaitRelease()
                            scrubbedIndex = null
                        }
                    )
                }
                .pointerInput(points) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val idx = ((offset.x / size.width) * (points.size - 1))
                                .roundToInt()
                                .coerceIn(0, points.lastIndex)
                            scrubbedIndex = idx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onHorizontalDrag = { change, _ ->
                            val idx = ((change.position.x / size.width) * (points.size - 1))
                                .roundToInt()
                                .coerceIn(0, points.lastIndex)
                            if (scrubbedIndex != idx) {
                                scrubbedIndex = idx
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onDragEnd = { scrubbedIndex = null },
                        onDragCancel = { scrubbedIndex = null }
                    )
                }
        ) {
            val padTop = 14.dp.toPx()
            val padBottom = 12.dp.toPx()
            val padHorizontal = 8.dp.toPx()
            val chartWidth = size.width - padHorizontal * 2
            val chartHeight = size.height - padTop - padBottom

            // Subtle reference bounds (high & low dashed hairlines)
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
            drawLine(
                color = gridColor,
                start = Offset(padHorizontal, padTop),
                end = Offset(size.width - padHorizontal, padTop),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect
            )
            drawLine(
                color = gridColor,
                start = Offset(padHorizontal, size.height - padBottom),
                end = Offset(size.width - padHorizontal, size.height - padBottom),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect
            )

            val coords = points.mapIndexed { idx, value ->
                val x = padHorizontal + (idx.toFloat() / (points.size - 1)) * chartWidth
                val normY = ((value - minVal) / range).toFloat()
                val y = (size.height - padBottom) - normY * chartHeight * progress
                Offset(x, y)
            }

            // Fritsch-Carlson Monotone Cubic Hermite Spline (zero overshoot!)
            val strokePath = buildMonotoneCubicPath(coords)

            val fillPath = Path().apply {
                addPath(strokePath)
                lineTo(coords.last().x, size.height - padBottom)
                lineTo(coords.first().x, size.height - padBottom)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lineColor.copy(alpha = if (colors.isDark) 0.13f else 0.07f),
                        Color.Transparent
                    ),
                    startY = padTop,
                    endY = size.height - padBottom
                )
            )

            drawPath(
                path = strokePath,
                color = lineColor,
                style = Stroke(
                    width = 2.1.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Quiet inflection pin rings for period Min & Max when not scrubbing
            if (scrubbedIndex == null) {
                if (minIdx in coords.indices && minIdx != coords.lastIndex) {
                    val p = coords[minIdx]
                    drawCircle(color = markerRingColor, radius = 4.dp.toPx(), center = p)
                    drawCircle(
                        color = colors.drop,
                        radius = 3.dp.toPx(),
                        center = p,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
                if (maxIdx in coords.indices && maxIdx != coords.lastIndex) {
                    val p = coords[maxIdx]
                    drawCircle(color = markerRingColor, radius = 4.dp.toPx(), center = p)
                    drawCircle(
                        color = colors.rise,
                        radius = 3.dp.toPx(),
                        center = p,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
            }

            // Active node (either scrubbed point or latest point)
            val activeIdx = scrubbedIndex ?: coords.lastIndex
            val activeCoord = coords[activeIdx]

            if (scrubbedIndex != null) {
                drawLine(
                    color = colors.inkTertiary.copy(alpha = 0.55f),
                    start = Offset(activeCoord.x, 4.dp.toPx()),
                    end = Offset(activeCoord.x, size.height - padBottom),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                )
            }

            val activeDotColor = if (scrubbedIndex != null) colors.inkPrimary else dotAccent
            drawCircle(
                color = activeDotColor.copy(alpha = 0.22f),
                radius = 8.5.dp.toPx(),
                center = activeCoord
            )
            drawCircle(
                color = markerRingColor,
                radius = 5.dp.toPx(),
                center = activeCoord
            )
            drawCircle(
                color = activeDotColor,
                radius = 3.4.dp.toPx(),
                center = activeCoord
            )
        }
    }
}

/**
 * Builds a monotone cubic Hermite spline path through [points] using the Fritsch-Carlson algorithm.
 * Guarantees that the interpolated curve never exceeds local maxima or dips below local minima.
 */
private fun buildMonotoneCubicPath(points: List<Offset>): Path {
    val path = Path()
    val n = points.size
    if (n == 0) return path
    path.moveTo(points[0].x, points[0].y)
    if (n == 1) return path
    if (n == 2) {
        path.lineTo(points[1].x, points[1].y)
        return path
    }

    val dx = FloatArray(n - 1)
    val dy = FloatArray(n - 1)
    val secant = FloatArray(n - 1)
    for (i in 0 until n - 1) {
        dx[i] = points[i + 1].x - points[i].x
        dy[i] = points[i + 1].y - points[i].y
        secant[i] = if (abs(dx[i]) > 1e-5f) dy[i] / dx[i] else 0f
    }

    val tangent = FloatArray(n)
    tangent[0] = secant[0]
    tangent[n - 1] = secant[n - 2]
    for (i in 1 until n - 1) {
        if (secant[i - 1] * secant[i] <= 0f) {
            tangent[i] = 0f
        } else {
            tangent[i] = (secant[i - 1] + secant[i]) * 0.5f
        }
    }

    // Enforce Fritsch-Carlson monotonicity condition
    for (i in 0 until n - 1) {
        if (abs(secant[i]) < 1e-6f) {
            tangent[i] = 0f
            tangent[i + 1] = 0f
        } else {
            val alpha = tangent[i] / secant[i]
            val beta = tangent[i + 1] / secant[i]
            val mag = hypot(alpha.toDouble(), beta.toDouble()).toFloat()
            if (mag > 3f) {
                val scale = 3f / mag
                tangent[i] = scale * alpha * secant[i]
                tangent[i + 1] = scale * beta * secant[i]
            }
        }
    }

    for (i in 0 until n - 1) {
        val h = dx[i]
        val c1x = points[i].x + h / 3f
        val c1y = points[i].y + tangent[i] * h / 3f
        val c2x = points[i + 1].x - h / 3f
        val c2y = points[i + 1].y - tangent[i + 1] * h / 3f
        path.cubicTo(c1x, c1y, c2x, c2y, points[i + 1].x, points[i + 1].y)
    }

    return path
}
