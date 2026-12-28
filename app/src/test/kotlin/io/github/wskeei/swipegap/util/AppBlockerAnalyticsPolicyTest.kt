package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.AppBlockerWindowOverride
import io.github.wskeei.swipegap.data.AppBlockerUsageLog
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy.TargetFilter
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy.UsageTrendDirection
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class AppBlockerAnalyticsPolicyTest {
    private val today = LocalDate.parse("2026-12-24")
    private val policy = AppBlockerAnalyticsPolicy
    private fun row(start: Long, end: Long, id: String = "1", pkg: String = "a", ago: Long = 0) =
        AppBlockerUsageLog(
            targetType = if (id == pkg) 0 else 1, targetId = id, targetLabel = "saved-$id",
            packageName = pkg, windowKey = "key", localDate = today.minusDays(ago).toString(),
            startedAt = start, endedAt = end, durationMs = end - start,
        )

    @Test
    fun overlappingRulesGroupsAndLiveSegmentsAreCountedOnce() {
        val result = policy.snapshot(
            Range.Today, today,
            listOf(row(0, 100), row(20, 50), row(30, 120, "2"), row(20, 140, "a"), row(0, 50, pkg = "b")),
            listOf(AppGroup(1, "Group", "[\"a\",\"b\"]")),
            listOf(BlockTimeRule(1, 1, "1", "10:00", "11:00", "1", allowedDurationMinutes = 42)),
            liveLogs = listOf(row(80, 150), row(80, 150)),
        ) { "app-$it" }
        assertEquals(200L, result.totalUsageMs)
        assertTrue(result.allItems.sumOf { it.currentMs } > result.totalUsageMs)
        assertEquals(200L, result.groupTotalMs)
        assertEquals(120L, result.appTotalMs)
        assertEquals(200L, result.dailySeries.single().totalMs)
        assertEquals(200L, result.dailySeries.single().groupMs)
        assertEquals(2, result.items(TargetFilter.Groups).size)
        assertEquals(3, result.items(TargetFilter.All).size)
        assertEquals("app-a", result.items(TargetFilter.Apps).single().label)
        val first = result.groupItems.first()
        assertEquals(200L, first.currentMs)
        assertEquals("Group", first.label)
        assertEquals(2, first.memberCount)
        assertEquals(42, first.allowedDurationMinutes)
        assertEquals(listOf(0.75f, 0.25f), first.memberBreakdown.map { it.share })
        assertEquals("saved-2", result.groupItems.last().label)
        assertNull(result.deltaPercent)
        assertEquals(UsageTrendDirection.Unavailable, result.trendDirection)
    }

    @Test
    fun rangesCompareAlignedDaysAndIgnoreOutOfRangeRows() {
        for (range in Range.entries) {
            val days = range.days
            val result = policy.snapshot(range, today, listOf(
                row(0, 100 * days), row(0, 200 * days, ago = days),
                row(10, 20, ago = days), row(0, 9999, ago = days * 2), row(0, 1000, ago = -1),
            ))
            assertEquals(days, result.dailySeries.size.toLong())
            assertEquals(today.minusDays(days * 2 - 1), result.previousStartDate)
            assertEquals(200 * days, result.dailySeries.last().previousTotalMs)
            assertEquals(100L, result.dailyAverageMs)
            assertEquals(200L, result.previousDailyAverageMs)
            assertTrue(result.isInProgress)
            assertEquals(-100L, result.deltaMs)
            assertEquals(-50.0, result.deltaPercent!!, 0.0)
            assertEquals(UsageTrendDirection.Decreased, result.trendDirection)
            assertEquals(result.previousTotalUsageMs, result.groupItems.single().dailySeries.last().previousMs)
        }
    }

    @Test
    fun earlyEndBadgeCountsOnlyRulesStillSuppressedNotHistoricalEvents() {
        val ended = AppBlockerWindowOverride(1, "1", 7L, "key", 4L, 10L)
        val other = ended.copy(ruleId = 8L, suppressedUntil = 11L)
        fun count(now: Long) = policy.snapshot(
            Range.Today, today, listOf(row(1L, 2L)),
            overrides = listOf(ended, other), nowEpochMs = now,
        ).groupItems.single().activeEarlyEndRuleCount
        assertEquals(0, count(3L))
        assertEquals(2, count(4L))
        assertEquals(1, count(10L))
        assertEquals(0, count(11L))
    }

    @Test
    fun emptyFlatAndIncreasing() {
        val empty = policy.snapshot(Range.SevenDays, today, listOf(row(1, 1), row(2, 0)))
        assertFalse(empty.hasData)
        assertTrue(empty.dailySeries.all { it.totalMs == 0L })
        assertEquals(UsageTrendDirection.Flat, empty.trendDirection)
        assertEquals(UsageTrendDirection.Flat, policy.trend(100, 100))
        assertEquals(UsageTrendDirection.Increased, policy.trend(200, 100))
    }
}
