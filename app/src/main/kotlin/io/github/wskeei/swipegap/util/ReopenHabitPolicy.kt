package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UsageReviewRow
import java.time.Instant
import java.time.ZoneId

/**
 * Pure aggregation policy answering "What repeated app-reopening habits do I have?"
 *
 * Detects rapid re-requests within a short threshold (default 3 minutes after ending previous
 * use of the same app/target), rapid post-interception retries, time-of-day clustering, and
 * consecutive loop chains — strictly from recorded local timestamps.
 */
object ReopenHabitPolicy {

    const val DEFAULT_RAPID_THRESHOLD_MINUTES = 3
    const val DEFAULT_RAPID_THRESHOLD_MS = DEFAULT_RAPID_THRESHOLD_MINUTES * 60_000L

    enum class DayPeriod(val hours: IntRange) {
        LATE_NIGHT(0..5),
        MORNING(6..11),
        NOON(12..13),
        AFTERNOON(14..17),
        EVENING(18..23);

        companion object {
            fun fromHour(hour: Int): DayPeriod = when (hour.coerceIn(0, 23)) {
                in 0..5 -> LATE_NIGHT
                in 6..11 -> MORNING
                in 12..13 -> NOON
                in 14..17 -> AFTERNOON
                else -> EVENING
            }
        }
    }

    enum class GapBucket {
        UNDER_1_MIN,
        ONE_TO_3_MIN,
        THREE_TO_10_MIN,
        OVER_10_MIN,
    }

    data class DayPeriodCount(
        val period: DayPeriod,
        val count: Int,
        val share: Float,
    )

    data class GapBucketCount(
        val bucket: GapBucket,
        val count: Int,
        val share: Float,
    )

    data class AppReopenHabit(
        val targetKey: String,
        val label: String,
        val rapidCount: Int,
        val totalWithGapCount: Int,
        val medianGapMs: Long?,
        val shortestGapMs: Long?,
        val dominantPeriod: DayPeriod?,
        val dominantPeriodCount: Int,
        val longestChainLength: Int,
    )

    data class ReopenChain(
        val targetKey: String,
        val label: String,
        val count: Int,
        val startedAt: Long,
        val endedAt: Long,
    )

    data class ReopenHabitSnapshot(
        val rangeDays: Long,
        val thresholdMinutes: Int,
        val rapidReRequestCount: Int,
        val previousRapidReRequestCount: Int?,
        val rapidReRequestDelta: Int?,
        val validGapSampleCount: Int,
        val dominantPeriod: DayPeriodCount?,
        val periodDistribution: List<DayPeriodCount>,
        val gapBuckets: List<GapBucketCount>,
        val appLoops: List<AppReopenHabit>,
        val rapidReBlockCount: Int,
        val reBlockDominantPeriod: DayPeriodCount?,
        val reBlockTargets: List<AppReopenHabit>,
        val longestChain: ReopenChain?,
        val isInProgress: Boolean = true,
    ) {
        val hasAnyRapidHabit: Boolean get() = rapidReRequestCount > 0 || rapidReBlockCount > 0
        val hasAnyData: Boolean get() = validGapSampleCount > 0 || rapidReBlockCount > 0
    }

    fun analyze(
        rangeDays: Long,
        currentUsageRows: List<UsageReviewRow>,
        currentAttemptEvents: List<SelfControlAttemptEvent>,
        previousUsageRows: List<UsageReviewRow>? = null,
        zoneId: ZoneId = ZoneId.systemDefault(),
        thresholdMinutes: Int = DEFAULT_RAPID_THRESHOLD_MINUTES,
        appNameResolver: (String) -> String? = { null },
    ): ReopenHabitSnapshot {
        val thresholdMs = thresholdMinutes.coerceAtLeast(1) * 60_000L

        val validGapRows = currentUsageRows
            .filter { it.requestGapMs != null && it.requestGapMs >= 0L }
            .sortedWith(compareBy<UsageReviewRow> { it.requestedAt }.thenBy { it.id })

        val rapidRows = validGapRows.filter { (it.requestGapMs ?: Long.MAX_VALUE) <= thresholdMs }
        val prevRapidCount = previousUsageRows?.count { row ->
            val gap = row.requestGapMs
            gap != null && gap in 0L..thresholdMs
        }

        val periodCounts = buildPeriodDistribution(rapidRows.map { it.requestedAt }, zoneId)
        val dominantPeriod = periodCounts.maxByOrNull { it.count }?.takeIf { it.count > 0 }
        val gapBuckets = buildGapBuckets(validGapRows.mapNotNull { it.requestGapMs })

        val rowsByTarget = validGapRows.groupBy { it.effectiveTargetKey }
        val chains = mutableListOf<ReopenChain>()
        val appLoops = rowsByTarget.mapNotNull { (targetKey, rows) ->
            val rapid = rows.filter { (it.requestGapMs ?: Long.MAX_VALUE) <= thresholdMs }
            if (rapid.isEmpty()) return@mapNotNull null
            val label = rows.last().appName.ifBlank { appNameResolver(rows.last().appId) ?: targetKey }
            val gaps = rapid.mapNotNull { it.requestGapMs }.sorted()
            val targetPeriods = rapid.groupingBy { periodOf(it.requestedAt, zoneId) }.eachCount()
            val topPeriod = targetPeriods.maxByOrNull { it.value }
            val chain = longestChainForTarget(targetKey, label, rows, thresholdMs)
            if (chain != null) chains.add(chain)
            AppReopenHabit(
                targetKey = targetKey,
                label = label,
                rapidCount = rapid.size,
                totalWithGapCount = rows.size,
                medianGapMs = medianOfSorted(gaps),
                shortestGapMs = gaps.firstOrNull(),
                dominantPeriod = topPeriod?.key,
                dominantPeriodCount = topPeriod?.value ?: 0,
                longestChainLength = chain?.count ?: 1,
            )
        }.sortedWith(
            compareByDescending<AppReopenHabit> { it.rapidCount }
                .thenBy { it.medianGapMs ?: Long.MAX_VALUE }
                .thenBy { it.label },
        )

        // Rapid post-interception retries
        val validIntercepts = currentAttemptEvents
            .filter { SelfControlAttempt.isInterceptKind(it.eventKind) && it.intervalMs != null && it.intervalMs >= 0L }
            .sortedWith(compareBy<SelfControlAttemptEvent> { it.occurredAt }.thenBy { it.id })
        val rapidIntercepts = validIntercepts.filter { (it.intervalMs ?: Long.MAX_VALUE) <= thresholdMs }
        val reBlockPeriods = buildPeriodDistribution(rapidIntercepts.map { it.occurredAt }, zoneId)
        val reBlockDominant = reBlockPeriods.maxByOrNull { it.count }?.takeIf { it.count > 0 }

        val reBlockTargets = validIntercepts
            .groupBy { DigitalSelfDisciplineReviewPolicy.targetKey(it) }
            .mapNotNull { (key, events) ->
                val rapid = events.filter { (it.intervalMs ?: Long.MAX_VALUE) <= thresholdMs }
                if (rapid.isEmpty()) return@mapNotNull null
                val sample = rapid.last()
                val label = sample.subjectLabel.ifBlank { appNameResolver(sample.subjectId) ?: sample.subjectId }
                val gaps = rapid.mapNotNull { it.intervalMs }.sorted()
                val topPeriod = rapid.groupingBy { periodOf(it.occurredAt, zoneId) }.eachCount().maxByOrNull { it.value }
                AppReopenHabit(
                    targetKey = key,
                    label = label,
                    rapidCount = rapid.size,
                    totalWithGapCount = events.size,
                    medianGapMs = medianOfSorted(gaps),
                    shortestGapMs = gaps.firstOrNull(),
                    dominantPeriod = topPeriod?.key,
                    dominantPeriodCount = topPeriod?.value ?: 0,
                    longestChainLength = 1,
                )
            }.sortedWith(
                compareByDescending<AppReopenHabit> { it.rapidCount }
                    .thenBy { it.medianGapMs ?: Long.MAX_VALUE }
                    .thenBy { it.label },
            )

        val longestChain = chains.maxWithOrNull(
            compareBy<ReopenChain> { it.count }.thenBy { it.endedAt },
        )?.takeIf { it.count >= 2 }

        return ReopenHabitSnapshot(
            rangeDays = rangeDays,
            thresholdMinutes = thresholdMinutes,
            rapidReRequestCount = rapidRows.size,
            previousRapidReRequestCount = prevRapidCount,
            rapidReRequestDelta = prevRapidCount?.let { rapidRows.size - it },
            validGapSampleCount = validGapRows.size,
            dominantPeriod = dominantPeriod,
            periodDistribution = periodCounts,
            gapBuckets = gapBuckets,
            appLoops = appLoops,
            rapidReBlockCount = rapidIntercepts.size,
            reBlockDominantPeriod = reBlockDominant,
            reBlockTargets = reBlockTargets,
            longestChain = longestChain,
        )
    }

    private fun periodOf(epochMs: Long, zoneId: ZoneId): DayPeriod =
        DayPeriod.fromHour(Instant.ofEpochMilli(epochMs).atZone(zoneId).hour)

    private fun buildPeriodDistribution(timestamps: List<Long>, zoneId: ZoneId): List<DayPeriodCount> {
        val total = timestamps.size.coerceAtLeast(1).toFloat()
        val grouped = timestamps.groupingBy { periodOf(it, zoneId) }.eachCount()
        return listOf(
            DayPeriod.MORNING,
            DayPeriod.NOON,
            DayPeriod.AFTERNOON,
            DayPeriod.EVENING,
            DayPeriod.LATE_NIGHT,
        ).map { period ->
            val count = grouped[period] ?: 0
            DayPeriodCount(
                period = period,
                count = count,
                share = if (timestamps.isEmpty()) 0f else count / total,
            )
        }
    }

    private fun buildGapBuckets(gapsMs: List<Long>): List<GapBucketCount> {
        val total = gapsMs.size.coerceAtLeast(1).toFloat()
        val counts = mutableMapOf<GapBucket, Int>()
        gapsMs.forEach { gap ->
            val bucket = when {
                gap < 60_000L -> GapBucket.UNDER_1_MIN
                gap <= 3 * 60_000L -> GapBucket.ONE_TO_3_MIN
                gap <= 10 * 60_000L -> GapBucket.THREE_TO_10_MIN
                else -> GapBucket.OVER_10_MIN
            }
            counts[bucket] = (counts[bucket] ?: 0) + 1
        }
        return GapBucket.entries.map { bucket ->
            val count = counts[bucket] ?: 0
            GapBucketCount(
                bucket = bucket,
                count = count,
                share = if (gapsMs.isEmpty()) 0f else count / total,
            )
        }
    }

    private fun longestChainForTarget(
        targetKey: String,
        label: String,
        sortedRows: List<UsageReviewRow>,
        thresholdMs: Long,
    ): ReopenChain? {
        var best: ReopenChain? = null
        var currentCount = 0
        var currentStart = 0L
        var currentEnd = 0L

        for (row in sortedRows) {
            val gap = row.requestGapMs
            if (gap != null && gap in 0L..thresholdMs) {
                if (currentCount == 0) {
                    currentCount = 2 // includes the preceding session + this rapid re-request
                    currentStart = (row.requestedAt - gap).coerceAtLeast(0L)
                } else {
                    currentCount++
                }
                currentEnd = row.requestedAt
                if (best == null || currentCount > best.count) {
                    best = ReopenChain(targetKey, label, currentCount, currentStart, currentEnd)
                }
            } else {
                currentCount = 0
            }
        }
        return best
    }

    private fun medianOfSorted(sorted: List<Long>): Long? {
        if (sorted.isEmpty()) return null
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2L
    }
}
