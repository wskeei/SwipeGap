package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.FocusSession
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UrlRuleGroup
import io.github.wskeei.swipegap.data.UrlTimeRule
import io.github.wskeei.swipegap.util.AppBlockerDecision
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy
import io.github.wskeei.swipegap.util.AutomatorModeOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.yield
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ScheduleTransitionTest {
    private val appId = "example.reader"
    private val monday = LocalDateTime.parse("2026-12-14T23:59:59")
    private val midnight = monday.plusSeconds(1)
    private val allow = BlockTimeRule(
        id = 1, targetType = BlockTimeRule.TARGET_TYPE_APP, targetId = appId,
        startTime = "22:00", endTime = "23:59", daysOfWeek = "1", isAllowMode = true,
    )

    @Test
    fun focusIndexChecksExactDeadlinesRollbackAndConfigIdentity() {
        val index = FocusIndex()
        val rule = FocusRule(name = "scheduled", startTime = "22:00", endTime = "23:59", daysOfWeek = "1")
        val rules = listOf(rule)
        val session = FocusSession(isActive = true, startTime = 2, endTime = 10)
        assertEquals(rule, index.resolve(session, rules, monday, 1).rule)
        assertEquals(session, index.resolve(session, rules, monday, 2).session)
        val edited = session.copy(whitelistApps = """["synthetic","synthetic"]""")
        assertEquals(setOf("synthetic"), index.resolve(edited, rules, monday, 9).whitelistSet)
        assertEquals(rule, index.resolve(edited, rules, monday, 10).rule)
        assertFalse(index.resolve(edited, emptyList(), monday, 10).active)
        assertEquals(session, index.resolve(session, rules, monday, 8).session)
        assertFalse(index.resolve(null, rules, midnight, 11).active)
        assertEquals(rule, index.resolve(null, rules, monday, 12).rule)
    }

    @Test
    fun indexedBrowserMatchesLinearOrderAcrossTypesCollisionsAndTimeChanges() {
        val long = "a".repeat(30)
        val patterns = listOf("HTTPS://WWW.Example.org", "sub.example.org/path", "example.org",
            "sub.example.org", long + "x", long + "y", "x$long", "y$long", "", "org")
        val rules = patterns.flatMapIndexed { i, pattern ->
            List(2) { type -> UrlBlockRule((2 * i + type).toLong(), pattern, type) }
        }
        val time = UrlTimeRule(targetType = UrlTimeRule.TARGET_TYPE_RULE, targetId = 0,
            startTime = "00:00", endTime = "01:00", daysOfWeek = "2")
        val schedule = UrlSchedule(emptyList(), listOf(time))
        for (offset in rules.indices) {
            val ordered = rules.drop(offset) + rules.take(offset)
            val index = BrowserRuleIndex(ordered, schedule)
            for (now in listOf(monday, midnight, monday)) {
                for (url in listOf("https://SUB.example.org/path?q", "www.example.org?q", "notexample.org",
                    "y$long", long + "y/path", "example.org:123", "x.", "", "other.invalid")) {
                    assertEquals(schedule.match(ordered, url, now), index.match(now) { url })
                }
            }
        }
    }

    @Test
    fun usageUpdatesReuseCompiledPlanAndScheduleMatchesEveryMinuteOfWeek() {
        for (inverse in listOf(false, true)) {
            val rule = allow.copy(startTime = "23:15", endTime = "01:30", daysOfWeek = "1,3,7", isAllowMode = inverse)
            val initial = AppBlockerDecisionPolicy.Snapshot(listOf(rule))
            val snapshot = initial.copy(usageByWindowKey = mapOf("synthetic" to 1L))
            assertTrue(snapshot.plan === initial.plan)
            repeat(7 * 1440) {
                val now = midnight.plusMinutes(it.toLong())
                val decision = AppBlockerDecisionPolicy.decide(appId, snapshot, now)
                assertEquals(rule.isActiveAt(now), decision is AppBlockerDecision.Block)
            }
        }
    }

    @Test
    fun sameForegroundGetsOneNewDecisionAtMidnightAndOnClockRollback() = runBlocking {
        val job = Job()
        try {
            val seen = mutableListOf<String>()
            val coordinator = SdpRuntimeFeatureCoordinator(
                foregroundApps = MutableStateFlow(appId),
                scope = CoroutineScope(job + Dispatchers.Unconfined),
                foregroundDispatcher = Dispatchers.Unconfined,
                handlers = listOf(SdpRuntimeFeatureCoordinator.Handler("app-blocker",
                    onAppChanged = { pkg, owner -> seen += "${owner.generation}:$pkg" },
                )),
            )
            val snapshot = AppBlockerDecisionPolicy.Snapshot(listOf(allow))
            val old = coordinator.attach("first", AutomatorModeOption.A11yMode)
            suspend fun tick(vararg times: LocalDateTime) {
                flowOf(*times).collectScheduleChanges { before, now ->
                    coordinator.reconcileSchedule { pkg ->
                        snapshot.blockingChanged(pkg, before, now)
                    }
                }
            }
            tick(monday.minusMinutes(30), monday, midnight, midnight, midnight.plusMinutes(1))
            assertEquals(listOf("1:$appId", "1:$appId"), seen)
            coordinator.reconcileSchedule {
                coordinator.attach("second", AutomatorModeOption.AutomationMode)
                true
            }
            val current = requireNotNull(coordinator.currentOwner())
            coordinator.detach(old)
            tick(midnight, monday)
            coordinator.invalidateCurrentApp("dismissed", appId)
            tick(monday, midnight)
            coordinator.detach(current)
            tick(midnight, monday)
            assertEquals(listOf("1:$appId", "1:$appId", "2:$appId", "2:$appId"), seen)
        } finally {
            job.cancel()
        }
    }

    @Test
    fun deadlineSurvivesRollbackAndCatchesUpAfterSleep() = runBlocking {
        val ticks = MutableStateFlow(monday)
        var now = 80_000L
        val pending = async(start = CoroutineStart.UNDISPATCHED) {
            ticks.awaitDeadline(120_000L) { now }
        }
        now = 10_000L
        ticks.value = monday.minusMinutes(1)
        yield()
        assertFalse(pending.isCompleted)
        now = 140_000L
        ticks.value = midnight
        yield()
        assertTrue(pending.isCompleted)
        pending.await()
    }

    @Test
    fun ordinaryEndMinuteTriggersWithoutWaitingForMidnight() {
        val snapshot = AppBlockerDecisionPolicy.Snapshot(listOf(allow.copy(endTime = "23:00")))
        val end = monday.withMinute(0).withSecond(0)
        assertTrue(snapshot.blockingChanged(appId, end.minusNanos(1), end))
        assertFalse(snapshot.blockingChanged(appId, end, monday))
    }

    @Test
    fun overnightGroupUsesStartDayAndOnlyAffectsMembers() {
        val rule = allow.copy(
            targetType = BlockTimeRule.TARGET_TYPE_GROUP, targetId = "2",
            endTime = "01:00", isAllowMode = false,
        )
        val group = AppGroup(id = 2, name = "reading", appIds = "[\"$appId\"]")
        val snapshot = AppBlockerDecisionPolicy.Snapshot(listOf(rule), listOf(group))
        assertFalse(snapshot.blockingChanged(appId, monday, midnight))
        assertTrue(snapshot.blockingChanged(appId, midnight, midnight.plusHours(1)))
        assertFalse(snapshot.blockingChanged("other", midnight, midnight.plusHours(1)))
    }

    @Test
    fun scheduledFocusTakesOverAtSessionExpiryAndChangesWhitelistAtBoundary() {
        val first = FocusRule(name = "first", daysOfWeek = "1", startTime = "22:00", endTime = "23:59")
        val next = first.copy(name = "next", daysOfWeek = "2", startTime = "00:00", endTime = "01:00",
            whitelistApps = "[\"$appId\"]")
        val session = FocusSession(isActive = true, startTime = 1, endTime = 10)
        val rules = listOf(first, next)
        assertEquals(session, effectiveFocus(session, rules, monday, 9).session)
        assertEquals(first, effectiveFocus(session, rules, monday, 10).rule)
        assertEquals(listOf(appId), effectiveFocus(session, rules, midnight, 11).whitelist)
        assertFalse(effectiveFocus(null, rules, midnight.plusHours(1), 12).active)
    }

    @Test
    fun inactiveUrlMatchDoesNotMaskLaterActiveGroupRule() {
        val rule = UrlBlockRule(id = 1, pattern = "example.org")
        val grouped = rule.copy(id = 2, groupId = 3)
        val time = UrlTimeRule(targetType = UrlTimeRule.TARGET_TYPE_GROUP, targetId = 3,
            startTime = "22:00", endTime = "23:59", daysOfWeek = "1", isAllowMode = true)
        val inactive = time.copy(targetType = UrlTimeRule.TARGET_TYPE_RULE, targetId = 1, endTime = "01:00")
        val group = UrlRuleGroup(id = 3, name = "example")
        val policy = UrlSchedule(listOf(group), listOf(time, inactive))
        assertFalse(policy.active(grouped, monday))
        assertTrue(policy.active(grouped, midnight))
        assertEquals(grouped, policy.match(listOf(rule, grouped), "example.org", midnight))
        assertFalse(UrlSchedule(emptyList(), listOf(time)).active(grouped, midnight))
    }

    @Test
    fun noBrowserReadOutsideWindowEvenAfterRollbackOrConfigChange() {
        val rule = UrlBlockRule(id = 1, pattern = "example.org")
        val time = UrlTimeRule(targetType = UrlTimeRule.TARGET_TYPE_RULE, targetId = 1,
            startTime = "00:00", endTime = "01:00", daysOfWeek = "2")
        val index = BrowserRuleIndex(listOf(rule), UrlSchedule(emptyList(), listOf(time)))
        var reads = 0
        fun read(): String { reads++; return "example.org" }
        assertEquals(null, index.match(monday, ::read))
        assertEquals(rule, index.match(midnight, ::read))
        assertEquals(rule, index.match(midnight.plusSeconds(4), ::read))
        assertEquals(null, index.match(monday, ::read))
        assertEquals(null, BrowserRuleIndex(emptyList(), UrlSchedule(emptyList(), emptyList())).match(midnight, ::read))
        assertEquals(2, reads)
    }
}
