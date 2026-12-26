package io.github.wskeei.swipegap.widget

import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.FocusSession
import io.github.wskeei.swipegap.store.PauseAnchorTarget
import io.github.wskeei.swipegap.util.PauseAnchorPolicy
import io.github.wskeei.swipegap.util.SleepGuardWidgetPolicy
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy
import io.github.wskeei.swipegap.util.WidgetRhythmPolicy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class WidgetActionAndPrivacyContractTest {
    private val preset = FocusRule(id = 5, name = "Read", ruleType = FocusRule.RULE_TYPE_QUICK_START)
    private val session = FocusSession(isManual = true, isActive = true, startTime = 1, endTime = 100)
    private val scheduled = FocusRule(name = "Schedule", daysOfWeek = "1,2,3,4,5,6,7")

    @Test
    fun tilePrefersRecentValidPresetAndFallsBackInStableOrder() {
        val rules = listOf(
            scheduled, preset.copy(id = 3, enabled = false), preset.copy(id = 2, durationMinutes = 4),
            preset, preset.copy(id = 4, durationMinutes = 5), preset.copy(id = 9, orderIndex = -1),
        )
        assertEquals(listOf(9L, 4L, 5L), quickPresets(rules).map { it.id })
        assertEquals(5L, tilePreset(rules, 5)?.id)
        assertEquals(9L, tilePreset(rules, 3)?.id)
        assertNull(tilePreset(rules.take(3), null))
    }

    @Test
    fun bothActionsRespectManualAndOverlappingScheduledLocks() {
        val locked = session.copy(isLocked = true, lockEndTime = 50)
        val schedules = listOf(scheduled, scheduled.copy(id = 2, isLocked = true, lockEndTime = 60))
        for (stop in listOf(false, true)) {
            for (access in listOf(
                focusAccess(locked, emptyList(), 49, ZoneOffset.UTC),
                focusAccess(session, schedules, 50, ZoneOffset.UTC),
                focusAccess(null, schedules, 50, ZoneOffset.UTC),
                focusAccess(locked, emptyList(), 0, ZoneOffset.UTC),
            )) assertEquals(FocusActionResult.BlockedByLock, access.rejection(stop))
            assertEquals(if (stop) null else FocusActionResult.AlreadyActive, focusAccess(locked, schedules, 60, ZoneOffset.UTC).rejection(stop))
        }
    }

    @Test
    fun stopRequiresAnActiveManualSession() {
        val schedule = focusAccess(null, listOf(scheduled), 10, ZoneOffset.UTC)
        assertEquals(FocusActionResult.ScheduledRuleCannotStop, schedule.rejection(true))
        assertEquals(FocusActionResult.AlreadyActive, schedule.rejection(false))
        val expired = focusAccess(session, emptyList(), 100, ZoneOffset.UTC)
        assertEquals(FocusActionResult.NotActive, expired.rejection(true))
        assertNull(focusAccess(session, emptyList(), 99, ZoneOffset.UTC).rejection(true))
        assertEquals(FocusActionResult.AlreadyActive, focusAccess(session, emptyList(), 99, ZoneOffset.UTC).rejection(false))
        assertNull(expired.rejection(false))
    }

    @Test
    fun independentMemberLimitsDoNotTransferOveruse() {
        fun quota(count: Int) = UsageGuardQuotaPolicy.evaluate(
            UsageGuardQuotaPolicy.QuotaLimit(2, 30), UsageGuardQuotaPolicy.QuotaUsage(count, 15),
            1, ZoneOffset.UTC,
        )
        assertNull(aggregateQuota(emptyList()))
        val group = requireNotNull(aggregateQuota(listOf(quota(4), quota(1))))
        assertEquals(1, group.remainingRequests)
        assertEquals(.25f, group.remainingFraction)
        assertFalse(group.isExhausted)
        assertTrue(requireNotNull(aggregateQuota(listOf(quota(2), quota(3)))).isExhausted)
    }

    @Test
    fun queueUnionsScopesAndKeepsTheNextBurstSeparate() = runBlocking {
        lateinit var queue: RefreshQueue
        var first = true
        queue = RefreshQueue {
            if (first) queue.enqueue(arrayOf(RefreshScope.TILES, RefreshScope.FOCUS))
            first = false
        }
        queue.enqueue(arrayOf(RefreshScope.FOCUS))
        queue.enqueue(arrayOf(RefreshScope.SLEEP))
        assertEquals(setOf(RefreshScope.FOCUS, RefreshScope.SLEEP, RefreshScope.TILES), queue.nextBatch())
        queue.enqueue(arrayOf(RefreshScope.GARDEN))
        assertEquals(setOf(RefreshScope.GARDEN), queue.nextBatch())
    }

    @Test
    fun displayLabelsExcludeWebAddresses() {
        assertEquals("Read", widgetLabel("Read"))
        assertEquals("", widgetLabel("Read https://example.invalid/page"))
        assertEquals("", widgetLabel("WWW.example.invalid"))
    }

    @Test
    fun snapshotsExposeOnlyApprovedStringsAndNoPersistenceModels() {
        val models = listOf(
            DailyRhythmWidgetSnapshot::class.java, WidgetRuntimeStatus::class.java,
            FocusCompanionWidgetSnapshot::class.java, ActiveFocusWidgetState::class.java,
            FocusPresetItem::class.java, PauseAnchorWidgetSnapshot::class.java, PauseAnchorTarget::class.java,
            PauseAnchorCandidate::class.java, SleepGuardWidgetSnapshot::class.java,
            WidgetRhythmPolicy.DailyRhythmMetrics::class.java, WidgetRhythmPolicy.RhythmBarSlot::class.java,
            PauseAnchorPolicy.PauseAnchorEvaluation::class.java, PauseAnchorPolicy.AnchorQuotaSnapshot::class.java,
            SleepGuardWidgetPolicy.SleepGuardEvaluation::class.java,
        )
        val strings = setOf("repairRouteUri", "name", "label", "displayLabel", "targetId", "fallbackLabel", "formattedUsageRatio")
        val sensitive = Regex("reason|url|selector|node|pattern|interceptMessage|whitelist", RegexOption.IGNORE_CASE)
        for (model in models) for (field in model.declaredFields) {
            assertFalse(field.name, sensitive.containsMatchIn(field.name))
            assertFalse(field.name, field.genericType.typeName.contains("swipegap.data."))
            if (field.type == String::class.java) assertTrue(field.name, field.name in strings)
        }
    }
}
