package io.github.wskeei.swipegap.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class SleepModePolicyTest {
    @Test
    fun sleepRewardOnlyBelongsToFirstMount() {
        val idle = SleepModeConfig()
        val session = idle.copy(activeStartEpochMs = 100L, activeEndEpochMs = 900L)
        val other = session.copy(activeStartEpochMs = 200L)
        val first = SleepModePolicy.MountDecision.FIRST_MOUNT
        val restore = SleepModePolicy.MountDecision.RESTORE
        val reject = SleepModePolicy.MountDecision.REJECT
        assertEquals(first, SleepModePolicy.classifyMount(idle, session, 300L))
        assertEquals(restore, SleepModePolicy.classifyMount(session, session, 400L))
        assertEquals(reject, SleepModePolicy.classifyMount(other, session, 400L))
        assertEquals(reject, SleepModePolicy.classifyMount(idle, session, 900L))
    }


    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    @Test
    fun computeAutoExitEpochMs_eveningResolvesToNextMorning() {
        val now = ZonedDateTime.of(2026, 4, 15, 22, 45, 0, 0, zone)
        val exitMs = SleepModePolicy.computeAutoExitEpochMs(now, autoExitMinuteOfDay = 5 * 60)
        val expected = ZonedDateTime.of(2026, 4, 16, 5, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expected, exitMs)
    }

    @Test
    fun computeAutoExitEpochMs_afterMidnightResolvesToSameMorning() {
        val now = ZonedDateTime.of(2026, 4, 16, 1, 20, 0, 0, zone)
        val exitMs = SleepModePolicy.computeAutoExitEpochMs(now, autoExitMinuteOfDay = 5 * 60)
        val expected = ZonedDateTime.of(2026, 4, 16, 5, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expected, exitMs)
    }

    @Test
    fun computeAutoExitEpochMs_exactMatchAdvancesToNextDay() {
        val now = ZonedDateTime.of(2026, 4, 16, 5, 0, 0, 0, zone)
        val exitMs = SleepModePolicy.computeAutoExitEpochMs(now, autoExitMinuteOfDay = 5 * 60)
        val expected = ZonedDateTime.of(2026, 4, 17, 5, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expected, exitMs)
    }

    @Test
    fun computeLockEndTime_startsFreshAndExtendsMonotonically() {
        val now = 1_000_000L
        val eightHours = 8L * 60L * 60L * 1_000L
        val firstEnd = SleepModePolicy.computeLockEndTime(
            currentLockEndTime = 0L,
            addDurationMillis = eightHours,
            nowEpochMs = now,
        )
        assertEquals(now + eightHours, firstEnd)

        val extendedEnd = SleepModePolicy.computeLockEndTime(
            currentLockEndTime = firstEnd,
            addDurationMillis = eightHours,
            nowEpochMs = now + 60_000L,
        )
        assertEquals(firstEnd + eightHours, extendedEnd)
    }

    @Test
    fun canModifySchedule_blockedWhileLockedAndAllowedAfterExpiry() {
        val locked = SleepModeConfig(lockEndTime = 10_000L)
        assertTrue(SleepModePolicy.isLockedAt(locked, 9_999L))
        assertFalse(SleepModePolicy.canModifySchedule(locked, 9_999L))
        assertFalse(SleepModePolicy.isLockedAt(locked, 10_000L))
        assertTrue(SleepModePolicy.canModifySchedule(locked, 10_000L))
    }

    @Test
    fun shouldTriggerReminder_honorsWindowDedupAndActiveSession() {
        val base = SleepModeConfig(
            reminderEnabled = true,
            reminderMinuteOfDay = 22 * 60 + 30,
        )
        val before = LocalDateTime.of(2026, 4, 15, 22, 29)
        assertFalse(SleepModePolicy.shouldTriggerReminder(base, before, before.atZone(zone).toInstant().toEpochMilli()))

        val exact = LocalDateTime.of(2026, 4, 15, 22, 30)
        assertTrue(SleepModePolicy.shouldTriggerReminder(base, exact, exact.atZone(zone).toInstant().toEpochMilli()))

        val insideWindow = LocalDateTime.of(2026, 4, 15, 22, 55)
        assertTrue(SleepModePolicy.shouldTriggerReminder(base, insideWindow, insideWindow.atZone(zone).toInstant().toEpochMilli()))

        val pastWindow = LocalDateTime.of(2026, 4, 15, 23, 5)
        assertFalse(SleepModePolicy.shouldTriggerReminder(base, pastWindow, pastWindow.atZone(zone).toInstant().toEpochMilli()))

        val alreadySent = SleepModePolicy.markReminderSent(base, LocalDate.of(2026, 4, 15))
        assertFalse(SleepModePolicy.shouldTriggerReminder(alreadySent, insideWindow, insideWindow.atZone(zone).toInstant().toEpochMilli()))

        val nextDay = LocalDateTime.of(2026, 4, 16, 22, 30)
        assertTrue(SleepModePolicy.shouldTriggerReminder(alreadySent, nextDay, nextDay.atZone(zone).toInstant().toEpochMilli()))

        val activeSession = SleepModePolicy.startSession(base, exact.atZone(zone))
        assertFalse(SleepModePolicy.shouldTriggerReminder(activeSession, insideWindow, insideWindow.atZone(zone).toInstant().toEpochMilli()))

        val disabled = base.copy(reminderEnabled = false)
        assertFalse(SleepModePolicy.shouldTriggerReminder(disabled, exact, exact.atZone(zone).toInstant().toEpochMilli()))
    }

    @Test
    fun shouldSuspendOverlayForCall_respectsToggleDialerAndAudioMode() {
        assertTrue(
            SleepModePolicy.shouldSuspendOverlayForCall(
                allowPhoneCalls = true,
                foregroundPackage = "com.google.android.dialer",
            ),
        )
        assertTrue(
            SleepModePolicy.shouldSuspendOverlayForCall(
                allowPhoneCalls = true,
                foregroundPackage = "com.custom.oem.phone",
                defaultDialerPackage = "com.custom.oem.phone",
            ),
        )
        assertTrue(
            SleepModePolicy.shouldSuspendOverlayForCall(
                allowPhoneCalls = true,
                foregroundPackage = "com.example.random",
                isInCallAudioMode = true,
            ),
        )
        assertFalse(
            SleepModePolicy.shouldSuspendOverlayForCall(
                allowPhoneCalls = true,
                foregroundPackage = "com.example.social",
                defaultDialerPackage = "com.google.android.dialer",
                isInCallAudioMode = false,
            ),
        )
        assertFalse(
            SleepModePolicy.shouldSuspendOverlayForCall(
                allowPhoneCalls = false,
                foregroundPackage = "com.google.android.dialer",
                defaultDialerPackage = "com.google.android.dialer",
                isInCallAudioMode = true,
            ),
        )
    }

    @Test
    fun buildCompletedSleepRecord_buildsValidRecordAndRejectsInvalidDurations() {
        val start = ZonedDateTime.of(2026, 4, 15, 22, 30, 0, 0, zone).toInstant().toEpochMilli()
        val end = ZonedDateTime.of(2026, 4, 16, 5, 0, 0, 0, zone).toInstant().toEpochMilli()
        val record = SleepModePolicy.buildCompletedSleepRecord(start, end, zone)
        assertNotNull(record)
        assertEquals(LocalDate.of(2026, 4, 16), record!!.wakeDate)
        assertEquals(Instant.ofEpochMilli(start), record.bedtime)
        assertEquals(Instant.ofEpochMilli(end), record.wakeTime)
        assertEquals(SleepEstimateSource.AUTOMATIC, record.source)

        // Too short (< 15 minutes)
        val shortEnd = start + 10L * 60_000L
        assertNull(SleepModePolicy.buildCompletedSleepRecord(start, shortEnd, zone))

        // Too long (>= 24 hours)
        val tooLongEnd = start + 24L * 60L * 60_000L
        assertNull(SleepModePolicy.buildCompletedSleepRecord(start, tooLongEnd, zone))
    }

    @Test
    fun sessionLifecycle_transitionsActiveToExpiredToCleared() {
        val startTime = ZonedDateTime.of(2026, 4, 15, 23, 0, 0, 0, zone)
        val started = SleepModePolicy.startSession(SleepModeConfig(autoExitMinuteOfDay = 5 * 60), startTime)
        val duringMs = startTime.plusHours(2).toInstant().toEpochMilli()
        assertTrue(SleepModePolicy.isSessionActiveAt(started, duringMs))
        assertFalse(SleepModePolicy.hasExpiredSession(started, duringMs))

        val afterMs = started.activeEndEpochMs + 1_000L
        assertFalse(SleepModePolicy.isSessionActiveAt(started, afterMs))
        assertTrue(SleepModePolicy.hasExpiredSession(started, afterMs))

        val cleared = SleepModePolicy.clearSession(started)
        assertFalse(SleepModePolicy.isSessionActiveAt(cleared, duringMs))
        assertFalse(SleepModePolicy.hasExpiredSession(cleared, afterMs))
    }

    @Test
    fun callExceptionDoesNotUnlockOtherForegroundAppsDuringAnOngoingCall() {
        val other = "com.example.other"
        assertFalse(SleepModePolicy.shouldSuspendOverlayForCall(
            true, other, isInCallAudioMode = true, hasForegroundOwner = true,
        ))
        assertTrue(SleepModePolicy.shouldSuspendOverlayForCall(
            true, other, ringing = true, hasForegroundOwner = true,
        ))
        assertFalse(SleepModePolicy.shouldSuspendOverlayForCall(false, other, ringing = true))
    }

    @Test
    fun reminderWindowAfterMidnightUsesScheduledDate() {
        val config = SleepModeConfig(reminderEnabled = true, reminderMinuteOfDay = 23 * 60 + 50)
        val late = LocalDateTime.of(2026, 4, 16, 0, 20)
        val date = SleepModePolicy.reminderDate(config, late)
        assertEquals(LocalDate.of(2026, 4, 15), date)
        assertTrue(SleepModePolicy.shouldTriggerReminder(config, late, 0))
        assertFalse(SleepModePolicy.shouldTriggerReminder(config, late.plusMinutes(1), 0))
        val sent = SleepModePolicy.markReminderSent(config, date)
        assertFalse(SleepModePolicy.shouldTriggerReminder(sent, late, 0))
        assertTrue(SleepModePolicy.shouldTriggerReminder(sent, late.withHour(23).withMinute(50), 0))
    }

    @Test
    fun repeatedHourUsesNextOccurrenceAndLockCannotOverflow() {
        val first = ZonedDateTime.parse("2026-11-01T01:45-04:00[America/New_York]")
        val next = first.withMinute(30).withLaterOffsetAtOverlap()
        assertEquals(next.toInstant().toEpochMilli(), SleepModePolicy.computeAutoExitEpochMs(first, 90))
        assertEquals(Long.MAX_VALUE, SleepModePolicy.computeLockEndTime(Long.MAX_VALUE - 2, 3, 1))
    }

    @Test
    fun launchRequiresMatchingActiveSessionAndFreezesSettings() {
        val config = SleepModeConfig(activeStartEpochMs = 10, activeEndEpochMs = 50)
        assertTrue(SleepModePolicy.matchesLaunch(config, 10, 50, 11))
        assertFalse(SleepModePolicy.matchesLaunch(config, 9, 50, 11))
        assertFalse(SleepModePolicy.matchesLaunch(config, 10, 51, 11))
        assertFalse(SleepModePolicy.matchesLaunch(config, 10, 50, 50))
        assertFalse(SleepModePolicy.matchesLaunch(SleepModePolicy.clearSession(config), 10, 50, 11))
        assertFalse(SleepModePolicy.canModifySchedule(config, 11))
        assertTrue(SleepModePolicy.canModifySchedule(config, 50))
    }

    @Test
    fun completedSessionOnlyFillsAnEmptyUndismissedDay() {
        val record = requireNotNull(SleepModePolicy.buildCompletedSleepRecord(1, 900_001, zone))
        val date = record.wakeDate
        val empty = SleepEstimateHistory(false, emptyMap(), emptyMap())
        val saved = empty.withSleepModeRecord(record)
        assertEquals(record, saved.day(date, zone))
        val later = record.copy(wakeTime = Instant.ofEpochMilli(1_800_001))
        assertEquals(saved, saved.withSleepModeRecord(later))
        val dismissed = saved.deleteRecord(date)
        assertEquals(dismissed, dismissed.withSleepModeRecord(later))
        val manual = empty.copy(manual = mapOf(date to record.copy(source = SleepEstimateSource.MANUAL)))
        assertEquals(manual, manual.withSleepModeRecord(later))
    }
}
