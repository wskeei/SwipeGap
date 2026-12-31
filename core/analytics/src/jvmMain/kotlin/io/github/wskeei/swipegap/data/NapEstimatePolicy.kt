package io.github.wskeei.swipegap.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class NapSource { AUTOMATIC, GUARD, CONFIRMED, MANUAL }

data class NapRecord(
    val date: LocalDate,
    val startAtEpochMs: Long,
    val endAtEpochMs: Long,
    val source: NapSource,
    val zone: ZoneId,
    val isDeleted: Boolean = false,
) {
    val durationMinutes get() = ((endAtEpochMs - startAtEpochMs) / 60_000L).toInt()
    val isManual get() = source == NapSource.MANUAL || source == NapSource.CONFIRMED
    val protectedRecord get() = isManual || isDeleted

    fun valid() = if (isDeleted) startAtEpochMs == 0L && endAtEpochMs == 0L else
        endAtEpochMs > startAtEpochMs &&
            listOf(startAtEpochMs, endAtEpochMs).all { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() == date }
}

data class NapSettings(
    val napTrackingEnabled: Boolean = false,
    val napWindowStartMinute: Int = 750,
    val napWindowEndMinute: Int = 870,
    val napDefaultDurationMinutes: Int = 30,
) {
    fun valid() = napWindowStartMinute in 480..1050 && napWindowEndMinute in 495..1080 &&
        napWindowEndMinute - napWindowStartMinute in 15..360 && napDefaultDurationMinutes in 15..180

    fun deadline(date: LocalDate, zone: ZoneId): Instant =
        date.atStartOfDay().plusMinutes(napWindowEndMinute + 90L).atZone(zone).toInstant()
}

object NapEstimatePolicy {
    fun overlapsNight(history: SleepEstimateHistory, nap: NapRecord): Boolean =
        listOf(nap.date, nap.date.plusDays(1)).any { date ->
            val night = history.manual[date] ?: history.automatic[date]?.takeUnless { date in history.dismissed }
            night?.bedtime != null && night.wakeTime != null &&
                night.bedtime.toEpochMilli() < nap.endAtEpochMs && night.wakeTime.toEpochMilli() > nap.startAtEpochMs
        }

    fun estimate(history: SleepEstimateHistory, off: SleepSignalTime, unlock: SleepSignalTime): NapRecord? {
        val settings = history.napSettings
        if (!settings.napTrackingEnabled || !settings.valid() || !unlock.follows(off) ||
            unlock.elapsedMillis - off.elapsedMillis !in 900_000L..10_800_000L
        ) return null
        val date = unlock.time.atZone(unlock.zone).toLocalDate()
        val existing = history.naps[date]
        if (existing != null && (existing.protectedRecord || existing.source == NapSource.GUARD)) return null
        fun time(minutes: Int) = date.atStartOfDay().plusMinutes(minutes.toLong())
            .atZone(unlock.zone).toInstant().toEpochMilli()
        val start = time(settings.napWindowStartMinute)
        val end = time(settings.napWindowEndMinute)
        val nap = NapRecord(date, off.time.toEpochMilli(), unlock.time.toEpochMilli(), NapSource.AUTOMATIC, unlock.zone)
        if (nap.startAtEpochMs < start - 1_800_000L || nap.endAtEpochMs > end + 1_800_000L ||
            nap.endAtEpochMs - nap.startAtEpochMs !in 900_000L..10_800_000L || overlapsNight(history, nap)
        ) return null
        fun overlap(row: NapRecord) = minOf(end, row.endAtEpochMs) - maxOf(start, row.startAtEpochMs)
        return nap.takeIf { overlap(it) > 0 && (existing == null || overlap(it) > overlap(existing)) }
    }
}

/** The editor and the wake-confirmation UI use the same same-day duration limits. */
fun isValidNapCheckIn(check: MorningCheckIn, wake: Instant, now: Instant): Boolean {
    if (check.kind != CheckInKind.NAP_WAKE || wake > now) return false
    val row = NapRecord(check.date, check.bedtimeAt.toEpochMilli(), wake.toEpochMilli(),
        NapSource.CONFIRMED, check.zone)
    return row.valid() && wake.toEpochMilli() - row.startAtEpochMs in 60_000L..10_800_000L
}

object NapWakeCheckInPolicy {
    fun screenOff(history: SleepEstimateHistory, at: SleepSignalTime, secure: Boolean): SleepEstimateHistory {
        val settings = history.napSettings
        val minute = at.time.atZone(at.zone).toLocalTime().toSecondOfDay() / 60
        val eligible = settings.napTrackingEnabled && secure &&
            minute in settings.napWindowStartMinute - 30 until settings.napWindowEndMinute
        val off = if (eligible) history.napOff?.takeIf {
            at.follows(it) && at.elapsedMillis - it.elapsedMillis < 10_800_000L
        } ?: at else null
        return history.copy(napOff = off, napCheck = history.napCheck?.copy(awaitingScreenOff = false))
    }

    fun settle(history: SleepEstimateHistory, now: Instant): SleepEstimateHistory {
        val check = history.napCheck ?: return history
        return if (now >= check.deadline) history.copy(napCheck = null) else history
    }

    // Keep the best fallback in the same transaction as the prompt. Pending estimates are
    // hidden until skip or expiry. A snooze extends the original interval on the next unlock.
    fun observe(history: SleepEstimateHistory, at: SleepSignalTime, guard: NapRecord? = null): SleepEstimateHistory {
        val state = settle(history, at.time).copy(napOff = null)
        val date = guard?.date ?: at.time.atZone(at.zone).toLocalDate()
        val previous = state.napCheck?.takeIf { it.date == date }
        val existing = state.naps[date]
        if (existing?.protectedRecord == true) return state
        if (guard != null && (!guard.valid() || guard.isDeleted || guard.source != NapSource.GUARD ||
                guard.endAtEpochMs > at.time.toEpochMilli() || existing?.startAtEpochMs == guard.startAtEpochMs &&
                existing.source == NapSource.GUARD)
        ) return state
        val estimate = history.napOff?.let { NapEstimatePolicy.estimate(state, it, at) }
        val candidate = guard ?: estimate
        val next = if (candidate == null) state else state.copy(naps = state.naps + (date to candidate))
        if (previous != null && guard == null) {
            if (previous.zone != at.zone || previous.observedAt > at.time || previous.awaitingScreenOff ||
                previous.status == MorningStatus.SKIPPED || previous.status == MorningStatus.CONFIRMED ||
                previous.snoozeUntil?.let { at.time < it } == true
            ) return next
            if (previous.status == MorningStatus.PENDING && estimate == null) return next
            val extended = previous.copy(
                observedAt = at.time, status = MorningStatus.PENDING, actionAt = null,
                bedtimeAt = if (previous.status == MorningStatus.PENDING && estimate != null) {
                    Instant.ofEpochMilli(estimate.startAtEpochMs)
                } else previous.bedtimeAt,
            )
            val row = existing?.copy(endAtEpochMs = at.time.toEpochMilli())
            return if (previous.status == MorningStatus.SNOOZED && row != null &&
                row.valid() && row.endAtEpochMs - row.startAtEpochMs <= 10_800_000L && !NapEstimatePolicy.overlapsNight(next, row)
            ) next.copy(napCheck = extended, naps = next.naps + (date to row))
            else next.copy(napCheck = extended)
        }
        if (candidate == null) return state
        val deadline = if (guard != null) Instant.ofEpochMilli(guard.endAtEpochMs).plusSeconds(5400)
            else state.napSettings.deadline(date, at.zone)
        if (at.time >= deadline || date != at.time.atZone(at.zone).toLocalDate() || candidate.zone != at.zone) return next
        return next.copy(napCheck = MorningCheckIn(
            date, at.zone, Instant.ofEpochMilli(candidate.startAtEpochMs), at.time,
            kind = CheckInKind.NAP_WAKE, napDeadline = deadline,
        ))
    }

    fun answer(
        history: SleepEstimateHistory,
        check: MorningCheckIn,
        now: Instant,
        status: MorningStatus,
        wake: Instant?,
    ): SleepEstimateHistory? {
        val row = history.naps[check.date] ?: return null
        if (check.kind != CheckInKind.NAP_WAKE || history.napCheck != check || row.protectedRecord || check.status != MorningStatus.PENDING ||
            check.awaitingScreenOff || now < check.observedAt || now >= check.deadline
        ) return null
        val updated = check.copy(
            status = status,
            actionAt = when (status) {
                MorningStatus.PENDING -> null
                MorningStatus.CONFIRMED -> wake
                else -> now
            },
            awaitingScreenOff = status == MorningStatus.SNOOZED || status == MorningStatus.PENDING,
        )
        if (status != MorningStatus.CONFIRMED) return history.copy(napCheck = updated)
        if (wake == null || !isValidNapCheckIn(check, wake, now)) return null
        val confirmed = NapRecord(check.date, check.bedtimeAt.toEpochMilli(), wake.toEpochMilli(),
            NapSource.CONFIRMED, check.zone)
        return history.copy(napCheck = updated, naps = history.naps + (check.date to confirmed))
    }
}
