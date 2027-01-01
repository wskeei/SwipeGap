package io.github.wskeei.swipegap.data

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

enum class CheckInKind { NIGHT_WAKE, NAP_WAKE }

enum class MorningStatus { PENDING, CONFIRMED, SNOOZED, SKIPPED }

enum class WakeOffset(val minutes: Long?) {
    JustNow(0), Minus15m(15), Minus30m(30), Custom(null);

    fun resolve(now: Instant, custom: Instant? = null, kind: CheckInKind = CheckInKind.NIGHT_WAKE): Instant? {
        val delta = if (kind == CheckInKind.NAP_WAKE) when (this) {
            Minus15m -> 10L
            Minus30m -> 20L
            else -> minutes
        } else minutes
        return delta?.let { now.minusSeconds(it * 60) } ?: custom
    }
}

data class MorningCheckIn(
    val date: LocalDate,
    val zone: ZoneId,
    val bedtimeAt: Instant,
    val observedAt: Instant,
    val status: MorningStatus = MorningStatus.PENDING,
    val actionAt: Instant? = null,
    val awaitingScreenOff: Boolean = false,
    val kind: CheckInKind = CheckInKind.NIGHT_WAKE,
    val napDeadline: Instant? = null,
) {
    val wakeTimeAt get() = actionAt.takeIf { status == MorningStatus.CONFIRMED }
    val snoozedAt get() = actionAt.takeIf { status == MorningStatus.SNOOZED }
    val skippedAt get() = actionAt.takeIf { status == MorningStatus.SKIPPED }
    val snoozeUntil: Instant?
        get() = snoozedAt?.plusSeconds(if (kind == CheckInKind.NAP_WAKE) 600 else 900)

    val deadline: Instant get() = napDeadline ?: date.atTime(12, 30).atZone(zone).toInstant()
}

object MorningWakeCheckInPolicy {
    fun inWindow(now: Instant, zone: ZoneId): Boolean {
        val time = now.atZone(zone).toLocalTime()
        return time >= LocalTime.of(4, 30) && time < LocalTime.of(12, 30)
    }

    /** Reject yesterday's queued broadcast, a clock reset, or a changed time zone. */
    fun isCurrentObservation(observed: SleepSignalTime, current: SleepSignalTime): Boolean =
        current.follows(observed) && observed.time <= current.time &&
            observed.time.atZone(observed.zone).toLocalDate() == current.time.atZone(current.zone).toLocalDate() &&
            inWindow(observed.time, observed.zone) && inWindow(current.time, current.zone)

    /** Only an observed unlock or foreground visit can supply a wake candidate. */
    fun prompt(
        history: SleepEstimateHistory,
        now: Instant,
        zone: ZoneId,
        detectorBed: Instant?,
        completedBed: Instant?,
        unlocked: Boolean,
    ): MorningCheckIn? {
        val date = now.atZone(zone).toLocalDate()
        if (!history.morningEnabled || !inWindow(now, zone) ||
            date in history.manual || date in history.dismissed
        ) return null
        val previous = history.morning?.takeIf { it.date == date }
        if (previous != null) {
            if (previous.zone != zone || previous.observedAt > now ||
                previous.status == MorningStatus.CONFIRMED || previous.status == MorningStatus.SKIPPED ||
                previous.awaitingScreenOff || previous.snoozeUntil?.let { now < it } == true
            ) return null
            if (!unlocked) return previous.takeIf { it.status == MorningStatus.PENDING }
            // The detector may have moved on or saved a backup since the first unlock.
            // Keep the validated overnight start across every subsequent screen cycle.
            return MorningCheckIn(date, zone, previous.bedtimeAt, now)
        }
        if (date in history.automatic) return null
        val bed = detectorBed?.takeIf { history.trackingEnabled } ?: completedBed ?: return null
        val local = bed.atZone(zone)
        if (Duration.between(bed, now) !in Duration.ofMinutes(150)..Duration.ofHours(16) ||
            !(local.toLocalDate() == date.minusDays(1) && local.hour >= 18 ||
                local.toLocalDate() == date && local.hour <= 6)
        ) return null
        return MorningCheckIn(date, zone, bed, now)
    }

    fun screenOff(check: MorningCheckIn?): MorningCheckIn? = when {
        check == null -> null
        // Older versions persisted a terminal skip. Re-arm it on the next screen-off.
        check.status == MorningStatus.SKIPPED -> check.copy(
            status = MorningStatus.PENDING, actionAt = null, awaitingScreenOff = false,
        )
        else -> check.copy(awaitingScreenOff = false)
    }

    fun answer(
        history: SleepEstimateHistory,
        prompt: MorningCheckIn,
        now: Instant,
        status: MorningStatus,
        wake: Instant? = null,
    ): SleepEstimateHistory? {
        if (prompt.kind == CheckInKind.NAP_WAKE) return NapWakeCheckInPolicy.answer(history, prompt, now, status, wake)
        val date = prompt.date
        if (history.morning != prompt || prompt.status != MorningStatus.PENDING ||
            prompt.awaitingScreenOff || !history.morningEnabled || date in history.manual ||
            date in history.dismissed || now < prompt.observedAt || now >= prompt.deadline
        ) return null
        val updated = when (status) {
            MorningStatus.PENDING, MorningStatus.SKIPPED -> prompt.copy(awaitingScreenOff = true)
            MorningStatus.SNOOZED -> prompt.copy(status = status, actionAt = now, awaitingScreenOff = true)
            MorningStatus.CONFIRMED -> prompt.copy(status = status, actionAt = wake)
        }
        if (status != MorningStatus.CONFIRMED) return history.copy(morning = updated)
        if (wake == null || !isValidManualSleep(date, prompt.bedtimeAt, wake, prompt.zone, now)) return null
        val day = SleepEstimateDay(date, prompt.bedtimeAt, wake, SleepEstimateSource.MANUAL, prompt.zone)
        return history.copy(morning = updated, manual = history.manual + (date to day))
    }

    /** Turning off check-in never promotes an unfinished prompt into an automatic record. */
    fun setEnabled(history: SleepEstimateHistory, enabled: Boolean): SleepEstimateHistory =
        history.copy(
            morningEnabled = enabled,
            morning = history.morning?.takeIf {
                enabled || it.status == MorningStatus.CONFIRMED || it.status == MorningStatus.SKIPPED
            },
        )

    /** Prefer the detector's sustained-use estimate. Never use the guard deadline as a wake. */
    fun settle(
        history: SleepEstimateHistory,
        now: Instant,
        allowAutomaticFallback: Boolean = true,
    ): SleepEstimateHistory {
        val check = history.morning ?: return history
        val date = check.date
        if (now < check.deadline) return history
        val cleared = history.copy(morning = null)
        if (!allowAutomaticFallback || !history.morningEnabled || !history.trackingEnabled ||
            check.status == MorningStatus.CONFIRMED ||
            date in history.manual || date in history.dismissed || date in history.automatic
        ) return cleared
        val day = SleepEstimateDay(
            date, check.bedtimeAt, check.observedAt, SleepEstimateSource.AUTOMATIC, check.zone,
        )
        return cleared.copy(automatic = history.automatic + (date to day))
    }
}
