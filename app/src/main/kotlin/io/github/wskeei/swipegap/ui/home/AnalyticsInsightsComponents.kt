package io.github.wskeei.swipegap.ui.home

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.util.AttentionTimelinePolicy
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.ReopenHabitPolicy
import io.github.wskeei.swipegap.util.RuleEffectivenessPolicy
import io.github.wskeei.swipegap.util.SelfControlIntervalPolicy
import io.github.wskeei.swipegap.util.WeeklyReportPolicy
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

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
