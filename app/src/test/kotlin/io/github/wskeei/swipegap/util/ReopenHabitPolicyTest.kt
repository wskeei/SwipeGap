package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.data.UsageReviewRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ReopenHabitPolicyTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val baseDay = LocalDate.of(2026, 12, 20)

    private fun epochAt(dayOffset: Long, hour: Int, minute: Int = 0): Long =
        baseDay.plusDays(dayOffset).atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun detectsThirtyTwoRapidReRequestsWithTwentyOneInEveningAndPreviousDelta() {
        val rows = mutableListOf<UsageReviewRow>()
        var id = 1L
        // 21 rapid re-requests in evening (18:00..23:59) across 7 days
        for (i in 0 until 21) {
            val dayOffset = (i % 7).toLong()
            val minute = (i * 2) % 55
            rows.add(
                UsageReviewRow(
                    id = id++,
                    appId = "com.example.feed",
                    appName = "短视频",
                    tagNames = emptyList(),
                    requestedDurationMinutes = 5,
                    requestedAt = epochAt(dayOffset, 21, minute),
                    endReason = UsageGuardRecord.END_REASON_EXPIRED,
                    requestGapMs = 90_000L, // 1.5 minutes
                ),
            )
        }
        // 11 rapid re-requests in morning (09:00..11:00)
        for (i in 0 until 11) {
            rows.add(
                UsageReviewRow(
                    id = id++,
                    appId = "com.example.chat",
                    appName = "聊天",
                    tagNames = emptyList(),
                    requestedDurationMinutes = 5,
                    requestedAt = epochAt((i % 7).toLong(), 10, i * 3),
                    endReason = UsageGuardRecord.END_REASON_EXPIRED,
                    requestGapMs = 150_000L, // 2.5 minutes
                ),
            )
        }
        // 4 calm re-requests (> 3 minutes) should NOT count as rapid
        for (i in 0 until 4) {
            rows.add(
                UsageReviewRow(
                    id = id++,
                    appId = "com.example.chat",
                    appName = "聊天",
                    tagNames = emptyList(),
                    requestedDurationMinutes = 5,
                    requestedAt = epochAt(i.toLong(), 15, 0),
                    endReason = UsageGuardRecord.END_REASON_EXPIRED,
                    requestGapMs = 20L * 60_000L,
                ),
            )
        }

        // Previous period had 40 rapid re-requests
        val prevRows = List(40) { idx ->
            UsageReviewRow(
                id = 1000L + idx,
                appId = "com.example.feed",
                appName = "短视频",
                tagNames = emptyList(),
                requestedDurationMinutes = 5,
                requestedAt = epochAt(-3L, 21, idx % 50),
                endReason = UsageGuardRecord.END_REASON_EXPIRED,
                requestGapMs = 60_000L,
            )
        }

        val snapshot = ReopenHabitPolicy.analyze(
            rangeDays = 7L,
            currentUsageRows = rows,
            currentAttemptEvents = emptyList(),
            previousUsageRows = prevRows,
            zoneId = zone,
        )

        assertEquals(32, snapshot.rapidReRequestCount)
        assertEquals(40, snapshot.previousRapidReRequestCount)
        assertTrue(snapshot.isInProgress)
        assertEquals(-8, snapshot.rapidReRequestDelta)
        assertEquals(36, snapshot.validGapSampleCount)
        val dominant = snapshot.dominantPeriod
        assertNotNull(dominant)
        assertEquals(ReopenHabitPolicy.DayPeriod.EVENING, dominant!!.period)
        assertEquals(21, dominant.count)

        assertEquals(2, snapshot.appLoops.size)
        assertEquals("短视频", snapshot.appLoops[0].label)
        assertEquals(21, snapshot.appLoops[0].rapidCount)
        assertEquals(90_000L, snapshot.appLoops[0].medianGapMs)
        assertNotNull(snapshot.longestChain)
        assertTrue(snapshot.longestChain!!.count >= 2)
    }

    @Test
    fun detectsRapidPostInterceptionRetriesSeparately() {
        val attempts = listOf(
            SelfControlAttemptEvent(
                id = 1L,
                eventKey = "app_blocker:com.example.game",
                eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
                subjectId = "com.example.game",
                subjectLabel = "小游戏",
                occurredAt = epochAt(0, 22, 0),
                intervalMs = 45_000L,
            ),
            SelfControlAttemptEvent(
                id = 2L,
                eventKey = "app_blocker:com.example.game",
                eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
                subjectId = "com.example.game",
                subjectLabel = "小游戏",
                occurredAt = epochAt(0, 22, 1),
                intervalMs = 60_000L,
            ),
        )

        val snapshot = ReopenHabitPolicy.analyze(
            rangeDays = 7L,
            currentUsageRows = emptyList(),
            currentAttemptEvents = attempts,
            zoneId = zone,
        )

        assertEquals(0, snapshot.rapidReRequestCount)
        assertEquals(2, snapshot.rapidReBlockCount)
        assertEquals(ReopenHabitPolicy.DayPeriod.EVENING, snapshot.reBlockDominantPeriod?.period)
        assertEquals("小游戏", snapshot.reBlockTargets.first().label)
    }

    @Test
    fun ignoresNegativeClockRollbackGaps() {
        val rows = listOf(
            UsageReviewRow(
                id = 1L,
                appId = "com.example.a",
                appName = "App A",
                tagNames = emptyList(),
                requestedDurationMinutes = 5,
                requestedAt = epochAt(0, 10, 0),
                endReason = UsageGuardRecord.END_REASON_EXPIRED,
                requestGapMs = -5_000L,
            ),
        )
        val snapshot = ReopenHabitPolicy.analyze(7L, rows, emptyList(), zoneId = zone)
        assertFalse(snapshot.hasAnyData)
        assertEquals(0, snapshot.rapidReRequestCount)
        assertNull(snapshot.dominantPeriod)
    }
}
