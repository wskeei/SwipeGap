package io.github.wskeei.swipegap.util

import java.time.ZoneId

object UsageGuardLockPolicy {
    enum class LockPreset { TODAY_END, ONE_WEEK, ONE_MONTH, CUSTOM }

    fun computeLockEndTime(
        preset: LockPreset,
        currentLockEndTime: Long,
        nowEpochMs: Long,
        customDays: Int = 0,
        customHours: Int = 0,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        val base = maxOf(currentLockEndTime, nowEpochMs)
        return try {
            val hours = when (preset) {
                LockPreset.TODAY_END -> {
                    val midnight = UsageGuardQuotaPolicy.localDayRange(nowEpochMs, zoneId).second
                    if (base < midnight) return midnight
                    24L
                }
                LockPreset.ONE_WEEK -> 7 * 24L
                LockPreset.ONE_MONTH -> 30 * 24L
                LockPreset.CUSTOM -> customDays * 24L + customHours
            }
            if (hours <= 0) return null
            Math.addExact(base, Math.multiplyExact(hours, 3_600_000L))
        } catch (_: ArithmeticException) {
            null
        }
    }

    sealed interface LockCheckResult {
        data object Allowed : LockCheckResult
        data class BlockedByGlobalLock(val lockEndTime: Long) : LockCheckResult
        data class BlockedByAppLock(val lockEndTime: Long) : LockCheckResult
        data class BlockedByRuleLock(val lockEndTime: Long) : LockCheckResult
    }

    fun isLocked(lockEndTime: Long, nowEpochMs: Long) = lockEndTime > nowEpochMs

    fun canModifyGlobalConfig(globalLockEndTime: Long, nowEpochMs: Long): LockCheckResult =
        if (isLocked(globalLockEndTime, nowEpochMs)) LockCheckResult.BlockedByGlobalLock(globalLockEndTime)
        else LockCheckResult.Allowed

    fun canModifyAppConfig(globalLockEndTime: Long, appLockEndTime: Long, nowEpochMs: Long): LockCheckResult =
        when {
            isLocked(globalLockEndTime, nowEpochMs) -> LockCheckResult.BlockedByGlobalLock(globalLockEndTime)
            isLocked(appLockEndTime, nowEpochMs) -> LockCheckResult.BlockedByAppLock(appLockEndTime)
            else -> LockCheckResult.Allowed
        }

    fun isLimitRelaxation(currentLimit: Int?, requestedLimit: Int?) =
        currentLimit != null && (requestedLimit == null || requestedLimit > currentLimit)

    fun canUpdateRuleUsageRequest(
        globalLockEndTime: Long,
        nowEpochMs: Long,
        isRuleLocked: Boolean,
        currentEnabled: Boolean,
        requestedEnabled: Boolean,
        currentMaxRequests: Int?,
        requestedMaxRequests: Int?,
        currentMaxMinutes: Int?,
        requestedMaxMinutes: Int?,
        currentGrantMode: Int,
        requestedGrantMode: Int,
        ruleLockEndTime: Long = 0L,
    ): LockCheckResult {
        val weakens = requestedEnabled && (!currentEnabled ||
            isLimitRelaxation(currentMaxRequests, requestedMaxRequests) ||
            isLimitRelaxation(currentMaxMinutes, requestedMaxMinutes) ||
            (currentGrantMode == UsageGuardPolicy.GRANT_MODE_STRICT &&
                requestedGrantMode != UsageGuardPolicy.GRANT_MODE_STRICT))
        if (!weakens) return LockCheckResult.Allowed
        if (isLocked(globalLockEndTime, nowEpochMs)) return LockCheckResult.BlockedByGlobalLock(globalLockEndTime)
        if (isRuleLocked) return LockCheckResult.BlockedByRuleLock(ruleLockEndTime)
        return LockCheckResult.Allowed
    }
}
