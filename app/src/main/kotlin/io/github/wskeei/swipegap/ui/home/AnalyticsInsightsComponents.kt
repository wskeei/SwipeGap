package io.github.wskeei.swipegap.ui.home

import android.content.res.Resources
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.component.chartHorizontalScrub
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.style.LiquidGlassColors
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.AttentionTimelinePolicy
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.ReopenHabitPolicy
import io.github.wskeei.swipegap.util.RuleEffectivenessPolicy
import io.github.wskeei.swipegap.util.SelfControlIntervalPolicy
import io.github.wskeei.swipegap.util.WeeklyReportPolicy
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private val shortDateFmt = DateTimeFormatter.ofPattern("MM/dd", Locale.ROOT)
private val clockTimeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

internal fun formatClockTime(epochMs: Long, zoneId: ZoneId): String =
    Instant.ofEpochMilli(epochMs).atZone(zoneId).format(clockTimeFmt)

internal fun formatCompactDuration(ms: Long): String =
    SelfControlIntervalPolicy.formatDurationCompact(ms.coerceAtLeast(0L))

internal fun formatPeriodName(resources: Resources, period: ReopenHabitPolicy.DayPeriod): String =
    when (period) {
        ReopenHabitPolicy.DayPeriod.MORNING -> resources.getString(R.string.analytics_reopen_period_morning)
        ReopenHabitPolicy.DayPeriod.NOON -> resources.getString(R.string.analytics_reopen_period_noon)
        ReopenHabitPolicy.DayPeriod.AFTERNOON -> resources.getString(R.string.analytics_reopen_period_afternoon)
        ReopenHabitPolicy.DayPeriod.EVENING -> resources.getString(R.string.analytics_reopen_period_evening)
        ReopenHabitPolicy.DayPeriod.NIGHT -> resources.getString(R.string.analytics_reopen_period_night)
        ReopenHabitPolicy.DayPeriod.LATE_NIGHT -> resources.getString(R.string.analytics_reopen_period_late_night)
    }

internal fun formatRuleKindLabel(resources: Resources, kind: RuleEffectivenessPolicy.RuleKind): String =
    when (kind) {
        RuleEffectivenessPolicy.RuleKind.USAGE_GUARD_APP -> resources.getString(R.string.analytics_rules_kind_usage_app)
        RuleEffectivenessPolicy.RuleKind.USAGE_GUARD_RULE -> resources.getString(R.string.analytics_rules_kind_usage_rule)
        RuleEffectivenessPolicy.RuleKind.APP_BLOCKER -> resources.getString(R.string.analytics_rules_kind_app_blocker)
        RuleEffectivenessPolicy.RuleKind.URL_BLOCKER -> resources.getString(R.string.analytics_rules_kind_url_blocker)
        RuleEffectivenessPolicy.RuleKind.FOCUS_RULE -> resources.getString(R.string.analytics_rules_kind_focus)
        RuleEffectivenessPolicy.RuleKind.SELECTOR_INTERCEPT -> resources.getString(R.string.analytics_rules_kind_selector)
    }

internal fun formatPeakWindowSpan(window: AttentionTimelinePolicy.PeakInterruptionWindow): String =
    "%02d:00–%02d:00".format(Locale.ROOT, window.startHour, window.endHourExclusive)

internal fun reportTitle(range: DigitalSelfDisciplineReviewPolicy.Range, historical: Boolean = false): Int =
    when (range) {
        DigitalSelfDisciplineReviewPolicy.Range.Today ->
            if (historical) R.string.report_daily else R.string.report_today
        DigitalSelfDisciplineReviewPolicy.Range.SevenDays ->
            if (historical) R.string.report_seven_days else R.string.report_last_seven_days
        DigitalSelfDisciplineReviewPolicy.Range.ThirtyDays ->
            if (historical) R.string.report_thirty_days else R.string.report_last_thirty_days
    }

internal fun buildWeeklyHeadline(
    resources: Resources,
    report: WeeklyReportPolicy.WeeklyReportSnapshot,
): String {
    if (report.isEmpty) {
        return resources.getString(R.string.analytics_weekly_report_empty_summary)
    }
    val parts = mutableListOf<String>()
    if (report.totalFocusMs > 0L) {
        val diff = report.totalFocusMs - report.previousFocusMs
        val currentText = formatCompactDuration(report.totalFocusMs)
        parts.add(
            when {
                !report.isInProgress && report.previousFocusMs > 0L && diff >= 60_000L -> resources.getString(
                    R.string.weekly_report_narrative_focus_up,
                    currentText,
                    formatCompactDuration(diff),
                )
                !report.isInProgress && report.previousFocusMs > 0L && diff <= -60_000L -> resources.getString(
                    R.string.weekly_report_narrative_focus_down,
                    currentText,
                    formatCompactDuration(abs(diff)),
                )
                else -> resources.getString(
                    R.string.weekly_report_narrative_focus_steady,
                    currentText,
                    report.focusSessionCount.coerceAtLeast(1),
                )
            },
        )
    }
    if (report.rapidReopenCount > 0) {
        val period = report.dominantReopenPeriod
        parts.add(
            if (period != null && report.dominantReopenPeriodCount > 0) {
                resources.getString(
                    R.string.weekly_report_narrative_reopen,
                    report.rapidReopenCount,
                    report.dominantReopenPeriodCount,
                    formatPeriodName(resources, period),
                )
            } else {
                resources.getString(
                    R.string.weekly_report_narrative_reopen_simple,
                    report.rapidReopenCount,
                )
            },
        )
    }
    if (report.totalVoluntaryWins > 0 && parts.size < 2) {
        val savedText = if (report.totalSavedMs > 0L) {
            formatCompactDuration(report.totalSavedMs)
        } else {
            "—"
        }
        parts.add(
            resources.getString(
                R.string.weekly_report_narrative_wins,
                report.totalVoluntaryWins,
                savedText,
            ),
        )
    }
    return if (parts.isNotEmpty()) {
        parts.joinToString(" ")
    } else {
        resources.getString(R.string.report_activity_summary, report.totalRequests, report.totalIntercepts, report.trackedSleepNights)
    }
}

/**
 * Editorial Apple Health / Oura style personal report banner card on AnalyticsPage.
 * Never shows an arbitrary composite score.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WeeklyReportHeroCard(
    report: WeeklyReportPolicy.WeeklyReportSnapshot,
    palette: AnalyticsPalette,
    onOpenReport: () -> Unit,
) {
    val resources = LocalResources.current
    val isDark = LocalLiquidGlassPalette.current.isDark
    val indigo = if (isDark) LiquidGlassColors.DarkIndigo else LiquidGlassColors.LightIndigo
    val teal = if (isDark) LiquidGlassColors.DarkTeal else LiquidGlassColors.LightTeal
    val coral = if (isDark) LiquidGlassColors.DarkRed else LiquidGlassColors.LightRed
    val dateRangeText = if (report.startDate == report.endDate) report.startDate.format(shortDateFmt)
    else "${report.startDate.format(shortDateFmt)} – ${report.endDate.format(shortDateFmt)}"
    val headline = remember(report, resources) { buildWeeklyHeadline(resources, report) }

    val gradient = Brush.linearGradient(
        colors = if (isDark) {
            listOf(indigo.copy(alpha = 0.22f), teal.copy(alpha = 0.10f), Color.Transparent)
        } else {
            listOf(indigo.copy(alpha = 0.10f), teal.copy(alpha = 0.06f), Color.Transparent)
        },
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LiquidGlassShapes.Card)
            .clickable(role = Role.Button, onClick = onOpenReport),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = resources.getString(R.string.analytics_weekly_report_kicker),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = indigo,
                        )
                        Text(
                            text = dateRangeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (report.isInProgress) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(indigo.copy(alpha = if (isDark) 0.24f else 0.12f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = resources.getString(R.string.analytics_weekly_report_current_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = indigo,
                            )
                        }
                    }
                }

                Text(
                    text = resources.getString(reportTitle(report.range)),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Text(
                    text = headline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                )

                if (!report.isEmpty) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        WeeklyStatPill(
                            label = resources.getString(R.string.weekly_report_metric_focus),
                            value = if (report.totalFocusMs > 0L) formatCompactDuration(report.totalFocusMs) else "0m",
                            accent = indigo,
                        )
                        WeeklyStatPill(
                            label = resources.getString(R.string.weekly_report_metric_wins),
                            value = "${report.totalVoluntaryWins}",
                            accent = palette.resist,
                        )
                        WeeklyStatPill(
                            label = resources.getString(R.string.weekly_report_metric_reopens),
                            value = "${report.rapidReopenCount}",
                            accent = if (report.rapidReopenCount > 0) coral else palette.resist,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = resources.getString(R.string.analytics_weekly_report_no_score_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = resources.getString(R.string.analytics_weekly_report_read_cta),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = indigo,
                        )
                        PerfIcon(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            modifier = Modifier.size(18.dp),
                            tint = indigo,
                            contentDescription = null,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyStatPill(
    label: String,
    value: String,
    accent: Color,
) {
    val isDark = LocalLiquidGlassPalette.current.isDark
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(accent.copy(alpha = if (isDark) 0.18f else 0.11f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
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
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = accent,
        )
    }
}

/**
 * Q1: "When is my attention most easily interrupted?"
 * Interactive 7-day selector + 24h hourly rhythm chart + visual vertical behavior timeline.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AttentionTimelineCard(
    dayStrip: List<AttentionTimelinePolicy.DayStripSummary>,
    timeline: AttentionTimelinePolicy.DailyTimelineSnapshot,
    today: LocalDate,
    palette: AnalyticsPalette,
    onSelectDate: (LocalDate) -> Unit,
    onOpenFullReview: (LocalDate, AttentionTimelinePolicy.TimelineEntry) -> Unit,
) {
    val resources = LocalResources.current
    val view = LocalView.current
    val isDark = LocalLiquidGlassPalette.current.isDark
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val indigo = if (isDark) LiquidGlassColors.DarkIndigo else LiquidGlassColors.LightIndigo
    val coral = if (isDark) LiquidGlassColors.DarkRed else LiquidGlassColors.LightRed
    var expanded by rememberSaveable(timeline.date.toString()) { mutableStateOf(false) }

    val semanticSummary = resources.getString(
        R.string.analytics_timeline_semantics,
        timeline.date.format(shortDateFmt),
        timeline.entries.size,
        formatCompactDuration(timeline.totalFocusMs),
        timeline.totalInterruptions,
    )

    AnalyticsSectionCard(
        title = resources.getString(R.string.analytics_timeline_section_title),
        subtitle = resources.getString(R.string.analytics_timeline_section_subtitle),
        trailingBadge = resources.getString(R.string.analytics_single_day, timeline.date.format(shortDateFmt)),
    ) {
        // 7-day interactive day selector strip
        if (dayStrip.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                dayStrip.forEach { day ->
                    val isSelected = day.date == timeline.date
                    val isToday = day.date == today
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) {
                                    indigo.copy(alpha = if (isDark) 0.24f else 0.13f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                            )
                            .border(
                                width = if (isSelected) 1.dp else 0.dp,
                                color = if (isSelected) indigo.copy(alpha = 0.55f) else Color.Transparent,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .semantics { selected = isSelected }
                            .clickable(role = Role.RadioButton) {
                                if (!isSelected) {
                                    LiquidGlassHaptics.segmentTick(view)
                                    onSelectDate(day.date)
                                }
                            }
                            .padding(vertical = 7.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = if (isToday) {
                                resources.getString(R.string.analytics_timeline_today_short)
                            } else {
                                weekdayShort(day.date)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) indigo else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Text(
                            text = "${day.date.dayOfMonth}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) indigo else MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.height(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (day.focusMinutes > 0) {
                                Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(indigo))
                            }
                            if (day.interruptionCount > 0) {
                                Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(coral))
                            }
                            if (day.voluntaryWinCount > 0) {
                                Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(palette.resist))
                            }
                        }
                    }
                }
            }
        }

        // Peak distraction callout
        val peak = timeline.peakWindow
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = if (peak != null) {
                coral.copy(alpha = if (isDark) 0.14f else 0.08f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (peak != null) coral else palette.resist),
                )
                Text(
                    text = when {
                        peak == null -> resources.getString(R.string.analytics_timeline_no_interruptions_today)
                        !peak.topTargetLabel.isNullOrBlank() -> resources.getString(
                            R.string.analytics_timeline_peak_window_with_app,
                            formatPeakWindowSpan(peak),
                            peak.interruptionCount,
                            peak.topTargetLabel,
                        )
                        else -> resources.getString(
                            R.string.analytics_timeline_peak_window,
                            formatPeakWindowSpan(peak),
                            peak.interruptionCount,
                        )
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        // 24-hour interactive rhythm strip
        HourlyAttentionRhythmStrip(
            hourly = timeline.hourlyProfile,
            indigo = indigo,
            blue = palette.request,
            coral = coral,
            emerald = palette.resist,
            gridLine = palette.gridLine,
            reduceMotion = reduceMotion,
            semanticDescription = semanticSummary,
        )

        // Compact daily summary chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (timeline.totalFocusMs > 0L) {
                SummaryMicroTag(
                    text = resources.getString(
                        R.string.analytics_timeline_summary_focus,
                        formatCompactDuration(timeline.totalFocusMs),
                    ),
                    color = indigo,
                )
            }
            if (timeline.totalUsageMs > 0L) {
                SummaryMicroTag(
                    text = resources.getString(
                        R.string.analytics_timeline_summary_usage,
                        formatCompactDuration(timeline.totalUsageMs),
                    ),
                    color = palette.request,
                )
            }
            SummaryMicroTag(
                text = resources.getString(R.string.analytics_timeline_summary_interrupts, timeline.totalInterruptions),
                color = coral,
            )
            if (timeline.totalVoluntaryWins > 0) {
                SummaryMicroTag(
                    text = resources.getString(R.string.analytics_timeline_summary_wins, timeline.totalVoluntaryWins),
                    color = palette.resist,
                )
            }
        }

        // Vertical Behavior Timeline (animated crossfade on date change)
        AnimatedContent(
            targetState = timeline,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(140))
                }
            },
            label = "daily_timeline",
        ) { daySnapshot ->
            if (daySnapshot.isEmpty) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(vertical = 20.dp, horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = resources.getString(R.string.analytics_timeline_empty_day),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val visibleEntries = if (expanded) daySnapshot.entries else daySnapshot.entries.take(8)
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    visibleEntries.forEachIndexed { index, entry ->
                        TimelineRowItem(
                            entry = entry,
                            zoneId = daySnapshot.zoneId,
                            isFirst = index == 0,
                            isLast = index == visibleEntries.lastIndex,
                            indigo = indigo,
                            blue = palette.request,
                            coral = coral,
                            emerald = palette.resist,
                            amber = palette.warning,
                            onClick = { onOpenFullReview(daySnapshot.date, entry) },
                        )
                    }
                    if (daySnapshot.entries.size > 8) {
                        TextButton(
                            onClick = { expanded = !expanded },
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Text(
                                text = if (expanded) {
                                    resources.getString(R.string.analytics_timeline_collapse)
                                } else {
                                    resources.getString(
                                        R.string.analytics_timeline_expand_all,
                                        daySnapshot.entries.size,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlyAttentionRhythmStrip(
    hourly: List<AttentionTimelinePolicy.HourBucket>,
    indigo: Color,
    blue: Color,
    coral: Color,
    emerald: Color,
    gridLine: Color,
    reduceMotion: Boolean,
    semanticDescription: String,
) {
    val resources = LocalResources.current
    val view = LocalView.current
    var selectedHour by remember { mutableIntStateOf(-1) }
    val progress = remember(hourly, reduceMotion) { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(hourly, reduceMotion) {
        if (reduceMotion) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        }
    }

    val maxInterrupts = hourly.maxOfOrNull { it.interruptionCount }?.coerceAtLeast(1) ?: 1
    val selectedBucket = hourly.getOrNull(selectedHour)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = resources.getString(R.string.analytics_timeline_hourly_title),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TinyLegend(indigo, resources.getString(R.string.analytics_timeline_legend_focus))
                TinyLegend(blue, resources.getString(R.string.analytics_timeline_legend_usage))
                TinyLegend(coral, resources.getString(R.string.analytics_timeline_legend_interrupt))
            }
        }

        val highlightTrack = MaterialTheme.colorScheme.primary.copy(alpha = 0.09f)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .semantics { contentDescription = semanticDescription }
                .chartHorizontalScrub(hourly) { x, width ->
                    val h = ((x / width.coerceAtLeast(1)) * 24f).toInt().coerceIn(0, 23)
                    if (h != selectedHour) {
                        LiquidGlassHaptics.segmentTick(view)
                        selectedHour = h
                    }
                },
        ) {
            val topY = 8.dp.toPx()
            val bottomY = size.height - 6.dp.toPx()
            val chartH = (bottomY - topY).coerceAtLeast(12f)
            val slotW = size.width / 24f
            val barW = (slotW * 0.62f).coerceIn(3.dp.toPx(), 10.dp.toPx())
            val corner = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            val anim = progress.value

            // Baseline
            drawLine(
                color = gridLine,
                start = Offset(0f, bottomY),
                end = Offset(size.width, bottomY),
                strokeWidth = 1f,
            )
            // 6h vertical markers
            for (h in listOf(6, 12, 18)) {
                val x = h * slotW
                drawLine(
                    color = gridLine.copy(alpha = 0.55f),
                    start = Offset(x, topY),
                    end = Offset(x, bottomY),
                    strokeWidth = 1f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)),
                )
            }

            hourly.forEach { bucket ->
                val cx = (bucket.hour + 0.5f) * slotW
                if (bucket.hour == selectedHour) {
                    drawRoundRect(
                        color = highlightTrack,
                        topLeft = Offset(bucket.hour * slotW, topY),
                        size = Size(slotW, chartH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                }
                val leftX = cx - barW * 0.5f
                if (bucket.focusMinutes > 0) {
                    val h = ((bucket.focusMinutes / 60f) * chartH * anim).coerceAtLeast(4.dp.toPx())
                    drawRoundRect(
                        color = indigo,
                        topLeft = Offset(leftX, bottomY - h),
                        size = Size(barW, h),
                        cornerRadius = corner,
                    )
                } else if (bucket.usageMinutes > 0) {
                    val h = ((bucket.usageMinutes / 60f) * chartH * anim).coerceAtLeast(4.dp.toPx())
                    drawRoundRect(
                        color = blue.copy(alpha = 0.62f),
                        topLeft = Offset(leftX, bottomY - h),
                        size = Size(barW, h),
                        cornerRadius = corner,
                    )
                }
                if (bucket.interruptionCount > 0) {
                    val norm = bucket.interruptionCount.toFloat() / maxInterrupts.toFloat()
                    val h = (norm * chartH * 0.82f * anim).coerceAtLeast(5.dp.toPx())
                    drawRoundRect(
                        color = coral.copy(alpha = 0.86f),
                        topLeft = Offset(leftX + barW * 0.25f, bottomY - h),
                        size = Size((barW * 0.55f).coerceAtLeast(2.5.dp.toPx()), h),
                        cornerRadius = corner,
                    )
                }
                if (bucket.resistCount > 0) {
                    drawCircle(
                        color = emerald,
                        radius = 2.4.dp.toPx(),
                        center = Offset(cx, topY + 2.dp.toPx()),
                    )
                }
            }
        }

        // 00 / 06 / 12 / 18 / 24 hour labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("00:00", "06:00", "12:00", "18:00", "24:00").forEach { tick ->
                Text(
                    text = tick,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        AnimatedVisibility(visible = selectedBucket != null) {
            selectedBucket?.let { b ->
                Text(
                    text = resources.getString(
                        R.string.analytics_timeline_hour_detail,
                        b.hour,
                        (b.hour + 1) % 24,
                        b.focusMinutes,
                        b.usageMinutes,
                        b.interruptionCount,
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun TimelineRowItem(
    entry: AttentionTimelinePolicy.TimelineEntry,
    zoneId: ZoneId,
    isFirst: Boolean,
    isLast: Boolean,
    indigo: Color,
    blue: Color,
    coral: Color,
    emerald: Color,
    amber: Color,
    onClick: () -> Unit,
) {
    val resources = LocalResources.current
    val isDark = LocalLiquidGlassPalette.current.isDark
    val railColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val startText = formatClockTime(entry.startAt, zoneId)
    val nodeColor = when (entry.kind) {
        AttentionTimelinePolicy.TimelineKind.WAKE_UP -> amber
        AttentionTimelinePolicy.TimelineKind.BEDTIME -> indigo
        AttentionTimelinePolicy.TimelineKind.FOCUS -> indigo
        AttentionTimelinePolicy.TimelineKind.USAGE_SESSION -> blue
        AttentionTimelinePolicy.TimelineKind.INTERCEPTION -> coral
        AttentionTimelinePolicy.TimelineKind.VOLUNTARY_RESIST,
        AttentionTimelinePolicy.TimelineKind.EARLY_EXIT -> emerald
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.Top,
    ) {
        // Left tabular clock column
        Text(
            text = startText,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .width(44.dp)
                .padding(top = 8.dp),
            textAlign = TextAlign.End,
        )

        // Vertical timeline rail + node
        Box(
            modifier = Modifier
                .width(22.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (!isFirst) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .height(14.dp)
                        .background(railColor),
                )
            }
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .padding(top = 14.dp)
                        .width(1.5.dp)
                        .fillMaxHeight()
                        .background(railColor),
                )
            }
            Box(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .size(if (entry.kind == AttentionTimelinePolicy.TimelineKind.FOCUS) 9.dp else 7.dp)
                    .clip(CircleShape)
                    .background(nodeColor),
            )
        }

        // Right visual event block (styled after user's sketch + Apple Health Sleep Stages)
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 8.dp),
        ) {
            when (entry.kind) {
                AttentionTimelinePolicy.TimelineKind.WAKE_UP,
                AttentionTimelinePolicy.TimelineKind.BEDTIME -> {
                    val milestoneLabel = if (entry.kind == AttentionTimelinePolicy.TimelineKind.WAKE_UP) {
                        resources.getString(R.string.analytics_timeline_wake_up)
                    } else {
                        resources.getString(R.string.analytics_timeline_bedtime)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = nodeColor.copy(alpha = 0.45f),
                        )
                        Text(
                            text = milestoneLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = nodeColor,
                        )
                        if (entry.kind == AttentionTimelinePolicy.TimelineKind.WAKE_UP && entry.durationMs > 0L) {
                            Text(
                                text = resources.getString(
                                    R.string.analytics_timeline_sleep_duration,
                                    formatCompactDuration(entry.durationMs),
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                AttentionTimelinePolicy.TimelineKind.FOCUS -> {
                    // Solid rich Focus block (███████ 专注)
                    val minutes = (entry.durationMs / 60_000L).toInt().coerceAtLeast(1)
                    val blockHeight = (42 + (minutes / 10).coerceAtMost(32)).dp
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = blockHeight)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        indigo.copy(alpha = if (isDark) 0.90f else 0.88f),
                                        indigo.copy(alpha = if (isDark) 0.68f else 0.70f),
                                    ),
                                ),
                            )
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title.ifBlank {
                                        resources.getString(R.string.analytics_timeline_focus_label)
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$startText – ${formatClockTime(entry.endAt, zoneId)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White.copy(alpha = 0.82f),
                                )
                            }
                            Text(
                                text = if (entry.focusEvidence == AttentionTimelinePolicy.FocusEvidence.ENTRY_ONLY) {
                                    resources.getString(R.string.analytics_focus_entry_only)
                                } else if (entry.isActiveNow) {
                                    resources.getString(R.string.analytics_timeline_active_now)
                                } else {
                                    formatCompactDuration(entry.durationMs)
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                        }
                    }
                }

                AttentionTimelinePolicy.TimelineKind.USAGE_SESSION -> {
                    // Soft hatched Usage block (░░░░░░░ 微信)
                    val hatchColor = blue.copy(alpha = if (isDark) 0.14f else 0.10f)
                    val bgColor = blue.copy(alpha = if (isDark) 0.16f else 0.09f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(bgColor)
                            .border(0.75.dp, blue.copy(alpha = 0.28f), RoundedCornerShape(12.dp)),
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val step = 10.dp.toPx()
                            var x = -size.height
                            while (x < size.width + size.height) {
                                drawLine(
                                    color = hatchColor,
                                    start = Offset(x, size.height),
                                    end = Offset(x + size.height, 0f),
                                    strokeWidth = 1.5.dp.toPx(),
                                )
                                x += step
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (entry.endedEarly) {
                                    val savedStr = if (entry.savedDurationMs > 0L) {
                                        " · ${resources.getString(R.string.analytics_timeline_saved_short, formatCompactDuration(entry.savedDurationMs))}"
                                    } else ""
                                    Text(
                                        text = resources.getString(R.string.analytics_timeline_early_exit_tag) + savedStr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = emerald,
                                    )
                                }
                            }
                            Text(
                                text = formatCompactDuration(entry.durationMs),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Medium,
                                color = blue,
                            )
                        }
                    }
                }

                AttentionTimelinePolicy.TimelineKind.INTERCEPTION -> {
                    val label = if (entry.count > 1) {
                        resources.getString(R.string.analytics_timeline_intercept_cluster, entry.title, entry.count)
                    } else {
                        resources.getString(R.string.analytics_timeline_intercept_prefix, entry.title)
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = coral.copy(alpha = if (isDark) 0.16f else 0.09f),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Medium,
                            color = coral,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        )
                    }
                }

                AttentionTimelinePolicy.TimelineKind.VOLUNTARY_RESIST,
                AttentionTimelinePolicy.TimelineKind.EARLY_EXIT -> {
                    val label = when {
                        entry.kind == AttentionTimelinePolicy.TimelineKind.EARLY_EXIT -> {
                            val base = resources.getString(R.string.analytics_timeline_early_end_prefix, entry.title)
                            if (entry.savedDurationMs > 0L) {
                                "$base · ${resources.getString(R.string.analytics_timeline_saved_short, formatCompactDuration(entry.savedDurationMs))}"
                            } else base
                        }
                        entry.count > 1 -> resources.getString(
                            R.string.analytics_timeline_resist_cluster,
                            entry.title,
                            entry.count,
                        )
                        else -> resources.getString(R.string.analytics_timeline_resist_prefix, entry.title)
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = emerald.copy(alpha = if (isDark) 0.16f else 0.09f),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Medium,
                            color = emerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Q2: "What repeated app-reopening habits do I have?"
 */
@Composable
internal fun ReopenHabitCard(
    snapshot: ReopenHabitPolicy.ReopenHabitSnapshot,
    palette: AnalyticsPalette,
    onOpenAppReview: (String) -> Unit,
) {
    val resources = LocalResources.current
    val isDark = LocalLiquidGlassPalette.current.isDark
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val coral = if (isDark) LiquidGlassColors.DarkRed else LiquidGlassColors.LightRed
    val amber = if (isDark) LiquidGlassColors.DarkOrange else LiquidGlassColors.LightOrange

    AnalyticsSectionCard(
        title = resources.getString(R.string.analytics_reopen_section_title),
        subtitle = resources.getString(R.string.analytics_reopen_section_subtitle, snapshot.thresholdMinutes),
    ) {
        if (!snapshot.hasAnyData) {
            Text(
                text = resources.getString(R.string.analytics_reopen_empty_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@AnalyticsSectionCard
        }

        // Editorial natural-language observation callout
        val accentBar = if (snapshot.rapidReRequestCount > 0) coral else palette.resist
        val narrative = when {
            snapshot.rapidReRequestCount == 0 -> resources.getString(
                R.string.analytics_reopen_calm_summary,
                snapshot.validGapSampleCount,
            )
            snapshot.rangeDays == 1L && snapshot.dominantPeriod != null -> resources.getString(
                R.string.analytics_reopen_today_with_period,
                snapshot.rapidReRequestCount,
                snapshot.thresholdMinutes,
                snapshot.dominantPeriod.count,
                formatPeriodName(resources, snapshot.dominantPeriod.period),
            )
            snapshot.rangeDays == 1L -> resources.getString(
                R.string.analytics_reopen_today_simple,
                snapshot.rapidReRequestCount,
                snapshot.thresholdMinutes,
            )
            snapshot.dominantPeriod != null -> resources.getString(
                R.string.analytics_reopen_headline_with_period,
                snapshot.rangeDays.toInt(),
                snapshot.rapidReRequestCount,
                snapshot.thresholdMinutes,
                snapshot.dominantPeriod.count,
                formatPeriodName(resources, snapshot.dominantPeriod.period),
            )
            else -> resources.getString(
                R.string.analytics_reopen_headline_simple,
                snapshot.rangeDays.toInt(),
                snapshot.rapidReRequestCount,
                snapshot.thresholdMinutes,
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = accentBar.copy(alpha = if (isDark) 0.14f else 0.08f),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(accentBar),
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = narrative,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (snapshot.isInProgress) {
                        Text(
                            text = resources.getString(R.string.analytics_weekly_report_current_badge),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    } else snapshot.rapidReRequestDelta?.let { delta ->
                        val deltaColor = when {
                            delta < 0 -> palette.resist
                            delta > 0 -> coral
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val deltaText = when {
                            delta < 0 -> resources.getString(R.string.analytics_reopen_delta_down, abs(delta))
                            delta > 0 -> resources.getString(R.string.analytics_reopen_delta_up, delta)
                            else -> resources.getString(R.string.analytics_reopen_delta_same)
                        }
                        Text(
                            text = deltaText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = deltaColor,
                        )
                    }
                }
            }
        }

        // Longest loop chain callout
        snapshot.longestChain?.let { chain ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = amber.copy(alpha = if (isDark) 0.14f else 0.08f),
            ) {
                Text(
                    text = resources.getString(R.string.analytics_reopen_chain_callout, chain.label, chain.count),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = amber,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        // Time-of-day distribution bar
        if (snapshot.rapidReRequestCount > 0) {
            val anim = remember(snapshot, reduceMotion) { Animatable(if (reduceMotion) 1f else 0f) }
            LaunchedEffect(snapshot, reduceMotion) {
                if (reduceMotion) anim.snapTo(1f) else {
                    anim.snapTo(0f)
                    anim.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
                }
            }
            val maxCount = snapshot.periodDistribution.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = resources.getString(R.string.analytics_reopen_period_distribution_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                snapshot.periodDistribution.forEach { bucket ->
                    val isPeak = bucket.period == snapshot.dominantPeriod?.period && bucket.count > 0
                    val barColor = if (isPeak) coral else palette.request.copy(alpha = 0.65f)
                    val fraction = (bucket.count.toFloat() / maxCount.toFloat()) * anim.value
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = formatPeriodName(resources, bucket.period),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPeak) coral else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isPeak) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.width(38.dp),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        ) {
                            if (bucket.count > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction.coerceIn(0.04f, 1f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(barColor),
                                )
                            }
                        }
                        Text(
                            text = "${bucket.count}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Medium,
                            color = if (isPeak) coral else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(28.dp),
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
        }

        // Top repeatedly-reopened apps
        if (snapshot.appLoops.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = resources.getString(R.string.analytics_reopen_top_apps_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column {
                        snapshot.appLoops.take(5).forEachIndexed { idx, appLoop ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.Button) { onOpenAppReview(appLoop.targetKey) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = appLoop.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val medianStr = appLoop.medianGapMs?.let(::formatCompactDuration) ?: "—"
                                    val shortestStr = appLoop.shortestGapMs?.let(::formatCompactDuration) ?: "—"
                                    val detail = if (appLoop.dominantPeriod != null) {
                                        resources.getString(
                                            R.string.analytics_reopen_app_detail,
                                            medianStr,
                                            shortestStr,
                                            formatPeriodName(resources, appLoop.dominantPeriod),
                                        )
                                    } else {
                                        resources.getString(
                                            R.string.analytics_reopen_app_detail_no_period,
                                            medianStr,
                                            shortestStr,
                                        )
                                    }
                                    Text(
                                        text = detail,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(coral.copy(alpha = if (isDark) 0.20f else 0.11f))
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = resources.getString(
                                            R.string.analytics_reopen_app_count_badge,
                                            appLoop.rapidCount,
                                        ),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = coral,
                                    )
                                }
                                PerfIcon(
                                    imageVector = PerfIcon.KeyboardArrowRight,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    contentDescription = null,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Rapid post-interception retry observation
        if (snapshot.rapidReBlockCount > 0) {
            val text = if (snapshot.reBlockDominantPeriod != null) {
                resources.getString(
                    R.string.analytics_reopen_reblock_callout,
                    snapshot.rapidReBlockCount,
                    formatPeriodName(resources, snapshot.reBlockDominantPeriod.period),
                )
            } else {
                resources.getString(
                    R.string.analytics_reopen_reblock_callout_simple,
                    snapshot.rapidReBlockCount,
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private enum class RuleFilter { ALL, ACTIVE, FREQUENTLY_DISABLED, COMPARED }

/**
 * Q3: "Which rules are helping me?"
 * Every rule can be tapped to open its own dedicated RuleReviewPage.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RuleEffectivenessSectionCard(
    catalog: RuleEffectivenessPolicy.RuleReviewCatalog,
    palette: AnalyticsPalette,
    onOpenRuleReview: (String) -> Unit,
) {
    val resources = LocalResources.current
    val isDark = LocalLiquidGlassPalette.current.isDark
    val amber = if (isDark) LiquidGlassColors.DarkOrange else LiquidGlassColors.LightOrange
    val coral = if (isDark) LiquidGlassColors.DarkRed else LiquidGlassColors.LightRed
    var selectedFilter by rememberSaveable { mutableStateOf(RuleFilter.ALL) }
    var showAll by rememberSaveable { mutableStateOf(false) }

    val filtered = remember(catalog, selectedFilter) {
        when (selectedFilter) {
            RuleFilter.ALL -> catalog.rules
            RuleFilter.ACTIVE -> catalog.rules.filter { it.triggerCount > 0 }.sortedByDescending { it.triggerCount }
            RuleFilter.FREQUENTLY_DISABLED -> catalog.frequentlyDisabledRules
            RuleFilter.COMPARED -> catalog.rulesWithBeforeAfter
        }
    }

    AnalyticsSectionCard(
        title = resources.getString(R.string.analytics_rules_section_title),
        subtitle = resources.getString(R.string.analytics_rules_section_subtitle),
    ) {
        if (catalog.frequentlyDisabledRules.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = amber.copy(alpha = if (isDark) 0.16f else 0.10f),
            ) {
                Text(
                    text = resources.getString(
                        R.string.analytics_rules_frequently_disabled_banner,
                        catalog.frequentlyDisabledRules.size,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = amber,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                RuleFilter.ALL to resources.getString(R.string.analytics_rules_filter_all),
                RuleFilter.ACTIVE to resources.getString(R.string.analytics_rules_filter_active),
                RuleFilter.FREQUENTLY_DISABLED to resources.getString(R.string.analytics_rules_filter_disabled),
                RuleFilter.COMPARED to resources.getString(R.string.analytics_rules_filter_compared),
            ).forEach { (filter, label) ->
                LiquidGlassChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = label,
                )
            }
        }

        if (filtered.isEmpty()) {
            Text(
                text = resources.getString(R.string.analytics_rules_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val visible = if (showAll) filtered else filtered.take(5)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column {
                    visible.forEachIndexed { idx, rule ->
                        if (idx > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            )
                        }
                        RuleSummaryRow(
                            rule = rule,
                            palette = palette,
                            amber = amber,
                            coral = coral,
                            onClick = { onOpenRuleReview(rule.ruleKey) },
                        )
                    }
                }
            }

            if (filtered.size > 5) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    TextButton(onClick = { showAll = !showAll }) {
                        Text(
                            text = if (showAll) {
                                resources.getString(R.string.analytics_rules_show_less)
                            } else {
                                resources.getString(R.string.analytics_rules_show_more, filtered.size)
                            },
                        )
                    }
                }
            }
        }

        Text(
            text = resources.getString(R.string.analytics_rules_non_causality_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleSummaryRow(
    rule: RuleEffectivenessPolicy.RuleReviewSummary,
    palette: AnalyticsPalette,
    amber: Color,
    coral: Color,
    onClick: () -> Unit,
) {
    val resources = LocalResources.current
    val isDark = LocalLiquidGlassPalette.current.isDark
    val kindColor = when (rule.ruleKind) {
        RuleEffectivenessPolicy.RuleKind.USAGE_GUARD_APP,
        RuleEffectivenessPolicy.RuleKind.USAGE_GUARD_RULE -> palette.request
        RuleEffectivenessPolicy.RuleKind.APP_BLOCKER -> palette.intercept
        RuleEffectivenessPolicy.RuleKind.URL_BLOCKER -> palette.resist
        RuleEffectivenessPolicy.RuleKind.FOCUS_RULE -> amber
        RuleEffectivenessPolicy.RuleKind.SELECTOR_INTERCEPT -> coral
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(kindColor.copy(alpha = if (isDark) 0.22f else 0.12f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = formatRuleKindLabel(resources, rule.ruleKind),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = kindColor,
                    )
                }
                Text(
                    text = rule.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }

            val statsText = if (rule.ruleKind == RuleEffectivenessPolicy.RuleKind.USAGE_GUARD_APP ||
                rule.ruleKind == RuleEffectivenessPolicy.RuleKind.USAGE_GUARD_RULE
            ) {
                resources.getString(
                    R.string.analytics_rules_row_stats,
                    rule.triggerCount,
                    rule.abandonedRequestCount,
                    rule.earlyExitCount,
                )
            } else {
                resources.getString(
                    R.string.analytics_rules_row_stats_simple,
                    rule.triggerCount,
                    rule.earlyExitCount,
                )
            }
            Text(
                text = statsText,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (rule.temporaryDisableCount > 0) {
                    SummaryMicroTag(
                        text = resources.getString(R.string.analytics_rules_disabled_badge, rule.temporaryDisableCount),
                        color = if (rule.frequentlyDisabled) coral else amber,
                    )
                }
                val comp = rule.beforeAfterComparison
                if (comp.status == RuleEffectivenessPolicy.ComparisonStatus.OBSERVED && comp.deltaMedianMs != null) {
                    val delta = comp.deltaMedianMs
                    if (delta != 0L) {
                        val isLonger = delta > 0L
                        SummaryMicroTag(
                            text = if (isLonger) {
                                resources.getString(R.string.analytics_rules_interval_up, formatCompactDuration(delta))
                            } else {
                                resources.getString(
                                    R.string.analytics_rules_interval_down,
                                    formatCompactDuration(abs(delta)),
                                )
                            },
                            color = if (isLonger) palette.resist else coral,
                        )
                    }
                }
            }
        }
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            contentDescription = null,
        )
    }
}

@Composable
internal fun SummaryMicroTag(
    text: String,
    color: Color,
) {
    val isDark = LocalLiquidGlassPalette.current.isDark
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = if (isDark) 0.18f else 0.11f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Medium,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun TinyLegend(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun weekdayShort(date: LocalDate): String = when (date.dayOfWeek.value) {
    1 -> HomePhrase.MON.text()
    2 -> HomePhrase.TUE.text()
    3 -> HomePhrase.WED.text()
    4 -> HomePhrase.THU.text()
    5 -> HomePhrase.FRI.text()
    6 -> HomePhrase.SAT.text()
    else -> HomePhrase.SUN.text()
}
