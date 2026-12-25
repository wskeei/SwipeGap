package io.github.wskeei.swipegap.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.OverlayStatusPill
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy.TargetFilter
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy.TargetUsageSummary
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy.UsageTrendDirection
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import kotlin.math.max

/**
 * Apple Screen Time style analytics card embedded inside [useAnalyticsPage],
 * showing App Blocker allowed-window usage totals, period-over-period change,
 * daily comparison bars, and App Group vs Single App breakdown.
 */
@Composable
internal fun AppBlockerUsageAnalyticsCard(
    state: AppBlockerAnalyticsState,
    range: DigitalSelfDisciplineReviewPolicy.Range,
    palette: AnalyticsPalette,
    onRetry: () -> Unit,
    onConfigureAppBlocker: () -> Unit,
    onOpenDetails: (TargetFilter, Int?, String?) -> Unit,
) {
    val resources = LocalResources.current
    val fontScale = LocalDensity.current.fontScale
    var filter by rememberSaveable { mutableStateOf(TargetFilter.All) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = resources.getString(R.string.app_blocker_analytics_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = resources.getString(R.string.app_blocker_analytics_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state is AppBlockerAnalyticsState.Ready && state.snapshot.hasData) {
                    TextButton(onClick = { onOpenDetails(filter, null, null) }) {
                        Text(resources.getString(R.string.app_blocker_analytics_open_detail))
                        PerfIcon(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            when (state) {
                AppBlockerAnalyticsState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                    }
                }

                AppBlockerAnalyticsState.Error -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = resources.getString(R.string.app_blocker_analytics_load_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onRetry) {
                            Text(resources.getString(R.string.app_blocker_analytics_retry))
                        }
                    }
                }

                is AppBlockerAnalyticsState.Ready -> {
                    val snapshot = state.snapshot
                    if (!snapshot.hasData) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = resources.getString(R.string.app_blocker_analytics_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                LiquidGlassTonalButton(onClick = onConfigureAppBlocker) {
                                    Text(resources.getString(R.string.app_blocker_analytics_empty_cta))
                                }
                            }
                        }
                    } else {
                        val filters = listOf(
                            TargetFilter.All to resources.getString(R.string.app_blocker_analytics_filter_all),
                            TargetFilter.Groups to resources.getString(R.string.app_blocker_analytics_filter_groups),
                            TargetFilter.Apps to resources.getString(R.string.app_blocker_analytics_filter_apps),
                        )
                        LiquidGlassSegmentedControl(
                            items = filters,
                            selectedIndex = filters.indexOfFirst { it.first == filter }.coerceAtLeast(0),
                            labelProvider = { it.second },
                            onSelect = { _, (next, _) -> filter = next },
                        )

                        val (currentTotalMs, previousTotalMs) = when (filter) {
                            TargetFilter.All -> snapshot.totalUsageMs to snapshot.previousTotalUsageMs
                            TargetFilter.Groups -> snapshot.groupTotalMs to snapshot.previousGroupTotalMs
                            TargetFilter.Apps -> snapshot.appTotalMs to snapshot.previousAppTotalMs
                        }
                        val days = range.days.coerceAtLeast(1L)
                        val currentAvgMs = currentTotalMs / days
                        val prevAvgMs = previousTotalMs / days
                        val direction = AppBlockerAnalyticsPolicy.trend(currentTotalMs, previousTotalMs)
                        val deltaPct = if (previousTotalMs == 0L) null else (currentTotalMs - previousTotalMs) * 100.0 / previousTotalMs

                        AppBlockerMetricHeader(
                            isToday = range == DigitalSelfDisciplineReviewPolicy.Range.Today,
                            totalMs = currentTotalMs,
                            previousTotalMs = previousTotalMs,
                            dailyAvgMs = currentAvgMs,
                            previousDailyAvgMs = prevAvgMs,
                            direction = direction,
                            deltaPercent = deltaPct,
                            palette = palette,
                            fontScale = fontScale,
                        )

                        val columns = remember(snapshot, filter) {
                            AppBlockerAnalyticsPresentation.columnsForFilter(snapshot, filter)
                        }
                        if (columns.size > 1) {
                            AppBlockerDailyComparisonBarChart(
                                columns = columns,
                                dailyAverageMs = currentAvgMs,
                                totalMs = currentTotalMs,
                                deltaSummaryText = AppBlockerAnalyticsPresentation.formatDeltaSummary(
                                    resources,
                                    direction,
                                    deltaPct,
                                ),
                                palette = palette,
                                scopeKey = "${range.name}_${filter.name}",
                            )
                        }

                        val items = snapshot.items(filter)
                        if (items.isNotEmpty()) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            )
                            val maxItemMs = items.maxOf { it.currentMs }.coerceAtLeast(1L)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items.take(5).forEach { item ->
                                    AppBlockerTargetUsageRow(
                                        item = item,
                                        maxItemMs = maxItemMs,
                                        showDailyAvg = range != DigitalSelfDisciplineReviewPolicy.Range.Today,
                                        palette = palette,
                                        onClick = { onOpenDetails(filter, item.targetType, item.targetId) },
                                    )
                                }
                            }
                            if (items.size > 5) {
                                LiquidGlassTonalButton(
                                    onClick = { onOpenDetails(filter, null, null) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(resources.getString(R.string.app_blocker_analytics_open_detail))
                                    PerfIcon(
                                        imageVector = PerfIcon.KeyboardArrowRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppBlockerMetricHeader(
    isToday: Boolean,
    totalMs: Long,
    previousTotalMs: Long,
    dailyAvgMs: Long,
    previousDailyAvgMs: Long,
    direction: UsageTrendDirection,
    deltaPercent: Double?,
    palette: AnalyticsPalette,
    fontScale: Float,
) {
    val resources = LocalResources.current
    val primaryLabel = resources.getString(
        if (isToday) R.string.app_blocker_analytics_total_label
        else R.string.app_blocker_analytics_daily_avg_label,
    )
    val primaryValue = AppBlockerAnalyticsPresentation.formatDuration(
        resources,
        if (isToday) totalMs else dailyAvgMs,
    )
    val secondaryCaption = if (isToday) {
        resources.getString(
            R.string.app_blocker_analytics_prev_total_label,
            AppBlockerAnalyticsPresentation.formatDuration(resources, previousTotalMs),
        )
    } else {
        resources.getString(
            R.string.app_blocker_analytics_prev_avg_label,
            AppBlockerAnalyticsPresentation.formatDuration(resources, previousDailyAvgMs),
        )
    }

    val primaryBlock: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = primaryLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            UsageTrendBadge(
                direction = direction,
                deltaPercent = deltaPercent,
                palette = palette,
            )
        }
    }

    val secondaryBlock: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = resources.getString(R.string.app_blocker_analytics_total_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = AppBlockerAnalyticsPresentation.formatDuration(resources, totalMs),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = secondaryCaption,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth < 310.dp || fontScale >= 1.3f || isToday) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                primaryBlock(Modifier.fillMaxWidth())
                if (!isToday) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    secondaryBlock(Modifier.fillMaxWidth())
                } else {
                    Text(
                        text = secondaryCaption,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                primaryBlock(Modifier.weight(1.2f))
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(vertical = 4.dp)
                        .width(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                )
                secondaryBlock(Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun UsageTrendBadge(
    direction: UsageTrendDirection,
    deltaPercent: Double?,
    palette: AnalyticsPalette,
    compact: Boolean = false,
) {
    val resources = LocalResources.current
    val text = if (compact) {
        AppBlockerAnalyticsPresentation.formatCompactDeltaBadge(direction, deltaPercent) ?: return
    } else {
        AppBlockerAnalyticsPresentation.formatDeltaSummary(resources, direction, deltaPercent)
    }
    val (bg, fg) = when (direction) {
        UsageTrendDirection.Decreased ->
            palette.resist.copy(alpha = 0.14f) to palette.resist
        UsageTrendDirection.Increased ->
            palette.warning.copy(alpha = 0.16f) to palette.warning
        UsageTrendDirection.Flat,
        UsageTrendDirection.Unavailable ->
            MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }
    OverlayStatusPill(
        text = text,
        containerColor = bg,
        contentColor = fg,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppBlockerDailyComparisonBarChart(
    columns: List<AppBlockerAnalyticsPresentation.ChartColumn>,
    dailyAverageMs: Long,
    totalMs: Long,
    deltaSummaryText: String,
    palette: AnalyticsPalette,
    scopeKey: String,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val view = LocalView.current
    var selectedDateStr by rememberSaveable(scopeKey) { mutableStateOf<String?>(null) }
    var tableExpanded by rememberSaveable(scopeKey) { mutableStateOf(false) }

    val selectedIndex = remember(columns, selectedDateStr) {
        val idx = selectedDateStr?.let { s -> columns.indexOfFirst { it.fullDateLabel == s } } ?: -1
        if (idx in columns.indices) idx else columns.indexOfLast { it.currentMs > 0 || it.previousMs > 0 }
            .takeIf { it >= 0 } ?: columns.lastIndex
    }

    val progress = remember(columns) { Animatable(0f) }
    LaunchedEffect(columns) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
    }

    val maxMs = columns.maxOfOrNull { max(it.currentMs, it.previousMs) } ?: 0L
    val scale = remember(maxMs) { AppBlockerAnalyticsPresentation.computeAxisScale(maxMs) }
    val semanticSummary = resources.getString(
        R.string.app_blocker_analytics_chart_semantic,
        columns.size,
        AppBlockerAnalyticsPresentation.formatDuration(resources, totalMs),
        deltaSummaryText,
    )
    val selectedCol = columns.getOrNull(selectedIndex)
    val prevBarColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val highlightTrack = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            LegendChip(color = palette.request, label = resources.getString(R.string.app_blocker_analytics_current_legend))
            LegendChip(color = prevBarColor, label = resources.getString(R.string.app_blocker_analytics_previous_legend))
            if (dailyAverageMs > 0L) {
                LegendChip(
                    color = palette.resist,
                    label = resources.getString(
                        R.string.app_blocker_analytics_avg_line_label,
                        AppBlockerAnalyticsPresentation.formatDuration(resources, dailyAverageMs),
                    ),
                )
            }
        }

        if (selectedCol != null) {
            LiquidGlassContainer(
                shape = RoundedCornerShape(12.dp),
                variant = LiquidGlassPolicy.GlassVariant.Regular,
                elevation = 3.dp,
                borderWidth = 0.75.dp,
            ) {
                Text(
                    text = resources.getString(
                        R.string.app_blocker_analytics_day_summary,
                        selectedCol.shortLabel,
                        AppBlockerAnalyticsPresentation.formatDuration(resources, selectedCol.currentMs),
                        AppBlockerAnalyticsPresentation.formatDuration(resources, selectedCol.previousMs),
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        val yTickStyle = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
        val chartTextMeasurer = rememberTextMeasurer()
        val chartDensity = LocalDensity.current
        val yAxisWidthDp = remember(scale, yTickStyle, chartDensity) {
            val widestPx = listOf(scale.topLabel, scale.midLabel, "0").maxOf {
                chartTextMeasurer.measure(it, style = yTickStyle, maxLines = 1).size.width
            }
            maxOf(34.dp, with(chartDensity) { widestPx.toDp() } + 4.dp)
        }
        val xLabelNormalStyle = MaterialTheme.typography.labelSmall.copy(
            fontFeatureSettings = "tnum",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val xLabelSelectedStyle = MaterialTheme.typography.labelSmall.copy(
            fontFeatureSettings = "tnum",
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        val xAxisHeightDp = remember(xLabelNormalStyle, chartDensity) {
            val h = chartTextMeasurer.measure("12-31", style = xLabelNormalStyle, maxLines = 1).size.height
            with(chartDensity) { h.toDp() } + 6.dp
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = yAxisWidthDp)
                    .height(152.dp)
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = scale.topLabel,
                    style = yTickStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = scale.midLabel,
                    style = yTickStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = "0",
                    style = yTickStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))

            Column(modifier = Modifier.weight(1f)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                        .semantics { contentDescription = semanticSummary }
                        .pointerInput(columns) {
                            detectTapGestures { offset ->
                                if (columns.isNotEmpty()) {
                                    val idx = ((offset.x / size.width.coerceAtLeast(1)) * columns.size)
                                        .toInt()
                                        .coerceIn(0, columns.lastIndex)
                                    val key = columns[idx].fullDateLabel
                                    if (key != selectedDateStr) {
                                        LiquidGlassHaptics.segmentTick(view)
                                        selectedDateStr = key
                                    }
                                }
                            }
                        }
                        .pointerInput(columns) {
                            detectDragGestures { change, _ ->
                                if (columns.isNotEmpty()) {
                                    change.consume()
                                    val idx = ((change.position.x / size.width.coerceAtLeast(1)) * columns.size)
                                        .toInt()
                                        .coerceIn(0, columns.lastIndex)
                                    val key = columns[idx].fullDateLabel
                                    if (key != selectedDateStr) {
                                        LiquidGlassHaptics.segmentTick(view)
                                        selectedDateStr = key
                                    }
                                }
                            }
                        },
                ) {
                    val topY = 8.dp.toPx()
                    val bottomY = size.height - 6.dp.toPx()
                    val chartH = (bottomY - topY).coerceAtLeast(20f)
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

                    drawLine(palette.gridLine, Offset(0f, topY), Offset(size.width, topY), 1f, pathEffect = dash)
                    drawLine(
                        palette.gridLine,
                        Offset(0f, topY + chartH * 0.5f),
                        Offset(size.width, topY + chartH * 0.5f),
                        1f,
                        pathEffect = dash,
                    )
                    drawLine(palette.gridLine, Offset(0f, bottomY), Offset(size.width, bottomY), 1.2f)

                    if (columns.isEmpty()) return@Canvas

                    val slotW = size.width / columns.size
                    val isDense = columns.size > 14
                    val maxGroupW = (slotW * 0.86f).coerceAtLeast(3.dp.toPx())
                    val gap = if (isDense) {
                        minOf(1.5.dp.toPx(), maxGroupW * 0.18f)
                    } else {
                        minOf(3.dp.toPx(), maxGroupW * 0.2f)
                    }
                    val maxAllowedBarW = ((maxGroupW - gap) / 2f).coerceAtLeast(1.dp.toPx())
                    val barW = if (isDense) {
                        minOf(maxAllowedBarW, (slotW * 0.36f).coerceIn(2.dp.toPx(), 7.dp.toPx()))
                    } else {
                        minOf(maxAllowedBarW, (slotW * 0.28f).coerceIn(4.dp.toPx(), 15.dp.toPx()))
                    }
                    val corner = CornerRadius(minOf(3.dp.toPx(), barW / 2f), minOf(3.dp.toPx(), barW / 2f))
                    val anim = progress.value
                    val topMs = scale.topMs.coerceAtLeast(1L).toFloat()
                    val minVisibleH = 2.dp.toPx()

                    columns.forEachIndexed { idx, col ->
                        val cx = slotW * (idx + 0.5f)
                        val isSelected = idx == selectedIndex
                        if (isSelected) {
                            drawRoundRect(
                                color = highlightTrack,
                                topLeft = Offset(cx - slotW * 0.44f, topY - 4.dp.toPx()),
                                size = Size(slotW * 0.88f, chartH + 6.dp.toPx()),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            )
                        }

                        val prevH = ((col.previousMs / topMs).coerceIn(0f, 1f) * chartH) * anim
                        val currH = ((col.currentMs / topMs).coerceIn(0f, 1f) * chartH) * anim
                        val leftX = cx - barW - gap * 0.5f
                        val rightX = cx + gap * 0.5f

                        if (prevH > 0f) {
                            val drawPrevH = prevH.coerceAtLeast(minVisibleH)
                            drawRoundRect(
                                color = if (isSelected) prevBarColor.copy(alpha = 0.85f) else prevBarColor,
                                topLeft = Offset(leftX, bottomY - drawPrevH),
                                size = Size(barW, drawPrevH),
                                cornerRadius = corner,
                            )
                        }
                        if (currH > 0f) {
                            val drawCurrH = currH.coerceAtLeast(minVisibleH)
                            drawRoundRect(
                                color = if (isSelected) palette.request else palette.request.copy(alpha = 0.82f),
                                topLeft = Offset(rightX, bottomY - drawCurrH),
                                size = Size(barW, drawCurrH),
                                cornerRadius = corner,
                            )
                        }
                    }

                    // Daily average reference dashed line
                    if (dailyAverageMs > 0L) {
                        val avgRatio = (dailyAverageMs / topMs).coerceIn(0f, 1f)
                        val avgY = bottomY - avgRatio * chartH
                        drawLine(
                            color = palette.resist.copy(alpha = 0.85f),
                            start = Offset(0f, avgY),
                            end = Offset(size.width, avgY),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f)),
                        )
                    }
                }

                // Aligned X-axis date labels at slot centers with collision checking
                val labelIndices = remember(columns.size) {
                    when {
                        columns.size <= 7 -> columns.indices.toList()
                        else -> listOf(0, columns.size / 3, (columns.size * 2) / 3, columns.lastIndex).distinct()
                    }
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(xAxisHeightDp),
                ) {
                    if (columns.isEmpty() || labelIndices.isEmpty()) return@Canvas
                    val slotW = size.width / columns.size
                    val minGapPx = 6.dp.toPx()
                    var lastRight = Float.NEGATIVE_INFINITY
                    labelIndices.forEach { idx ->
                        val style = if (idx == selectedIndex) xLabelSelectedStyle else xLabelNormalStyle
                        val measured = chartTextMeasurer.measure(columns[idx].shortLabel, style = style, maxLines = 1)
                        val cx = slotW * (idx + 0.5f)
                        val x = (cx - measured.size.width / 2f)
                            .coerceIn(0f, (size.width - measured.size.width).coerceAtLeast(0f))
                        if (x >= lastRight + minGapPx || lastRight == Float.NEGATIVE_INFINITY) {
                            drawText(measured, topLeft = Offset(x, 4.dp.toPx()))
                            lastRight = x + measured.size.width
                        }
                    }
                }
            }
        }

        // Accessible text alternative toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = { tableExpanded = !tableExpanded }) {
                Text(
                    text = resources.getString(
                        if (tableExpanded) R.string.app_blocker_analytics_hide_table
                        else R.string.app_blocker_analytics_show_table,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        AnimatedVisibility(visible = tableExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                columns.reversed().forEach { col ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = col.fullDateLabel,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${AppBlockerAnalyticsPresentation.formatDuration(resources, col.currentMs)} / ${
                                AppBlockerAnalyticsPresentation.formatDuration(resources, col.previousMs)
                            }",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppBlockerTargetUsageRow(
    item: TargetUsageSummary,
    maxItemMs: Long,
    showDailyAvg: Boolean,
    palette: AnalyticsPalette,
    onClick: () -> Unit,
) {
    val resources = LocalResources.current
    val isGroup = item.targetType == BlockTimeRule.TARGET_TYPE_GROUP
    val barColor = if (isGroup) palette.intercept else palette.request
    val fraction = (item.currentMs.toFloat() / maxItemMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isGroup) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.intercept.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Layers,
                        tint = palette.intercept,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                AppIcon(appId = item.targetId, modifier = Modifier.size(34.dp))
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Surface(
                        shape = CircleShape,
                        color = barColor.copy(alpha = 0.12f),
                    ) {
                        Text(
                            text = resources.getString(
                                if (isGroup) R.string.app_blocker_analytics_type_group
                                else R.string.app_blocker_analytics_type_app,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = barColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
                val metaParts = buildList {
                    if (showDailyAvg) {
                        add(
                            resources.getString(
                                R.string.app_blocker_analytics_target_daily_avg,
                                AppBlockerAnalyticsPresentation.formatDuration(resources, item.dailyAverageMs),
                            ),
                        )
                    }
                    item.allowedDurationMinutes?.let { cap ->
                        add(
                            resources.getString(
                                R.string.app_blocker_analytics_target_cap,
                                AppBlockerAnalyticsPresentation.formatMinutes(resources, cap),
                            ),
                        )
                    }
                    if (isGroup && item.memberCount > 0) {
                        add(resources.getString(R.string.app_blocker_analytics_group_members, item.memberCount))
                    }
                    if (item.activeEarlyEndRuleCount > 0) {
                        add(resources.getString(R.string.app_blocker_analytics_active_early_end_rules, item.activeEarlyEndRuleCount))
                    }
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = AppBlockerAnalyticsPresentation.formatDuration(resources, item.currentMs),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                UsageTrendBadge(
                    direction = item.trendDirection,
                    deltaPercent = item.deltaPercent,
                    palette = palette,
                    compact = true,
                )
            }
        }

        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }
}

@Composable
private fun LegendChip(
    color: Color,
    label: String,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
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
