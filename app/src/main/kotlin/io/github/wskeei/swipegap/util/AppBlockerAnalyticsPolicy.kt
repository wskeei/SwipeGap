package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.AppBlockerUsageLog
import io.github.wskeei.swipegap.data.AppBlockerWindowOverride
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.BlockTimeRule.Companion.TARGET_TYPE_APP
import io.github.wskeei.swipegap.data.BlockTimeRule.Companion.TARGET_TYPE_GROUP
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range
import java.time.LocalDate

object AppBlockerAnalyticsPolicy {
    enum class TargetFilter { All, Groups, Apps }
    enum class UsageTrendDirection { Decreased, Increased, Flat, Unavailable }

    data class DailyUsagePoint(
        val date: LocalDate,
        val totalMs: Long,
        val groupMs: Long,
        val appMs: Long,
        val previousTotalMs: Long,
        val previousGroupMs: Long,
        val previousAppMs: Long,
    )

    data class MemberAppUsage(
        val packageName: String,
        val appLabel: String,
        val totalMs: Long,
        val share: Float,
    )

    data class TargetDailyUsage(val date: LocalDate, val currentMs: Long, val previousMs: Long)

    data class TargetUsageSummary(
        val targetType: Int,
        val targetId: String,
        val label: String,
        val currentMs: Long,
        val previousMs: Long,
        val dailyAverageMs: Long,
        val previousDailyAverageMs: Long,
        val deltaMs: Long,
        val deltaPercent: Double?,
        val trendDirection: UsageTrendDirection,
        val allowedDurationMinutes: Int?,
        val memberCount: Int,
        val dailySeries: List<TargetDailyUsage>,
        val memberBreakdown: List<MemberAppUsage>,
        val activeEarlyEndRuleCount: Int = 0,
    )

    data class AppBlockerAnalyticsSnapshot(
        val range: Range,
        val startDate: LocalDate,
        val endDate: LocalDate,
        val previousStartDate: LocalDate,
        val previousEndDate: LocalDate,
        val totalUsageMs: Long,
        val previousTotalUsageMs: Long,
        val dailyAverageMs: Long,
        val previousDailyAverageMs: Long,
        val deltaMs: Long,
        val deltaPercent: Double?,
        val trendDirection: UsageTrendDirection,
        val groupTotalMs: Long,
        val previousGroupTotalMs: Long,
        val appTotalMs: Long,
        val previousAppTotalMs: Long,
        val dailySeries: List<DailyUsagePoint>,
        val groupItems: List<TargetUsageSummary>,
        val appItems: List<TargetUsageSummary>,
        val allItems: List<TargetUsageSummary>,
        val hasData: Boolean,
        val isInProgress: Boolean = true,
    ) {
        fun items(filter: TargetFilter) = when (filter) {
            TargetFilter.All -> allItems
            TargetFilter.Groups -> groupItems
            TargetFilter.Apps -> appItems
        }
    }

    fun trend(current: Long, previous: Long) = when {
        current == previous -> UsageTrendDirection.Flat
        previous == 0L -> UsageTrendDirection.Unavailable
        current > previous -> UsageTrendDirection.Increased
        else -> UsageTrendDirection.Decreased
    }

    private fun percent(current: Long, previous: Long) =
        if (previous == 0L) null else (current - previous) * 100.0 / previous

    /** Union of half-open intervals. A package can match several groups and several rules. */
    fun total(rows: List<AppBlockerUsageLog>): Long =
        rows.groupBy { it.localDate to it.packageName }.values.sumOf { segments ->
            var end = Long.MIN_VALUE
            var sum = 0L
            for (row in segments.sortedBy { it.startedAt }) {
                val start = maxOf(end, row.startedAt)
                if (row.endedAt <= start || row.durationMs <= 0L) continue
                sum += row.endedAt - start
                end = row.endedAt
            }
            sum
        }

    fun snapshot(
        range: Range,
        today: LocalDate,
        logs: List<AppBlockerUsageLog>,
        groups: List<AppGroup> = emptyList(),
        rules: List<BlockTimeRule> = emptyList(),
        liveLogs: List<AppBlockerUsageLog> = emptyList(),
        overrides: List<AppBlockerWindowOverride> = emptyList(),
        nowEpochMs: Long = System.currentTimeMillis(),
        appNameResolver: (String) -> String? = { null },
    ): AppBlockerAnalyticsSnapshot {
        val days = range.days
        val start = today.minusDays(days - 1)
        val previousStart = start.minusDays(days)
        val dates = (0L until days).map(start::plusDays)
        val bounds = previousStart.toString()..today.toString()
        val rows = (logs + liveLogs).filter {
            it.localDate in bounds && it.durationMs > 0 && it.endedAt > it.startedAt
        }
        val byDate = rows.groupBy { it.localDate }
        fun List<AppBlockerUsageLog>.ofType(type: Int) = filter { it.targetType == type }
        val daily = dates.map { date ->
            val current = byDate[date.toString()].orEmpty()
            val previousDay = byDate[date.minusDays(days).toString()].orEmpty()
            DailyUsagePoint(
                date, total(current), total(current.ofType(TARGET_TYPE_GROUP)), total(current.ofType(TARGET_TYPE_APP)),
                total(previousDay), total(previousDay.ofType(TARGET_TYPE_GROUP)), total(previousDay.ofType(TARGET_TYPE_APP)),
            )
        }
        val current = daily.sumOf { it.totalMs }
        val previous = daily.sumOf { it.previousTotalMs }
        val past = rows.filter { it.localDate < start.toString() }
        val groupMap = groups.associateBy { it.id.toString() }
        val caps = rules.filter { it.enabled && it.allowedDurationMinutes > 0 }
            .groupBy { it.targetType to it.targetId }
        val early = overrides.filter {
            it.endedAt <= nowEpochMs && nowEpochMs < it.suppressedUntil
        }.groupingBy { it.targetType to it.targetId }.eachCount()
        val items = rows.groupBy { it.targetType to it.targetId }.map { (key, entries) ->
            val (type, id) = key
            val group = if (type == TARGET_TYPE_GROUP) groupMap[id] else null
            val name = if (type == TARGET_TYPE_APP) appNameResolver(id) else group?.name
            val targetDays = entries.groupBy { it.localDate }.mapValues { total(it.value) }
            val series = dates.map {
                TargetDailyUsage(it, targetDays[it.toString()] ?: 0, targetDays[it.minusDays(days).toString()] ?: 0)
            }
            val used = series.sumOf { it.currentMs }
            val baseline = series.sumOf { it.previousMs }
            val members = if (type == TARGET_TYPE_GROUP) {
                entries.filter { it.localDate >= start.toString() }.groupBy { it.packageName }
                    .map { (pkg, segments) ->
                        val ms = total(segments)
                        val share = if (used > 0L) (ms.toFloat() / used.toFloat()).coerceIn(0f, 1f) else 0f
                        MemberAppUsage(pkg, appNameResolver(pkg) ?: pkg, ms, share)
                    }.sortedWith(compareByDescending<MemberAppUsage> { it.totalMs }.thenBy { it.packageName })
            } else emptyList()
            TargetUsageSummary(
                type, id, name?.displayName() ?: entries.maxBy { it.startedAt }.targetLabel.displayName() ?: "—", used, baseline,
                used / days, baseline / days, (used / days) - (baseline / days), percent(used, baseline),
                trend(used, baseline), caps[key]?.minOf { it.allowedDurationMinutes },
                group?.getAppList()?.distinct()?.size ?: members.size, series, members, early[key] ?: 0,
            )
        }.sortedWith(compareByDescending<TargetUsageSummary> { it.currentMs }
            .thenBy { it.targetType }.thenBy { it.targetId })
        return AppBlockerAnalyticsSnapshot(
            range, start, today, previousStart, start.minusDays(1), current, previous,
            current / days, previous / days, (current / days) - (previous / days),
            percent(current, previous), trend(current, previous),
            daily.sumOf { it.groupMs }, total(past.ofType(TARGET_TYPE_GROUP)),
            daily.sumOf { it.appMs }, total(past.ofType(TARGET_TYPE_APP)), daily,
            items.filter { it.targetType == TARGET_TYPE_GROUP }, items.filter { it.targetType == TARGET_TYPE_APP },
            items, rows.isNotEmpty(),
        )
    }
}
