package io.github.wskeei.swipegap.util

import java.time.Instant
import java.time.ZoneId

object UsageGuardQuotaPolicy {
    data class QuotaLimit(val maxRequests: Int? = null, val maxMinutes: Int? = null) {
        val hasAnyLimit get() = maxRequests != null || maxMinutes != null
    }

    data class QuotaUsage(val usedRequests: Int = 0, val usedMinutes: Int = 0)

    data class QuotaStatus(
        val limit: QuotaLimit,
        val usage: QuotaUsage,
        val remainingRequests: Int?,
        val remainingMinutes: Int?,
        val isCountExhausted: Boolean,
        val isMinutesExhausted: Boolean,
        val isExhausted: Boolean,
        val nextResetAt: Long,
    )

    fun normalizePositiveOrNull(value: Int?) = value?.takeIf { it > 0 }

    /** Rules have independent quotas. Only application targets supply defaults. */
    fun effectiveLimit(
        overrideMaxRequests: Int?,
        overrideMaxMinutes: Int?,
        defaultMaxRequests: Int?,
        defaultMaxMinutes: Int?,
    ) = QuotaLimit(
        normalizePositiveOrNull(overrideMaxRequests) ?: normalizePositiveOrNull(defaultMaxRequests),
        normalizePositiveOrNull(overrideMaxMinutes) ?: normalizePositiveOrNull(defaultMaxMinutes),
    )

    fun localDayRange(nowEpochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): Pair<Long, Long> {
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        return today.atStartOfDay(zoneId).toInstant().toEpochMilli() to
            today.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
    }

    /** Identifies the actual local day that an overlay quota snapshot covers. */
    data class DayWindow(val start: Long, val end: Long, val zoneId: ZoneId) {
        fun covers(instant: Long, zone: ZoneId) = zoneId == zone && instant >= start && instant < end
    }

    fun dayWindow(nowEpochMs: Long, zoneId: ZoneId): DayWindow {
        val (start, end) = localDayRange(nowEpochMs, zoneId)
        return DayWindow(start, end, zoneId)
    }

    fun evaluate(
        limit: QuotaLimit,
        usage: QuotaUsage,
        nowEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): QuotaStatus {
        fun remaining(max: Int?, used: Int) = max?.let { (it - used.coerceAtLeast(0)).coerceAtLeast(0) }
        val count = remaining(limit.maxRequests, usage.usedRequests)
        val minutes = remaining(limit.maxMinutes, usage.usedMinutes)
        return QuotaStatus(
            limit, usage, count, minutes, count == 0, minutes == 0, count == 0 || minutes == 0,
            localDayRange(nowEpochMs, zoneId).second,
        )
    }

    sealed interface DurationQuotaCheck {
        data object Allowed : DurationQuotaCheck
        data class QuotaExhausted(val status: QuotaStatus) : DurationQuotaCheck
        data class ExceedsRemainingMinutes(
            val requestedMinutes: Int,
            val remainingMinutes: Int,
            val status: QuotaStatus,
        ) : DurationQuotaCheck
    }

    fun checkRequestedDuration(requestedMinutes: Int, status: QuotaStatus): DurationQuotaCheck = when {
        status.isExhausted -> DurationQuotaCheck.QuotaExhausted(status)
        status.remainingMinutes != null && requestedMinutes > status.remainingMinutes ->
            DurationQuotaCheck.ExceedsRemainingMinutes(requestedMinutes, status.remainingMinutes, status)
        else -> DurationQuotaCheck.Allowed
    }

    fun availableQuickDurations(baseOptions: List<Int>, remainingMinutes: Int?): List<Int> {
        if (remainingMinutes == null) return baseOptions
        if (remainingMinutes <= 0) return emptyList()
        val options = baseOptions.filter { it <= remainingMinutes }.toSortedSet()
        if (options.isEmpty() || baseOptions.any { it > remainingMinutes }) options.add(remainingMinutes)
        return options.toList()
    }
}
