package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.ui.home.DayHourlyRhythmPolicy
import io.github.wskeei.swipegap.util.AttentionRiverPolicy
import io.github.wskeei.swipegap.util.AttentionTimelinePolicy
import java.time.ZonedDateTime
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class SleepModeNapTest {
    private val now = ZonedDateTime.parse("2026-08-02T13:00:13.165+08:00")
    private val start = now.toInstant().toEpochMilli()
    private val config = SleepModeConfig(lockEndTime = start + 86_400_000, shizukuFreezeEnabled = true,
        lastCompletedStartEpochMs = 100, lastCompletedAtEpochMs = 200, sessionCount = 8)
    private val session = SleepModePolicy.startNap(config, now, 30)
    private val end = start + 1_800_000

    @Test fun napUsesMountedSessionAuthorizationAndExactDuration() {
        assertEquals(SessionKind.NIGHT, Json.decodeFromString<SleepModeConfig>("{}").sessionKind)
        assertEquals(SessionKind.NAP, session.sessionKind)
        assertEquals(end, session.activeEndEpochMs)
        val grant = SleepNativeSessionAuthorization(start, end)
        assertFalse(grant.matches(config, start))
        assertEquals(SleepModePolicy.MountDecision.FIRST_MOUNT, SleepModePolicy.classifyMount(config, session, start))
        val mounted = SleepModePolicy.commitFirstMount(config, session)
        assertEquals(session, mounted)
        assertTrue(grant.matches(mounted, start))
        assertTrue(mounted.nativeZenEnabled && mounted.shizukuFreezeEnabled)
        assertTrue(SleepNativeZenPolicy(35, mounted.allowPhoneCalls).allowAlarms)
        assertTrue(SleepModePolicy.shouldSuspendOverlayForCall(mounted.allowPhoneCalls, "com.android.dialer"))
        assertEquals(SleepModePolicy.MountDecision.RESTORE, SleepModePolicy.classifyMount(mounted, session, start))
        assertFalse(grant.matches(mounted, end))
        assertTrue(SleepModePolicy.hasExpiredSession(mounted, end))
        assertEquals(SleepModePolicy.MountDecision.REJECT, SleepModePolicy.classifyMount(mounted, session, end))
        assertTrue(SleepRecoverySchedule.next(0, end, true) > end)
    }

    @Test fun nightLockSurvivesEarlyExitAndDoesNotTrapNap() {
        assertTrue(SleepModePolicy.canEndManually(session, start, end, start + 1))
        assertFalse(SleepModePolicy.canEndManually(session, start + 1, end, start + 1))
        assertFalse(SleepModePolicy.canEndManually(session.copy(sessionKind = SessionKind.NIGHT), start, end, start + 1))
        assertNull(SleepNativeZenPolicy.edit(session, start, calls = false))
        for (exit in listOf(start + 1, end)) {
            val cleared = SleepModePolicy.clearSession(session.copy(activeEndEpochMs = exit))
            assertEquals(NapCompletion(start, exit, now.zone.id), cleared.pendingNap)
            assertEquals(config, cleared.copy(pendingNap = null))
            assertEquals(cleared, Json.decodeFromString<SleepModeConfig>(Json.encodeToString(cleared)))
        }
        assertFalse(SleepModePolicy.canModifySchedule(config, start))
        assertTrue(runCatching { SleepModePolicy.startNap(config, now, 14) }.isFailure)
        assertTrue(runCatching { SleepModePolicy.startNap(config, now, 181) }.isFailure)
    }

    @Test fun unresolvedNapCompletionCannotBeOverwrittenByAnotherNap() {
        val cleared = SleepModePolicy.clearSession(session)
        val nextStart = now.plusMinutes(45)
        val pending = Json.decodeFromString<SleepModeConfig>(Json.encodeToString(cleared))
        assertEquals(NapCompletion(start, end, now.zone.id), pending.pendingNap)
        assertTrue(runCatching { SleepModePolicy.startNap(pending, nextStart, 30) }.isFailure)

        // A night session does not consume the pending nap and remains usable.
        val night = SleepModePolicy.startSession(pending, nextStart)
        assertEquals(pending.pendingNap, SleepModePolicy.clearSession(night).pendingNap)
        val acknowledged = pending.copy(pendingNap = null)
        assertEquals(SessionKind.NAP, SleepModePolicy.startNap(acknowledged, nextStart, 30).sessionKind)
        assertTrue(SleepModePolicy.isLockedAt(acknowledged, nextStart.toInstant().toEpochMilli()))
    }

    @Test fun napOnlyTimelineAndFilmHaveIdenticalSpanAndNoNightMetrics() {
        val date = now.toLocalDate()
        val nap = NapRecord(date, start, end, NapSource.GUARD, now.zone)
        val day = SleepEstimateDay(date, null, null, SleepEstimateSource.MISSING, now.zone, nap = nap)
        val timeline = AttentionTimelinePolicy.buildDailyTimeline(date, now.zone, end,
            emptyList(), emptyList(), emptyList(), sleepDay = day)
        val entry = timeline.entries.single()
        val film = entry.toFilmRecord()
        assertEquals(AttentionTimelinePolicy.TimelineKind.NAP, entry.kind)
        assertEquals(FilmRecord.NAP, film.kind)
        assertEquals(start, film.atMillis)
        assertEquals(end - start, film.durationMs)
        assertNull(timeline.sleepDurationMs)
        val river = AttentionRiverPolicy.buildDayRiver(date, now.zone, emptyList())
        val model = DayHourlyRhythmPolicy.build(river, day)
        assertTrue(model.hasAnyData)
        assertEquals(0L, model.totalSleepMs)
        assertNull(model.wakeClockLabel)
        assertEquals(film.durationMs, model.napSpan!!.durationMs)
        assertEquals(film.durationMs, model.hours[13].sleepMs)
    }
}
