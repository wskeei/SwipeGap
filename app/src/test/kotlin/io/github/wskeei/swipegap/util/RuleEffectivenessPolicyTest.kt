package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.data.earlyExitIn
import io.github.wskeei.swipegap.data.usageHistoryStart
import io.github.wskeei.swipegap.data.RuleLifecycleEvent
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UsageGuardAppProfile
import io.github.wskeei.swipegap.data.UsageGuardRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class RuleEffectivenessPolicyTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val anchorDay = LocalDate.of(2026, 12, 15)
    private fun dayMs(date: LocalDate, hour: Int = 12): Long =
        date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun computesPerRuleTriggersAbandonsEarlyExitsDisablesAndBeforeAfterComparison() {
        val anchorMs = dayMs(anchorDay, 9)
        val appId = "com.example.social"
        val ruleKey = RuleLifecycleEvent.usageGuardAppKey(appId)

        val profile = UsageGuardAppProfile(appId = appId, selectedTarget = true, updatedAt = anchorMs)

        // 2 samples BEFORE enable (median = 5 min), 3 samples AFTER enable (median = 25 min)
        val usageRecords = listOf(
            UsageGuardRecord(
                id = 1L, appId = appId, appName = "社交", tagNames = emptyList(), reasonText = "x",
                requestedDurationMinutes = 5, requestedAt = dayMs(anchorDay.minusDays(4), 10),
                grantedAt = dayMs(anchorDay.minusDays(4), 10), expiresAt = dayMs(anchorDay.minusDays(4), 10) + 300_000L,
                endedAt = dayMs(anchorDay.minusDays(4), 10) + 300_000L, endReason = UsageGuardRecord.END_REASON_EXPIRED,
                requestGapMs = 4L * 60_000L,
            ),
            UsageGuardRecord(
                id = 2L, appId = appId, appName = "社交", tagNames = emptyList(), reasonText = "x",
                requestedDurationMinutes = 5, requestedAt = dayMs(anchorDay.minusDays(2), 10),
                grantedAt = dayMs(anchorDay.minusDays(2), 10), expiresAt = dayMs(anchorDay.minusDays(2), 10) + 300_000L,
                endedAt = dayMs(anchorDay.minusDays(2), 10) + 300_000L, endReason = UsageGuardRecord.END_REASON_EXPIRED,
                requestGapMs = 6L * 60_000L,
            ),
            UsageGuardRecord(
                id = 3L, appId = appId, appName = "社交", tagNames = emptyList(), reasonText = "x",
                requestedDurationMinutes = 10, requestedAt = dayMs(anchorDay.plusDays(1), 10),
                grantedAt = dayMs(anchorDay.plusDays(1), 10), expiresAt = dayMs(anchorDay.plusDays(1), 10) + 600_000L,
                endedAt = dayMs(anchorDay.plusDays(1), 10) + 240_000L, endReason = UsageGuardRecord.END_REASON_USER_TERMINATED,
                requestGapMs = 20L * 60_000L,
            ),
            UsageGuardRecord(
                id = 4L, appId = appId, appName = "社交", tagNames = emptyList(), reasonText = "x",
                requestedDurationMinutes = 10, requestedAt = dayMs(anchorDay.plusDays(2), 10),
                grantedAt = dayMs(anchorDay.plusDays(2), 10), expiresAt = dayMs(anchorDay.plusDays(2), 10) + 600_000L,
                endedAt = dayMs(anchorDay.plusDays(2), 10) + 600_000L, endReason = UsageGuardRecord.END_REASON_EXPIRED,
                requestGapMs = 25L * 60_000L,
            ),
            UsageGuardRecord(
                id = 5L, appId = appId, appName = "社交", tagNames = emptyList(), reasonText = "x",
                requestedDurationMinutes = 10, requestedAt = dayMs(anchorDay.plusDays(3), 10),
                grantedAt = dayMs(anchorDay.plusDays(3), 10), expiresAt = dayMs(anchorDay.plusDays(3), 10) + 600_000L,
                endedAt = dayMs(anchorDay.plusDays(3), 10) + 600_000L, endReason = UsageGuardRecord.END_REASON_EXPIRED,
                requestGapMs = 30L * 60_000L,
            ),
        )

        val attempts = listOf(
            SelfControlAttemptEvent(
                id = 1L, eventKey = "usage_guard_cancelled:$appId",
                eventKind = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
                subjectId = appId, subjectLabel = "社交",
                occurredAt = dayMs(anchorDay.plusDays(1), 15), intervalMs = null,
            ),
            SelfControlAttemptEvent(
                id = 2L, eventKey = "usage_guard_cancelled:$appId",
                eventKind = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
                subjectId = appId, subjectLabel = "社交",
                occurredAt = dayMs(anchorDay.plusDays(2), 15), intervalMs = null,
            ),
        )

        val lifecycle = listOf(
            RuleLifecycleEvent(1L, ruleKey, RuleLifecycleEvent.KIND_USAGE_GUARD_APP, "社交", appId, RuleLifecycleEvent.ACTION_ENABLED, anchorMs),
            RuleLifecycleEvent(2L, ruleKey, RuleLifecycleEvent.KIND_USAGE_GUARD_APP, "社交", appId, RuleLifecycleEvent.ACTION_DISABLED, dayMs(anchorDay.plusDays(1), 20)),
            RuleLifecycleEvent(3L, ruleKey, RuleLifecycleEvent.KIND_USAGE_GUARD_APP, "社交", appId, RuleLifecycleEvent.ACTION_AUTO_REENABLED, dayMs(anchorDay.plusDays(1), 21)),
            RuleLifecycleEvent(4L, ruleKey, RuleLifecycleEvent.KIND_USAGE_GUARD_APP, "社交", appId, RuleLifecycleEvent.ACTION_DISABLED, dayMs(anchorDay.plusDays(2), 20)),
        )

        val catalog = RuleEffectivenessPolicy.buildCatalog(
            rangeStartAt = dayMs(anchorDay, 0),
            rangeEndAt = dayMs(anchorDay.plusDays(7), 0),
            usageRecordsAll = usageRecords,
            attemptEventsAll = attempts,
            positiveEventsAll = emptyList(),
            lifecycleEventsAll = lifecycle,
            usageGuardProfiles = listOf(profile),
        )

        val rule = catalog.rules.single()
        assertEquals(5, rule.triggerCount) // 3 requests + 2 cancellations
        assertEquals(2, rule.abandonedRequestCount)
        assertEquals(0.4, rule.abandonRate!!, 1e-6)
        assertEquals(1, rule.earlyExitCount)
        assertEquals(360_000L, rule.savedDurationMs)
        assertEquals(2, rule.temporaryDisableCount)
        assertEquals(1, rule.autoReenableCount)
        assertTrue(rule.frequentlyDisabled)
        assertEquals(1, catalog.frequentlyDisabledRules.size)

        val comp = rule.beforeAfterComparison
        assertEquals(RuleEffectivenessPolicy.ComparisonStatus.OBSERVED, comp.status)
        assertEquals(5L * 60_000L, comp.beforeMedianMs)
        assertEquals(25L * 60_000L, comp.afterMedianMs)
        assertEquals(20L * 60_000L, comp.deltaMedianMs)
    }

    @Test
    fun reportsInsufficientBeforeSamplesHonestlyInsteadOfFabricatingComparison() {
        val anchorMs = dayMs(anchorDay, 9)
        val rule = BlockTimeRule(
            id = 7L, targetType = BlockTimeRule.TARGET_TYPE_APP, targetId = "com.example.video",
            startTime = "22:00", endTime = "08:00", daysOfWeek = "1,2,3,4,5,6,7",
            enabled = true, createdAt = anchorMs,
        )
        val catalog = RuleEffectivenessPolicy.buildCatalog(
            rangeStartAt = dayMs(anchorDay, 0),
            rangeEndAt = dayMs(anchorDay.plusDays(7), 0),
            usageRecordsAll = emptyList(),
            attemptEventsAll = emptyList(),
            positiveEventsAll = emptyList(),
            lifecycleEventsAll = emptyList(),
            blockTimeRules = listOf(rule),
        )
        val summary = catalog.rules.single()
        assertEquals(
            RuleEffectivenessPolicy.ComparisonStatus.INSUFFICIENT_BEFORE,
            summary.beforeAfterComparison.status,
        )
    }

    @Test
    fun sanitizesUrlLabelsToNeverExposeQueryStringsOrPaths() {
        assertEquals(
            "example.com",
            RuleLifecycleEvent.sanitizeLabel("https://example.com/private/feed?token=secret#top", "fallback"),
        )
        assertEquals("example.com", RuleLifecycleEvent.sanitizeLabel("HTTPS://user:secret@example.com/private", "fallback"))
    }

    @Test
    fun assignsFocusInterceptOnlyToUniquelyObservedScheduledSession() {
        val start = dayMs(anchorDay, 9)
        val events = listOf(
            SelfControlAttemptEvent(
                id = 1L, eventKey = "focus:feed", eventKind = SelfControlAttempt.KIND_FOCUS_INTERCEPT,
                subjectId = "feed", subjectLabel = "Feed", occurredAt = start + 60_000L, intervalMs = null,
            ),
            SelfControlAttemptEvent(
                id = 2L, eventKey = "focus:feed", eventKind = SelfControlAttempt.KIND_FOCUS_INTERCEPT,
                subjectId = "feed", subjectLabel = "Feed", occurredAt = start + 7_200_000L, intervalMs = null,
            ),
        )
        val log = io.github.wskeei.swipegap.data.FocusSessionLog(
            id = 1L, ruleId = 1L, sessionLabel = "Morning", isManual = false,
            startedAt = start, plannedEndAt = start + 3_600_000L, endedAt = start + 3_600_000L,
            endReason = io.github.wskeei.swipegap.data.FocusSessionLog.END_RULE_ENDED,
        )
        val catalog = RuleEffectivenessPolicy.buildCatalog(
            rangeStartAt = start, rangeEndAt = start + 86_400_000L,
            usageRecordsAll = emptyList(), attemptEventsAll = events,
            positiveEventsAll = emptyList(), lifecycleEventsAll = emptyList(),
            focusRules = listOf(
                io.github.wskeei.swipegap.data.FocusRule(id = 1L, name = "Morning"),
                io.github.wskeei.swipegap.data.FocusRule(id = 2L, name = "Evening"),
            ),
            focusSessionLogs = listOf(log),
        )
        assertEquals(1, catalog.rules.single { it.ruleKey == "focus_rule:1" }.interceptCount)
        assertEquals(0, catalog.rules.single { it.ruleKey == "focus_rule:2" }.interceptCount)
    }


    @Test
    fun repeatedRecordedStatesDoNotInflateObservedDisableOrReenableCounts() {
        val key = "focus_rule:1"
        val a = RuleLifecycleEvent.ACTION_ENABLED
        val d = RuleLifecycleEvent.ACTION_DISABLED
        val r = RuleLifecycleEvent.ACTION_AUTO_REENABLED
        val raw = listOf(a, d, d, r, r, d, a).mapIndexed { index, action ->
            RuleLifecycleEvent(
                id = index.toLong() + 1L, ruleKey = key,
                ruleKind = RuleLifecycleEvent.KIND_FOCUS_RULE,
                ruleLabel = "Focus", targetId = "1", action = action,
                occurredAt = 1_000L + index * 100L,
            )
        }
        val transitions = RuleLifecycleEvent.observedTransitions(raw)
        assertEquals(listOf(a, d, r, d, a), transitions.map { it.action })
        assertEquals(7, raw.size)
    }


    @Test
    fun newYearMidnightExitIsReadAndAttributedOnlyToItsEndPeriod() {
        val start = dayMs(LocalDate.of(2027, 1, 1), 0)
        val record = UsageGuardRecord(
            id = 1, appId = "feed", appName = "Feed", tagNames = emptyList(), reasonText = "",
            requestedDurationMinutes = 10, requestedAt = start - 60_000, grantedAt = start - 60_000,
            endedAt = start, expiresAt = start + 540_000, endReason = UsageGuardRecord.END_REASON_USER_TERMINATED,
        )
        assertTrue(record.endedAt > usageHistoryStart(start))
        assertTrue(record.earlyExitIn(start, start + 1))
        assertTrue(!record.earlyExitIn(start - 60_000, start))
        val positive = PositiveReinforcementEvent(
            eventType = PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT,
            targetKey = "feed", targetLabel = "Feed", localDate = "2027-01-01", occurredAt = start,
            savedDurationMs = 540_000,
        )
        val second = record.copy(id = 2, requestedAt = start + 10, grantedAt = start + 10, endedAt = start + 40_000)
        val records = listOf(record, second, second.copy(id = 3, endedAt = second.expiresAt))
        fun catalog(from: Long, until: Long) = RuleEffectivenessPolicy.buildCatalog(
            from, until, records, emptyList(), listOf(positive), emptyList(),
        )
        val yesterday = catalog(start - 60_000, start).rules.single()
        assertEquals(1, yesterday.requestCount)
        assertEquals(0, yesterday.earlyExitCount)
        val today = catalog(start, start + 600_000).usageRule("feed")!!
        assertEquals(2, today.earlyExitCount)
        assertEquals(1_040_000L, today.savedDurationMs)
        assertEquals(2, today.recentEvents.count { it.type == RuleEffectivenessPolicy.RuleEventType.EARLY_EXIT })
    }

    @Test
    fun ambiguousAndPreCreationBlocksStayAtTargetLevelAndSelectorHasNoAnchor() {
        val start = dayMs(anchorDay)
        val first = BlockTimeRule(1, 0, "feed", "12:00", "13:00", "1", createdAt = start + 1)
        val second = first.copy(id = 2, createdAt = start + 2)
        val events = (0L..2L).map {
            SelfControlAttemptEvent(it, "block", SelfControlAttempt.KIND_APP_BLOCKER, "feed", "Feed", start + it, 10)
        }
        val selector = events.first().copy(eventKey = "selector", eventKind = SelfControlAttempt.KIND_SELECTOR_INTERCEPT)
        val catalog = RuleEffectivenessPolicy.buildCatalog(
            start, start + 10, emptyList(), events + selector, emptyList(), emptyList(),
            blockTimeRules = listOf(first, second),
        )
        val counts = catalog.rules.associate { it.ruleKey to it.interceptCount }
        assertEquals(2, counts["app_blocker_app:feed"])
        assertEquals(1, counts[RuleLifecycleEvent.appBlockerRuleKey(1)])
        assertEquals(0, counts[RuleLifecycleEvent.appBlockerRuleKey(2)])
        assertEquals(null, catalog.usageRule("feed"))
        val historical = catalog.rules.single { it.ruleKey == "selector" }
        assertEquals(1, historical.interceptCount)
        assertEquals(RuleEffectivenessPolicy.ComparisonStatus.NO_ANCHOR, historical.beforeAfterComparison.status)
    }
}
