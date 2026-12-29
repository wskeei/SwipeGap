package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.FilmRecord
import io.github.wskeei.swipegap.data.toFilmRecord
import io.github.wskeei.swipegap.data.FocusSessionLog
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.SleepEstimateDay
import io.github.wskeei.swipegap.data.SleepEstimateSource
import io.github.wskeei.swipegap.data.UsageGuardRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class AttentionTimelinePolicyTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val day = LocalDate.of(2026, 12, 26)

    private fun epochAt(hour: Int, minute: Int = 0): Long =
        day.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun buildsChronologicalTimelineWithSleepFocusUsageInterceptsAndResists() {
        val sleepDay = SleepEstimateDay(
            wakeDate = day,
            bedtime = Instant.ofEpochMilli(day.minusDays(1).atTime(23, 0).atZone(zone).toInstant().toEpochMilli()),
            wakeTime = Instant.ofEpochMilli(epochAt(6, 0)),
            source = SleepEstimateSource.AUTOMATIC,
            zoneId = zone,
        )
        val focusLog = FocusSessionLog(
            id = 1L,
            ruleId = null,
            sessionLabel = "深度专注",
            isManual = true,
            startedAt = epochAt(8, 0),
            plannedEndAt = epochAt(10, 0),
            endedAt = epochAt(10, 0),
            endReason = FocusSessionLog.END_COMPLETED,
        )
        val usageWechat = UsageGuardRecord(
            id = 10L,
            appId = "com.tencent.mm",
            appName = "微信",
            tagNames = emptyList(),
            reasonText = "synthetic",
            requestedDurationMinutes = 10,
            requestedAt = epochAt(7, 0),
            grantedAt = epochAt(7, 0),
            expiresAt = epochAt(7, 10),
            endedAt = epochAt(7, 4),
            endReason = UsageGuardRecord.END_REASON_USER_TERMINATED,
        )
        // Two rapid intercepts on ShortVideo within 1 minute should cluster into 1 entry with count=2
        val intercepts = listOf(
            SelfControlAttemptEvent(
                id = 1L,
                eventKey = "app_blocker:com.video.short",
                eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
                subjectId = "com.video.short",
                subjectLabel = "短视频",
                occurredAt = epochAt(11, 10),
                intervalMs = null,
            ),
            SelfControlAttemptEvent(
                id = 2L,
                eventKey = "app_blocker:com.video.short",
                eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
                subjectId = "com.video.short",
                subjectLabel = "短视频",
                occurredAt = epochAt(11, 11),
                intervalMs = 60_000L,
            ),
            SelfControlAttemptEvent(
                id = 3L,
                eventKey = "usage_guard_cancelled:com.video.short",
                eventKind = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
                subjectId = "com.video.short",
                subjectLabel = "短视频",
                occurredAt = epochAt(11, 15),
                intervalMs = null,
            ),
        )

        val snapshot = AttentionTimelinePolicy.buildDailyTimeline(
            date = day,
            zoneId = zone,
            nowEpochMs = epochAt(20, 0),
            usageRecords = listOf(usageWechat),
            attemptEvents = intercepts,
            focusSessionLogs = listOf(focusLog),
            sleepDay = sleepDay,
        )

        val film = snapshot.entries.map { it.toFilmRecord() }
        assertEquals(snapshot.entries.map { it.startAt }, film.map { it.atMillis })
        assertEquals(listOf(FilmRecord.WAKE, FilmRecord.GRANTED, FilmRecord.FOCUS,
            SelfControlAttempt.KIND_APP_BLOCKER, SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED), film.map { it.kind })
        assertEquals(usageWechat.requestedDurationMinutes, film[1].minutes)
        assertEquals(6L * 60_000L, film[1].savedDurationMs)
        assertEquals(focusLog.sessionLabel, film[2].label)
        assertEquals(2, film[3].count)
        assertEquals(5, snapshot.entries.size)
        assertEquals(AttentionTimelinePolicy.TimelineKind.WAKE_UP, snapshot.entries[0].kind)
        assertEquals(AttentionTimelinePolicy.TimelineKind.USAGE_SESSION, snapshot.entries[1].kind)
        assertTrue(snapshot.entries[1].endedEarly)
        assertEquals(6L * 60_000L, snapshot.entries[1].savedDurationMs)
        assertEquals(AttentionTimelinePolicy.TimelineKind.FOCUS, snapshot.entries[2].kind)
        assertEquals(2L * 3_600_000L, snapshot.totalFocusMs)
        assertEquals(AttentionTimelinePolicy.TimelineKind.INTERCEPTION, snapshot.entries[3].kind)
        assertEquals(2, snapshot.entries[3].count)
        assertEquals(AttentionTimelinePolicy.TimelineKind.VOLUNTARY_RESIST, snapshot.entries[4].kind)

        // Peak 2-hour window should identify 10:00–12:00 or 11:00–13:00 with 2 interruptions led by 短视频
        val peak = snapshot.peakWindow
        assertNotNull(peak)
        assertEquals(2, peak!!.interruptionCount)
        assertEquals("短视频", peak.topTargetLabel)
        assertEquals(2, snapshot.totalVoluntaryWins) // 1 early exit + 1 cancelled request
        assertEquals(60, snapshot.hourlyProfile[8].focusMinutes)
        assertEquals(60, snapshot.hourlyProfile[9].focusMinutes)
    }

    @Test
    fun reconstructsPreV39FocusFromPositiveEventsWithoutDoubleCountingLogs() {
        val log = FocusSessionLog(
            id = 1L,
            ruleId = null,
            sessionLabel = "专注",
            isManual = true,
            startedAt = epochAt(9, 0),
            plannedEndAt = epochAt(9, 30),
            endedAt = epochAt(9, 30),
            endReason = FocusSessionLog.END_COMPLETED,
        )
        val duplicatePositive = PositiveReinforcementEvent(
            id = 100L,
            eventType = PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED,
            targetKey = "focus_session",
            targetLabel = "专注",
            usedDurationMs = 30L * 60_000L,
            plannedDurationMs = 30L * 60_000L,
            localDate = day.toString(),
            occurredAt = epochAt(9, 30),
        )
        val legacyOnlyPositive = PositiveReinforcementEvent(
            id = 101L,
            eventType = PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED,
            targetKey = "focus_session",
            targetLabel = "午后专注",
            usedDurationMs = 45L * 60_000L,
            plannedDurationMs = 45L * 60_000L,
            localDate = day.toString(),
            occurredAt = epochAt(15, 45),
        )

        val snapshot = AttentionTimelinePolicy.buildDailyTimeline(
            date = day,
            zoneId = zone,
            nowEpochMs = epochAt(20, 0),
            usageRecords = emptyList(),
            attemptEvents = emptyList(),
            focusSessionLogs = listOf(log),
            positiveEvents = listOf(duplicatePositive, legacyOnlyPositive),
        )

        val focusEntries = snapshot.entries.filter { it.kind == AttentionTimelinePolicy.TimelineKind.FOCUS }
        assertEquals(2, focusEntries.size)
        assertEquals(75L * 60_000L, snapshot.totalFocusMs)
    }

    @Test
    fun overnightFocusOnlyShowsActiveOnCurrentDay() {
        val start = epochAt(23)
        val log = FocusSessionLog(
            id = 1, ruleId = null, sessionLabel = "Focus", isManual = true,
            startedAt = start, plannedEndAt = start + 3 * 3_600_000L,
        )
        fun film(date: LocalDate) = AttentionTimelinePolicy.buildDailyTimeline(
            date, zone, start + 5_400_000L, emptyList(), emptyList(), listOf(log),
        ).entries.single().toFilmRecord()

        assertEquals(false, film(day).active)
        assertEquals(3_600_000L, film(day).durationMs)
        assertEquals(true, film(day.plusDays(1)).active)
        assertEquals(1_800_000L, film(day.plusDays(1)).durationMs)
    }

    @Test
    fun emptyDayProducesCleanEmptySnapshotWithoutPeak() {
        val snapshot = AttentionTimelinePolicy.buildDailyTimeline(
            date = day,
            zoneId = zone,
            nowEpochMs = epochAt(18, 0),
            usageRecords = emptyList(),
            attemptEvents = emptyList(),
            focusSessionLogs = emptyList(),
        )
        assertTrue(snapshot.isEmpty)
        assertNull(snapshot.peakWindow)
        assertEquals(0L, snapshot.totalFocusMs)
        assertEquals(24, snapshot.hourlyProfile.size)
    }

    @Test
    fun wallClockBucketsStayAlignedAfterDaylightSavingJump() {
        val zone = ZoneId.of("America/New_York")
        val date = LocalDate.of(2026, 3, 8)
        val start = date.atTime(3, 0).atZone(zone).toInstant().toEpochMilli()
        val log = FocusSessionLog(
            id = 1L, sessionLabel = "focus", isManual = true, startedAt = start,
            plannedEndAt = start + 3_600_000L, endedAt = start + 3_600_000L,
            endReason = FocusSessionLog.END_COMPLETED,
        )
        val snapshot = AttentionTimelinePolicy.buildDailyTimeline(
            date, zone, start + 7_200_000L, emptyList(), emptyList(), listOf(log),
        )
        assertEquals(0, snapshot.hourlyProfile[2].focusMinutes)
        assertEquals(60, snapshot.hourlyProfile[3].focusMinutes)
    }

    @Test
    fun clusteringAcrossTheHourKeepsTrueHourlyCounts() {
        val events = listOf(59, 60).mapIndexed { index, minute ->
            SelfControlAttemptEvent(
                id = index.toLong() + 1L, eventKey = "app_blocker:feed",
                eventKind = SelfControlAttempt.KIND_APP_BLOCKER, subjectId = "feed",
                subjectLabel = "Feed", occurredAt = epochAt(10) + minute * 60_000L, intervalMs = null,
            )
        }
        val snapshot = AttentionTimelinePolicy.buildDailyTimeline(
            day, zone, epochAt(20), emptyList(), events, emptyList(),
        )
        assertEquals(1, snapshot.entries.size)
        assertEquals(1, snapshot.hourlyProfile[10].interruptionCount)
        assertEquals(1, snapshot.hourlyProfile[11].interruptionCount)
    }

}
