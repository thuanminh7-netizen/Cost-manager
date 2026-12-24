package com.app.expense.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.app.expense.R
import com.app.expense.ui.theme.AppTheme
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

@Immutable
data class DonutSliceData(
    val categoryId: Long,
    val label: String,
    val amount: Long,
    val percentage: Float,
    val color: Color,
)

@Immutable
data class MonthlyBarData(
    val periodKey: String,
    val label: String,
    val income: Long,
    val expense: Long,
)

/**
 * Custom Canvas 240-degree Health Score gauge (120Hz smooth).
 */
@Composable
fun HealthScoreGauge(
    score: Int,
    modifier: Modifier = Modifier,
) {
    val extendedColors = AppTheme.extendedColors
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val gaugeColor = when {
        score >= 75 -> extendedColors.incomeGreen
        score >= 50 -> extendedColors.warningAmber
        else -> extendedColors.expenseRed
    }
    val animatedProgress by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100) / 100f),
        animationSpec = tween(durationMillis = 450),
        label = "health_gauge_progress",
    )

    Box(
        modifier = modifier.size(116.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(116.dp)) {
            val strokePx = 11.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            if (animatedProgress > 0f) {
                drawArc(
                    color = gaugeColor,
                    startAngle = 150f,
                    sweepAngle = 240f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = score.toString(),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                ),
                color = gaugeColor,
            )
            Text(
                text = stringResource(R.string.reports_health_score_out_of),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Interactive Custom Canvas Donut Chart with slice touch detection (SPEC.md Section 6.2).
 */
@Composable
fun InteractiveDonutChart(
    slices: List<DonutSliceData>,
    totalAmount: Long,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
    selectedCategoryId: Long?,
    onSliceTap: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val surfaceColor = MaterialTheme.colorScheme.surface
    val selectedSlice = slices.firstOrNull { it.categoryId == selectedCategoryId }

    Box(
        modifier = modifier.size(216.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(216.dp)
                .pointerInput(slices) {
                    detectTapGestures { offset ->
                        if (slices.isEmpty() || totalAmount <= 0L) return@detectTapGestures
                        val centerX = size.width / 2f
                        val centerY = size.height / 2f
                        val dx = offset.x - centerX
                        val dy = offset.y - centerY
                        val radius = hypot(dx, dy)
                        val maxRadius = minOf(centerX, centerY)
                        val innerRadius = maxRadius * 0.45f
                        if (radius < innerRadius || radius > maxRadius) return@detectTapGestures

                        // Convert atan2 angle into 0..360 starting from top (-90 deg) clockwise
                        var angleDeg = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat() + 90f
                        if (angleDeg < 0f) angleDeg += 360f

                        var cumulative = 0f
                        for (slice in slices) {
                            val sweep = slice.percentage * 360f
                            if (angleDeg >= cumulative && angleDeg <= cumulative + sweep) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSliceTap(slice.categoryId)
                                break
                            }
                            cumulative += sweep
                        }
                    }
                },
        ) {
            val baseStroke = 28.dp.toPx()
            val selectedStroke = 35.dp.toPx()
            val pad = selectedStroke / 2f + 4.dp.toPx()
            val diameter = minOf(size.width, size.height) - pad * 2f
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            var startAngle = -90f
            val gapDeg = if (slices.size > 1) 1.8f else 0f

            for (slice in slices) {
                val rawSweep = slice.percentage * 360f
                val sweep = (rawSweep - gapDeg).coerceAtLeast(1f)
                val isSelected = slice.categoryId == selectedCategoryId
                val strokeWidth = if (isSelected) selectedStroke else baseStroke
                val alpha = if (selectedCategoryId == null || isSelected) 1f else 0.4f

                drawArc(
                    color = slice.color.copy(alpha = alpha),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                )
                startAngle += rawSweep
            }

            // Inner mask ring for crisp donut hole edge
            drawCircle(
                color = surfaceColor,
                radius = diameter / 2f - baseStroke / 2f - 1.dp.toPx(),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 28.dp),
        ) {
            Text(
                text = selectedSlice?.label ?: stringResource(R.string.reports_donut_total),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(2.dp))
            MoneyText(
                amountMinorUnits = selectedSlice?.amount ?: totalAmount,
                currencyCode = currencyCode,
                isHidden = isPrivacyModeEnabled,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            if (selectedSlice != null) {
                Text(
                    text = "${(selectedSlice.percentage * 100f).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = selectedSlice.color,
                )
            }
        }
    }
}

/**
 * Custom Canvas 6-Cycle Income vs Expense Paired Bar Chart (SPEC.md Section 6.2).
 */
@Composable
fun SixMonthComparisonBarChart(
    bars: List<MonthlyBarData>,
    selectedIndex: Int,
    onSelectBar: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val extendedColors = AppTheme.extendedColors
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val maxVal = bars.maxOfOrNull { maxOf(it.income, it.expense) }?.coerceAtLeast(1L) ?: 1L

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
                .pointerInput(bars) {
                    detectTapGestures { offset ->
                        if (bars.isEmpty()) return@detectTapGestures
                        val slotWidth = size.width.toFloat() / bars.size.toFloat()
                        val idx = (offset.x / slotWidth).toInt().coerceIn(0, bars.lastIndex)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectBar(idx)
                    }
                },
        ) {
            val chartHeight = size.height - 8.dp.toPx()
            val slotCount = bars.size.coerceAtLeast(1)
            val slotWidth = size.width / slotCount.toFloat()

            // Horizontal guide lines (0%, 50%, 100%)
            for (step in 0..2) {
                val y = chartHeight * (step / 2f)
                drawLine(
                    color = gridColor.copy(alpha = 0.6f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            val barWidth = (slotWidth * 0.28f).coerceIn(8.dp.toPx(), 18.dp.toPx())
            val pairGap = 3.dp.toPx()
            val cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

            bars.forEachIndexed { index, item ->
                val isSelected = index == selectedIndex
                val alpha = if (isSelected) 1f else 0.6f
                val centerX = slotWidth * index + slotWidth / 2f

                val incomeHeight = ((item.income.toDouble() / maxVal.toDouble()) * chartHeight)
                    .toFloat()
                    .coerceAtLeast(if (item.income > 0L) 4.dp.toPx() else 0f)
                val expenseHeight = ((item.expense.toDouble() / maxVal.toDouble()) * chartHeight)
                    .toFloat()
                    .coerceAtLeast(if (item.expense > 0L) 4.dp.toPx() else 0f)

                if (incomeHeight > 0f) {
                    drawRoundRect(
                        color = extendedColors.incomeGreen.copy(alpha = alpha),
                        topLeft = Offset(
                            x = centerX - pairGap / 2f - barWidth,
                            y = chartHeight - incomeHeight,
                        ),
                        size = Size(barWidth, incomeHeight),
                        cornerRadius = cornerRadius,
                    )
                }

                if (expenseHeight > 0f) {
                    drawRoundRect(
                        color = extendedColors.expenseRed.copy(alpha = alpha),
                        topLeft = Offset(
                            x = centerX + pairGap / 2f,
                            y = chartHeight - expenseHeight,
                        ),
                        size = Size(barWidth, expenseHeight),
                        cornerRadius = cornerRadius,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            bars.forEachIndexed { index, item ->
                val isSelected = index == selectedIndex
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    ),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Immutable
data class DailyBarData(
    val dateIso: String,
    val shortLabel: String,
    val fullDateLabel: String,
    val expense: Long,
)

/**
 * Custom Canvas 7-Day Daily Spending Bar Chart with tap-to-inspect and average line.
 */
@Composable
fun SevenDaySpendingBarChart(
    bars: List<DailyBarData>,
    averageExpense: Long,
    selectedIndex: Int,
    onSelectBar: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val extendedColors = AppTheme.extendedColors
    val primaryColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val maxVal = maxOf(
        bars.maxOfOrNull { it.expense } ?: 0L,
        averageExpense,
    ).coerceAtLeast(1L)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .pointerInput(bars) {
                    detectTapGestures { offset ->
                        if (bars.isEmpty()) return@detectTapGestures
                        val slotWidth = size.width.toFloat() / bars.size.toFloat()
                        val idx = (offset.x / slotWidth).toInt().coerceIn(0, bars.lastIndex)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectBar(idx)
                    }
                },
        ) {
            val chartHeight = size.height - 8.dp.toPx()
            val slotCount = bars.size.coerceAtLeast(1)
            val slotWidth = size.width / slotCount.toFloat()

            // Base & midpoint gridlines
            for (step in 0..2) {
                val y = chartHeight * (step / 2f)
                drawLine(
                    color = gridColor.copy(alpha = 0.55f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            // Average horizontal reference line
            if (averageExpense > 0L) {
                val avgY = chartHeight - ((averageExpense.toDouble() / maxVal.toDouble()) * chartHeight).toFloat()
                drawLine(
                    color = primaryColor.copy(alpha = 0.55f),
                    start = Offset(0f, avgY),
                    end = Offset(size.width, avgY),
                    strokeWidth = 1.5.dp.toPx(),
                )
            }

            val barWidth = (slotWidth * 0.44f).coerceIn(12.dp.toPx(), 28.dp.toPx())
            val cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())

            bars.forEachIndexed { index, item ->
                val isSelected = index == selectedIndex
                val centerX = slotWidth * index + slotWidth / 2f
                val barHeight = ((item.expense.toDouble() / maxVal.toDouble()) * chartHeight)
                    .toFloat()
                    .coerceAtLeast(if (item.expense > 0L) 6.dp.toPx() else 2.dp.toPx())

                val barColor = when {
                    item.expense == 0L -> gridColor.copy(alpha = 0.45f)
                    isSelected -> extendedColors.expenseRed
                    else -> primaryColor.copy(alpha = 0.65f)
                }

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(
                        x = centerX - barWidth / 2f,
                        y = chartHeight - barHeight,
                    ),
                    size = Size(barWidth, barHeight),
                    cornerRadius = cornerRadius,
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            bars.forEachIndexed { index, item ->
                val isSelected = index == selectedIndex
                Text(
                    text = item.shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    ),
                    color = if (isSelected) {
                        extendedColors.expenseRed
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * Compact 7-day bar sparkline for the Home screen Today's Spending card (120Hz Canvas).
 */
@Composable
fun MiniSevenDaySparkline(
    bars: List<DailyBarData>,
    averageExpense: Long,
    modifier: Modifier = Modifier,
) {
    val extendedColors = AppTheme.extendedColors
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val maxVal = maxOf(
        bars.maxOfOrNull { it.expense } ?: 0L,
        averageExpense,
    ).coerceAtLeast(1L)

    Canvas(modifier = modifier) {
        if (bars.isEmpty()) return@Canvas
        val chartHeight = size.height
        val slotWidth = size.width / bars.size.toFloat()
        val barWidth = (slotWidth * 0.56f).coerceIn(4.dp.toPx(), 10.dp.toPx())
        val cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())

        // Baseline
        drawLine(
            color = trackColor.copy(alpha = 0.65f),
            start = Offset(0f, chartHeight),
            end = Offset(size.width, chartHeight),
            strokeWidth = 1.dp.toPx(),
        )

        // Subtle daily average reference line
        if (averageExpense > 0L) {
            val avgY = (chartHeight - ((averageExpense.toDouble() / maxVal.toDouble()) * (chartHeight - 4.dp.toPx())).toFloat())
                .coerceIn(2.dp.toPx(), chartHeight - 2.dp.toPx())
            drawLine(
                color = primaryColor.copy(alpha = 0.35f),
                start = Offset(0f, avgY),
                end = Offset(size.width, avgY),
                strokeWidth = 1.dp.toPx(),
            )
        }

        bars.forEachIndexed { index, item ->
            val isToday = index == bars.lastIndex
            val centerX = slotWidth * index + slotWidth / 2f
            val barHeight = if (item.expense > 0L) {
                ((item.expense.toDouble() / maxVal.toDouble()) * (chartHeight - 4.dp.toPx()))
                    .toFloat()
                    .coerceAtLeast(4.dp.toPx())
            } else {
                2.5.dp.toPx()
            }
            val barColor = when {
                item.expense == 0L -> trackColor.copy(alpha = 0.55f)
                isToday -> extendedColors.expenseRed
                else -> primaryColor.copy(alpha = 0.52f)
            }
            drawRoundRect(
                color = barColor,
                topLeft = Offset(
                    x = centerX - barWidth / 2f,
                    y = chartHeight - barHeight,
                ),
                size = Size(barWidth, barHeight),
                cornerRadius = cornerRadius,
            )
        }
    }
}

/**
 * Animated, interactive Donut Chart crafted for the Home dashboard (120Hz Canvas).
 * Features smooth entrance sweep animation, outer glow halo on the selected slice,
 * crisp slice gaps, and tap-to-inspect center readout.
 */
@Composable
fun HomeAnimatedDonutChart(
    slices: List<DonutSliceData>,
    totalAmount: Long,
    totalCategoryCount: Int,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
    selectedCategoryId: Long?,
    onSliceTap: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    chartSize: androidx.compose.ui.unit.Dp = 154.dp,
) {
    val haptic = LocalHapticFeedback.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val innerHaloColor = MaterialTheme.colorScheme.outlineVariant
    val selectedSlice = slices.firstOrNull { it.categoryId == selectedCategoryId }

    val sweepProgress = remember { Animatable(0f) }
    LaunchedEffect(slices.size, totalAmount) {
        if (totalAmount > 0L && slices.isNotEmpty()) {
            sweepProgress.snapTo(0f)
            sweepProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing),
            )
        } else {
            sweepProgress.snapTo(1f)
        }
    }

    Box(
        modifier = modifier.size(chartSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(chartSize)
                .pointerInput(slices, totalAmount) {
                    detectTapGestures { offset ->
                        if (slices.isEmpty() || totalAmount <= 0L) return@detectTapGestures
                        val centerX = size.width / 2f
                        val centerY = size.height / 2f
                        val dx = offset.x - centerX
                        val dy = offset.y - centerY
                        val radius = hypot(dx, dy)
                        val maxRadius = minOf(centerX, centerY)
                        val innerRadius = maxRadius * 0.48f

                        // Tapping inside the donut hole resets selection to total
                        if (radius < innerRadius) {
                            if (selectedCategoryId != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSliceTap(null)
                            }
                            return@detectTapGestures
                        }
                        if (radius > maxRadius) return@detectTapGestures

                        var angleDeg = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat() + 90f
                        if (angleDeg < 0f) angleDeg += 360f

                        var cumulative = 0f
                        for (slice in slices) {
                            val sweep = slice.percentage * 360f
                            if (angleDeg >= cumulative && angleDeg <= cumulative + sweep) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSliceTap(slice.categoryId)
                                break
                            }
                            cumulative += sweep
                        }
                    }
                },
        ) {
            val baseStroke = 19.dp.toPx()
            val selectedStroke = 23.dp.toPx()
            val glowStroke = 31.dp.toPx()
            val pad = glowStroke / 2f + 2.dp.toPx()
            val diameter = minOf(size.width, size.height) - pad * 2f
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            // Soft ring track
            drawArc(
                color = trackColor.copy(alpha = 0.72f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = baseStroke, cap = StrokeCap.Butt),
            )

            // Crisp inner precision accent ring
            drawCircle(
                color = innerHaloColor.copy(alpha = 0.45f),
                radius = diameter / 2f - baseStroke / 2f - 4.dp.toPx(),
                style = Stroke(width = 1.dp.toPx()),
            )

            if (slices.isNotEmpty() && totalAmount > 0L) {
                val animatedTotalDegrees = 360f * sweepProgress.value
                var startAngle = -90f
                val gapDeg = if (slices.size > 1) 2.4f else 0f

                for (slice in slices) {
                    val rawSweep = slice.percentage * animatedTotalDegrees
                    if (rawSweep <= 0.1f) continue
                    val sweep = (rawSweep - gapDeg).coerceAtLeast(1.2f)
                    val isSelected = slice.categoryId == selectedCategoryId
                    val alpha = if (selectedCategoryId == null || isSelected) 1f else 0.30f

                    if (isSelected) {
                        // Subtle colored glow halo behind the selected slice
                        drawArc(
                            color = slice.color.copy(alpha = 0.22f),
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = glowStroke, cap = StrokeCap.Butt),
                        )
                    }

                    drawArc(
                        color = slice.color.copy(alpha = alpha),
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(
                            width = if (isSelected) selectedStroke else baseStroke,
                            cap = StrokeCap.Butt,
                        ),
                    )
                    startAngle += rawSweep
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            Text(
                text = selectedSlice?.label ?: stringResource(R.string.home_donut_center_total),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            MoneyText(
                amountMinorUnits = selectedSlice?.amount ?: totalAmount,
                currencyCode = currencyCode,
                isHidden = isPrivacyModeEnabled,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            if (selectedSlice != null) {
                Surface(
                    color = selectedSlice.color.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = "${(selectedSlice.percentage * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                        ),
                        color = selectedSlice.color,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                    )
                }
            } else if (totalCategoryCount > 0) {
                Text(
                    text = stringResource(R.string.home_donut_categories_count, totalCategoryCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
    }
}


