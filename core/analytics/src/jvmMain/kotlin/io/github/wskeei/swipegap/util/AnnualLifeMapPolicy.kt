package io.github.wskeei.swipegap.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Year
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Pure Kotlin policy for 7.3 Annual Digital Life Map (年度数字生活地图).
 *
 * Aggregates every day of a calendar year into a GitHub-Contribution-Graph style 53×7 matrix
 * supporting all 7 switchable dimensions:
 * 1. Focus duration (专注时间)
 * 2. Usage request frequency (申请频率)
 * 3. Voluntary early exits (主动提前结束)
 * 4. Consecutive usage / rapid re-requests (连续使用)
 * 5. Sleep regularity (睡眠规律)
 * 6. Rule temporary disables (规则临时关闭)
 * 7. Entertainment budget usage (娱乐预算使用)
 */
object AnnualLifeMapPolicy {

    enum class LifeMapMetric {
        FOCUS_MINUTES,
        REQUEST_FREQUENCY,
        EARLY_EXITS,
        CONSECUTIVE_USAGE,
        SLEEP_REGULARITY,
        RULE_TEMP_DISABLES,
        ENTERTAINMENT_BUDGET,
    }

    /** Per-day aggregated raw metrics from local stores. */
    data class DailyLifeMetrics(
        val date: LocalDate,
        val focusMinutes: Int = 0,
        val requestCount: Int = 0,
        val earlyExitCount: Int = 0,
        val consecutiveUsageCount: Int = 0,
        /** Null when no reliable sleep estimate exists for this day; 0..100 regularity score otherwise. */
        val sleepRegularityScore: Int? = null,
        val sleepDurationMinutes: Int? = null,
        val ruleTempDisableCount: Int = 0,
        val entertainmentMinutes: Int = 0,
        /** Optional daily budget minutes configured via App Blocker rules. */
        val entertainmentBudgetMinutes: Int? = null,
    ) {
        val hasAnySignal: Boolean
            get() = focusMinutes > 0 || requestCount > 0 || earlyExitCount > 0 ||
                consecutiveUsageCount > 0 || sleepRegularityScore != null ||
                ruleTempDisableCount > 0 || entertainmentMinutes > 0
    }

    data class DayCell(
        val date: LocalDate,
        val inTargetYear: Boolean,
        val isFuture: Boolean,
        val metricValue: Int?, // null = no reliable signal (e.g. missing sleep night)
        val level: Int,        // 0 = empty/no signal, 1..4 = intensity tiers
        val metrics: DailyLifeMetrics,
    )

    data class WeekColumn(
        val weekIndex: Int,
        val mondayDate: LocalDate,
        val days: List<DayCell>, // Always 7 cells (Mon..Sun)
    )

    data class MonthSummary(
        val month: Int,
        val activeDays: Int,
        val totalValue: Long,
        val averageValue: Double,
        val peakDate: LocalDate?,
        val peakValue: Int,
    )

    data class AnnualLifeMapSnapshot(
        val year: Int,
        val metric: LifeMapMetric,
        val weeks: List<WeekColumn>,
        val monthSummaries: List<MonthSummary>,
        val activeDays: Int,
        val totalValue: Long,
        val averageActiveValue: Double,
        val peakDate: LocalDate?,
        val peakValue: Int,
        val longestActiveRunDays: Int,
        val dayLookup: Map<LocalDate, DailyLifeMetrics>,
    ) {
        val isEmpty: Boolean get() = activeDays == 0
    }

    /**
     * Computes a 0..100 sleep regularity score from bedtime/wake deviation against target or median.
     * Deviation <= 15m scores 100; 180m+ scores 10. Never fabricates a score for missing nights.
     */
    fun computeSleepRegularityScore(
        bedtimeDeviationMinutes: Long?,
        wakeDeviationMinutes: Long?,
    ): Int? {
        val parts = listOfNotNull(bedtimeDeviationMinutes?.let(::abs), wakeDeviationMinutes?.let(::abs))
        if (parts.isEmpty()) return null
        val avgDev = parts.average()
        val score = (100.0 - ((avgDev - 15.0).coerceAtLeast(0.0) / 165.0) * 90.0).toInt()
        return score.coerceIn(10, 100)
    }

    // Percentages are averaged over recorded dates, never accumulated.
    private fun summaryValue(metric: LifeMapMetric, sum: Long, count: Int): Long =
        if (metric == LifeMapMetric.SLEEP_REGULARITY && count > 0) (sum.toDouble() / count).roundToLong()
        else sum

    fun buildAnnualMap(
        year: Int,
        metric: LifeMapMetric,
        dailyMetrics: Map<LocalDate, DailyLifeMetrics>,
        today: LocalDate = LocalDate.now(),
    ): AnnualLifeMapSnapshot {
        val jan1 = LocalDate.of(year, 1, 1)
        val dec31 = LocalDate.of(year, 12, 31)
        val gridStart = jan1.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val gridEnd = dec31.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))

        val yearDates = (0 until Year.of(year).length()).map { jan1.plusDays(it.toLong()) }
        val nonZeroValues = yearDates.mapNotNull { d ->
            if (d.isAfter(today)) return@mapNotNull null
            val m = dailyMetrics[d] ?: return@mapNotNull null
            extractValue(m, metric)?.takeIf { it > 0 }
        }.sorted()

        val thresholds = computeTierThresholds(metric, nonZeroValues)

        val weeks = mutableListOf<WeekColumn>()
        var cursor = gridStart
        var weekIdx = 0
        while (!cursor.isAfter(gridEnd)) {
            val cells = (0L..6L).map { offset ->
                val d = cursor.plusDays(offset)
                val inYear = d.year == year
                val isFuture = d.isAfter(today)
                val metrics = dailyMetrics[d] ?: DailyLifeMetrics(date = d)
                val value = if (inYear && !isFuture) dailyMetrics[d]?.let { extractValue(it, metric) } else null
                val level = if (value == null || value <= 0) 0 else resolveLevel(value, thresholds)
                DayCell(
                    date = d,
                    inTargetYear = inYear,
                    isFuture = isFuture,
                    metricValue = value,
                    level = level,
                    metrics = metrics,
                )
            }
            weeks.add(WeekColumn(weekIndex = weekIdx++, mondayDate = cursor, days = cells))
            cursor = cursor.plusWeeks(1L)
        }

        var activeDays = 0
        var totalValue = 0L
        var peakDate: LocalDate? = null
        var peakValue = 0
        var currentRun = 0
        var longestRun = 0

        val monthBuckets = Array(12) { mutableListOf<Pair<LocalDate, Int>>() }

        yearDates.forEach { d ->
            if (d.isAfter(today)) return@forEach
            val m = dailyMetrics[d]
            val v = m?.let { extractValue(it, metric) }
            if (v != null && (v > 0 || metric == LifeMapMetric.SLEEP_REGULARITY)) {
                activeDays++
                totalValue += v.toLong()
                monthBuckets[d.monthValue - 1].add(d to v)
                if (peakDate == null || v > peakValue) {
                    peakValue = v
                    peakDate = d
                }
                currentRun++
                if (currentRun > longestRun) longestRun = currentRun
            } else {
                currentRun = 0
            }
        }

        val monthSummaries = (1..12).map { month ->
            val items = monthBuckets[month - 1]
            val sum = items.sumOf { it.second.toLong() }
            val peak = items.maxWithOrNull(compareBy<Pair<LocalDate, Int>> { it.second }.thenByDescending { it.first })
            MonthSummary(
                month = month,
                activeDays = items.size,
                totalValue = summaryValue(metric, sum, items.size),
                averageValue = if (items.isEmpty()) 0.0 else sum.toDouble() / items.size.toDouble(),
                peakDate = peak?.first,
                peakValue = peak?.second ?: 0,
            )
        }

        return AnnualLifeMapSnapshot(
            year = year,
            metric = metric,
            weeks = weeks,
            monthSummaries = monthSummaries,
            activeDays = activeDays,
            totalValue = summaryValue(metric, totalValue, activeDays),
            averageActiveValue = if (activeDays == 0) 0.0 else totalValue.toDouble() / activeDays.toDouble(),
            peakDate = peakDate,
            peakValue = peakValue,
            longestActiveRunDays = longestRun,
            dayLookup = dailyMetrics,
        )
    }

    fun extractValue(m: DailyLifeMetrics, metric: LifeMapMetric): Int? = when (metric) {
        LifeMapMetric.FOCUS_MINUTES -> m.focusMinutes
        LifeMapMetric.REQUEST_FREQUENCY -> m.requestCount
        LifeMapMetric.EARLY_EXITS -> m.earlyExitCount
        LifeMapMetric.CONSECUTIVE_USAGE -> m.consecutiveUsageCount
        LifeMapMetric.SLEEP_REGULARITY -> m.sleepRegularityScore
        LifeMapMetric.RULE_TEMP_DISABLES -> m.ruleTempDisableCount
        LifeMapMetric.ENTERTAINMENT_BUDGET -> m.entertainmentMinutes
    }

    private fun computeTierThresholds(metric: LifeMapMetric, sortedPositive: List<Int>): IntArray {
        if (metric == LifeMapMetric.SLEEP_REGULARITY) {
            return intArrayOf(45, 65, 82)
        }
        if (sortedPositive.size < 4) {
            return when (metric) {
                LifeMapMetric.FOCUS_MINUTES -> intArrayOf(25, 60, 120)
                LifeMapMetric.REQUEST_FREQUENCY -> intArrayOf(2, 5, 10)
                LifeMapMetric.EARLY_EXITS -> intArrayOf(1, 3, 6)
                LifeMapMetric.CONSECUTIVE_USAGE -> intArrayOf(1, 3, 5)
                LifeMapMetric.RULE_TEMP_DISABLES -> intArrayOf(1, 2, 4)
                LifeMapMetric.ENTERTAINMENT_BUDGET -> intArrayOf(20, 45, 90)
                LifeMapMetric.SLEEP_REGULARITY -> intArrayOf(45, 65, 82)
            }
        }
        val q1 = sortedPositive[(sortedPositive.size * 0.25).toInt().coerceIn(0, sortedPositive.lastIndex)]
        val q2 = sortedPositive[(sortedPositive.size * 0.50).toInt().coerceIn(0, sortedPositive.lastIndex)]
        val q3 = sortedPositive[(sortedPositive.size * 0.78).toInt().coerceIn(0, sortedPositive.lastIndex)]
        return intArrayOf(
            q1.coerceAtLeast(1),
            maxOf(q2, q1 + 1),
            maxOf(q3, q2 + 1),
        )
    }

    private fun resolveLevel(value: Int, thresholds: IntArray): Int = when {
        value <= 0 -> 0
        value <= thresholds[0] -> 1
        value <= thresholds[1] -> 2
        value <= thresholds[2] -> 3
        else -> 4
    }
}
