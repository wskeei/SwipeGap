package io.github.wskeei.swipegap.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class MorningWakeCheckInPolicyTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val date = LocalDate.of(2026, 12, 30)
    private val now = date.atTime(7, 30).atZone(zone).toInstant()
    private val bed = now.minusSeconds(8 * 3600)
    private val history = SleepEstimateHistory(true, emptyMap(), emptyMap())
    private val policy = MorningWakeCheckInPolicy
    private val check = MorningCheckIn(date, zone, bed, now)
    private val pending = history.copy(morning = check)

    private fun prompt(
        state: SleepEstimateHistory = history,
        at: Instant = now,
        off: Instant? = bed,
        completed: Instant? = null,
        unlock: Boolean = true,
    ) = policy.prompt(state, at, zone, off, completed, unlock)

    @Test
    fun oldHistoryDefaultsOnAndMalformedStateCannotCreateEvidence() {
        val old = decodeSleepHistory(listOf("enabled\t1", "check\tbad"))
        assertEquals(history, old)
        val disabled = pending.copy(morningEnabled = false)
        assertEquals(disabled, decodeSleepHistory(encodeSleepHistory(disabled).lines()))
        assertNull(prompt(disabled))
    }

    @Test
    fun disablingDiscardsUnfinishedCheckInAndPreventsFallbackEvenAfterRestart() {
        val disabled = policy.setEnabled(pending, false)
        assertNull(disabled.morning)
        assertNull(policy.settle(disabled, check.deadline).automatic[date])
        val restored = decodeSleepHistory(encodeSleepHistory(pending.copy(morningEnabled = false)).lines())
        assertNull(policy.settle(restored, check.deadline).automatic[date])
        val confirmed = requireNotNull(policy.answer(pending, check, now, MorningStatus.CONFIRMED, now))
        val disabledConfirmed = policy.setEnabled(confirmed, false)
        assertEquals(confirmed.manual, disabledConfirmed.manual)
        assertEquals(MorningStatus.CONFIRMED, disabledConfirmed.morning?.status)
        assertNull(prompt(policy.setEnabled(disabledConfirmed, true)))
    }

    @Test
    fun notificationCanConfirmAfterAnEstimateButManualEditsAlwaysWin() {
        val automatic = SleepEstimateDay(date, bed, now, SleepEstimateSource.AUTOMATIC, zone)
        val estimated = pending.copy(automatic = mapOf(date to automatic))
        assertEquals(check, prompt(estimated, off = null))
        assertNull(prompt(estimated.copy(morning = null)))
        assertEquals(check, prompt(estimated, unlock = false))
        val corrected = estimated.copy(manual = mapOf(date to automatic.copy(source = SleepEstimateSource.MANUAL)))
        assertNull(prompt(corrected, unlock = false))
        assertEquals(corrected.manual, policy.settle(corrected, check.deadline).manual)
    }

    @Test
    fun coldStartNoOvernightEvidenceOrDisabledNeverPrompts() {
        assertNull(prompt(off = null))
        assertNull(prompt(off = now.minusSeconds(149 * 60)))
        assertNull(prompt(off = now.minusSeconds(17 * 3600)))
        assertNull(prompt(history.copy(morningEnabled = false)))
        val guardOnly = history.copy(trackingEnabled = false)
        assertNull(prompt(guardOnly))
        assertEquals(check, prompt(guardOnly, completed = bed))
        assertNull(policy.settle(guardOnly.copy(morning = check), check.deadline).automatic[date])
    }

    @Test
    fun usesLocalHalfOpenWindowAndRejectsRollback() {
        val start = date.atTime(4, 30).atZone(zone).toInstant()
        assertNull(prompt(at = start.minusMillis(1)))
        assertEquals(start, prompt(at = start)?.observedAt)
        assertTrue(prompt(at = check.deadline.minusMillis(1)) != null)
        assertNull(prompt(at = check.deadline))
        assertNull(prompt(pending, now.minusSeconds(1)))
        assertNull(policy.prompt(pending, now, ZoneId.of("Asia/Tokyo"), bed, null, true))
    }

    @Test
    fun confirmsPresetsAndCustomAsManualWhilePreservingAutomaticBackup() {
        for ((offset, minutes) in WakeOffset.entries.zip(listOf(0L, 15L, 30L, 51L))) {
            val wake = offset.resolve(now, now.minusSeconds(51 * 60))
            assertEquals(now.minusSeconds(minutes * 60), wake)
            val result = requireNotNull(policy.answer(pending, check, now, MorningStatus.CONFIRMED, wake))
            assertEquals(MorningStatus.CONFIRMED, result.morning?.status)
            val auto = SleepEstimateDay(date, bed, now, SleepEstimateSource.AUTOMATIC, zone)
            val later = result.copy(automatic = mapOf(date to auto))
            assertEquals(wake, later.day(date, zone).wakeTime)
            assertEquals(bed, later.day(date, zone).bedtime)
            assertTrue(later.day(date, zone).hasAutomaticBackup)
            assertNull(prompt(result))
            assertNull(prompt(result.clearCorrection(date)))
            assertNull(policy.answer(result, check, now, MorningStatus.SKIPPED))
            assertEquals(result, decodeSleepHistory(encodeSleepHistory(result).lines()))
        }
    }

    @Test
    fun rejectsInvalidTimesStaleActionsAndUserEdits() {
        for (wake in listOf(bed, bed.minusSeconds(1), now.plusSeconds(1), bed.plusSeconds(1))) {
            assertNull(policy.answer(pending, check, now, MorningStatus.CONFIRMED, wake))
        }
        val manual = SleepEstimateDay(date, bed, now, SleepEstimateSource.MANUAL, zone)
        for (state in listOf(pending.copy(manual = mapOf(date to manual)),
            pending.copy(dismissed = setOf(date)), pending.copy(morningEnabled = false))) {
            assertNull(prompt(state))
            assertNull(policy.answer(state, check, now, MorningStatus.CONFIRMED, now))
        }
        assertNull(policy.answer(pending, check, check.deadline, MorningStatus.CONFIRMED, now))
    }

    @Test
    fun snoozeRequiresAnotherScreenCycleAndFullCooldown() {
        val result = requireNotNull(policy.answer(pending, check, now, MorningStatus.SNOOZED))
        val snoozed = requireNotNull(result.morning)
        val next = now.plusSeconds(900)
        assertEquals(next, snoozed.snoozeUntil)
        assertNull(policy.settle(result, next).automatic[date])
        assertEquals(now, policy.settle(result, check.deadline).automatic[date]?.wakeTime)
        assertNull(prompt(result, next))
        val rearmed = result.copy(morning = policy.screenOff(snoozed))
        assertNull(prompt(rearmed, next.minusMillis(1)))
        assertNull(prompt(rearmed, next, unlock = false))
        val resumed = requireNotNull(prompt(rearmed, next))
        val saved = policy.answer(rearmed.copy(morning = resumed), resumed, next, MorningStatus.CONFIRMED, next)
        assertEquals(495L, saved?.day(date, zone)?.durationMinutes)
        assertEquals(result, decodeSleepHistory(encodeSleepHistory(result).lines()))
    }

    @Test
    fun dismissAndSkipWaitForScreenOffAcrossRestart() {
        for (status in listOf(MorningStatus.PENDING, MorningStatus.SKIPPED)) {
            val result = requireNotNull(policy.answer(pending, check, now, status))
            assertEquals(check.copy(awaitingScreenOff = true), result.morning)
            assertNull(prompt(result))
            assertEquals(SleepEstimateSource.MISSING, result.day(date, zone).source)
            val restored = decodeSleepHistory(encodeSleepHistory(result).lines())
            val rearmed = restored.copy(morning = policy.screenOff(restored.morning))
            assertEquals(check, prompt(rearmed, off = null))
            assertEquals(result, policy.settle(result, check.deadline.minusMillis(1)))
            val settled = policy.settle(restored, check.deadline)
            assertEquals(SleepEstimateSource.AUTOMATIC, settled.day(date, zone).source)
            assertEquals(now, settled.day(date, zone).wakeTime)
            assertEquals(settled, policy.settle(settled, check.deadline))
        }
    }

    private fun time(hour: Int, minute: Int) = date.atTime(hour, minute).atZone(zone).toInstant()

    @Test
    fun skipDismissTimeoutAndDirectScreenOffRefreshAllPresetsWithoutDetectorEvidence() {
        val first = check.copy(observedAt = time(6, 0))
        val initial = history.copy(morning = first)
        for (status in listOf(MorningStatus.SKIPPED, MorningStatus.PENDING, null)) {
            val closed = if (status == null) initial else {
                requireNotNull(policy.answer(initial, first, time(6, 1), status)).also {
                    assertNull(prompt(it, time(6, 2)))
                    assertNull(prompt(it, time(6, 2), unlock = false))
                }
            }
            val ready = closed.copy(morning = policy.screenOff(closed.morning))
            val next = requireNotNull(prompt(ready, time(7, 45), off = null))
            assertEquals(bed, next.bedtimeAt)
            assertEquals(time(7, 45), WakeOffset.JustNow.resolve(next.observedAt))
            assertEquals(time(7, 30), WakeOffset.Minus15m.resolve(next.observedAt))
            assertEquals(time(7, 15), WakeOffset.Minus30m.resolve(next.observedAt))
            assertNull(policy.answer(ready.copy(morning = next), first, next.observedAt, MorningStatus.PENDING))
        }
    }

    @Test
    fun repeatedUnlocksKeepOriginalBedAndConfirmOnlyLastObservation() {
        var state = history
        for ((index, at) in listOf(time(6, 0), time(6, 40), time(7, 15), time(8, 0)).withIndex()) {
            val current = requireNotNull(prompt(state, at, off = if (index == 0) bed else time(6, 1)))
            assertEquals(at, current.observedAt)
            assertEquals(bed, current.bedtimeAt)
            val status = when (index) {
                0 -> MorningStatus.SKIPPED
                3 -> MorningStatus.CONFIRMED
                else -> MorningStatus.PENDING
            }
            val saved = requireNotNull(policy.answer(state.copy(morning = current), current, at, status, at))
            assertNull(prompt(saved, at))
            state = saved.copy(morning = policy.screenOff(saved.morning))
        }
        assertEquals(MorningStatus.CONFIRMED, state.morning?.status)
        assertEquals(time(8, 0), state.manual[date]?.wakeTime)
        assertEquals(510L, state.day(date, zone).durationMinutes)
        assertNull(prompt(state, time(9, 0)))
    }

    @Test
    fun queuedObservationMustStillBelongToThisMorningAndClock() {
        fun stamp(at: Instant, elapsed: Long, tz: ZoneId = zone) = SleepSignalTime(at, elapsed, tz)
        val observed = stamp(now, 5_000)
        assertTrue(policy.isCurrentObservation(observed, stamp(now.plusSeconds(2), 7_000)))
        assertFalse(policy.isCurrentObservation(observed, stamp(now.plusSeconds(86400), 86_405_000)))
        assertFalse(policy.isCurrentObservation(observed, stamp(now.plusSeconds(2), 1_000)))
        assertFalse(policy.isCurrentObservation(observed, stamp(now.plusSeconds(2), 7_000, ZoneId.of("UTC"))))
        assertFalse(policy.isCurrentObservation(observed, stamp(time(12, 30), 18_005_000)))
    }

    @Test
    fun removingDeviceLockCannotTurnAnUnansweredScreenWakeIntoAnAutomaticRecord() {
        val expired = policy.settle(pending, check.deadline, allowAutomaticFallback = false)
        assertNull(expired.morning)
        assertNull(expired.automatic[date])
        val confirmed = requireNotNull(policy.answer(pending, check, now, MorningStatus.CONFIRMED, now))
        assertEquals(now, policy.settle(confirmed, check.deadline, false).manual[date]?.wakeTime)
        assertEquals(now, policy.settle(pending, check.deadline, true).automatic[date]?.wakeTime)
    }

    @Test
    fun earlyPeekSurvivesThreeHoursAndExpiresAtLocalCutoffWithOptionalFallback() {
        val early = check.copy(observedAt = time(5, 30))
        val legacy = early.copy(status = MorningStatus.SKIPPED, actionAt = early.observedAt)
        for (enabled in listOf(true, false)) {
            val state = history.copy(trackingEnabled = enabled, morning = policy.screenOff(legacy))
            val later = requireNotNull(prompt(state, time(8, 30), off = null))
            assertEquals(time(8, 30), later.observedAt)
            assertEquals(time(12, 30), later.deadline)
            val observed = state.copy(morning = later)
            assertNull(prompt(observed, later.deadline))
            val expired = policy.settle(observed, later.deadline)
            assertNull(expired.morning)
            assertEquals(if (enabled) later.observedAt else null, expired.automatic[date]?.wakeTime)
            assertTrue(expired.manual.isEmpty())
        }
    }

    @Test
    fun detectorRetainsBedtimeThroughSnoozeAndSustainedUseWinsOverFallback() {
        fun stamp(time: Instant) = SleepSignalTime(time, time.toEpochMilli(), zone)
        val detector = SleepEstimateDetector()
        detector.reset(enabledFromUi = true)
        detector.observe(SleepScreenSignal.SCREEN_OFF, stamp(bed))
        detector.observe(SleepScreenSignal.USER_PRESENT, stamp(now))
        assertEquals(bed, detector.morningBedtime(stamp(now)))
        detector.snoozeMorning()
        assertNull(detector.evaluateActive(stamp(now.plusSeconds(300))))
        val next = now.plusSeconds(1200)
        detector.observe(SleepScreenSignal.USER_PRESENT, stamp(next))
        val auto = requireNotNull(detector.evaluateActive(stamp(next.plusSeconds(240))))
        assertEquals(next, auto.wakeTime)
        assertEquals(bed, auto.bedtime)
        val settled = policy.settle(pending.copy(automatic = mapOf(date to auto)), check.deadline)
        assertEquals(auto, settled.day(date, zone))
        assertFalse(settled.manual.containsKey(date))
    }
}
