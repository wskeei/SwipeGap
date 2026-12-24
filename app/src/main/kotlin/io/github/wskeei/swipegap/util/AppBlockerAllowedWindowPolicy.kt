package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.AppBlockerUsageLog
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.parseTimeOrNull
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object AppBlockerAllowedWindowPolicy {
    data class AllowedWindow(
        val ruleId: Long,
        val targetType: Int,
        val targetId: String,
        val windowStart: LocalDateTime,
        val windowEnd: LocalDateTime,
        val windowStartEpochMs: Long,
        val windowEndEpochMs: Long,
        val windowKey: String,
    )

    fun resolveAllowedWindow(
        rule: BlockTimeRule,
        now: LocalDateTime,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): AllowedWindow? {
        if (!rule.enabled || !AppBlockerDecisionPolicy.isValidDays(rule.daysOfWeek) ||
            rule.isActiveAt(now)
        ) return null
        val start = parseTimeOrNull(rule.startTime) ?: return null
        val end = parseTimeOrNull(rule.endTime) ?: return null
        val today = now.toLocalDate()
        val tomorrow = today.plusDays(1).atStartOfDay()

        fun interval(day: LocalDate): Pair<LocalDateTime, LocalDateTime> {
            val midnight = day.plusDays(1).atStartOfDay()
            return when {
                start == end -> day.atStartOfDay() to midnight
                start > end -> day.atTime(start) to day.plusDays(1).atTime(end)
                end == LocalTime.of(23, 59) -> day.atTime(start) to midnight
                else -> day.atTime(start) to day.atTime(end)
            }
        }

        val (from, until) = if (rule.isAllowMode) {
            interval(if (start > end && now.toLocalTime() < end) today.minusDays(1) else today)
        } else {
            val days = rule.getDaysOfWeekList()
            val blocks = (-7L..7L).map { today.plusDays(it) }
                .filter { it.dayOfWeek.value in days }.map(::interval)
            val previous = blocks.lastOrNull { it.second <= now }?.second
            val next = blocks.firstOrNull { it.first > now }?.first
            // Join evenings to the next morning only for a single continuous gap.
            // Use the whole gap length so its key never changes midway through a free day.
            if (previous != null && next != null && Duration.between(previous, next) <= Duration.ofDays(1)) {
                previous to next
            } else {
                maxOf(previous ?: today.atStartOfDay(), today.atStartOfDay()) to minOf(next ?: tomorrow, tomorrow)
            }
        }
        if (now < from || now >= until) return null
        val startMs = from.atZone(zoneId).toInstant().toEpochMilli()
        val endMs = until.atZone(zoneId).withLaterOffsetAtOverlap().toInstant().toEpochMilli()
        return AllowedWindow(rule.id, rule.targetType, rule.targetId, from, until, startMs, endMs, "${rule.id}:$startMs")
    }

    fun splitUsageByLocalDay(
        targetType: Int,
        targetId: String,
        targetLabel: String,
        packageName: String,
        ruleId: Long,
        windowKey: String,
        startedAtEpochMs: Long,
        endedAtEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<AppBlockerUsageLog> = buildList {
        var cursor = startedAtEpochMs
        while (cursor < endedAtEpochMs) {
            val day = Instant.ofEpochMilli(cursor).atZone(zoneId).toLocalDate()
            val midnight = day.plusDays(1).atStartOfDay(zoneId).toInstant()
            val end = if (midnight >= Instant.ofEpochMilli(endedAtEpochMs)) endedAtEpochMs else midnight.toEpochMilli()
            add(AppBlockerUsageLog(
                targetType = targetType, targetId = targetId, targetLabel = targetLabel,
                packageName = packageName, ruleId = ruleId, windowKey = windowKey,
                localDate = day.toString(), startedAt = cursor, endedAt = end, durationMs = end - cursor,
            ))
            cursor = end
        }
    }
}
