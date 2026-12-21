package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.util.UsageGuardLockPolicy.LockPreset
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityGuardControlPolicyTest {
    @Test
    fun guardCanBeEnabledWhenAccessibilityIsAlreadyOff() {
        assertEquals(
            AccessibilityGuardControlPolicy.EnableDecision.ALLOW,
            AccessibilityGuardControlPolicy.enableDecision(
                strictChannelAvailable = true,
                useA11yMode = true,
                accessibilityComponentEnabled = false,
            ),
        )
    }

    @Test
    fun unavailableStrictChannelHidesTheGuard() {
        assertEquals(
            AccessibilityGuardControlPolicy.EnableDecision.UNAVAILABLE_CHANNEL,
            AccessibilityGuardControlPolicy.enableDecision(
                strictChannelAvailable = false,
                useA11yMode = true,
                accessibilityComponentEnabled = false,
            ),
        )
    }

    @Test
    fun automationModeCannotEnableAccessibilityGuard() {
        assertEquals(
            AccessibilityGuardControlPolicy.EnableDecision.REQUIRE_A11Y_MODE,
            AccessibilityGuardControlPolicy.enableDecision(
                strictChannelAvailable = true,
                useA11yMode = false,
                accessibilityComponentEnabled = false,
            ),
        )
    }

    @Test
    fun activeLockBlocksDisableBeforeQuotaIsConsidered() {
        assertEquals(
            AccessibilityGuardControlPolicy.DisableDecision.BLOCKED_BY_LOCK,
            AccessibilityGuardControlPolicy.disableDecision(
                currentlyEnabled = true,
                anyActiveLock = true,
                quotaAllowed = false,
            ),
        )
    }

    @Test
    fun unlockedDisableUsesTheSharedQuotaDecision() {
        assertEquals(
            AccessibilityGuardControlPolicy.DisableDecision.ALLOW,
            AccessibilityGuardControlPolicy.disableDecision(
                currentlyEnabled = true,
                anyActiveLock = false,
                quotaAllowed = true,
            ),
        )
        assertEquals(
            AccessibilityGuardControlPolicy.DisableDecision.BLOCKED_BY_QUOTA,
            AccessibilityGuardControlPolicy.disableDecision(
                currentlyEnabled = true,
                anyActiveLock = false,
                quotaAllowed = false,
            ),
        )
    }

    @Test
    fun disablingAnAlreadyOffGuardIsANoOp() {
        assertEquals(
            AccessibilityGuardControlPolicy.DisableDecision.NO_CHANGE,
            AccessibilityGuardControlPolicy.disableDecision(
                currentlyEnabled = false,
                anyActiveLock = true,
                quotaAllowed = false,
            ),
        )
    }

    @Test
    fun autoReenableRequiresEnrollmentAndCurrentOffState() {
        assertTrue(
            AccessibilityGuardControlPolicy.shouldAutoReenable(
                strictChannelAvailable = true,
                useA11yMode = true,
                armed = true,
                currentlyEnabled = false,
            ),
        )
        assertFalse(
            AccessibilityGuardControlPolicy.shouldAutoReenable(
                strictChannelAvailable = true,
                useA11yMode = true,
                armed = false,
                currentlyEnabled = false,
            ),
        )
        assertFalse(
            AccessibilityGuardControlPolicy.shouldAutoReenable(
                strictChannelAvailable = true,
                useA11yMode = true,
                armed = true,
                currentlyEnabled = true,
            ),
        )
    }

    @Test
    fun autoReenableDoesNotCrossChannelOrModeBoundaries() {
        assertFalse(
            AccessibilityGuardControlPolicy.shouldAutoReenable(
                strictChannelAvailable = false,
                useA11yMode = true,
                armed = true,
                currentlyEnabled = false,
            ),
        )
        assertFalse(
            AccessibilityGuardControlPolicy.shouldAutoReenable(
                strictChannelAvailable = true,
                useA11yMode = false,
                armed = true,
                currentlyEnabled = false,
            ),
        )
    }

    @Test
    fun selfLockBlocksDisableBeforeCrossFeatureLockAndQuota() {
        assertEquals(
            AccessibilityGuardControlPolicy.DisableDecision.BLOCKED_BY_SELF_LOCK,
            AccessibilityGuardControlPolicy.disableDecision(
                currentlyEnabled = true,
                anyActiveLock = true,
                quotaAllowed = false,
                selfLockActive = true,
            ),
        )
        assertEquals(
            AccessibilityGuardControlPolicy.DisableDecision.NO_CHANGE,
            AccessibilityGuardControlPolicy.disableDecision(
                currentlyEnabled = false,
                anyActiveLock = false,
                quotaAllowed = true,
                selfLockActive = true,
            ),
        )
    }

    @Test
    fun selfLockExpiryAndMonotonicExtensionBoundaries() {
        val dayMs = 86_400_000L
        assertFalse(AccessibilityGuardControlPolicy.isSelfLocked(lockEndTime = 0L, nowEpochMs = 1_000L))
        assertFalse(AccessibilityGuardControlPolicy.isSelfLocked(lockEndTime = 1_000L, nowEpochMs = 1_000L))
        assertTrue(AccessibilityGuardControlPolicy.isSelfLocked(lockEndTime = 1_001L, nowEpochMs = 1_000L))

        assertEquals(
            dayMs,
            AccessibilityGuardControlPolicy.computeLockEndTime(
                preset = LockPreset.TODAY_END,
                currentLockEndTime = 0L,
                nowEpochMs = 100L,
                zoneId = ZoneOffset.UTC,
            ),
        )
        assertEquals(
            dayMs * 7 + 100L,
            AccessibilityGuardControlPolicy.computeLockEndTime(
                preset = LockPreset.ONE_WEEK,
                currentLockEndTime = 0L,
                nowEpochMs = 100L,
                zoneId = ZoneOffset.UTC,
            ),
        )
        assertEquals(
            dayMs * 30 + 200L,
            AccessibilityGuardControlPolicy.computeLockEndTime(
                preset = LockPreset.ONE_MONTH,
                currentLockEndTime = 200L,
                nowEpochMs = 100L,
                zoneId = ZoneOffset.UTC,
            ),
        )
        assertEquals(
            200L + 3L * 3_600_000L,
            AccessibilityGuardControlPolicy.computeLockEndTime(
                preset = LockPreset.CUSTOM,
                currentLockEndTime = 200L,
                nowEpochMs = 100L,
                customDays = 0,
                customHours = 3,
                zoneId = ZoneOffset.UTC,
            ),
        )
        assertNull(
            AccessibilityGuardControlPolicy.computeLockEndTime(
                preset = LockPreset.CUSTOM,
                currentLockEndTime = 0L,
                nowEpochMs = 100L,
                customDays = 0,
                customHours = 0,
                zoneId = ZoneOffset.UTC,
            ),
        )
        assertNull(
            AccessibilityGuardControlPolicy.computeLockEndTime(
                preset = LockPreset.ONE_WEEK,
                currentLockEndTime = Long.MAX_VALUE,
                nowEpochMs = 100L,
                zoneId = ZoneOffset.UTC,
            ),
        )
        assertEquals(
            5_000L,
            AccessibilityGuardControlPolicy.resolveMonotonicLockEndTime(
                currentLockEndTime = 5_000L,
                requestedLockEndTime = 3_000L,
            ),
        )
        assertEquals(
            8_000L,
            AccessibilityGuardControlPolicy.resolveMonotonicLockEndTime(
                currentLockEndTime = 5_000L,
                requestedLockEndTime = 8_000L,
            ),
        )
    }

    @Test
    fun activeSelfLockArmsAutoReenableWithinChannelAndModeBounds() {
        assertTrue(
            AccessibilityGuardControlPolicy.shouldAutoReenable(
                strictChannelAvailable = true,
                useA11yMode = true,
                armed = false,
                currentlyEnabled = false,
                selfLockActive = true,
            ),
        )
        assertFalse(
            AccessibilityGuardControlPolicy.shouldAutoReenable(
                strictChannelAvailable = false,
                useA11yMode = true,
                armed = false,
                currentlyEnabled = false,
                selfLockActive = true,
            ),
        )
        assertFalse(
            AccessibilityGuardControlPolicy.shouldAutoReenable(
                strictChannelAvailable = true,
                useA11yMode = false,
                armed = false,
                currentlyEnabled = false,
                selfLockActive = true,
            ),
        )
    }

    @Test
    fun activeSelfLockBlocksSwitchingOutOfAccessibilityModeOnlyOnStrictChannel() {
        assertFalse(
            AccessibilityGuardControlPolicy.canSwitchAutomatorMode(
                strictChannelAvailable = true,
                targetUseA11yMode = false,
                guardLockEndTime = 5_000L,
                nowEpochMs = 4_999L,
            ),
        )
        assertTrue(
            AccessibilityGuardControlPolicy.canSwitchAutomatorMode(
                strictChannelAvailable = true,
                targetUseA11yMode = true,
                guardLockEndTime = 5_000L,
                nowEpochMs = 4_999L,
            ),
        )
        assertTrue(
            AccessibilityGuardControlPolicy.canSwitchAutomatorMode(
                strictChannelAvailable = true,
                targetUseA11yMode = false,
                guardLockEndTime = 5_000L,
                nowEpochMs = 5_000L,
            ),
        )
        assertTrue(
            AccessibilityGuardControlPolicy.canSwitchAutomatorMode(
                strictChannelAvailable = false,
                targetUseA11yMode = false,
                guardLockEndTime = 5_000L,
                nowEpochMs = 4_999L,
            ),
        )
    }
}
