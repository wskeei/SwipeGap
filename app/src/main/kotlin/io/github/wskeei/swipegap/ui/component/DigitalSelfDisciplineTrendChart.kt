package io.github.wskeei.swipegap.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.home.rememberAnalyticsPalette
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun DigitalSelfDisciplineTrendChart(
    presentation: DigitalSelfDisciplineReviewPresentation.TrendPresentation,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
) {
    val pageResources = LocalResources.current
    val view = LocalView.current
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val isDark = LocalDarkTheme.current
    val a11y = LocalLiquidGlassAccessibility.current
    val palette = rememberAnalyticsPalette()
    val cs = MaterialTheme.colorScheme

    val lineAccent = accentColor ?: when (presentation.metric) {
        DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO -> palette.ratio
        DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP -> palette.request
        DigitalSelfDisciplineReviewPolicy.ReviewMetric.INTERCEPT_INTERVAL -> palette.intercept
    }
    val deltaColor = when {
        presentation.deltaText.startsWith("+") -> palette.resist
        presentation.deltaText.startsWith("-") -> palette.intercept
        else -> cs.onSurface
    }

    val scopeKey = remember(
        presentation.metric,
        presentation.points.size,
        presentation.points.firstOrNull()?.occurredAt,
        presentation.points.lastOrNull()?.occurredAt,
    ) {
        "${presentation.metric.name}_${presentation.points.size}_${presentation.points.firstOrNull()?.occurredAt}_${presentation.points.lastOrNull()?.occurredAt}"
    }
    var selectedPointIndex by rememberSaveable(scopeKey) { mutableIntStateOf(-1) }
    var detailsExpanded by rememberSaveable(scopeKey) { mutableStateOf(false) }

    val defaultSelectedIndex = remember(presentation.points) {
        presentation.points.indexOfLast { it.value != null }
            .takeIf { it >= 0 } ?: presentation.points.lastIndex
    }
    val effectiveSelectedIndex = if (selectedPointIndex in presentation.points.indices) {
        selectedPointIndex
    } else {
        defaultSelectedIndex
    }
    val latestSelected by rememberUpdatedState(effectiveSelectedIndex)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useThreeColumns = maxWidth >= 340.dp && fontScale <= 1.3f
            if (useThreeColumns) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TrendHeadline(
                        label = pageResources.getString(R.string.i18n_pages_current_average),
                        value = presentation.currentAverageText,
                        valueColor = lineAccent,
                        modifier = Modifier.weight(1f),
                    )
                    TrendHeadline(
                        label = pageResources.getString(R.string.i18n_pages_previous_period),
                        value = presentation.previousAverageText,
                        valueColor = cs.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TrendHeadline(
                        label = pageResources.getString(R.string.i18n_pages_change),
                        value = presentation.deltaText,
                        valueColor = deltaColor,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TrendHeadline(
                            label = pageResources.getString(R.string.i18n_pages_current_average),
                            value = presentation.currentAverageText,
                            valueColor = lineAccent,
                            modifier = Modifier.weight(1f),
                        )
                        TrendHeadline(
                            label = pageResources.getString(R.string.i18n_pages_previous_period),
                            value = presentation.previousAverageText,
                            valueColor = cs.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    TrendHeadline(
                        label = pageResources.getString(R.string.i18n_pages_change),
                        value = presentation.deltaText,
                        valueColor = deltaColor,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        Text(
            text = presentation.coverageText,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
        )

        if (presentation.empty) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = presentation.semanticSummary },
                shape = RoundedCornerShape(12.dp),
                color = cs.surfaceContainerLow,
            ) {
                Text(
                    text = DigitalSelfDisciplineReviewPresentation.emptyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
            return@Column
        }

        val validValues = remember(presentation.points) { presentation.points.mapNotNull { it.value } }
        val minValue = validValues.min()
        val maxValue = validValues.max()
        val missingSlots = remember(presentation.points) { presentation.points.count { it.value == null } }
        val axisUnit = DigitalSelfDisciplineReviewPresentation.axisUnitLabel(presentation.metric)

        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = pageResources.getString(R.string.i18n_pages_axis_summary, presentation.metricLabel, axisUnit),
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
            )
            Text(
                text = pageResources.getString(
                    R.string.i18n_pages_chart_max,
                    DigitalSelfDisciplineReviewPresentation.formatTrendValue(maxValue, presentation.metric),
                ),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurfaceVariant,
            )
            Text(
                text = pageResources.getString(
                    R.string.i18n_pages_chart_min,
                    DigitalSelfDisciplineReviewPresentation.formatTrendValue(minValue, presentation.metric),
                ),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurfaceVariant,
            )
        }
        if (missingSlots > 0) {
            Text(
                text = pageResources.getString(
                    R.string.i18n_pages_missing_slots_note,
                    missingSlots.toString(),
                    presentation.points.size.toString(),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }

        val selectedPt = presentation.points.getOrNull(effectiveSelectedIndex)
        if (selectedPt != null) {
            val valText = DigitalSelfDisciplineReviewPresentation.formatTrendValue(
                selectedPt.value,
                presentation.metric,
            )
            val sampleSuffix = if (selectedPt.sampleCount > 1) {
                pageResources.getString(R.string.i18n_pages_average, selectedPt.sampleCount.toString())
            } else {
                ""
            }
            val tone = if (selectedPt.value != null) lineAccent else cs.onSurfaceVariant
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(tone.copy(alpha = if (isDark) 0.14f else 0.08f))
                    .border(
                        width = 0.6.dp,
                        color = tone.copy(alpha = if (isDark) 0.30f else 0.20f),
                        shape = RoundedCornerShape(14.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(tone),
                )
                Text(
                    text = pageResources.getString(
                        R.string.i18n_pages_selected_trend_point,
                        selectedPt.label,
                        valText,
                    ) + sampleSuffix,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = tone,
                )
            }
        }

        val beamFraction = remember(scopeKey) {
            val initial = if (presentation.points.size <= 1) 0.5f else {
                effectiveSelectedIndex.coerceIn(0, presentation.points.lastIndex).toFloat() /
                    presentation.points.lastIndex
            }
            Animatable(initial)
        }
        LaunchedEffect(effectiveSelectedIndex, presentation.points.size, a11y.reduceMotion) {
            val target = if (presentation.points.size <= 1) 0.5f else {
                effectiveSelectedIndex.coerceIn(0, presentation.points.lastIndex).toFloat() /
                    presentation.points.lastIndex
            }
            if (a11y.reduceMotion) {
                beamFraction.snapTo(target)
            } else if (beamFraction.value != target) {
                beamFraction.animateTo(target, LiquidGlassMotion.wheelSpring(a11y.reduceMotion))
            }
        }

        val scrubPadPx = with(density) { 14.dp.toPx() }
        val maxAxisLabels = when {
            fontScale >= 1.5f -> 3
            fontScale >= 1.2f -> 4
            else -> 6
        }
        val axisTicks = remember(presentation.points, maxAxisLabels) {
            DigitalSelfDisciplineReviewPresentation.xAxisTicks(
                points = presentation.points,
                maxLabels = maxAxisLabels,
                compactSameDay = true,
            )
        }
        val axisLabelStyle = MaterialTheme.typography.labelSmall.copy(
            fontFeatureSettings = "tnum",
            color = cs.onSurfaceVariant,
        )
        val axisMeasurer = rememberTextMeasurer()
        val measuredTicks = remember(axisTicks, axisLabelStyle, axisMeasurer) {
            axisTicks.map { tick ->
                tick.index to axisMeasurer.measure(tick.label, style = axisLabelStyle, maxLines = 1)
            }
        }
        val axisHeightPx = remember(axisLabelStyle, axisMeasurer) {
            axisMeasurer.measure("00:00", style = axisLabelStyle, maxLines = 1).size.height
        }
        val axisHeightDp = with(density) { axisHeightPx.toDp() } + 6.dp
        val dash = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) }
        val dotCenter = cs.surfaceContainer
        val gridLine = palette.gridLine
        val reduceTransparency = a11y.reduceTransparency

        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp + axisHeightDp)
                .graphicsLayer {}
                .semantics {
                    contentDescription = presentation.semanticSummary
                    if (presentation.points.size > 1) {
                        customActions = listOf(
                            CustomAccessibilityAction(pageResources.getString(R.string.review_work_trend_prev_action)) {
                                val next = (latestSelected - 1).coerceAtLeast(0)
                                selectedPointIndex = next
                                true
                            },
                            CustomAccessibilityAction(pageResources.getString(R.string.review_work_trend_next_action)) {
                                val next = (latestSelected + 1).coerceAtMost(presentation.points.lastIndex)
                                selectedPointIndex = next
                                true
                            },
                        )
                    }
                }
                .chartHorizontalScrub(presentation.points, scrubPadPx) { x, width ->
                    if (presentation.points.size > 1) {
                        val spanX = (width - scrubPadPx * 2).coerceAtLeast(1f)
                        val nextIdx = (((x - scrubPadPx) / spanX) * presentation.points.lastIndex)
                            .roundToInt()
                            .coerceIn(0, presentation.points.lastIndex)
                        if (nextIdx != latestSelected) {
                            LiquidGlassHaptics.scrubTick(view)
                            selectedPointIndex = nextIdx
                        }
                    }
                }
                .drawWithCache {
                    val points = presentation.points
                    val padX = 14.dp.toPx()
                    val topY = 12.dp.toPx()
                    val axisSpace = axisHeightPx + 10.dp.toPx()
                    val bottomY = (size.height - axisSpace).coerceAtLeast(topY + 40.dp.toPx())
                    val usableW = (size.width - padX * 2).coerceAtLeast(1f)
                    val usableH = (bottomY - topY).coerceAtLeast(1f)
                    val hasRange = maxValue > minValue
                    val spanVal = max(maxValue - minValue, 1e-6)

                    fun xFor(index: Int): Float = if (points.size <= 1) {
                        size.width / 2f
                    } else {
                        padX + usableW * (index.toFloat() / points.lastIndex)
                    }

                    val coords = points.mapIndexed { index, point ->
                        val value = point.value ?: return@mapIndexed null
                        val normY = if (!hasRange) 0.5f else ((value - minValue) / spanVal).toFloat()
                        Offset(x = xFor(index), y = bottomY - normY * usableH)
                    }

                    // Split valid points into contiguous runs so missing slots stay disconnected.
                    val runs = mutableListOf<List<Offset>>()
                    var currentRun = mutableListOf<Offset>()
                    for (pt in coords) {
                        if (pt != null) {
                            currentRun.add(pt)
                        } else if (currentRun.isNotEmpty()) {
                            runs.add(currentRun)
                            currentRun = mutableListOf()
                        }
                    }
                    if (currentRun.isNotEmpty()) runs.add(currentRun)

                    val strokePaths = runs.filter { it.size >= 2 }.map { run ->
                        Path().apply {
                            moveTo(run[0].x, run[0].y)
                            for (i in 1 until run.size) {
                                val prev = run[i - 1]
                                val curr = run[i]
                                val midX = (prev.x + curr.x) * 0.5f
                                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                            }
                        }
                    }
                    val fillPaths = if (reduceTransparency) {
                        emptyList()
                    } else {
                        runs.filter { it.size >= 2 }.map { run ->
                            Path().apply {
                                moveTo(run[0].x, bottomY)
                                lineTo(run[0].x, run[0].y)
                                for (i in 1 until run.size) {
                                    val prev = run[i - 1]
                                    val curr = run[i]
                                    val midX = (prev.x + curr.x) * 0.5f
                                    cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                                }
                                lineTo(run.last().x, bottomY)
                                close()
                            }
                        }
                    }
                    val areaBrush = Brush.verticalGradient(
                        0f to lineAccent.copy(alpha = if (isDark) 0.28f else 0.19f),
                        0.72f to lineAccent.copy(alpha = if (isDark) 0.08f else 0.05f),
                        1f to Color.Transparent,
                        startY = topY,
                        endY = bottomY,
                    )
                    val beamBrush = Brush.verticalGradient(
                        0f to lineAccent.copy(alpha = if (isDark) 0.06f else 0.04f),
                        0.30f to lineAccent.copy(alpha = if (isDark) 0.22f else 0.14f),
                        0.85f to lineAccent.copy(alpha = if (isDark) 0.14f else 0.08f),
                        1f to Color.Transparent,
                        startY = topY - 4.dp.toPx(),
                        endY = bottomY,
                    )
                    val beamW = 20.dp.toPx()
                    val beamRadius = CornerRadius(10.dp.toPx())
                    val lineStroke = Stroke(
                        width = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    )
                    val haloRadius = 11.dp.toPx()
                    val selectedOuterR = 5.5.dp.toPx()
                    val selectedInnerR = 2.5.dp.toPx()
                    val normalR = 3.dp.toPx()
                    val missingSelectedR = 3.8.dp.toPx()
                    val missingR = 2.2.dp.toPx()
                    val minGapPx = 6.dp.toPx()
                    val axisTopY = bottomY + 6.dp.toPx()

                    onDrawBehind {
                        // Horizontal reference grid lines
                        for (i in 0..2) {
                            val y = topY + usableH * (i / 2f)
                            drawLine(
                                color = gridLine.copy(alpha = if (i == 2) 0.72f else 0.42f),
                                start = Offset(padX, y),
                                end = Offset(size.width - padX, y),
                                strokeWidth = if (i == 2) 1.dp.toPx() else 0.75.dp.toPx(),
                                pathEffect = if (i == 2) null else dash,
                            )
                        }

                        // Phase-deferred animated tracking beam (read Animatable inside drawBehind only)
                        if (points.isNotEmpty()) {
                            val beamX = if (points.size <= 1) {
                                size.width / 2f
                            } else {
                                padX + usableW * beamFraction.value.coerceIn(0f, 1f)
                            }
                            if (!reduceTransparency) {
                                drawRoundRect(
                                    brush = beamBrush,
                                    topLeft = Offset(beamX - beamW * 0.5f, topY - 4.dp.toPx()),
                                    size = Size(beamW, (bottomY - topY + 4.dp.toPx()).coerceAtLeast(1f)),
                                    cornerRadius = beamRadius,
                                )
                            }
                            drawLine(
                                color = lineAccent.copy(alpha = 0.42f),
                                start = Offset(beamX, topY),
                                end = Offset(beamX, bottomY),
                                strokeWidth = 1.1.dp.toPx(),
                                pathEffect = dash,
                            )
                        }

                        // Soft gradient area fills
                        fillPaths.forEach { path -> drawPath(path = path, brush = areaBrush) }

                        // Smooth curves
                        strokePaths.forEach { path ->
                            drawPath(path = path, color = lineAccent, style = lineStroke)
                        }

                        // Sample nodes & missing-slot markers
                        points.forEachIndexed { index, _ ->
                            val pt = coords[index]
                            val isSelected = index == effectiveSelectedIndex
                            if (pt == null) {
                                val center = Offset(xFor(index), bottomY)
                                drawCircle(
                                    color = dotCenter,
                                    radius = if (isSelected) missingSelectedR else missingR,
                                    center = center,
                                )
                                drawCircle(
                                    color = if (isSelected) cs.onSurfaceVariant else gridLine,
                                    radius = if (isSelected) missingSelectedR else missingR,
                                    center = center,
                                    style = Stroke(width = 1.2.dp.toPx()),
                                )
                            } else if (isSelected) {
                                if (!reduceTransparency) {
                                    drawCircle(
                                        color = lineAccent.copy(alpha = if (isDark) 0.24f else 0.16f),
                                        radius = haloRadius,
                                        center = pt,
                                    )
                                }
                                drawCircle(color = lineAccent, radius = selectedOuterR, center = pt)
                                drawCircle(color = dotCenter, radius = selectedInnerR, center = pt)
                            } else {
                                drawCircle(color = lineAccent, radius = normalR, center = pt)
                            }
                        }

                        // X-axis ticks (at most 6, collision-guarded)
                        var lastRight = Float.NEGATIVE_INFINITY
                        measuredTicks.forEach { (idx, measured) ->
                            val x = (xFor(idx) - measured.size.width / 2f)
                                .coerceIn(0f, (size.width - measured.size.width).coerceAtLeast(0f))
                            if (x >= lastRight + minGapPx || lastRight == Float.NEGATIVE_INFINITY) {
                                drawText(measured, topLeft = Offset(x, axisTopY))
                                lastRight = x + measured.size.width
                            }
                        }
                    }
                },
        )

        TextButton(
            onClick = { detailsExpanded = !detailsExpanded },
            modifier = Modifier.semantics {
                contentDescription = if (detailsExpanded) {
                    pageResources.getString(R.string.i18n_pages_hide_trend_details)
                } else {
                    pageResources.getString(R.string.i18n_pages_show_trend_details_as_text)
                }
            },
        ) {
            Text(
                if (detailsExpanded) {
                    pageResources.getString(R.string.i18n_pages_hide_trend_details)
                } else {
                    pageResources.getString(R.string.i18n_pages_show_trend_details_as_text)
                },
            )
        }
        if (detailsExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                presentation.textRows.forEach { row ->
                    Text(
                        text = row,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendHeadline(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = valueColor,
            )
        }
    }
}
