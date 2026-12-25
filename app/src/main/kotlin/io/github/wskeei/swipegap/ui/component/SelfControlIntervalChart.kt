package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.R
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.util.SelfControlInsightWindowPolicy
import io.github.wskeei.swipegap.util.SelfControlIntervalPolicy
import io.github.wskeei.swipegap.util.UsageRequestRhythmPolicy
import kotlin.math.max

/**
 * Pure 2D Liquid Glass rounded-bar chart used by request and interception overlays.
 * Highlights the current event bar, draws an optional average baseline, and supports
 * tap-to-inspect while keeping full TalkBack semantic summaries.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelfControlWindowChart(
    points: List<SelfControlInsightChartPoint>,
    metric: SelfControlInsightWindowPolicy.Metric,
    semanticSummary: String,
    currentPointLabel: String? = null,
    currentPointValue: String? = null,
    aggregationLabel: String? = null,
    averageValue: Double? = null,
    onPointSelected: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return

    val palette = LocalLiquidGlassPalette.current
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    val defaultSelectedIndex = remember(points) {
        points.indexOfFirst { it.isCurrent }.takeIf { it >= 0 } ?: points.lastIndex
    }
    var inspectedIndex by remember(points, metric) {
        mutableIntStateOf(defaultSelectedIndex)
    }
    val safeInspectedIndex = inspectedIndex.coerceIn(0, points.lastIndex)
    val inspectedPoint = points[safeInspectedIndex]

    fun inspect(index: Int): Boolean {
        if (index !in points.indices || index == inspectedIndex) return false
        inspectedIndex = index
        onPointSelected?.invoke()
        return true
    }

    val maxDataValue = remember(points, averageValue) {
        val peakPoint = points.maxOf { it.value }.coerceAtLeast(0.0)
        val peak = max(peakPoint, (averageValue ?: 0.0).coerceAtLeast(0.0))
        if (peak <= 0.0) 1.0 else peak
    }
    val midValue = maxDataValue * 0.5
    val maxAxisLabel = remember(maxDataValue, metric) { formatChartAxisTick(maxDataValue, metric) }
    val midAxisLabel = remember(midValue, metric) { formatChartAxisTick(midValue, metric) }

    val primaryColor = cs.primary
    val currentHighlightColor = overlaySemanticPositiveColor()
    val averageLineColor = overlaySemanticWarningColor()
    val gridColor = cs.outlineVariant.copy(alpha = if (palette.isDark) 0.35f else 0.48f)

    val visibleAxisIndices = remember(points.size) {
        when {
            points.size <= 3 -> points.indices.toList()
            else -> listOf(0, points.size / 2, points.lastIndex).distinct()
        }
    }
    val compactAxisLabels = remember(points) {
        compactChartAxisLabels(points.map { it.label })
    }
    val xAxisLabelStyle = MaterialTheme.typography.labelSmall.copy(
        fontFeatureSettings = "tnum",
        color = cs.onSurfaceVariant.copy(alpha = 0.82f),
    )
    val xAxisLabelHeightDp = remember(xAxisLabelStyle, density) {
        val sampleH = textMeasurer.measure("00:00", style = xAxisLabelStyle, maxLines = 1).size.height
        with(density) { sampleH.toDp() } + 6.dp
    }

    val chartShape = RoundedCornerShape(14.dp)
    val chartSurfaceColor = if (palette.isDark) {
        Color.White.copy(alpha = 0.04f)
    } else {
        Color.White.copy(alpha = 0.65f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(chartShape)
            .background(chartSurfaceColor)
            .border(0.5.dp, palette.cardHairlineBorder, chartShape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .semantics {
                contentDescription = listOfNotNull(
                    semanticSummary,
                    currentPointLabel?.let { app.getString(R.string.i18n_overlay_current_time_bucket, it) },
                    currentPointValue?.let { app.getString(R.string.i18n_overlay_current_value, it) },
                    aggregationLabel ?: app.getString(R.string.i18n_overlay_the_chart_shows_each_valid_observation),
                ).joinToString("；")
            },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Interactive inspected bar readout + average legend (independently wrapping so values never clip)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (inspectedPoint.isCurrent) currentHighlightColor else primaryColor),
                )
                Text(
                    text = inspectedPoint.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                )
                Text(
                    text = SelfControlInsightPresentation.formatValue(inspectedPoint.value, metric),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = cs.onSurface,
                )
                if (inspectedPoint.isCurrent) {
                    val (bg, fg) = overlaySemanticPositiveContainer()
                    OverlayStatusPill(
                        text = app.getString(R.string.i18n_overlay_current),
                        containerColor = bg,
                        contentColor = fg,
                    )
                } else if (inspectedPoint.sampleCount > 1) {
                    Text(
                        text = app.getString(R.string.i18n_overlay_mean_of, inspectedPoint.sampleCount.toString()),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
            if (averageValue != null && averageValue > 0.0) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 12.dp, height = 2.dp)
                            .clip(CircleShape)
                            .background(averageLineColor),
                    )
                    Text(
                        text = app.getString(R.string.i18n_overlay_mean, SelfControlInsightPresentation.formatValue(averageValue, metric)),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }

        // Chart canvas + left Y-axis ticks + aligned X-axis ticks sharing exact plot bounds
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.height(112.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = maxAxisLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                )
                Text(
                    text = midAxisLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                )
                Text(
                    text = "0",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant.copy(alpha = 0.65f),
                    maxLines = 1,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .semantics {
                            stateDescription = inspectedPoint.label + "：" +
                                SelfControlInsightPresentation.formatValue(inspectedPoint.value, metric)
                            customActions = buildList {
                                if (safeInspectedIndex > 0) add(CustomAccessibilityAction(app.getString(R.string.i18n_overlay_previous_item)) { inspect(safeInspectedIndex - 1) })
                                if (safeInspectedIndex < points.lastIndex) add(CustomAccessibilityAction(app.getString(R.string.i18n_overlay_next_item)) { inspect(safeInspectedIndex + 1) })
                            }
                        }
                        .onKeyEvent {
                            if (it.type != KeyEventType.KeyDown) false
                            else when (it.key) {
                                Key.DirectionLeft -> inspect(safeInspectedIndex - 1)
                                Key.DirectionRight -> inspect(safeInspectedIndex + 1)
                                else -> false
                            }
                        }
                        .focusable()
                        .pointerInput(points, metric, onPointSelected) {
                            detectTapGestures { offset ->
                                if (size.width <= 0 || points.isEmpty()) return@detectTapGestures
                                val tapped = ((offset.x / size.width.toFloat()) * points.size)
                                    .toInt()
                                    .coerceIn(0, points.lastIndex)
                                if (tapped != inspectedIndex) {
                                    LiquidGlassHaptics.segmentTick(view)
                                    inspectedIndex = tapped
                                }
                                onPointSelected?.invoke()
                            }
                        }
                        .drawWithCache {
                            val topInset = 8.dp.toPx()
                            val bottomInset = 4.dp.toPx()
                            val plotHeight = (size.height - topInset - bottomInset).coerceAtLeast(1f)
                            val baselineY = size.height - bottomInset

                            // Horizontal grid lines (top, mid, baseline)
                            val dashGrid = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                            val slotWidth = size.width / points.size.toFloat()
                            val maxBarWidth = 22.dp.toPx()
                            val barWidth = (slotWidth * 0.58f).coerceIn(4.dp.toPx(), maxBarWidth)
                            val cornerRadius = CornerRadius(
                                x = (barWidth * 0.42f).coerceAtMost(7.dp.toPx()),
                                y = (barWidth * 0.42f).coerceAtMost(7.dp.toPx()),
                            )

                            val bars = points.mapIndexed { index, point ->
                                val normalized = (point.value / maxDataValue).toFloat().coerceIn(0f, 1f)
                                val barHeight = max(plotHeight * normalized, if (point.value > 0.0) 4.dp.toPx() else 2.dp.toPx())
                                val centerX = slotWidth * (index + 0.5f)
                                val left = centerX - barWidth * 0.5f
                                val top = baselineY - barHeight

                                val isSelected = index == safeInspectedIndex
                                val barTint = when {
                                    point.isCurrent -> currentHighlightColor
                                    isSelected -> primaryColor
                                    else -> primaryColor.copy(alpha = if (palette.isDark) 0.48f else 0.42f)
                                }
                                val barBrush = Brush.verticalGradient(
                                    colors = listOf(
                                        barTint,
                                        barTint.copy(alpha = (barTint.alpha * 0.68f).coerceAtLeast(0.24f)),
                                    ),
                                    startY = top,
                                    endY = baselineY,
                                )

                                Triple(Offset(left, top), Size(barWidth, barHeight), barBrush)
                            }
                            val averageDash = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                            onDrawBehind {
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, topInset),
                                    end = Offset(size.width, topInset),
                                    strokeWidth = 1f,
                                    pathEffect = dashGrid,
                                )
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, topInset + plotHeight * 0.5f),
                                    end = Offset(size.width, topInset + plotHeight * 0.5f),
                                    strokeWidth = 1f,
                                    pathEffect = dashGrid,
                                )
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, baselineY),
                                    end = Offset(size.width, baselineY),
                                    strokeWidth = 1.2f,
                                )

                                points.forEachIndexed { index, point ->
                                    val (position, barSize, barBrush) = bars[index]
                                    val isSelected = index == safeInspectedIndex
                                    val centerX = position.x + barWidth * 0.5f
                                    val top = position.y
                                    drawRoundRect(
                                        brush = barBrush,
                                        topLeft = position,
                                        size = barSize,
                                        cornerRadius = cornerRadius,
                                    )

                                    if (point.isCurrent || isSelected) {
                                        drawCircle(
                                            color = if (point.isCurrent) currentHighlightColor else primaryColor,
                                            radius = 2.6.dp.toPx(),
                                            center = Offset(centerX, (top - 4.5.dp.toPx()).coerceAtLeast(3.dp.toPx())),
                                        )
                                    }
                                }

                                // Average dashed reference line
                                if (averageValue != null && averageValue > 0.0) {
                                    val avgFraction = (averageValue / maxDataValue).toFloat().coerceIn(0f, 1f)
                                    val avgY = baselineY - plotHeight * avgFraction
                                    drawLine(
                                        color = averageLineColor.copy(alpha = 0.85f),
                                        start = Offset(0f, avgY),
                                        end = Offset(size.width, avgY),
                                        strokeWidth = 1.6.dp.toPx(),
                                        pathEffect = averageDash,
                                    )
                                }
                            }
                        },
                )

                // Aligned X-axis labels drawn directly at bar-center coordinates with collision checking
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(xAxisLabelHeightDp)
                        .semantics {
                            contentDescription = visibleAxisIndices.map { points[it].label }.joinToString(", ")
                        }
                        .drawWithCache {
                            val slotWidth = size.width / points.size.toFloat()
                            val minGapPx = 6.dp.toPx()
                            val measuredLabels = visibleAxisIndices.map { idx ->
                                val raw = compactAxisLabels.getOrElse(idx) { points[idx].label }
                                val layout = textMeasurer.measure(raw, style = xAxisLabelStyle, maxLines = 1)
                                val centerX = slotWidth * (idx + 0.5f)
                                val x = (centerX - layout.size.width / 2f)
                                    .coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
                                Triple(idx, layout, x)
                            }
                            // Keep first and last where possible; drop middle label if it collides with neighbors.
                            val placed = mutableListOf<Pair<androidx.compose.ui.text.TextLayoutResult, Float>>()
                            if (measuredLabels.size == 3) {
                                val first = measuredLabels[0]
                                val mid = measuredLabels[1]
                                val last = measuredLabels[2]
                                val firstRight = first.third + first.second.size.width
                                val lastLeft = last.third
                                val midLeft = mid.third
                                val midRight = mid.third + mid.second.size.width
                                placed.add(first.second to first.third)
                                if (midLeft >= firstRight + minGapPx && midRight + minGapPx <= lastLeft) {
                                    placed.add(mid.second to mid.third)
                                }
                                if (lastLeft >= firstRight + minGapPx) {
                                    placed.add(last.second to last.third)
                                }
                            } else {
                                var lastRight = Float.NEGATIVE_INFINITY
                                measuredLabels.forEach { (_, layout, x) ->
                                    if (x >= lastRight + minGapPx || placed.isEmpty()) {
                                        placed.add(layout to x)
                                        lastRight = x + layout.size.width
                                    }
                                }
                            }
                            val topOffset = 4.dp.toPx()
                            onDrawBehind {
                                placed.forEach { (layout, x) ->
                                    drawText(layout, topLeft = Offset(x, topOffset))
                                }
                            }
                        },
                )
            }
        }
    }
}

private fun compactChartAxisLabels(rawLabels: List<String>): List<String> {
    if (rawLabels.isEmpty()) return rawLabels
    val parsed = rawLabels.map { it.trim().split(' ', limit = 2) }
    val allHaveDateAndTime = parsed.all { it.size == 2 }
    if (!allHaveDateAndTime) return rawLabels
    val distinctDates = parsed.map { it[0] }.distinct()
    // Same date -> show concise HH:mm on the axis (full timestamp stays in the inspected readout).
    // Multiple dates -> show MM-dd on the axis to prevent crowding.
    return if (distinctDates.size == 1) {
        parsed.map { it[1] }
    } else {
        parsed.map { it[0] }
    }
}

private fun formatChartAxisTick(
    value: Double,
    metric: SelfControlInsightWindowPolicy.Metric,
): String = when (metric) {
    SelfControlInsightWindowPolicy.Metric.INTERVAL -> {
        val unit = SelfControlIntervalPolicy.chooseAxisUnit(value.toLong().coerceAtLeast(1L))
        SelfControlIntervalPolicy.formatAxisValue(value.toLong(), unit)
    }

    SelfControlInsightWindowPolicy.Metric.USAGE_RATIO ->
        "${UsageRequestRhythmPolicy.formatRatio(value) ?: "—"}×"
}
