package io.github.wskeei.swipegap.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageGuardUsageEndPolicyTest {
    @Test
    fun strictLeaveMarksAndClosesWhileResumableLeaveOnlyMarks() {
        assertEquals(
            UsageGuardUsageEndPolicy.LeaveDecision.MARK_AND_CLOSE,
            UsageGuardUsageEndPolicy.onLeave(UsageGuardPolicy.GRANT_MODE_STRICT),
        )
        assertEquals(
            UsageGuardUsageEndPolicy.LeaveDecision.MARK_ONLY,
            UsageGuardUsageEndPolicy.onLeave(UsageGuardPolicy.GRANT_MODE_RESUMABLE),
        )
    }

    @Test
    fun returningToResumableUsageClearsPreviousCandidate() {
        assertTrue(
            UsageGuardUsageEndPolicy.shouldClearCandidateOnReturn(
                UsageGuardPolicy.GRANT_MODE_RESUMABLE,
            )
        )
        assertFalse(
            UsageGuardUsageEndPolicy.shouldClearCandidateOnReturn(
                UsageGuardPolicy.GRANT_MODE_STRICT,
            )
        )
    }

    @Test
    fun foregroundExpiryAndExplicitTerminateMarkAndClose() {
        assertEquals(
            UsageGuardUsageEndPolicy.LeaveDecision.MARK_AND_CLOSE,
            UsageGuardUsageEndPolicy.onForegroundExpiry(),
        )
        assertEquals(
            UsageGuardUsageEndPolicy.LeaveDecision.MARK_AND_CLOSE,
            UsageGuardUsageEndPolicy.onExplicitTerminate(),
        )
    }

    @Test
    fun backgroundExpiryClosesWithoutReplacingKnownEnd() {
        assertEquals(
            UsageGuardUsageEndPolicy.LeaveDecision.CLOSE_ONLY,
            UsageGuardUsageEndPolicy.onBackgroundExpiry(),
        )
    }

    @Test
    fun staleOrLowerEndDoesNotMoveCandidateBackwards() {
        assertEquals(
            100L,
            UsageGuardUsageEndPolicy.monotonicEnd(existing = 100L, candidate = 50L),
        )
        assertEquals(
            150L,
            UsageGuardUsageEndPolicy.monotonicEnd(existing = 100L, candidate = 150L),
        )
        assertEquals(
            150L,
            UsageGuardUsageEndPolicy.monotonicEnd(existing = null, candidate = 150L),
        )
    }

    @Test
    fun anomalousActiveRecordForcesUnknownNewRequestGap() {
        assertEquals(
            null,
            UsageGuardUsageEndPolicy.newRequestGapMs(
                activeRecordPresent = true,
                previousEndAt = 1_000L,
                requestedAt = 2_000L,
            ),
        )
        assertEquals(
            1_000L,
            UsageGuardUsageEndPolicy.newRequestGapMs(
                activeRecordPresent = false,
                previousEndAt = 1_000L,
                requestedAt = 2_000L,
            ),
        )
    }

    @Test
    fun fiveMinuteGrantLeftAfterThreeMinutesRequiresANewRequestAfterExpiry() {
        val minute = 60_000L
        val grant = io.github.wskeei.swipegap.data.UsageGuardRecord(
            appId = "test.app", appName = "Test", tagNames = emptyList(), reasonText = "test",
            requestedDurationMinutes = 5, requestedAt = minute, grantedAt = minute,
            expiresAt = 6 * minute, lastUsageEndedAt = 4 * minute,
        )
        assertFalse(UsageGuardUsageEndPolicy.expiredWhileAway(grant, 6 * minute - 1))
        assertTrue(UsageGuardUsageEndPolicy.expiredWhileAway(grant, 6 * minute))
        assertTrue(UsageGuardUsageEndPolicy.expiredWhileAway(grant, 1441 * minute))
        assertFalse(UsageGuardUsageEndPolicy.expiredWhileAway(grant.copy(lastUsageEndedAt = null), 6 * minute))
        assertFalse(UsageGuardUsageEndPolicy.expiredWhileAway(grant, 0))
    }

    @Test
    fun earliestLiveGrantWinsWithoutBypassingAppProtection() {
        val app = io.github.wskeei.swipegap.data.UsageGuardRecord(
            id = 1, appId = "example", appName = "Example", tagNames = emptyList(), reasonText = "",
            requestedDurationMinutes = 5, requestedAt = 1, grantedAt = 1, expiresAt = 300001,
        )
        val rule = app.copy(id = 2, targetKey = "rule:1:example:1", expiresAt = 200001)
        val other = rule.copy(id = 3, targetKey = "rule:1::2")
        val ignored = listOf(rule.copy(endedAt = 2), rule.copy(appId = "other"), rule.copy(expiresAt = 100))
        fun select(protect: Boolean, vararg records: io.github.wskeei.swipegap.data.UsageGuardRecord) =
            UsageGuardUsageEndPolicy.countdownRecord(ignored + records, "example", protect, 100)
        assertEquals(null, select(true, rule))
        assertEquals(null, select(false, app))
        assertEquals(rule, select(false, rule))
        assertEquals(other, select(true, app, rule, other))
        assertEquals(app, select(true, app, rule.copy(expiresAt = 400001)))
    }
}
