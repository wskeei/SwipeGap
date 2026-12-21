package io.github.wskeei.swipegap.util

import java.time.ZoneId

/**
 * Pure decisions for the user-facing accessibility guard controls.
 *
 * The accessibility component being disabled is intentionally not an enable
 * blocker. The feature exists precisely to observe and remind after that
 * permission is lost.
 */
object AccessibilityGuardControlPolicy {
    enum class EnableDecision {
        ALLOW,
        UNAVAILABLE_CHANNEL,
        REQUIRE_A11Y_MODE,
    }

    enum class DisableDecision {
        NO_CHANGE,
        ALLOW,
        BLOCKED_BY_SELF_LOCK,
        BLOCKED_BY_LOCK,
        BLOCKED_BY_QUOTA,
    }

    fun isSelfLocked(lockEndTime: Long, nowEpochMs: Long): Boolean =
        UsageGuardLockPolicy.isLocked(lockEndTime, nowEpochMs)

    fun computeLockEndTime(
        preset: UsageGuardLockPolicy.LockPreset,
        currentLockEndTime: Long,
        nowEpochMs: Long,
        customDays: Int = 0,
        customHours: Int = 0,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long? = UsageGuardLockPolicy.computeLockEndTime(
        preset = preset,
        currentLockEndTime = currentLockEndTime,
        nowEpochMs = nowEpochMs,
        customDays = customDays,
        customHours = customHours,
        zoneId = zoneId,
    )

    fun resolveMonotonicLockEndTime(
        currentLockEndTime: Long,
        requestedLockEndTime: Long,
    ): Long = maxOf(currentLockEndTime, requestedLockEndTime)

    @Suppress("UNUSED_PARAMETER")
    fun enableDecision(
        strictChannelAvailable: Boolean,
        useA11yMode: Boolean,
        accessibilityComponentEnabled: Boolean,
    ): EnableDecision {
        if (!strictChannelAvailable) return EnableDecision.UNAVAILABLE_CHANNEL
        if (!useA11yMode) return EnableDecision.REQUIRE_A11Y_MODE
        return EnableDecision.ALLOW
    }

    fun disableDecision(
        currentlyEnabled: Boolean,
        anyActiveLock: Boolean,
        quotaAllowed: Boolean,
        selfLockActive: Boolean = false,
    ): DisableDecision {
        if (!currentlyEnabled) return DisableDecision.NO_CHANGE
        if (selfLockActive) return DisableDecision.BLOCKED_BY_SELF_LOCK
        if (anyActiveLock) return DisableDecision.BLOCKED_BY_LOCK
        if (!quotaAllowed) return DisableDecision.BLOCKED_BY_QUOTA
        return DisableDecision.ALLOW
    }

    fun shouldAutoReenable(
        strictChannelAvailable: Boolean,
        useA11yMode: Boolean,
        armed: Boolean,
        currentlyEnabled: Boolean,
        selfLockActive: Boolean = false,
    ): Boolean = strictChannelAvailable &&
        useA11yMode &&
        (armed || selfLockActive) &&
        !currentlyEnabled

    fun canSwitchAutomatorMode(
        strictChannelAvailable: Boolean,
        targetUseA11yMode: Boolean,
        guardLockEndTime: Long,
        nowEpochMs: Long,
    ): Boolean {
        if (!strictChannelAvailable || targetUseA11yMode) return true
        return !isSelfLocked(guardLockEndTime, nowEpochMs)
    }
}
