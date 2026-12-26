package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.BlockTimeRule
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
    }
}
