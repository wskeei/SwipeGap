package io.github.wskeei.swipegap.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.SleepEstimateSource
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import kotlin.math.ceil

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SleepInteractiveChartCard(
    chart: SleepChartPresentation,
    mode: SleepChartMode,
    palette: SleepVisualPalette,
    onModeChange: (SleepChartMode) -> Unit,
    onEditRow: (SleepDayPresentation) -> Unit,
) {
    val homeResources = LocalResources.current
    val scopeKey = "${chart.range.name}_${chart.bars.firstOrNull()?.row?.day?.wakeDate}_${chart.bars.lastOrNull()?.row?.day?.wakeDate}"
    var selectedIndex by rememberSaveable(scopeKey) { mutableIntStateOf(-1) }

    val defaultIndex = remember(chart.bars) {
        chart.bars.indexOfLast { it.hasRecord }.takeIf { it >= 0 } ?: chart.bars.lastIndex
    }
    val effectiveIndex = if (selectedIndex in chart.bars.indices) selectedIndex else defaultIndex
    val selectedBar = chart.bars.getOrNull(effectiveIndex)

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val modes = SleepChartMode.entries
            val chartHeaderFontScale = LocalDensity.current.fontScale
            val chartTitle = if (mode == SleepChartMode.SCHEDULE) {
                homeResources.getString(R.string.sleep_chart_schedule_title)
            } else {
                homeResources.getString(R.string.sleep_chart_duration_title)
            }
            val modeSelector: @Composable (Modifier) -> Unit = { mod ->
                Box(modifier = mod) {
                    LiquidGlassSegmentedControl(
                        items = modes,
                        selectedIndex = modes.indexOf(mode).coerceAtLeast(0),
                        labelProvider = { m ->
                            when (m) {
                                SleepChartMode.SCHEDULE -> homeResources.getString(R.string.sleep_chart_mode_schedule)
                                SleepChartMode.DURATION -> homeResources.getString(R.string.sleep_chart_mode_duration)
                            }
                        },
                        onSelect = { _, m -> onModeChange(m) },
                    )
                }
            }
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth < 340.dp || chartHeaderFontScale >= 1.25f) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = chartTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        modeSelector(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = chartTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        modeSelector(Modifier.width(172.dp))
                    }
                }
            }

            if (!chart.hasAnyRecord) {
                Text(
                    text = homeResources.getString(R.string.sleep_chart_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics {
                        contentDescription = if (mode == SleepChartMode.SCHEDULE) {
                            chart.scheduleSemanticSummary
                        } else {
                            chart.durationSemanticSummary
                        }
                    },
                )
            } else {
                // Apple-style floating inspector strip for the selected day
                if (selectedBar != null) {
                    SleepChartInspectorStrip(
                        bar = selectedBar,
                        palette = palette,
                        onEdit = { onEditRow(selectedBar.row) },
                    )
                }

                AnimatedContent(
                    targetState = mode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "sleep_chart_mode",
                ) { activeMode ->
                    if (activeMode == SleepChartMode.SCHEDULE) {
                        SleepScheduleRangeCanvas(
                            chart = chart,
                            selectedIndex = effectiveIndex,
                            palette = palette,
                            onSelectIndex = { selectedIndex = it },
                        )
                    } else {
                        SleepDurationBarCanvas(
                            chart = chart,
                            selectedIndex = effectiveIndex,
                            palette = palette,
                            onSelectIndex = { selectedIndex = it },
                        )
                    }
                }

                // Legend row
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ChartLegendDot(
                        color = palette.bedtime,
                        label = homeResources.getString(R.string.sleep_chart_legend_auto),
                    )
                    ChartLegendDot(
                        color = palette.manual,
                        label = homeResources.getString(R.string.sleep_chart_legend_manual),
                    )
                    if (chart.targetDurationMinutes != null) {
                        ChartLegendDash(
                            color = palette.goal,
                            label = homeResources.getString(R.string.sleep_chart_legend_goal),
                        )
                    }
                    if (mode == SleepChartMode.DURATION && chart.avgDurationMinutes != null) {
                        ChartLegendDash(
                            color = palette.wake,
                            label = homeResources.getString(R.string.sleep_chart_legend_avg),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepChartInspectorStrip(
    bar: SleepScheduleBar,
    palette: SleepVisualPalette,
    onEdit: () -> Unit,
) {
    val homeResources = LocalResources.current
    val row = bar.row
    val isManual = row.day.source == SleepEstimateSource.MANUAL

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (row.minutes == null) {
                    Text(
                        text = homeResources.getString(
                            R.string.sleep_inspector_missing,
                            "${row.dateLabel} · ${row.weekdayLabel}",
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isManual) palette.manual else palette.bedtime),
                        )
                        Text(
                            text = "${row.dateLabel} · ${row.weekdayLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = sleepCompactDurationLabel(row.minutes),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = homeResources.getString(
                            R.string.sleep_inspector_time_range,
                            row.bedtimeClockLabel ?: "--:--",
                            row.wakeClockLabel ?: "--:--",
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onEdit),
            ) {
                Text(
                    text = if (row.minutes == null) {
                        homeResources.getString(R.string.sleep_inspector_add)
                    } else {
                        homeResources.getString(R.string.sleep_inspector_edit)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun SleepScheduleRangeCanvas(
    chart: SleepChartPresentation,
    selectedIndex: Int,
    palette: SleepVisualPalette,
    onSelectIndex: (Int) -> Unit,
) {
    val view = LocalView.current
    val textMeasurer = rememberTextMeasurer()
    val outline = MaterialTheme.colorScheme.outlineVariant
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surfaceLow = MaterialTheme.colorScheme.surfaceContainerHighest
    val axisLabelStyle = TextStyle(
        color = onSurfaceVariant,
        fontSize = 10.sp,
        fontFeatureSettings = "tnum",
    )
    val selectedAxisStyle = TextStyle(
        color = onSurface,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    )

    val bars = chart.bars
    val count = bars.size.coerceAtLeast(1)
    val density = LocalDensity.current
    val dynamicLeftPadPx = remember(chart.scheduleTickMinutes, axisLabelStyle, density) {
        val maxYWidth = chart.scheduleTickMinutes.maxOfOrNull {
            textMeasurer.measure(sleepMinuteOfDayLabel(it), axisLabelStyle).size.width.toFloat()
        } ?: 0f
        maxOf(with(density) { 42.dp.toPx() }, maxYWidth + with(density) { 8.dp.toPx() })
    }
    val dynamicBottomPadPx = remember(axisLabelStyle, density) {
        val labelH = textMeasurer.measure("12/31", axisLabelStyle).size.height.toFloat()
        maxOf(with(density) { 24.dp.toPx() }, labelH + with(density) { 10.dp.toPx() })
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(212.dp)
            .semantics { contentDescription = chart.scheduleSemanticSummary }
            .pointerInput(bars, dynamicLeftPadPx) {
                val leftPad = dynamicLeftPadPx
                val rightPad = 8.dp.toPx()
                fun resolveIdx(x: Float): Int {
                    val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val slotW = plotW / count
                    return ((x - leftPad) / slotW).toInt().coerceIn(0, bars.lastIndex)
                }
                detectTapGestures { offset ->
                    if (bars.isNotEmpty()) {
                        val idx = resolveIdx(offset.x)
                        if (idx != selectedIndex) {
                            LiquidGlassHaptics.segmentTick(view)
                            onSelectIndex(idx)
                        }
                    }
                }
            }
            .pointerInput(bars, dynamicLeftPadPx) {
                val leftPad = dynamicLeftPadPx
                val rightPad = 8.dp.toPx()
                fun resolveIdx(x: Float): Int {
                    val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val slotW = plotW / count
                    return ((x - leftPad) / slotW).toInt().coerceIn(0, bars.lastIndex)
                }
                detectDragGestures { change, _ ->
                    if (bars.isNotEmpty()) {
                        change.consume()
                        val idx = resolveIdx(change.position.x)
                        if (idx != selectedIndex) {
                            LiquidGlassHaptics.segmentTick(view)
                            onSelectIndex(idx)
                        }
                    }
                }
            },
    ) {
        val leftPad = dynamicLeftPadPx
        val rightPad = 8.dp.toPx()
        val topPad = 10.dp.toPx()
        val bottomPad = dynamicBottomPadPx
        val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val minMin = chart.scheduleMinMinute.toFloat()
        val maxMin = chart.scheduleMaxMinute.toFloat()
        val span = (maxMin - minMin).coerceAtLeast(60f)

        fun yFor(offsetMin: Float): Float =
            topPad + ((offsetMin - minMin) / span).coerceIn(0f, 1f) * plotH

        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

        // Goal band & reference lines (Apple Health style)
        if (chart.targetBedtimeOffset != null && chart.targetWakeOffset != null) {
            val goalTop = yFor(chart.targetBedtimeOffset)
            val goalBottom = yFor(chart.targetWakeOffset)
            drawRect(
                color = palette.goalBand,
                topLeft = Offset(leftPad, goalTop),
                size = Size(plotW, (goalBottom - goalTop).coerceAtLeast(1f)),
            )
            drawLine(
                color = palette.goal.copy(alpha = 0.65f),
                start = Offset(leftPad, goalTop),
                end = Offset(size.width - rightPad, goalTop),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = dash,
            )
            drawLine(
                color = palette.goal.copy(alpha = 0.65f),
                start = Offset(leftPad, goalBottom),
                end = Offset(size.width - rightPad, goalBottom),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = dash,
            )
        }

        // Horizontal Y-axis clock gridlines & labels
        chart.scheduleTickMinutes.forEach { tickMin ->
            val y = yFor(tickMin.toFloat())
            val isMidnight = Math.floorMod(tickMin, 1440) == 0
            drawLine(
                color = outline.copy(alpha = if (isMidnight) 0.72f else 0.40f),
                start = Offset(leftPad, y),
                end = Offset(size.width - rightPad, y),
                strokeWidth = if (isMidnight) 1.1.dp.toPx() else 0.8.dp.toPx(),
                pathEffect = if (isMidnight) null else dash,
            )
            val measured = textMeasurer.measure(sleepMinuteOfDayLabel(tickMin), axisLabelStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = (leftPad - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                    y = (y - measured.size.height / 2f).coerceIn(0f, size.height - bottomPad),
                ),
            )
        }

        val slotW = plotW / count
        val barWidth = when {
            count <= 7 -> (slotW * 0.42f).coerceIn(10.dp.toPx(), 20.dp.toPx())
            count <= 14 -> (slotW * 0.52f).coerceIn(6.dp.toPx(), 13.dp.toPx())
            count <= 30 -> (slotW * 0.62f).coerceIn(3.5.dp.toPx(), 8.dp.toPx())
            else -> (slotW * 0.72f).coerceIn(2.dp.toPx(), 4.dp.toPx())
        }
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

        // Selected column subtle highlight
        if (selectedIndex in bars.indices) {
            val cx = leftPad + slotW * (selectedIndex + 0.5f)
            drawRoundRect(
                color = surfaceLow.copy(alpha = 0.55f),
                topLeft = Offset(cx - slotW * 0.42f, topPad),
                size = Size(slotW * 0.84f, plotH),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
            )
        }

        // Draw floating sleep schedule capsules
        bars.forEachIndexed { index, bar ->
            val cx = leftPad + slotW * (index + 0.5f)
            val isSelected = index == selectedIndex
            val bed = bar.bedtimeOffsetMinutes
            val wake = bar.wakeOffsetMinutes
            if (bed != null && wake != null) {
                val topY = yFor(bed)
                val bottomY = yFor(wake)
                val barH = (bottomY - topY).coerceAtLeast(barWidth)
                val isManual = bar.row.day.source == SleepEstimateSource.MANUAL
                val brush = if (isManual) {
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.manual.copy(alpha = if (isSelected) 1f else 0.85f),
                            palette.bedtime.copy(alpha = if (isSelected) 0.95f else 0.75f),
                        ),
                        startY = topY,
                        endY = topY + barH,
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.bedtime.copy(alpha = if (isSelected) 1f else 0.85f),
                            palette.wake.copy(alpha = if (isSelected) 1f else 0.85f),
                        ),
                        startY = topY,
                        endY = topY + barH,
                    )
                }
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(cx - barWidth / 2f, topY),
                    size = Size(barWidth, barH),
                    cornerRadius = radius,
                )
                if (isSelected) {
                    drawRoundRect(
                        color = onSurface.copy(alpha = 0.35f),
                        topLeft = Offset(cx - barWidth / 2f - 1.dp.toPx(), topY - 1.dp.toPx()),
                        size = Size(barWidth + 2.dp.toPx(), barH + 2.dp.toPx()),
                        cornerRadius = CornerRadius(barWidth / 2f + 1.dp.toPx(), barWidth / 2f + 1.dp.toPx()),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
            } else if (count <= 14) {
                // Subtle empty slot dot for missing days in 7D/14D view
                drawCircle(
                    color = outline.copy(alpha = 0.45f),
                    radius = 2.dp.toPx(),
                    center = Offset(cx, topPad + plotH / 2f),
                )
            }
        }

        // X-axis date/weekday labels with smart non-overlapping stride + collision check
        val maxLabels = if (count <= 7) 7 else 5
        val stride = if (count <= maxLabels) 1 else ceil((count - 1).toFloat() / (maxLabels - 1)).toInt()
        val minGapPx = 6.dp.toPx()
        var lastLabelRight = Float.NEGATIVE_INFINITY
        bars.forEachIndexed { index, bar ->
            val showLabel = index == 0 || index == bars.lastIndex || (index % stride == 0 && bars.lastIndex - index >= stride / 2)
            if (showLabel) {
                val style = if (index == selectedIndex) selectedAxisStyle else axisLabelStyle
                val measured = textMeasurer.measure(bar.shortAxisLabel, style)
                val cx = leftPad + slotW * (index + 0.5f)
                val x = (cx - measured.size.width / 2f).coerceIn(leftPad, (size.width - rightPad - measured.size.width).coerceAtLeast(leftPad))
                if (x >= lastLabelRight + minGapPx || lastLabelRight == Float.NEGATIVE_INFINITY) {
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(x, size.height - bottomPad + 6.dp.toPx()),
                    )
                    lastLabelRight = x + measured.size.width
                }
            }
        }
    }
}

@Composable
private fun SleepDurationBarCanvas(
    chart: SleepChartPresentation,
    selectedIndex: Int,
    palette: SleepVisualPalette,
    onSelectIndex: (Int) -> Unit,
) {
    val view = LocalView.current
    val textMeasurer = rememberTextMeasurer()
    val outline = MaterialTheme.colorScheme.outlineVariant
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surfaceLow = MaterialTheme.colorScheme.surfaceContainerHighest
    val axisLabelStyle = TextStyle(
        color = onSurfaceVariant,
        fontSize = 10.sp,
        fontFeatureSettings = "tnum",
    )
    val selectedAxisStyle = TextStyle(
        color = onSurface,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    )

    val bars = chart.bars
    val count = bars.size.coerceAtLeast(1)
    val density = LocalDensity.current
    val dynamicLeftPadPx = remember(chart.durationTickHours, axisLabelStyle, density) {
        val maxYWidth = chart.durationTickHours.maxOfOrNull {
            textMeasurer.measure("${it}h", axisLabelStyle).size.width.toFloat()
        } ?: 0f
        maxOf(with(density) { 34.dp.toPx() }, maxYWidth + with(density) { 8.dp.toPx() })
    }
    val dynamicBottomPadPx = remember(axisLabelStyle, density) {
        val labelH = textMeasurer.measure("12/31", axisLabelStyle).size.height.toFloat()
        maxOf(with(density) { 24.dp.toPx() }, labelH + with(density) { 10.dp.toPx() })
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(212.dp)
            .semantics { contentDescription = chart.durationSemanticSummary }
            .pointerInput(bars, dynamicLeftPadPx) {
                val leftPad = dynamicLeftPadPx
                val rightPad = 8.dp.toPx()
                fun resolveIdx(x: Float): Int {
                    val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val slotW = plotW / count
                    return ((x - leftPad) / slotW).toInt().coerceIn(0, bars.lastIndex)
                }
                detectTapGestures { offset ->
                    if (bars.isNotEmpty()) {
                        val idx = resolveIdx(offset.x)
                        if (idx != selectedIndex) {
                            LiquidGlassHaptics.segmentTick(view)
                            onSelectIndex(idx)
                        }
                    }
                }
            }
            .pointerInput(bars, dynamicLeftPadPx) {
                val leftPad = dynamicLeftPadPx
                val rightPad = 8.dp.toPx()
                fun resolveIdx(x: Float): Int {
                    val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val slotW = plotW / count
                    return ((x - leftPad) / slotW).toInt().coerceIn(0, bars.lastIndex)
                }
                detectDragGestures { change, _ ->
                    if (bars.isNotEmpty()) {
                        change.consume()
                        val idx = resolveIdx(change.position.x)
                        if (idx != selectedIndex) {
                            LiquidGlassHaptics.segmentTick(view)
                            onSelectIndex(idx)
                        }
                    }
                }
            },
    ) {
        val leftPad = dynamicLeftPadPx
        val rightPad = 8.dp.toPx()
        val topPad = 10.dp.toPx()
        val bottomPad = dynamicBottomPadPx
        val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val maxMin = chart.durationMaxMinutes.toFloat().coerceAtLeast(60f)

        fun yForMinutes(minutes: Float): Float =
            topPad + (1f - (minutes / maxMin).coerceIn(0f, 1f)) * plotH

        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

        // Horizontal Y-axis hour ticks
        chart.durationTickHours.forEach { hr ->
            val y = yForMinutes(hr * 60f)
            drawLine(
                color = outline.copy(alpha = if (hr == 0) 0.72f else 0.40f),
                start = Offset(leftPad, y),
                end = Offset(size.width - rightPad, y),
                strokeWidth = if (hr == 0) 1.1.dp.toPx() else 0.8.dp.toPx(),
                pathEffect = if (hr == 0) null else dash,
            )
            val measured = textMeasurer.measure("${hr}h", axisLabelStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = (leftPad - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                    y = (y - measured.size.height / 2f).coerceIn(0f, size.height - bottomPad),
                ),
            )
        }

        val slotW = plotW / count
        val barWidth = when {
            count <= 7 -> (slotW * 0.44f).coerceIn(10.dp.toPx(), 22.dp.toPx())
            count <= 14 -> (slotW * 0.54f).coerceIn(6.dp.toPx(), 14.dp.toPx())
            count <= 30 -> (slotW * 0.64f).coerceIn(3.5.dp.toPx(), 8.dp.toPx())
            else -> (slotW * 0.74f).coerceIn(2.dp.toPx(), 4.dp.toPx())
        }
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

        if (selectedIndex in bars.indices) {
            val cx = leftPad + slotW * (selectedIndex + 0.5f)
            drawRoundRect(
                color = surfaceLow.copy(alpha = 0.55f),
                topLeft = Offset(cx - slotW * 0.42f, topPad),
                size = Size(slotW * 0.84f, plotH),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
            )
        }

        // Bars
        val baselineY = yForMinutes(0f)
        bars.forEachIndexed { index, bar ->
            val minutes = bar.row.minutes ?: return@forEachIndexed
            val cx = leftPad + slotW * (index + 0.5f)
            val isSelected = index == selectedIndex
            val topY = yForMinutes(minutes.toFloat())
            val barH = (baselineY - topY).coerceAtLeast(3.dp.toPx())
            val baseColor = when {
                bar.row.day.source == SleepEstimateSource.MANUAL -> palette.manual
                bar.row.meetsGoal == true -> palette.goal
                else -> palette.bedtime
            }
            drawRoundRect(
                color = baseColor.copy(alpha = if (isSelected) 1f else 0.78f),
                topLeft = Offset(cx - barWidth / 2f, topY),
                size = Size(barWidth, barH),
                cornerRadius = radius,
            )
        }

        // Average duration reference line
        chart.avgDurationMinutes?.let { avg ->
            val y = yForMinutes(avg.toFloat())
            drawLine(
                color = palette.wake.copy(alpha = 0.85f),
                start = Offset(leftPad, y),
                end = Offset(size.width - rightPad, y),
                strokeWidth = 1.4.dp.toPx(),
                pathEffect = dash,
            )
        }

        // Goal duration reference line
        chart.targetDurationMinutes?.let { target ->
            val y = yForMinutes(target.toFloat())
            drawLine(
                color = palette.goal.copy(alpha = 0.85f),
                start = Offset(leftPad, y),
                end = Offset(size.width - rightPad, y),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = dash,
            )
        }

        // X-axis labels with collision check
        val maxLabels = if (count <= 7) 7 else 5
        val stride = if (count <= maxLabels) 1 else ceil((count - 1).toFloat() / (maxLabels - 1)).toInt()
        val minGapPx = 6.dp.toPx()
        var lastLabelRight = Float.NEGATIVE_INFINITY
        bars.forEachIndexed { index, bar ->
            val showLabel = index == 0 || index == bars.lastIndex || (index % stride == 0 && bars.lastIndex - index >= stride / 2)
            if (showLabel) {
                val style = if (index == selectedIndex) selectedAxisStyle else axisLabelStyle
                val measured = textMeasurer.measure(bar.shortAxisLabel, style)
                val cx = leftPad + slotW * (index + 0.5f)
                val x = (cx - measured.size.width / 2f).coerceIn(leftPad, (size.width - rightPad - measured.size.width).coerceAtLeast(leftPad))
                if (x >= lastLabelRight + minGapPx || lastLabelRight == Float.NEGATIVE_INFINITY) {
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(x, size.height - bottomPad + 6.dp.toPx()),
                    )
                    lastLabelRight = x + measured.size.width
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ChartLegendDash(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .width(12.dp)
                .height(2.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
