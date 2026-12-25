package io.github.wskeei.swipegap.ui.home

import android.content.res.Resources
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Pure formatting and presentation helpers for App Blocker usage analytics.
 * Keeps charts, summary headers, and TalkBack alternatives consistent across screens.
 */
object AppBlockerAnalyticsPresentation {
    private val shortDateFormatter = DateTimeFormatter.ofPattern("MM-dd", Locale.ROOT)

    data class ChartColumn(
        val date: LocalDate,
        val shortLabel: String,
        val fullDateLabel: String,
        val currentMs: Long,
        val previousMs: Long,
    )

    data class AxisScale(
        val topMinutes: Int,
        val midMinutes: Int,
    ) {
        val midMinutesExact: Double get() = topMinutes / 2.0
        val topLabel: String get() = formatAxisTickMinutes(topMinutes)
        val midLabel: String get() = formatAxisTickMinutes(midMinutesExact)
        val topMs: Long get() = topMinutes * 60_000L
    }

    fun formatDuration(resources: Resources, durationMs: Long): String {
        val safeMs = durationMs.coerceAtLeast(0L)
        if (safeMs == 0L) {
            return resources.getString(R.string.app_blocker_analytics_duration_zero)
        }
        val totalMinutes = safeMs / 60_000L
        if (totalMinutes == 0L) {
            return resources.getString(R.string.app_blocker_analytics_duration_under_min)
        }
        return formatMinutes(resources, totalMinutes.toInt())
    }

    fun formatMinutes(resources: Resources, minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        if (safe == 0) return resources.getString(R.string.app_blocker_analytics_duration_zero)
        val hours = safe / 60
        val rem = safe % 60
        return when {
            hours > 0 && rem > 0 -> resources.getString(
                R.string.app_blocker_analytics_duration_hour_min,
                hours,
                rem,
            )
            hours > 0 -> resources.getString(R.string.app_blocker_analytics_duration_hour, hours)
            else -> resources.getString(R.string.app_blocker_analytics_duration_min, rem)
        }
    }

    fun formatMinutesPlain(minutes: Int, zh: Boolean): String {
        val safe = minutes.coerceAtLeast(0)
        val hours = safe / 60
        val rem = safe % 60
        return if (zh) {
            when {
                hours > 0 && rem > 0 -> "${hours}小时${rem}分"
                hours > 0 -> "${hours}小时"
                else -> "${rem}分钟"
            }
        } else {
            when {
                hours > 0 && rem > 0 -> "${hours}h ${rem}m"
                hours > 0 -> "${hours}h"
                else -> "${rem}m"
            }
        }
    }

    fun formatDeltaPercent(deltaPercent: Double?): String? {
        val value = deltaPercent ?: return null
        val absRounded = abs(value).roundToInt()
        return if (absRounded == 0 && abs(value) > 0.0) "<1%" else "$absRounded%"
    }

    fun formatDeltaSummary(
        resources: Resources,
        direction: AppBlockerAnalyticsPolicy.UsageTrendDirection,
        deltaPercent: Double?,
    ): String {
        val pct = formatDeltaPercent(deltaPercent)
        return when (direction) {
            AppBlockerAnalyticsPolicy.UsageTrendDirection.Decreased ->
                resources.getString(R.string.app_blocker_analytics_delta_decreased, pct ?: "0%")
            AppBlockerAnalyticsPolicy.UsageTrendDirection.Increased ->
                resources.getString(R.string.app_blocker_analytics_delta_increased, pct ?: "0%")
            AppBlockerAnalyticsPolicy.UsageTrendDirection.Flat ->
                resources.getString(R.string.app_blocker_analytics_delta_flat)
            AppBlockerAnalyticsPolicy.UsageTrendDirection.Unavailable ->
                resources.getString(R.string.app_blocker_analytics_delta_unavailable)
        }
    }

    fun formatCompactDeltaBadge(
        direction: AppBlockerAnalyticsPolicy.UsageTrendDirection,
        deltaPercent: Double?,
    ): String? {
        val pct = formatDeltaPercent(deltaPercent)
        return when (direction) {
            AppBlockerAnalyticsPolicy.UsageTrendDirection.Decreased -> "↓ ${pct ?: "0%"}"
            AppBlockerAnalyticsPolicy.UsageTrendDirection.Increased -> "↑ ${pct ?: "0%"}"
            AppBlockerAnalyticsPolicy.UsageTrendDirection.Flat -> "0%"
            AppBlockerAnalyticsPolicy.UsageTrendDirection.Unavailable -> null
        }
    }

    fun columnsForFilter(
        snapshot: AppBlockerAnalyticsPolicy.AppBlockerAnalyticsSnapshot,
        filter: AppBlockerAnalyticsPolicy.TargetFilter,
    ): List<ChartColumn> {
        return snapshot.dailySeries.map { point ->
            val current = when (filter) {
                AppBlockerAnalyticsPolicy.TargetFilter.All -> point.totalMs
                AppBlockerAnalyticsPolicy.TargetFilter.Groups -> point.groupMs
                AppBlockerAnalyticsPolicy.TargetFilter.Apps -> point.appMs
            }
            val prev = when (filter) {
                AppBlockerAnalyticsPolicy.TargetFilter.All -> point.previousTotalMs
                AppBlockerAnalyticsPolicy.TargetFilter.Groups -> point.previousGroupMs
                AppBlockerAnalyticsPolicy.TargetFilter.Apps -> point.previousAppMs
            }
            ChartColumn(
                date = point.date,
                shortLabel = shortDateFormatter.format(point.date),
                fullDateLabel = point.date.toString(),
                currentMs = current,
                previousMs = prev,
            )
        }
    }

    fun columnsForTarget(
        target: AppBlockerAnalyticsPolicy.TargetUsageSummary,
    ): List<ChartColumn> {
        return target.dailySeries.map { day ->
            ChartColumn(
                date = day.date,
                shortLabel = shortDateFormatter.format(day.date),
                fullDateLabel = day.date.toString(),
                currentMs = day.currentMs,
                previousMs = day.previousMs,
            )
        }
    }

    /** Rounds chart max up to a clean minute ceiling (5, 10, 15, 30, 60, 120, ...). */
    fun computeAxisScale(maxMs: Long): AxisScale {
        val rawMinutes = ceil(maxMs.coerceAtLeast(0L) / 60_000.0).toInt().coerceAtLeast(1)
        val top = when {
            rawMinutes <= 5 -> 5
            rawMinutes <= 10 -> 10
            rawMinutes <= 20 -> 20
            rawMinutes <= 30 -> 30
            rawMinutes <= 60 -> 60
            rawMinutes <= 120 -> 120
            rawMinutes <= 180 -> 180
            rawMinutes <= 240 -> 240
            else -> ((rawMinutes + 59) / 60) * 60
        }
        return AxisScale(topMinutes = top, midMinutes = top / 2)
    }

    fun formatAxisTickMinutes(minutes: Int): String = formatAxisTickMinutes(minutes.toDouble())

    fun formatAxisTickMinutes(minutes: Double): String {
        if (!minutes.isFinite() || minutes <= 0.0) return "0"
        val hours = minutes >= 60.0
        val value = if (hours) minutes / 60.0 else minutes
        val number = if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(Locale.ROOT, value)
        return number + if (hours) "h" else "m"
    }
}
