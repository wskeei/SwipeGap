package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.FocusSessionLog
import io.github.wskeei.swipegap.data.RuleLifecycleEvent
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.SleepEstimateDay
import io.github.wskeei.swipegap.data.SleepEstimateSource
import io.github.wskeei.swipegap.data.UsageGuardRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class WeeklyReportPolicyTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 12, 26)

    private fun at(date: LocalDate, hour: Int, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun buildsWeekOverWeekTrendsDailyBarsAndPrivacySafeRawEventsWithoutAnyCompositeScore() {
        val thisWeekFocus = FocusSessionLog(
            id = 1L, ruleId = null, sessionLabel = "上午专注", isManual = true,
            startedAt = at(today.minusDays(1), 9, 0),
            plannedEndAt = at(today.minusDays(1), 11, 0),
            endedAt = at(today.minusDays(1), 11, 0),
            endReason = FocusSessionLog.END_COMPLETED,
        )
        val lastWeekFocus = FocusSessionLog(
            id = 2L, ruleId = null, sessionLabel = "上周专注", isManual = true,
            startedAt = at(today.minusDays(8), 9, 0),
            plannedEndAt = at(today.minusDays(8), 10, 0),
            endedAt = at(today.minusDays(8), 10, 0),
            endReason = FocusSessionLog.END_COMPLETED,
        )
        val secretReason = "SENSITIVE_PRIVATE_REASON_DO_NOT_LEAK"
        val thisWeekReq = UsageGuardRecord(
            id = 10L, appId = "com.example.feed", appName = "短视频", tagNames = emptyList(),
            reasonText = secretReason,
            requestedDurationMinutes = 5,
            requestedAt = at(today.minusDays(1), 21, 10),
            grantedAt = at(today.minusDays(1), 21, 10),
            expiresAt = at(today.minusDays(1), 21, 15),
            endedAt = at(today.minusDays(1), 21, 12),
            endReason = UsageGuardRecord.END_REASON_USER_TERMINATED,
            requestGapMs = 120_000L,
        )
        val cancelEvent = SelfControlAttemptEvent(
            id = 20L, eventKey = "usage_guard_cancelled:com.example.feed",
            eventKind = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
            subjectId = "com.example.feed", subjectLabel = "短视频",
            occurredAt = at(today.minusDays(1), 21, 20), intervalMs = null,
        )
        val sleepDay = SleepEstimateDay(
            wakeDate = today.minusDays(1),
            bedtime = Instant.ofEpochMilli(at(today.minusDays(2), 23, 0)),
            wakeTime = Instant.ofEpochMilli(at(today.minusDays(1), 7, 0)),
            source = SleepEstimateSource.AUTOMATIC,
            zoneId = zone,
        )
        val disableEvent = RuleLifecycleEvent(
            id = 30L, ruleKey = "app_blocker_rule:1", ruleKind = RuleLifecycleEvent.KIND_APP_BLOCKER_RULE,
            ruleLabel = "短视频时段", targetId = "com.example.feed",
            action = RuleLifecycleEvent.ACTION_DISABLED, occurredAt = at(today.minusDays(1), 21, 5),
        )

        val report = WeeklyReportPolicy.buildReport(
            today = today,
            periodOffset = 0,
            zoneId = zone,
            nowEpochMs = at(today, 18, 0),
            usageRecords = listOf(thisWeekReq),
            attemptEvents = listOf(cancelEvent),
            focusSessionLogs = listOf(thisWeekFocus, lastWeekFocus),
            lifecycleEvents = listOf(disableEvent),
            sleepDays = listOf(sleepDay),
        )

        assertFalse(report.isEmpty)
        assertTrue(report.isInProgress)
        assertEquals(today.minusDays(6), report.startDate)
        assertEquals(today, report.endDate)
        assertEquals(120L * 60_000L, report.totalFocusMs)
        assertEquals(60L * 60_000L, report.previousFocusMs)
        assertEquals(2, report.totalVoluntaryWins) // 1 early exit + 1 cancel
        assertEquals(1, report.rapidReopenCount)
        assertEquals(480L, report.averageSleepMinutes)
        assertEquals(7, report.dailyBars.size)
        val gaps = report.metricCards.single { it.kind == WeeklyReportPolicy.MetricKind.REQUEST_INTERVAL }
        assertEquals(listOf(null, null, null, null, null, 120_000L, null), gaps.dailySparkline)
        assertNotNull(report.peakHourWindow)

        // Verify raw events expose every category and never leak private reasonText
        assertTrue(report.rawEvents.any { it.category == WeeklyReportPolicy.RawEventCategory.FOCUS })
        assertTrue(report.rawEvents.any { it.category == WeeklyReportPolicy.RawEventCategory.USAGE_REQUEST })
        assertTrue(report.rawEvents.any { it.category == WeeklyReportPolicy.RawEventCategory.VOLUNTARY_WIN })
        assertTrue(report.rawEvents.any { it.category == WeeklyReportPolicy.RawEventCategory.RULE_TOGGLE })
        assertTrue(report.rawEvents.none { it.title.contains(secretReason) })

        // Verify previous week stepping marks week as complete
        val previousWeekReport = WeeklyReportPolicy.buildReport(
            today = today,
            periodOffset = 1,
            zoneId = zone,
            nowEpochMs = at(today, 18, 0),
            usageRecords = listOf(thisWeekReq),
            attemptEvents = listOf(cancelEvent),
            focusSessionLogs = listOf(thisWeekFocus, lastWeekFocus),
        )
        assertFalse(previousWeekReport.isInProgress)
        assertEquals(60L * 60_000L, previousWeekReport.totalFocusMs)
    }

    @Test
    fun earlyExitBelongsToCompletionDayAcrossWeekBoundary() {
        val startDate = today.minusDays(6)
        val start = at(startDate.minusDays(1), 23, 55)
        val ended = at(startDate, 0, 2)
        val record = UsageGuardRecord(
            id = 1L, appId = "feed", appName = "Feed", tagNames = emptyList(), reasonText = "",
            requestedDurationMinutes = 15, requestedAt = start, grantedAt = start,
            expiresAt = start + 900_000L, endedAt = ended,
            endReason = UsageGuardRecord.END_REASON_USER_TERMINATED,
        )
        val report = WeeklyReportPolicy.buildReport(
            today, 0, zone, at(today, 18), listOf(record), emptyList(), emptyList(),
        )
        assertEquals(0, report.totalRequests)
        assertEquals(1, report.previousRequests)
        assertEquals(1, report.totalVoluntaryWins)
        assertEquals(0, report.previousVoluntaryWins)
        assertEquals(480_000L, report.totalSavedMs)
        assertEquals(1, report.dailyBars.first().voluntaryWinCount)
        assertTrue(report.rawEvents.any { it.occurredAt == ended })
        assertTrue(report.rawEvents.none { it.occurredAt == start })
    }

    @Test
    fun selectedRangeUsesAdjacentCalendarPeriodsForEventsSleepAndHistory() {
        for (range in DigitalSelfDisciplineReviewPolicy.Range.entries) {
            val days = range.days
            val events = (-1L..2 * days).map { index ->
                SelfControlAttemptEvent(
                    id = index + 2, eventKey = "cancel", eventKind = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
                    subjectId = "feed", subjectLabel = "Feed",
                    occurredAt = at(today.minusDays(index), 0), intervalMs = null,
                )
            }
            val sleep = (0L until 2 * days).map { index ->
                val date = today.minusDays(index)
                SleepEstimateDay(
                    wakeDate = date, bedtime = Instant.ofEpochMilli(at(date, 0)),
                    wakeTime = Instant.ofEpochMilli(at(date, if (index < days) 8 else 6)),
                    source = SleepEstimateSource.AUTOMATIC, zoneId = zone,
                )
            }
            fun report(offset: Int) = WeeklyReportPolicy.buildReport(
                today, offset, zone, at(today, 18), emptyList(), events, emptyList(),
                range = range, sleepDays = sleep,
            )
            val current = report(0)
            assertEquals(range, current.range)
            assertEquals(today.minusDays(days - 1), current.startDate)
            assertEquals(today.minusDays(2 * days - 1), current.previousStartDate)
            assertEquals(days.toInt(), current.totalVoluntaryWins)
            assertEquals(days.toInt(), current.previousVoluntaryWins)
            assertEquals(days.toInt(), current.rawEvents.size)
            assertEquals(List(days.toInt()) { 1 }, current.dailyBars.map { it.voluntaryWinCount })
            assertEquals(480L, current.averageSleepMinutes)
            assertEquals(360L, current.previousAverageSleepMinutes)
            assertTrue(current.isInProgress)
            val wins = WeeklyReportPolicy.MetricKind.VOLUNTARY_WINS
            assertEquals(null, current.metricCards.single { it.kind == wins }.delta)
            val previous = report(1)
            assertEquals(current.previousStartDate, previous.startDate)
            assertEquals(current.previousEndDate, previous.endDate)
            assertFalse(previous.isInProgress)
            assertEquals(days - 1, previous.metricCards.single { it.kind == wins }.delta)
            assertTrue(report(3).isEmpty)
        }
    }

    @Test
    fun sleepAverageRoundsHalfMinutesUp() {
        val nights = (0L..1L).map { offset ->
            val day = today.minusDays(offset)
            SleepEstimateDay(
                wakeDate = day, bedtime = Instant.ofEpochMilli(at(day, 0)),
                wakeTime = Instant.ofEpochMilli(at(day, 8, offset.toInt())),
                source = SleepEstimateSource.AUTOMATIC, zoneId = zone,
            )
        }
        val report = WeeklyReportPolicy.buildReport(
            today, 0, zone, at(today, 18), emptyList(), emptyList(), emptyList(), sleepDays = nights,
        )
        assertEquals(481L, report.averageSleepMinutes)
    }
}
