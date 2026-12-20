package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.util.UsageGuardLockPolicy.LockCheckResult
import io.github.wskeei.swipegap.util.UsageGuardLockPolicy.LockPreset
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneOffset

class UsageGuardLockPolicyTest {
    private val policy = UsageGuardLockPolicy
    private val day = 86400000L

    @Test
    fun presetsStrictlyExtendAndRejectOverflow() {
        fun end(preset: LockPreset, current: Long, days: Int = 0, hours: Int = 0) =
            policy.computeLockEndTime(preset, current, 100L, days, hours, ZoneOffset.UTC)
        assertEquals(day, end(LockPreset.TODAY_END, 200))
        assertEquals(day * 2, end(LockPreset.TODAY_END, day))
        assertEquals(day * 3 + 1, end(LockPreset.TODAY_END, day * 2 + 1))
        assertEquals(day * 7 + 100, end(LockPreset.ONE_WEEK, 0))
        assertEquals(day * 30 + 200, end(LockPreset.ONE_MONTH, 200))
        assertEquals(day + 3600200, end(LockPreset.CUSTOM, 200, 1, 1))
        assertNull(end(LockPreset.CUSTOM, 0))
        assertNull(end(LockPreset.CUSTOM, 0, -1))
        assertNull(end(LockPreset.ONE_WEEK, Long.MAX_VALUE))
        assertEquals(day * Int.MAX_VALUE + 100, end(LockPreset.CUSTOM, 0, Int.MAX_VALUE))
        assertNull(end(LockPreset.CUSTOM, Long.MAX_VALUE - 1, Int.MAX_VALUE))
    }

    @Test
    fun lockPrecedenceAndRelaxations() {
        assertEquals(LockCheckResult.BlockedByGlobalLock(4), policy.canModifyAppConfig(4, 5, 3))
        assertEquals(LockCheckResult.BlockedByAppLock(5), policy.canModifyAppConfig(4, 5, 4))
        assertEquals(LockCheckResult.Allowed, policy.canModifyGlobalConfig(4, 4))
        assertTrue(policy.isLimitRelaxation(2, null))
        assertTrue(policy.isLimitRelaxation(2, 3))
        assertFalse(policy.isLimitRelaxation(null, 2))
        assertFalse(policy.isLimitRelaxation(2, 1))
        assertFalse(policy.isLimitRelaxation(2, 2))
    }

    @Test
    fun lockedRulesAllowRemovalAndTighteningOnly() {
        fun check(enabled: Boolean, requested: Boolean, mode: Int, minutes: Int?, global: Boolean = false) =
            policy.canUpdateRuleUsageRequest(if (global) 10 else 0, 1, !global, enabled, requested,
                3, 2, 10, minutes, 0, mode, 20)
        assertEquals(LockCheckResult.Allowed, check(true, false, 1, null))
        assertEquals(LockCheckResult.Allowed, check(true, true, 0, 5))
        assertEquals(LockCheckResult.BlockedByRuleLock(20), check(false, true, 0, 5))
        assertEquals(LockCheckResult.BlockedByRuleLock(20), check(true, true, -1, 5))
        assertEquals(LockCheckResult.BlockedByRuleLock(20), check(true, true, 1, 5))
        assertEquals(LockCheckResult.BlockedByGlobalLock(10), check(true, true, 0, null, true))
    }
}
