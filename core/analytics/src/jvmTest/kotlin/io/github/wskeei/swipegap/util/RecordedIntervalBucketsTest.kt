package io.github.wskeei.swipegap.util

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordedIntervalBucketsTest {
    @Test
    fun splitsOverlappingSpansAcrossMidnightWithoutDoubleCounting() {
        val zone = ZoneId.of("Asia/Shanghai")
        val date = LocalDate.of(2026, 12, 25)
        val midnight = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val m = 60_000L
        val actual = RecordedIntervalBuckets.byDay(
            listOf(midnight - 30 * m to midnight + 30 * m, midnight to midnight + 45 * m), 2026, zone,
        )
        assertEquals(mapOf(date to 30 * m, date.plusDays(1) to 45 * m), actual)
    }

    @Test
    fun daylightSavingDoesNotShiftWallClockBuckets() {
        val zone = ZoneId.of("America/New_York")
        val date = LocalDate.of(2026, 3, 8)
        val start = date.atTime(1, 30).atZone(zone).toInstant().toEpochMilli()
        val end = date.atTime(3, 30).atZone(zone).toInstant().toEpochMilli()
        val m = 60_000L
        assertEquals(
            mapOf((date to 1) to 30 * m, (date to 3) to 30 * m),
            RecordedIntervalBuckets.byHour(listOf(start to end), zone),
        )
    }

    @Test
    fun partialOverlapRetainsOnlyUncoveredObservedUsage() {
        assertEquals(listOf(0L to 20L, 40L to 70L, 90L to 100L), RecordedIntervalBuckets.uncovered(
            0L, 100L, listOf(20L to 40L, 70L to 90L, 30L to 35L),
        ))
    }
}
