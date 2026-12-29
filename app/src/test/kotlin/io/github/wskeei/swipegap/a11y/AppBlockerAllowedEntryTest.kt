package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.util.AppBlockerDecision
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class AppBlockerAllowedEntryTest {
    private val hour = 3_600_000L
    private val midnight = SelfControlAttempt.dayStart(1_800_000_000_000L)
    private var now = midnight + 8 * hour
    private val visits = AppBlockerCooldown({ now }, { now })
    private val pkg = "com.example.video"
    private val allowed = AppBlockerDecision.OutsideSchedule

    @Test
    fun allowedOpenAfterEightHoursLeavesTwoHourGapAndNoExtraBlock() = runBlocking {
        val rule = BlockTimeRule(
            targetType = BlockTimeRule.TARGET_TYPE_APP,
            targetId = pkg,
            startTime = "08:00",
            endTime = "10:00",
            daysOfWeek = "1,2,3,4,5,6,7",
            isAllowMode = true,
            createdAt = 0,
        )
        val snapshot = AppBlockerDecisionPolicy.Snapshot(listOf(rule))
        fun decision() = AppBlockerDecisionPolicy.decide(
            pkg, snapshot, LocalDateTime.of(2026, 8, 3, 0, 0).plusHours((now - midnight) / hour),
        )
        val dao = AttemptDao()
        val block = SelfControlAttemptEvent(
            eventKey = "app_blocker:$pkg",
            eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
            subjectId = pkg,
            subjectLabel = "Video",
            occurredAt = midnight,
            intervalMs = null,
        )
        dao.recordEventAndGetInsight(block)
        val visit = checkNotNull(visits.onForeground(pkg))
        val entry = checkNotNull(visits.takeAllowedEntry(visit, decision()))
        dao.recordAndGetPrevious(entry)
        dao.recordAndGetPrevious(entry.copy(lastOccurredAt = now - hour))
        assertEquals(1, dao.events.size)
        now += hour
        assertNull(visits.takeAllowedEntry(checkNotNull(visits.onForeground(pkg)), decision()))
        now += hour
        assertTrue(decision() is AppBlockerDecision.Block)
        assertNull(visits.takeAllowedEntry(visit, decision()))
        val insight = dao.recordEventAndGetInsight(block.copy(occurredAt = now), visit.openedWhileAllowed)
        assertEquals(SelfControlAttempt.DailyCounts(blocks = 2, opens = 2), insight.dailyCounts)
        assertEquals(midnight + 8 * hour, insight.previousOccurredAt)
        assertEquals(2 * hour, dao.events.last().intervalMs)
        assertEquals(2, dao.events.size)
    }

    @Test
    fun endingFocusDoesNotTurnABlockedEntryIntoAnAllowedOpen() {
        visits.onForeground(pkg, eligibleForEntry = false)
        now += hour
        val recheck = checkNotNull(visits.onForeground(pkg))
        assertNull(visits.takeAllowedEntry(recheck, allowed))
    }

    @Test
    fun onlyANewAllowedVisitAdvancesTheAnchor() {
        for (decision in listOf(
            AppBlockerDecision.NoMatchingTarget, AppBlockerDecision.NoEnabledRule,
            AppBlockerDecision.GroupDisabled, AppBlockerDecision.InvalidRule(listOf(1L)),
            AppBlockerDecision.Block(1L, "blocked"),
        )) {
            val visit = checkNotNull(visits.onForeground(pkg))
            assertNull(visits.takeAllowedEntry(visit, decision))
            assertNull(visits.takeAllowedEntry(visit, allowed))
            visits.onForeground("launcher")
        }
        val first = checkNotNull(visits.onForeground(pkg))
        assertEquals(now, visits.takeAllowedEntry(first, allowed)?.lastOccurredAt)
        visits.onForeground("launcher")
        now += hour
        val second = checkNotNull(visits.onForeground(pkg))
        assertNull(visits.takeAllowedEntry(first, allowed))
        assertEquals(now, visits.takeAllowedEntry(second, allowed)?.lastOccurredAt)
    }

    @Test
    fun dailyAttemptsIncludeAllowedReturnsAndResetAtLocalMidnight() = runBlocking {
        val dao = AttemptDao()
        val key = "app_blocker:$pkg"
        val event = SelfControlAttemptEvent(
            eventKey = key, eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
            subjectId = pkg, subjectLabel = "Video", occurredAt = now, intervalMs = null,
        )
        val first = dao.recordEventAndGetInsight(event)
        assertEquals(SelfControlAttempt.DailyCounts(1, 1), first.dailyCounts)
        assertTrue(first.samples.isEmpty())
        dao.recordAndGetPrevious(SelfControlAttempt(key, event.eventKind, now + 1))
        dao.recordAndGetPrevious(SelfControlAttempt(key, event.eventKind, now + 2))
        assertEquals(SelfControlAttempt.DailyCounts(2, 4),
            dao.recordEventAndGetInsight(event.copy(occurredAt = now + 3)).dailyCounts)
        assertNull(dao.recordEventAndGetInsight(event.copy(occurredAt = now - 1)).dailyCounts)
        assertEquals(4L, dao.getByKey(key)?.dailyOpenCount)
        val tomorrow = SelfControlAttempt.dayStart(now + 24 * hour)
        assertEquals(SelfControlAttempt.DailyCounts(1, 0),
            dao.recordEventAndGetInsight(event.copy(occurredAt = tomorrow), continuingVisit = true).dailyCounts)
        assertEquals(SelfControlAttempt.DailyCounts(2, 1),
            dao.recordEventAndGetInsight(event.copy(occurredAt = tomorrow + 1)).dailyCounts)
    }

    @Test
    fun legacyAppAnchorUsesTodaysExistingBlocksAndKeepsYesterdayOut() = runBlocking {
        val dao = AttemptDao()
        val key = "app_blocker:$pkg"
        val kind = SelfControlAttempt.KIND_APP_BLOCKER
        val event = SelfControlAttemptEvent(
            eventKey = key, eventKind = kind, subjectId = pkg, subjectLabel = "Video",
            occurredAt = midnight, intervalMs = null,
        )
        dao.insertEvent(event.copy(occurredAt = midnight - 1))
        dao.insertEvent(event)
        dao.insert(SelfControlAttempt(key, kind, midnight))
        assertEquals(SelfControlAttempt.DailyCounts(2, 2),
            dao.recordEventAndGetInsight(event.copy(occurredAt = now)).dailyCounts)
    }

    @Test
    fun blocksUseExactKeysAndIncludeNullIntervalsButExcludeCancellations() = runBlocking {
        val dao = AttemptDao()
        suspend fun record(key: String, kind: Int) = dao.recordEventAndGetInsight(
            SelfControlAttemptEvent(
                eventKey = key, eventKind = kind, subjectId = "example", subjectLabel = "Example",
                occurredAt = now, intervalMs = null,
            ),
        ).dailyCounts
        for (kind in listOf(
            SelfControlAttempt.KIND_URL_INTERCEPT,
            SelfControlAttempt.KIND_SELECTOR_INTERCEPT,
            SelfControlAttempt.KIND_FOCUS_INTERCEPT,
        )) {
            assertEquals(SelfControlAttempt.DailyCounts(1), record("$kind:a", kind))
            assertEquals(SelfControlAttempt.DailyCounts(1), record("$kind:b", kind))
            assertEquals(SelfControlAttempt.DailyCounts(2), record("$kind:a", kind))
        }
        assertNull(record("cancel", SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED))
    }

    // Exercise the real transaction bodies with in-memory rows.
    private class AttemptDao : SelfControlAttempt.SelfControlAttemptDao {
        private val anchors = mutableMapOf<String, SelfControlAttempt>()
        val events = mutableListOf<SelfControlAttemptEvent>()
        override suspend fun latestAttemptForPackages(packages: List<String>) =
            events.filter { it.subjectId in packages }.maxOfOrNull { it.occurredAt }

        override suspend fun getByKey(eventKey: String) = anchors[eventKey]
        override suspend fun insert(attempt: SelfControlAttempt) {
            anchors[attempt.eventKey] = attempt
        }
        override suspend fun insertEvent(event: SelfControlAttemptEvent): Long {
            events.add(event)
            return events.size.toLong()
        }
        override suspend fun countAttempts() = anchors.size
        override suspend fun countBlocks(key: String, start: Long, now: Long) =
            events.count { it.eventKey == key && it.occurredAt in start..now }.toLong()
        override suspend fun countEvents() = events.size
        override suspend fun deleteEventsBefore(cutoffAt: Long) = 0
        override suspend fun deleteAttemptsBefore(cutoffAt: Long) = 0
        override suspend fun deleteOldestEvents(limit: Int) = error("unexpected eviction")
        override suspend fun deleteOldestAttempts(limit: Int) = error("unexpected eviction")
        override suspend fun queryByEventKeyAndOccurredAtRange(
            eventKey: String, startAt: Long, endAt: Long,
        ) = events.filter { it.eventKey == eventKey && it.intervalMs != null }
        override suspend fun queryRecentCompletedIntervals(eventKey: String, limit: Int) = error("unused")
        override fun queryByOccurredAtRange(startAt: Long, endAt: Long) = error("unused")
        override fun filmAttempts(startAt: Long, endAt: Long) = error("unused")
        override fun eventKinds(startAt: Long, endAt: Long) = error("unused")
    }
}
