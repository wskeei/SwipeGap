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
}
