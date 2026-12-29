package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.SleepEstimateSummary
import io.github.wskeei.swipegap.ui.AppBlockerRoute
import io.github.wskeei.swipegap.ui.UsageGuardRoute
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.util.BehaviorFlowPolicy
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.ReopenHabitPolicy
import io.github.wskeei.swipegap.util.RuleEffectivenessPolicy
import io.github.wskeei.swipegap.util.WeeklyReportPolicy
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private val periodShortDateFmt = DateTimeFormatter.ofPattern("MM/dd", Locale.ROOT)

private sealed interface HabitInsightRow {
    val key: String
    val text: String
    val targetKey: String?

    data class Reopen(
        override val key: String,
        override val text: String,
        override val targetKey: String?,
    ) : HabitInsightRow

    data class Chain(
        override val key: String,
        override val text: String,
        override val targetKey: String?,
    ) : HabitInsightRow
}

@Composable
internal fun AnalyticsPeriodSection(
    range: DigitalSelfDisciplineReviewPolicy.Range,
    insightsState: AnalyticsInsightsState,
    behaviorFlow: BehaviorFlowPolicy.BehaviorFlowSnapshot?,
    sleepSummary: SleepEstimateSummary?,
    palette: AnalyticsPalette,
    onInspectDay: (LocalDate) -> Unit,
    onRetry: () -> Unit,
) {
    val resources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val view = LocalView.current
    val cs = MaterialTheme.colorScheme
    val isMonth = range == DigitalSelfDisciplineReviewPolicy.Range.ThirtyDays

    when (val insights = insightsState.takeUnless {
        it is AnalyticsInsightsState.Ready && it.bundle.range != range
    } ?: AnalyticsInsightsState.Loading) {
        AnalyticsInsightsState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        AnalyticsInsightsState.Error -> {
            LiquidGlassGroupedCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = resources.getString(R.string.analytics_insights_load_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                    TextButton(onClick = onRetry) {
                        Text(resources.getString(R.string.analytics_retry_insights))
                    }
                }
            }
        }

        is AnalyticsInsightsState.Ready -> {
            val bundle = insights.bundle
            val report = bundle.reportPreview
            val headline = remember(report, resources) { buildWeeklyHeadline(resources, report) }
            val bars = report.dailyBars
            var selectedDayIso by rememberSaveable(range.name, bars.lastOrNull()?.date?.toString()) {
                mutableStateOf(
                    bars.lastOrNull { it.focusMinutes > 0 || it.totalEvents > 0 }?.date?.toString()
                        ?: bars.lastOrNull()?.date?.toString(),
                )
            }
            val selectedBar = bars.firstOrNull { it.date.toString() == selectedDayIso } ?: bars.lastOrNull()

            // Top Narrative Header + Full Report CTA
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        LiquidGlassHaptics.softTap(view)
                        mainVm.navigatePage(WeeklyReportRoute(range = range))
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = resources.getString(R.string.analytics_period_full_report),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    PerfIcon(
                        imageVector = PerfIcon.KeyboardArrowRight,
                        modifier = Modifier.size(16.dp),
                        contentDescription = null,
                    )
                }
            }

            // Sole Visual Hero: Period Rhythm Canvas (7-day composite bar chart / 30-day compact trend strip)
            LiquidGlassGroupedCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val rhythmTitle = resources.getString(
                        if (isMonth) R.string.analytics_period_rhythm_title_month
                        else R.string.analytics_period_rhythm_title_week,
                    )
                    Text(
                        text = rhythmTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )

                    if (bars.isNotEmpty()) {
                        PeriodRhythmCanvas(
                            bars = bars,
                            isMonth = isMonth,
                            selectedDate = selectedBar?.date,
                            palette = palette,
                            semanticDescription = resources.getString(
                                R.string.analytics_period_rhythm_semantics,
                                rhythmTitle,
                                bars.size,
                            ),
                            onSelectBar = { bar ->
                                LiquidGlassHaptics.selectionChip(view)
                                selectedDayIso = bar.date.toString()
                            },
                        )

                        PeriodLegendRow(palette = palette)

                        selectedBar?.let { bar ->
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = resources.getString(
                                        R.string.analytics_period_day_preview,
                                        bar.date.format(periodShortDateFmt),
                                        formatCompactDuration(bar.focusMinutes * 60_000L),
                                        bar.voluntaryWinCount,
                                        bar.requestCount + bar.interceptCount,
                                    ),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = cs.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val canOpenInDayScale = !bar.date.isBefore(LocalDate.now().minusDays(13L))
                                TextButton(
                                    onClick = {
                                        LiquidGlassHaptics.softTap(view)
                                        if (canOpenInDayScale) {
                                            onInspectDay(bar.date)
                                        } else {
                                            mainVm.navigatePage(AttentionRiverRoute(initialDateIso = bar.date.toString()))
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = resources.getString(R.string.analytics_period_inspect_day),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                    PerfIcon(
                                        imageVector = PerfIcon.KeyboardArrowRight,
                                        modifier = Modifier.size(15.dp),
                                        contentDescription = null,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Insight Block 1: Reopen & Chain Habits
            PeriodHabitsBlock(
                reopenHabit = bundle.reopenHabit,
                behaviorFlow = behaviorFlow,
                ruleCatalog = bundle.ruleCatalog,
                range = range,
                palette = palette,
                onOpenRuleReview = { ruleKey -> mainVm.navigatePage(RuleReviewRoute(ruleKey, range)) },
                onFallbackManage = { isAppBlocker ->
                    mainVm.navigatePage(if (isAppBlocker) AppBlockerRoute else UsageGuardRoute)
                },
            )

            // Insight Block 2: Rule Checkup (Most Helpful & Possibly Too Strict)
            PeriodRuleCheckupBlock(
                catalog = bundle.ruleCatalog,
                range = range,
                palette = palette,
                onOpenRuleReview = { ruleKey -> mainVm.navigatePage(RuleReviewRoute(ruleKey, range)) },
            )

            // Insight Block 3: Sleep & Routine Boundary
            PeriodSleepBoundaryBlock(
                summary = sleepSummary,
                palette = palette,
                onOpenSleepReview = { mainVm.navigatePage(SleepEstimateRoute) },
            )
        }
    }
}

@Composable
private fun PeriodRhythmCanvas(
    bars: List<WeeklyReportPolicy.DailyRhythmBar>,
    isMonth: Boolean,
    selectedDate: LocalDate?,
    palette: AnalyticsPalette,
    semanticDescription: String,
    onSelectBar: (WeeklyReportPolicy.DailyRhythmBar) -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val latestOnSelect by rememberUpdatedState(onSelectBar)
    val selectedIdx = bars.indexOfFirst { it.date == selectedDate }
    val maxFocus = max(bars.maxOfOrNull { it.focusMinutes } ?: 0, 15).toFloat()
    val maxEvents = max(bars.maxOfOrNull { it.requestCount + it.interceptCount } ?: 0, 3).toFloat()

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isMonth) 112.dp else 132.dp)
                .semantics {
                    contentDescription = semanticDescription
                    customActions = buildList {
                        bars.getOrNull(if (selectedIdx < 0) bars.lastIndex else selectedIdx - 1)?.let { b ->
                            add(CustomAccessibilityAction(resources.getString(R.string.viz2_river_prev_day)) { latestOnSelect(b); true })
                        }
                        bars.getOrNull(if (selectedIdx < 0) 0 else selectedIdx + 1)?.let { b ->
                            add(CustomAccessibilityAction(resources.getString(R.string.viz2_river_next_day)) { latestOnSelect(b); true })
                        }
                    }
                }
                .pointerInput(bars) {
                    detectTapGestures { offset ->
                        val slot = size.width.toFloat() / bars.size.coerceAtLeast(1)
                        val idx = (offset.x / slot).toInt().coerceIn(0, bars.lastIndex)
                        latestOnSelect(bars[idx])
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            val padTop = 14.dp.toPx()
            val padBottom = 6.dp.toPx()
            val chartH = (h - padTop - padBottom).coerceAtLeast(1f)
            val slotW = w / bars.size.coerceAtLeast(1)

            // Baseline guide
            drawLine(
                color = palette.gridLine,
                start = Offset(0f, h - padBottom),
                end = Offset(w, h - padBottom),
                strokeWidth = 1.dp.toPx(),
            )

            bars.forEachIndexed { idx, bar ->
                val left = idx * slotW
                val isSelected = bar.date == selectedDate
                if (isSelected) {
                    drawRoundRect(
                        color = cs.primary.copy(alpha = 0.10f),
                        topLeft = Offset(left + 1.dp.toPx(), 0f),
                        size = Size((slotW - 2.dp.toPx()).coerceAtLeast(2f), h - padBottom),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    )
                }

                val focusFrac = (bar.focusMinutes / maxFocus).coerceIn(0f, 1f)
                val eventTotal = bar.requestCount + bar.interceptCount
                val eventFrac = (eventTotal / maxEvents).coerceIn(0f, 1f)
                val eventColor = if (bar.interceptCount > bar.requestCount) palette.intercept else palette.request

                if (isMonth) {
                    val barW = (slotW * 0.62f).coerceIn(3.dp.toPx(), 8.dp.toPx())
                    val cx = left + slotW / 2f
                    val barLeft = cx - barW / 2f
                    val focusH = if (bar.focusMinutes > 0) (focusFrac * chartH * 0.65f).coerceAtLeast(3.dp.toPx()) else 0f
                    val eventH = if (eventTotal > 0) (eventFrac * chartH * 0.35f).coerceAtLeast(3.dp.toPx()) else 0f
                    var cursorY = h - padBottom
                    if (eventH > 0f) {
                        cursorY -= eventH
                        drawRoundRect(
                            color = eventColor.copy(alpha = if (isSelected) 1f else 0.78f),
                            topLeft = Offset(barLeft, cursorY),
                            size = Size(barW, eventH),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        )
                    }
                    if (focusH > 0f) {
                        val gap = if (eventH > 0f) 2.dp.toPx() else 0f
                        cursorY -= (focusH + gap)
                        drawRoundRect(
                            color = palette.focus.copy(alpha = if (isSelected) 1f else 0.85f),
                            topLeft = Offset(barLeft, cursorY.coerceAtLeast(padTop)),
                            size = Size(barW, focusH),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        )
                    }
                    if (bar.voluntaryWinCount > 0) {
                        drawCircle(
                            color = palette.resist,
                            radius = if (isSelected) 3.dp.toPx() else 2.2.dp.toPx(),
                            center = Offset(cx, (cursorY - 5.dp.toPx()).coerceAtLeast(5.dp.toPx())),
                        )
                    }
                } else {
                    // 7-day grouped dual bars (Focus + Events) with restraint pip
                    val groupW = (slotW * 0.66f).coerceAtMost(32.dp.toPx())
                    val gap = 3.dp.toPx()
                    val colW = ((groupW - gap) / 2f).coerceAtLeast(4.dp.toPx())
                    val startX = left + (slotW - (colW * 2f + gap)) / 2f
                    val radius = CornerRadius(colW * 0.35f, colW * 0.35f)

                    if (bar.focusMinutes > 0) {
                        val fh = (focusFrac * chartH).coerceAtLeast(4.dp.toPx())
                        drawRoundRect(
                            color = palette.focus.copy(alpha = if (isSelected) 1f else 0.85f),
                            topLeft = Offset(startX, h - padBottom - fh),
                            size = Size(colW, fh),
                            cornerRadius = radius,
                        )
                    }
                    if (eventTotal > 0) {
                        val eh = (eventFrac * chartH).coerceAtLeast(4.dp.toPx())
                        drawRoundRect(
                            color = eventColor.copy(alpha = if (isSelected) 1f else 0.82f),
                            topLeft = Offset(startX + colW + gap, h - padBottom - eh),
                            size = Size(colW, eh),
                            cornerRadius = radius,
                        )
                    }
                    if (bar.voluntaryWinCount > 0) {
                        drawCircle(
                            color = palette.resist,
                            radius = if (isSelected) 4.dp.toPx() else 3.dp.toPx(),
                            center = Offset(left + slotW / 2f, 6.dp.toPx()),
                        )
                    }
                }
            }
        }

        // X-axis date labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (isMonth) {
                val indices = listOf(0, bars.size / 3, (bars.size * 2) / 3, bars.lastIndex).distinct()
                indices.forEach { idx ->
                    val bar = bars[idx]
                    Text(
                        text = bar.date.format(periodShortDateFmt),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (bar.date == selectedDate) cs.primary else cs.onSurfaceVariant,
                    )
                }
            } else {
                bars.forEach { bar ->
                    val isSelected = bar.date == selectedDate
                    Text(
                        text = bar.date.format(periodShortDateFmt),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        ),
                        color = if (isSelected) cs.primary else cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeriodLegendRow(palette: AnalyticsPalette) {
    val resources = LocalResources.current
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PeriodLegendDot(palette.focus, resources.getString(R.string.weekly_report_rhythm_legend_focus))
        PeriodLegendDot(palette.resist, resources.getString(R.string.weekly_report_rhythm_legend_wins))
        PeriodLegendDot(palette.request, resources.getString(R.string.weekly_report_rhythm_legend_events))
    }
}

@Composable
private fun PeriodLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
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

@Composable
private fun PeriodHabitsBlock(
    reopenHabit: ReopenHabitPolicy.ReopenHabitSnapshot,
    behaviorFlow: BehaviorFlowPolicy.BehaviorFlowSnapshot?,
    ruleCatalog: RuleEffectivenessPolicy.RuleReviewCatalog,
    range: DigitalSelfDisciplineReviewPolicy.Range,
    palette: AnalyticsPalette,
    onOpenRuleReview: (String) -> Unit,
    onFallbackManage: (Boolean) -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current

    val rows = remember(reopenHabit, behaviorFlow, resources) {
        buildList<HabitInsightRow> {
            val combinedLoops = (reopenHabit.appLoops + reopenHabit.reBlockTargets)
                .distinctBy { it.targetKey }
                .filter { it.rapidCount > 0 }
                .sortedByDescending { it.rapidCount }
            combinedLoops
                .take(3)
                .forEach { habit ->
                    val text = if (habit.dominantPeriod != null) {
                        resources.getString(
                            R.string.analytics_period_reopen_row,
                            habit.label,
                            habit.rapidCount,
                            formatPeriodName(resources, habit.dominantPeriod),
                        )
                    } else {
                        resources.getString(
                            R.string.analytics_period_reopen_row_simple,
                            habit.label,
                            habit.rapidCount,
                        )
                    }
                    add(
                        HabitInsightRow.Reopen(
                            key = "reopen_${habit.targetKey}",
                            text = text,
                            targetKey = habit.targetKey,
                        ),
                    )
                }

            val links = behaviorFlow?.appSwitching?.links.orEmpty()
                .ifEmpty { behaviorFlow?.intoEntertainment?.links.orEmpty() }
                .ifEmpty { behaviorFlow?.allTransitions?.links.orEmpty() }
                .filter { it.count >= 2 && it.sourceLabel != it.targetLabel }
            val remaining = (5 - size).coerceAtLeast(0)
            links.take(remaining).forEach { link ->
                add(
                    HabitInsightRow.Chain(
                        key = "chain_${link.sourceId}_${link.targetId}",
                        text = resources.getString(
                            R.string.analytics_period_chain_row,
                            link.sourceLabel,
                            link.targetLabel,
                            link.count,
                        ),
                        targetKey = link.targetId.substringAfter(':').takeIf { it.isNotBlank() },
                    ),
                )
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = resources.getString(R.string.analytics_period_habits_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurfaceVariant,
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .semantics { heading() },
        )
        LiquidGlassGroupedCard {
            if (rows.isEmpty()) {
                Text(
                    text = resources.getString(R.string.analytics_period_habits_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                rows.forEachIndexed { idx, row ->
                    val accent = when (row) {
                        is HabitInsightRow.Reopen -> palette.intercept
                        is HabitInsightRow.Chain -> palette.request
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) {
                                LiquidGlassHaptics.softTap(view)
                                val tk = row.targetKey
                                val matchingRule = tk?.let { k ->
                                    ruleCatalog.usageRule(k)
                                        ?: ruleCatalog.rules.firstOrNull { it.targetId == k }
                                }
                                if (matchingRule != null) {
                                    onOpenRuleReview(matchingRule.ruleKey)
                                } else {
                                    onFallbackManage(tk?.startsWith("group:") == true)
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                        Text(
                            text = row.text,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            color = cs.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        PerfIcon(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            tint = cs.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp),
                            contentDescription = null,
                        )
                    }
                    if (idx < rows.lastIndex) {
                        LiquidGlassInsetDivider(startIndent = 32.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodRuleCheckupBlock(
    catalog: RuleEffectivenessPolicy.RuleReviewCatalog,
    range: DigitalSelfDisciplineReviewPolicy.Range,
    palette: AnalyticsPalette,
    onOpenRuleReview: (String) -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current

    val helpfulRules = remember(catalog) {
        catalog.rules
            .filter { rule ->
                rule.hasObservedActivity && (
                    (rule.abandonRate ?: 0.0) >= 0.30 ||
                        (rule.beforeAfterComparison.deltaMedianMs ?: 0L) >= 60_000L ||
                        rule.earlyExitCount > 0
                    )
            }
            .sortedWith(
                compareByDescending<RuleEffectivenessPolicy.RuleReviewSummary> { it.abandonRate ?: 0.0 }
                    .thenByDescending { it.beforeAfterComparison.deltaMedianMs ?: 0L }
                    .thenByDescending { it.savedDurationMs },
            )
            .take(3)
    }

    val strictRules = remember(catalog) {
        catalog.rules
            .filter { it.temporaryDisableCount >= 1 }
            .sortedWith(
                compareByDescending<RuleEffectivenessPolicy.RuleReviewSummary> { it.temporaryDisableCount }
                    .thenByDescending { it.lastDisabledAt ?: 0L },
            )
            .take(3)
    }

    val duplicateTitles = remember(helpfulRules, strictRules) {
        (helpfulRules + strictRules)
            .groupingBy { it.title }
            .eachCount()
            .filterValues { it > 1 }
            .keys
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = resources.getString(R.string.analytics_period_rules_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurfaceVariant,
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .semantics { heading() },
        )
        LiquidGlassGroupedCard {
            if (helpfulRules.isEmpty() && strictRules.isEmpty()) {
                Text(
                    text = resources.getString(R.string.analytics_period_rules_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                var emittedAny = false
                if (helpfulRules.isNotEmpty()) {
                    emittedAny = true
                    RuleSubgroupTag(
                        label = resources.getString(R.string.analytics_period_rules_helpful),
                        accent = palette.resist,
                    )
                    helpfulRules.forEachIndexed { idx, rule ->
                        val kindLabel = formatRuleKindLabel(resources, rule.ruleKind)
                        val disambiguator = if (rule.title in duplicateTitles && rule.targetId.isNotBlank()) {
                            "$kindLabel (${rule.targetId.substringAfterLast('.')})"
                        } else {
                            kindLabel
                        }
                        val meta = when {
                            (rule.abandonRate ?: 0.0) >= 0.30 -> resources.getString(
                                R.string.analytics_period_rule_helpful_abandon,
                                disambiguator,
                                ((rule.abandonRate ?: 0.0) * 100.0).roundToInt(),
                            )

                            (rule.beforeAfterComparison.deltaMedianMs ?: 0L) >= 60_000L -> resources.getString(
                                R.string.analytics_period_rule_helpful_gap,
                                disambiguator,
                                formatCompactDuration(rule.beforeAfterComparison.deltaMedianMs ?: 0L),
                            )

                            else -> resources.getString(
                                R.string.analytics_period_rule_helpful_saved,
                                disambiguator,
                                formatCompactDuration(rule.savedDurationMs),
                            )
                        }
                        RuleCheckupRow(
                            title = rule.title,
                            subtitle = meta,
                            accent = palette.resist,
                            onClick = {
                                LiquidGlassHaptics.softTap(view)
                                onOpenRuleReview(rule.ruleKey)
                            },
                        )
                        if (idx < helpfulRules.lastIndex) {
                            LiquidGlassInsetDivider(startIndent = 32.dp)
                        }
                    }
                }

                if (strictRules.isNotEmpty()) {
                    if (emittedAny) {
                        LiquidGlassInsetDivider(startIndent = 16.dp)
                    }
                    RuleSubgroupTag(
                        label = resources.getString(R.string.analytics_period_rules_strict),
                        accent = palette.intercept,
                    )
                    strictRules.forEachIndexed { idx, rule ->
                        val kindLabel = formatRuleKindLabel(resources, rule.ruleKind)
                        val disambiguator = if (rule.title in duplicateTitles && rule.targetId.isNotBlank()) {
                            "$kindLabel (${rule.targetId.substringAfterLast('.')})"
                        } else {
                            kindLabel
                        }
                        val meta = resources.getString(
                            R.string.analytics_period_rule_strict_meta,
                            disambiguator,
                            rule.temporaryDisableCount,
                        )
                        RuleCheckupRow(
                            title = rule.title,
                            subtitle = meta,
                            accent = palette.intercept,
                            onClick = {
                                LiquidGlassHaptics.softTap(view)
                                onOpenRuleReview(rule.ruleKey)
                            },
                        )
                        if (idx < strictRules.lastIndex) {
                            LiquidGlassInsetDivider(startIndent = 32.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleSubgroupTag(label: String, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accent),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = accent,
        )
    }
}

@Composable
private fun RuleCheckupRow(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = accent.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp),
            contentDescription = null,
        )
    }
}

@Composable
private fun PeriodSleepBoundaryBlock(
    summary: SleepEstimateSummary?,
    palette: AnalyticsPalette,
    onOpenSleepReview: () -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = resources.getString(R.string.analytics_period_sleep_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurfaceVariant,
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .semantics { heading() },
        )
        LiquidGlassGroupedCard(
            modifier = Modifier.clickable(role = Role.Button) {
                LiquidGlassHaptics.softTap(view)
                onOpenSleepReview()
            },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.sleep.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.DarkMode,
                        tint = palette.sleep,
                        modifier = Modifier.size(20.dp),
                        contentDescription = null,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (summary == null || summary.completeCount == 0 || summary.avgDurationMinutes == null) {
                        Text(
                            text = resources.getString(R.string.analytics_period_sleep_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = resources.getString(
                                R.string.analytics_period_sleep_avg_nights,
                                sleepDurationLabel(summary.avgDurationMinutes!!),
                                summary.completeCount,
                            ),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = cs.onSurface,
                        )
                        val avgBed = summary.avgBedtimeMinuteOfDay?.let(::sleepMinuteOfDayLabel)
                        val avgWake = summary.avgWakeMinuteOfDay?.let(::sleepMinuteOfDayLabel)
                        if (avgBed != null && avgWake != null) {
                            val bedSpread = summary.bedtimeSpreadMinutes
                            val wakeSpread = summary.wakeSpreadMinutes
                            Text(
                                text = if (bedSpread != null && wakeSpread != null) {
                                    resources.getString(
                                        R.string.analytics_period_sleep_spread,
                                        avgBed,
                                        bedSpread,
                                        avgWake,
                                        wakeSpread,
                                    )
                                } else {
                                    resources.getString(
                                        R.string.analytics_period_sleep_avg_times,
                                        avgBed,
                                        avgWake,
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = cs.onSurfaceVariant,
                            )
                        }
                        val wd = summary.weekdayAvgDurationMinutes
                        val we = summary.weekendAvgDurationMinutes
                        if (wd != null && we != null) {
                            val diff = we - wd
                            val deltaLabel = when {
                                abs(diff) < 10L -> resources.getString(R.string.analytics_period_sleep_weekend_even)
                                diff > 0L -> resources.getString(
                                    R.string.analytics_period_sleep_weekend_more,
                                    sleepDurationLabel(diff),
                                )

                                else -> resources.getString(
                                    R.string.analytics_period_sleep_weekend_less,
                                    sleepDurationLabel(abs(diff)),
                                )
                            }
                            Text(
                                text = deltaLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = palette.sleep,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    tint = cs.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp),
                    contentDescription = null,
                )
            }
        }
    }
}
