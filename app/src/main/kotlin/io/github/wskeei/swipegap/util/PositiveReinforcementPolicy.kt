package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.data.parseTimeOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException

object PositiveReinforcementPolicy {
    enum class HapticTier { GENTLE_SPARK, CELEBRATION_CHIME, MILESTONE_FANFARE, CALM_SETTLE }

    data class Snapshot(
        val eventType: Int,
        val targetKey: String,
        val targetLabel: String,
        val isGroupTarget: Boolean = false,
        val usedDurationMs: Long = 0L,
        val savedDurationMs: Long = 0L,
        val plannedDurationMs: Long = 0L,
        val totalSuccessCount: Int,
        val todaySuccessCount: Int,
        val typeSuccessCount: Int,
        val streakDays: Int,
        val totalSavedDurationMs: Long,
        val isMilestone: Boolean,
        val hapticTier: HapticTier,
        val occurredAt: Long,
    )

    data class Summary(
        val totalSuccessCount: Int = 0,
        val todaySuccessCount: Int = 0,
        val streakDays: Int = 0,
        val totalSavedDurationMs: Long = 0L,
        val appBlockerEarlyEndCount: Int = 0,
        val usageGuardAppEarlyExitCount: Int = 0,
        val usageGuardRuleEarlyExitCount: Int = 0,
        val requestResistedCount: Int = 0,
        val focusCompletedCount: Int = 0,
        val focusEnteredCount: Int = 0,
        val sleepModeEnteredCount: Int = 0,
    )

    data class DurationBreakdown(
        val usedDurationMs: Long,
        val savedDurationMs: Long,
        val plannedDurationMs: Long,
    )

    fun localDateString(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate().toString()

    fun computeStreakDays(distinctLocalDates: Collection<String>, today: LocalDate): Int =
        computeActiveStreakDays(distinctLocalDates, today)

    fun computeActiveStreakDays(
        dates: Collection<String>,
        today: LocalDate,
        allowYesterdayAnchor: Boolean = false,
    ): Int {
        val days = dates.mapNotNullTo(mutableSetOf()) {
            try {
                LocalDate.parse(it).toEpochDay()
            } catch (_: DateTimeParseException) {
                null
            }
        }
        var anchor = today.toEpochDay()
        // The dashboard keeps yesterday's streak until today's first success.
        if (allowYesterdayAnchor && anchor !in days) anchor--
        var length = 0
        while (anchor - length in days) length++
        return length
    }

    private val countMilestones = setOf(1, 3, 5, 10, 20, 30, 50, 75, 100)
    private val streakMilestones = setOf(3, 7, 14, 21, 30, 60, 100)

    fun isMilestone(totalSuccessCount: Int, streakDays: Int): Boolean =
        totalSuccessCount in countMilestones ||
            (totalSuccessCount > 100 && totalSuccessCount % 50 == 0) ||
            streakDays in streakMilestones

    fun resolveHapticTier(eventType: Int, isMilestone: Boolean): HapticTier = when {
        eventType == PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED -> HapticTier.CALM_SETTLE
        isMilestone -> HapticTier.MILESTONE_FANFARE
        eventType == PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED ||
            eventType == PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED -> HapticTier.GENTLE_SPARK
        else -> HapticTier.CELEBRATION_CHIME
    }

    private val sleepKeywords = listOf(
        "睡眠", "睡觉", "晚安", "就寝", "入睡", "助眠", "睡前",
        "sleep", "bedtime", "goodnight", "wind down", "wind-down",
    )

    private fun minutesOfDay(time: String): Int? = parseTimeOrNull(time)?.let { it.hour * 60 + it.minute }

    fun isSleepFocusMode(
        label: String,
        interceptMessage: String = "",
        startTime: String? = null,
        endTime: String? = null,
    ): Boolean {
        if (sleepKeywords.any { label.contains(it, ignoreCase = true) || interceptMessage.contains(it, ignoreCase = true) }) {
            return true
        }
        val start = minutesOfDay(startTime ?: return false) ?: return false
        val end = minutesOfDay(endTime ?: return false) ?: return false
        return start > end && start >= 21 * 60 && end <= 10 * 60
    }

    fun scheduledWindowDurationMs(startTime: String, endTime: String): Long {
        val start = minutesOfDay(startTime) ?: return 0L
        val end = minutesOfDay(endTime) ?: return 0L
        return (end - start).mod(1440) * 60_000L
    }

    private fun elapsed(end: Long, start: Long): Long = when {
        end <= start -> 0L
        start < 0 && end > Long.MAX_VALUE + start -> Long.MAX_VALUE
        else -> end - start
    }

    private fun addDurations(a: Long, b: Long) = a + b.coerceIn(0L, Long.MAX_VALUE - a)

    fun computeAppBlockerEarlyEndDurations(
        usedMs: Long,
        allowedDurationMs: Long,
        windowEndEpochMs: Long,
        nowEpochMs: Long,
    ): DurationBreakdown {
        val used = usedMs.coerceAtLeast(0L)
        val remaining = elapsed(windowEndEpochMs, nowEpochMs)
        if (allowedDurationMs <= 0) {
            return DurationBreakdown(used, remaining, addDurations(used, remaining))
        }
        val saved = minOf(elapsed(allowedDurationMs, used), remaining)
        return DurationBreakdown(used, saved, allowedDurationMs)
    }

    fun computeUsageGuardEarlyExitDurations(
        grantedAt: Long,
        expiresAt: Long,
        requestedDurationMinutes: Int,
        nowEpochMs: Long,
    ): DurationBreakdown {
        val planned = maxOf(requestedDurationMinutes * 60_000L, elapsed(expiresAt, grantedAt))
        return DurationBreakdown(
            usedDurationMs = elapsed(nowEpochMs, grantedAt).coerceAtMost(planned),
            savedDurationMs = elapsed(expiresAt, nowEpochMs),
            plannedDurationMs = planned,
        )
    }

    fun summarize(events: List<PositiveReinforcementEvent>, today: LocalDate): Summary {
        val dates = events.groupingBy { it.localDate }.eachCount()
        val counts = events.groupingBy { it.eventType }.eachCount()
        return Summary(
            totalSuccessCount = events.size,
            todaySuccessCount = dates[today.toString()] ?: 0,
            streakDays = computeActiveStreakDays(dates.keys, today, allowYesterdayAnchor = true),
            totalSavedDurationMs = events.fold(0L) { sum, event -> addDurations(sum, event.savedDurationMs) },
            appBlockerEarlyEndCount = counts[PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END] ?: 0,
            usageGuardAppEarlyExitCount = counts[PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT] ?: 0,
            usageGuardRuleEarlyExitCount = counts[PositiveReinforcementEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT] ?: 0,
            requestResistedCount = (counts[PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED] ?: 0) +
                (counts[PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED] ?: 0),
            focusEnteredCount = counts[PositiveReinforcementEvent.TYPE_FOCUS_MODE_ENTERED] ?: 0,
            sleepModeEnteredCount = counts[PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED] ?: 0,
            focusCompletedCount = counts[PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED] ?: 0,
        )
    }
}
