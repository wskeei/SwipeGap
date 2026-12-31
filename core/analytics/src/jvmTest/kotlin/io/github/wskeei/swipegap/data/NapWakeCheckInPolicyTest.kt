package io.github.wskeei.swipegap.data

import org.junit.Assert.*
import org.junit.Test

class NapWakeCheckInPolicyTest {
    private val policy = NapWakeCheckInPolicy
    private val at = signalAt(820)
    private val morning = MorningCheckIn(napDate, napZone, signalAt(-60).time, signalAt(420).time)
    private val state = policy.observe(tracking.copy(morning = morning), at)
    private val check = state.napCheck!!

    @Test fun confirmsOffsetsWithoutTouchingMorning() {
        assertEquals(CheckInKind.NAP_WAKE, check.kind)
        assertEquals(signalAt(960).time, check.deadline)
        for ((offset, minutes) in WakeOffset.entries.zip(listOf(0, 10, 20, 25))) {
            val wake = offset.resolve(at.time, signalAt(795).time, check.kind)
            val saved = MorningWakeCheckInPolicy.answer(state, check, at.time, MorningStatus.CONFIRMED, wake)!!
            assertEquals(morning, saved.morning)
            assertTrue(saved.manual.isEmpty())
            val nap = saved.day(napDate, napZone).nap!!
            assertEquals(40 - minutes, nap.durationMinutes)
            assertEquals(NapSource.CONFIRMED, nap.source)
            assertEquals(nap, policy.observe(saved, signalAt(850)).naps[napDate])
            assertNull(policy.answer(saved, check, at.time, MorningStatus.SKIPPED, null))
        }
    }

    @Test fun snoozeRequiresScreenOffAndTenMinutes() {
        val snooze = policy.answer(state, check, at.time, MorningStatus.SNOOZED, null)!!
        assertEquals(signalAt(830).time, snooze.napCheck!!.snoozeUntil)
        assertEquals(snooze, policy.observe(snooze, signalAt(831)))
        val off = policy.screenOff(snooze, signalAt(821), true)
        assertEquals(off.copy(napOff = null), policy.observe(off, signalAt(829)))
        val next = policy.observe(off, signalAt(830))
        assertEquals(MorningStatus.PENDING, next.napCheck!!.status)
        assertEquals(check.bedtimeAt, next.napCheck.bedtimeAt)
        assertEquals(50, next.naps[napDate]!!.durationMinutes)
    }

    @Test fun noActionStaysPendingWhileSkipAndExpiryRevealAutomaticFallback() {
        val pending = policy.answer(state, check, at.time, MorningStatus.PENDING, null)!!
        assertTrue(pending.napCheck!!.awaitingScreenOff)
        assertNull(pending.day(napDate, napZone).nap)
        val skipped = policy.answer(state, check, at.time, MorningStatus.SKIPPED, null)!!
        val settled = policy.settle(pending, check.deadline)
        assertNull(settled.napCheck)
        assertEquals(NapSource.AUTOMATIC, settled.day(napDate, napZone).nap!!.source)
        assertEquals(settled.day(napDate, napZone), skipped.day(napDate, napZone))
        assertEquals(skipped, policy.observe(skipped, signalAt(840)))
        assertNull(policy.answer(state, check, check.deadline, MorningStatus.CONFIRMED, at.time))
        assertNull(policy.answer(state, check, at.time, MorningStatus.CONFIRMED, check.bedtimeAt))
        assertNull(policy.answer(state, check, at.time, MorningStatus.CONFIRMED, at.time.plusSeconds(1)))
    }

    @Test fun screenOffRequiresSecureLockAndDuplicateUnlockCannotChangeThePrompt() {
        val blank = tracking.copy(napOff = null)
        assertNull(policy.screenOff(blank, signalAt(780), false).napOff)
        assertNull(policy.screenOff(blank, signalAt(710), true).napOff)
        val off = policy.screenOff(blank, signalAt(780), true)
        assertEquals(off, policy.screenOff(off, signalAt(782), true))
        assertEquals(state, policy.observe(state, signalAt(821)))
    }

    @Test fun lateGuardConfirmationRespectsManualNapDurationLimits() {
        val guard = NapRecord(napDate, signalAt(720).time.toEpochMilli(), signalAt(900).time.toEpochMilli(),
            NapSource.GUARD, napZone)
        val guarded = policy.observe(tracking.copy(napSettings = NapSettings()), signalAt(900), guard)
        val prompt = guarded.napCheck!!
        val now = signalAt(960).time
        assertFalse(isValidNapCheckIn(prompt, now, now))
        assertNull(policy.answer(guarded, prompt, now, MorningStatus.CONFIRMED, now))
        assertFalse(isValidNapCheckIn(prompt, prompt.bedtimeAt.plusSeconds(59), now))
        assertNull(policy.answer(guarded, prompt, now, MorningStatus.CONFIRMED, prompt.bedtimeAt.plusSeconds(59)))
        val saved = policy.answer(guarded, prompt, now, MorningStatus.CONFIRMED, signalAt(900).time)!!
        assertEquals(180, saved.naps.getValue(napDate).durationMinutes)
        assertEquals(guarded.automatic, saved.automatic)
        assertEquals(guarded.manual, saved.manual)
    }

    @Test fun guardCanPromptWithBothTrackersOff() {
        val guard = state.naps.getValue(napDate).copy(source = NapSource.GUARD)
        val disabled = tracking.copy(napSettings = NapSettings(), morningEnabled = false)
        assertNull(policy.observe(disabled, at).napCheck)
        val guarded = policy.observe(disabled, at, guard)
        assertEquals(guard, guarded.day(napDate, napZone).nap)
        assertEquals(check.bedtimeAt, guarded.napCheck!!.bedtimeAt)
        assertEquals(at.time.plusSeconds(5400), guarded.napCheck.deadline)
        assertNull(policy.observe(disabled, signalAt(911), guard).napCheck)
        val manual = disabled.copy(naps = mapOf(napDate to guard.copy(source = NapSource.MANUAL)))
        assertNull(policy.observe(manual, at, guard).napCheck)
    }
}
