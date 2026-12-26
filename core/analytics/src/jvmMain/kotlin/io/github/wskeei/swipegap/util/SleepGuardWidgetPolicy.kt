package io.github.wskeei.swipegap.util

import java.time.Instant
import java.time.ZoneId

object SleepGuardWidgetPolicy {
    enum class SleepGuardVisualMode { DAYTIME, REMINDER_WINDOW, SLEEPING }

    data class SleepGuardEvaluation(
        val mode: SleepGuardVisualMode,
        val lastNightDurationMinutes: Long?,
        val targetBedtimeMinuteOfDay: Int?,
        val nextTargetBedtimeEpochMs: Long?,
        val millisUntilTargetBedtime: Long?,
        val autoExitMinuteOfDay: Int,
        val activeEndEpochMs: Long?,
        val isScheduleLocked: Boolean,
    )

    fun evaluate(
        nowEpochMs: Long,
        zoneId: ZoneId,
        isSessionActive: Boolean,
        activeEndEpochMs: Long,
        isScheduleLocked: Boolean,
        reminderEnabled: Boolean,
        reminderMinuteOfDay: Int,
        autoExitMinuteOfDay: Int,
        goalEnabled: Boolean,
        targetBedtimeMinuteOfDay: Int,
        lastNightDurationMinutes: Long?,
        preReminderWindowMinutes: Int = 30,
        postReminderWindowMinutes: Int = 90,
    ): SleepGuardEvaluation {
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        fun occurrences(minute: Int, days: LongRange) = days.flatMap { offset ->
            val local = today.plusDays(offset).atTime(minute / 60, minute % 60)
            val time = local.atZone(zoneId)
            listOf(time, time.withLaterOffsetAtOverlap()).distinct().map { it.toInstant().toEpochMilli() }
        }

        val reminder = reminderMinuteOfDay.coerceIn(0, 1439)
        val activeEnd = activeEndEpochMs.takeIf { isSessionActive && it > nowEpochMs }
        val mode = when {
            activeEnd != null -> SleepGuardVisualMode.SLEEPING
            reminderEnabled && occurrences(reminder, -1L..1L).any {
                nowEpochMs - it in -preReminderWindowMinutes.coerceAtLeast(0) * 60_000L..
                    postReminderWindowMinutes.coerceAtLeast(0) * 60_000L
            } -> SleepGuardVisualMode.REMINDER_WINDOW
            else -> SleepGuardVisualMode.DAYTIME
        }
        val target = when {
            goalEnabled -> targetBedtimeMinuteOfDay.coerceIn(0, 1439)
            reminderEnabled -> reminder
            else -> null
        }
        val next = target?.let { occurrences(it, 0L..2L).filter { time -> time > nowEpochMs }.minOrNull() }
        return SleepGuardEvaluation(
            mode, lastNightDurationMinutes, target, next, next?.minus(nowEpochMs),
            autoExitMinuteOfDay, activeEnd, isScheduleLocked,
        )
    }
}
