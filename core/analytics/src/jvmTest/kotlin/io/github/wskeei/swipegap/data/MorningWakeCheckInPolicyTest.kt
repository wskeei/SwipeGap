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
        assertNull(prompt(estimated))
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
        val rearmed = result.copy(morning = snoozed.copy(awaitingScreenOff = false))
        assertNull(prompt(rearmed, next.minusMillis(1)))
        assertNull(prompt(rearmed, next, unlock = false))
        val resumed = requireNotNull(prompt(rearmed, next))
        val saved = policy.answer(rearmed.copy(morning = resumed), resumed, next, MorningStatus.CONFIRMED, next)
        assertEquals(495L, saved?.day(date, zone)?.durationMinutes)
        assertEquals(result, decodeSleepHistory(encodeSleepHistory(result).lines()))
    }

    @Test
    fun noActionStaysPendingAndSkipSuppressesOnlyPrompt() {
        for (status in listOf(MorningStatus.PENDING, MorningStatus.SKIPPED)) {
            val result = requireNotNull(policy.answer(pending, check, now, status))
            assertEquals(status, result.morning?.status)
            assertNull(prompt(result))
            assertEquals(SleepEstimateSource.MISSING, result.day(date, zone).source)
            val restored = decodeSleepHistory(encodeSleepHistory(result).lines())
            val rearmed = restored.copy(morning = restored.morning?.copy(awaitingScreenOff = false))
            assertEquals(status == MorningStatus.PENDING, prompt(rearmed) != null)
            assertEquals(result, policy.settle(result, check.deadline.minusMillis(1)))
            val settled = policy.settle(restored, check.deadline)
            assertEquals(SleepEstimateSource.AUTOMATIC, settled.day(date, zone).source)
            assertEquals(now, settled.day(date, zone).wakeTime)
            assertEquals(settled, policy.settle(settled, check.deadline))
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
