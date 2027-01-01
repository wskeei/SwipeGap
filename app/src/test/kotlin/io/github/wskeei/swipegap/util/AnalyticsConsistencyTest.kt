package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.AnalyticsTargetNames
import io.github.wskeei.swipegap.data.AppBlockerUsageLog
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.SleepEstimateDay
import io.github.wskeei.swipegap.data.SleepEstimateSource
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UrlRuleGroup
import io.github.wskeei.swipegap.data.UsageGuardRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class AnalyticsConsistencyTest {
    private val day = LocalDate.of(2026, 12, 20)
    private val zone = ZoneOffset.UTC
    private val start = day.atStartOfDay().toInstant(zone).toEpochMilli()
    private val end = start + 86_400_000L
    private val window = AppBlockerUsageLog(
        id = 1, targetType = BlockTimeRule.TARGET_TYPE_GROUP, targetId = "7", targetLabel = "娱乐",
        packageName = "example.chat", localDate = day.toString(), windowKey = "w",
        startedAt = start, endedAt = start + 600_000, durationMs = 600_000,
    )
    private val grant = UsageGuardRecord(
        id = 1, appId = window.packageName, appName = "Chat", tagNames = emptyList(), reasonText = "",
        requestedDurationMinutes = 10, requestedAt = start, grantedAt = start, expiresAt = start + 600_000L,
        endedAt = start + 600_000L, endReason = UsageGuardRecord.END_REASON_EXPIRED,
    )
    private val exit = PositiveReinforcementEvent(
        eventType = PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END, targetKey = "7",
        targetLabel = "7", savedDurationMs = 300_000L, localDate = day.toString(), occurredAt = start + 1,
    )

    @Test
    fun overlappingGroupsPreserveAttributionAndCountDurationOnce() {
        val windows = listOf(
            window,
            window.copy(id = 2, targetId = "8", targetLabel = "视频", startedAt = start + 120_000),
            window.copy(id = 3, targetType = 0, targetId = window.packageName, targetLabel = "Chat"),
        )
        val timeline = AttentionTimelinePolicy.buildDailyTimeline(
            day, zone, end, emptyList(), emptyList(), emptyList(), appBlockerUsageLogs = windows,
        )
        assertEquals(600_000L, timeline.totalUsageMs)
        assertEquals(2, timeline.entries.size)
        assertEquals("娱乐 · 视频 · Chat", timeline.entries.last().title)
        assertEquals(listOf("group:7", "group:8", "app:example.chat"), timeline.entries.last().windowTargets)
        val segments = ManagedUsagePolicy.segments(emptyList(), windows.reversed(), start, end, end)
        assertTrue(segments.all { it.kind == AttentionRiverPolicy.RiverKind.ENTERTAINMENT })
        val covered = ManagedUsagePolicy.segments(listOf(grant), windows, start, end, end)
        assertTrue(covered.none { it.kind == AttentionRiverPolicy.RiverKind.ENTERTAINMENT })
        assertEquals(3, covered.last().targets.size)
        val report = WeeklyReportPolicy.buildReport(
            day, zoneId = zone, nowEpochMs = end, usageRecords = emptyList(), attemptEvents = emptyList(),
            focusSessionLogs = emptyList(), blockerUsageLogs = windows,
        )
        assertEquals(0, report.totalRequests)
        assertEquals(600_000L, report.rawEvents.sumOf { it.durationMs ?: 0L })
        assertTrue(report.rawEvents.all { it.category == WeeklyReportPolicy.RawEventCategory.ALLOWED_USAGE })
    }

    @Test
    fun midnightExitBelongsToNextDayWithoutAddingAnotherGrant() {
        val overnight = grant.copy(
            requestedAt = start - 300_000L, grantedAt = start - 300_000L, endedAt = start,
            expiresAt = start + 300_000L, endReason = UsageGuardRecord.END_REASON_USER_TERMINATED,
        )
        fun timeline(date: LocalDate) = AttentionTimelinePolicy.buildDailyTimeline(
            date, zone, end, listOf(overnight), emptyList(), emptyList(),
        )
        val today = timeline(day)
        assertEquals(1, today.totalVoluntaryWins)
        assertEquals(0, today.totalInterruptions)
        assertEquals(AttentionTimelinePolicy.TimelineKind.EARLY_EXIT, today.entries.single().kind)
        assertEquals(300_000L, today.entries.single().savedDurationMs)
        assertEquals(0L, timeline(day.minusDays(1)).entries.single().savedDurationMs)
    }

    @Test
    fun entryAloneDoesNotCreateMeasuredFocusAndBothBedtimesSurvive() {
        val sleep = SleepEstimateDay(
            day, Instant.ofEpochMilli(start + 1_800_000L), Instant.ofEpochMilli(start + 25_200_000L),
            SleepEstimateSource.MANUAL, zone,
        )
        val next = sleep.copy(wakeDate = day.plusDays(1), bedtime = Instant.ofEpochMilli(end - 3_600_000L))
        val entered = exit.copy(eventType = PositiveReinforcementEvent.TYPE_FOCUS_MODE_ENTERED, plannedDurationMs = 900_000)
        val timeline = AttentionTimelinePolicy.buildDailyTimeline(
            day, zone, end, emptyList(), emptyList(), emptyList(), positiveEvents = listOf(entered),
            sleepDay = sleep, nextSleepDay = next,
        )
        assertEquals(0L, timeline.totalFocusMs)
        assertEquals(AttentionTimelinePolicy.FocusEvidence.ENTRY_ONLY, timeline.entries.first().focusEvidence)
        assertEquals(2, timeline.entries.count { it.kind == AttentionTimelinePolicy.TimelineKind.BEDTIME })
        assertEquals(next.bedtime!!.toEpochMilli(), timeline.bedtimeAt)
        assertEquals(sleep.bedtime!!.toEpochMilli(), timeline.entries.single { it.kind == AttentionTimelinePolicy.TimelineKind.WAKE_UP }.sleepStartedAt)
        val report = WeeklyReportPolicy.buildReport(
            day, zoneId = zone, nowEpochMs = end, usageRecords = emptyList(), attemptEvents = emptyList(),
            focusSessionLogs = emptyList(), positiveEvents = listOf(entered),
        )
        assertEquals(0L, report.totalFocusMs)
        assertEquals(0, report.focusSessionCount)
    }

    @Test
    fun numericIdsAreResolvedByTypeAndAmbiguousExitsCountOnce() {
        val groups = listOf(AppGroup(7, "Games"))
        val names = AnalyticsTargetNames(
            groups, listOf(UrlBlockRule(7, "example.invalid", groupId = 1)),
            listOf(UrlRuleGroup(1, "Reading")), { "App" }, "Group", "Web", { "Manual focus" },
        )
        val url = SelfControlAttemptEvent(1, "url:7", SelfControlAttempt.KIND_URL_INTERCEPT, "7", "7", start, null)
        assertEquals("Reading", names.attempt(url).subjectLabel)
        assertEquals("Web", names.attempt(url.copy(subjectId = "8")).subjectLabel)
        assertEquals("Games", names.positive(exit).targetLabel)
        val rule = BlockTimeRule(1, BlockTimeRule.TARGET_TYPE_GROUP, "7", "12:00", "13:00", "1", createdAt = start)
        val rules = RuleEffectivenessPolicy.buildCatalog(
            start, end, emptyList(), emptyList(), listOf(exit), emptyList(), appGroups = groups,
            blockTimeRules = listOf(rule, rule.copy(id = 2), rule.copy(id = 3, targetType = 0)),
        ).rules
        assertEquals(1, rules.sumOf { it.earlyExitCount })
        assertEquals("Games", rules.single { it.earlyExitCount > 0 }.title)
    }

    @Test
    fun manualFocusEntryUsesLocalizedNameWithoutChangingAttribution() {
        val entry = SelfControlAttemptEvent(
            1, "focus", SelfControlAttempt.KIND_FOCUS_INTERCEPT, "manual_start", "manual_start", start, null,
        )
        for (label in listOf("Manual focus", "手动专注")) {
            val names = AnalyticsTargetNames(emptyList(), emptyList(), emptyList(), { "App" }, "Group", "Web") { label }
            assertEquals(entry.copy(subjectLabel = label), names.attempt(entry))
            assertEquals(label, names.attempt(entry.copy(subjectLabel = "")).subjectLabel)
            assertEquals("Snapshot", names.attempt(entry.copy(subjectLabel = "Snapshot")).subjectLabel)
            assertEquals("App", names.attempt(entry.copy(eventKind = SelfControlAttempt.KIND_APP_BLOCKER)).subjectLabel)
        }
    }

    @Test
    fun periodBoundariesMatchDashboard() {
        assertEquals(ReopenHabitPolicy.DayPeriod.MORNING, ReopenHabitPolicy.DayPeriod.fromHour(5))
        assertEquals(ReopenHabitPolicy.DayPeriod.NOON, ReopenHabitPolicy.DayPeriod.fromHour(11))
        assertEquals(ReopenHabitPolicy.DayPeriod.NIGHT, ReopenHabitPolicy.DayPeriod.fromHour(21))
    }
}
