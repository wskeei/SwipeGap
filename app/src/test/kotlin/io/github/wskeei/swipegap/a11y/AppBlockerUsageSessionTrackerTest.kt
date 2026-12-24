package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.data.*
import io.github.wskeei.swipegap.util.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class AppBlockerUsageSessionTrackerTest {
    private val zone = ZoneOffset.UTC
    private var epoch = Instant.parse("2026-12-24T23:59:30Z").toEpochMilli()
    private var elapsed = 1_000L
    private val logs = mutableListOf<AppBlockerUsageLog>()
    private val overrides = mutableListOf<AppBlockerWindowOverride>()
    private val rule = BlockTimeRule(1, 1, "7", "22:00", "02:00", "4", isAllowMode = true, allowedDurationMinutes = 1)
    private val snapshot = AppBlockerDecisionPolicy.Snapshot(listOf(rule), listOf(AppGroup(7, "G", "[\"a\",\"b\"]")))
    private val tracker = AppBlockerUsageSessionTracker({ elapsed }, { epoch }, { zone }) { rows, early ->
        logs += rows
        overrides += early
    }.also { it.acceptRoom(snapshot) }

    private fun advance(ms: Long) {
        elapsed += ms
        epoch += ms
    }

    private fun decision(pkg: String) = AppBlockerDecisionPolicy.decide(
        pkg, tracker.liveSnapshot(), Instant.ofEpochMilli(epoch).atZone(zone).toLocalDateTime(), zoneId = zone,
    )

    @Test
    fun rapidSwitchesCarryTotalsThroughPartialAndCompleteRoomAcknowledgments() {
        val first = requireNotNull(tracker.reconcile("a", 1))
        val key = first.primary.usageKey
        assertEquals(epoch + 60_000, first.nextLimitDeadlineEpochMs)
        advance(15_000)
        assertSame(first, tracker.reconcile("a", 1))
        assertEquals(15_000L, tracker.reconcile("b", 1)?.baseUsedMs)
        advance(20_000)
        assertEquals(35_000L, tracker.reconcile("a", 1)?.baseUsedMs)
        assertEquals(listOf("a", "b", "b"), logs.map { it.packageName })
        tracker.acceptRoom(snapshot.copy(usageByWindowKey = mapOf(key to 15_000L)))
        assertEquals(35_000L, tracker.reconcile("a", 1)?.baseUsedMs)
        tracker.acceptRoom(snapshot.copy(usageByWindowKey = mapOf(key to 35_000L)))
        advance(25_000)
        assertEquals(AppBlockerBlockReason.QUOTA_EXHAUSTED, (decision("b") as AppBlockerDecision.Block).reason)
        assertNull(tracker.reconcile("a", 1))
        assertEquals(60_000L, logs.sumOf { it.durationMs })
        assertNull(tracker.activeSessionFlow.value)
    }

    @Test
    fun departingPausingAndReplacingOwnerStopsAccrual() {
        tracker.reconcile("a", 1)
        advance(200)
        assertNull(tracker.reconcile("launcher", 1))
        advance(500)
        val after = requireNotNull(tracker.reconcile("b", 1))
        assertEquals(200L, after.baseUsedMs)
        advance(100)
        val next = requireNotNull(tracker.reconcile("b", 2))
        assertNotEquals(after.sessionToken, next.sessionToken)
        assertFalse(tracker.endCurrentAllowedWindowEarly(after.sessionToken))
        advance(100)
        tracker.stop()
        tracker.stop()
        assertNull(tracker.activeSessionFlow.value)
        assertEquals(400L, logs.sumOf { it.durationMs })
    }

    @Test
    fun earlyEndIsImmediateForAllTargetsAndSurvivesDelayedEmissions() {
        val both = snapshot.copy(rules = listOf(rule, rule.copy(id = 2, targetType = 0, targetId = "a")))
        tracker.acceptRoom(both)
        val first = requireNotNull(tracker.reconcile("a", 1))
        advance(111)
        assertTrue(tracker.endCurrentAllowedWindowEarly(first.sessionToken))
        assertFalse(tracker.endCurrentAllowedWindowEarly(first.sessionToken))
        assertEquals(2, logs.size)
        assertEquals(2, overrides.size)
        assertTrue(overrides.all { it.endedAt == epoch && it.suppressedUntil == first.primary.window.windowEndEpochMs })
        tracker.acceptRoom(both)
        assertNull(tracker.reconcile("b", 1))
        assertEquals(AppBlockerBlockReason.WINDOW_ENDED_EARLY, (decision("a") as AppBlockerDecision.Block).reason)
        tracker.acceptRoom(both.copy(windowOverrides = overrides))
        advance(7 * 86_400_000L)
        assertEquals(0L, tracker.reconcile("b", 1)?.baseUsedMs)
    }

    @Test
    fun unlimitedSessionClipsDelayedWakeAtWindowEnd() {
        tracker.acceptRoom(snapshot.copy(rules = listOf(rule.copy(allowedDurationMinutes = 0))))
        val session = requireNotNull(tracker.reconcile("a", 1))
        assertNull(session.nextLimitDeadlineEpochMs)
        advance(3 * 3_600_000L)
        assertFalse(tracker.endCurrentAllowedWindowEarly(session.sessionToken))
        assertNull(tracker.reconcile("a", 1))
        assertEquals(session.deadlineEpochMs, logs.last().endedAt)
        assertEquals(AppBlockerBlockReason.SCHEDULE, (decision("a") as AppBlockerDecision.Block).reason)
    }

    @Test
    fun quotaUsesElapsedEvenWhenWallTimeRunsAhead() {
        val session = requireNotNull(tracker.reconcile("a", 1))
        advance(59_999)
        epoch += 4
        assertEquals(1L, session.remainingUntilDeadlineMs(epoch, elapsed))
        assertSame(session, tracker.reconcile("a", 1))
        advance(1)
        assertEquals(0L, session.remainingUntilDeadlineMs(epoch, elapsed))
        assertFalse(tracker.endCurrentAllowedWindowEarly(session.sessionToken))
        assertNull(tracker.reconcile("a", 1))
        assertEquals(60_000L, logs.sumOf { it.durationMs })
    }

    @Test
    fun coldStartAndConfigRefreshUsePersistedTotals() {
        val session = requireNotNull(tracker.reconcile("a", 1))
        tracker.stop()
        val restored = snapshot.copy(usageByWindowKey = mapOf(session.primary.usageKey to 50_000L))
        tracker.acceptRoom(restored)
        assertEquals(epoch + 10_000, tracker.reconcile("a", 2)?.nextLimitDeadlineEpochMs)
        advance(5_000)
        tracker.acceptRoom(restored.copy(rules = listOf(rule.copy(allowedDurationMinutes = 2))))
        assertEquals(55_000L, tracker.reconcile("a", 2)?.baseUsedMs)
        tracker.acceptRoom(restored.copy(groups = emptyList()))
        assertNull(tracker.reconcile("a", 2))
        assertEquals(5_000L, logs.single().durationMs)
    }

    @Test
    fun rollbackNeverAddsNegativeOrWallClockTime() {
        tracker.reconcile("a", 1)
        elapsed -= 500
        tracker.stop()
        assertTrue(logs.isEmpty())
        tracker.reconcile("a", 1)
        epoch -= 60_000
        elapsed += 150
        tracker.stop()
        assertEquals(150L, logs.single().durationMs)
    }
}
