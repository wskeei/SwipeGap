package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.a11y.focusLockDeadline
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UrlRuleGroup
import io.github.wskeei.swipegap.data.UrlTimeRule
import org.junit.Assert.*
import org.junit.Test

class BlockerEditPolicyTest {
    private val group = UrlRuleGroup(id = 1, name = "group", createdAt = 1)
    private val url = UrlBlockRule(id = 2, pattern = "example.invalid", groupId = group.id)
    private val time = UrlTimeRule(
        id = 3, targetType = UrlTimeRule.TARGET_TYPE_RULE, targetId = url.id,
        startTime = "08:00", endTime = "10:00", daysOfWeek = "1",
        enabled = false, createdAt = 10, interceptMessage = "custom",
    )

    private fun policy(
        global: Boolean = false,
        parent: UrlRuleGroup = group,
        rule: UrlBlockRule = url,
        child: UrlTimeRule = time,
    ) = UrlEditPolicy(global, listOf(parent), listOf(rule), listOf(child), now = 100)

    @Test
    fun globalLockAllowsNewItemsOnly() {
        assertTrue(canWriteBlocker(creating = true, globallyLocked = true))
        assertFalse(canWriteBlocker(creating = false, globallyLocked = true))
        with(policy(global = true)) {
            assertFalse(canLock(group))
            assertFalse(canLock(url))
            assertFalse(canLock(time))
            assertTrue(canSaveGroup(null))
            assertTrue(canSaveRule(null, group.id))
            assertTrue(canSaveTime(null, time.targetType, url.id))
            assertFalse(canSaveGroup(group))
            assertFalse(canSaveRule(url, group.id))
            assertFalse(canSaveTime(time, time.targetType, url.id))
        }
    }

    @Test
    fun movesAndCascadesRespectLocksInBothDirections() {
        with(policy(parent = group.copy(isLocked = true, lockEndTime = 101))) {
            assertFalse(canSaveRule(url, 0))
            assertFalse(canSaveRule(null, group.id))
            assertFalse(canSaveTime(time, time.targetType, url.id))
        }
        with(policy(child = time.copy(isLocked = true, lockEndTime = 101))) {
            assertFalse(canSaveGroup(group))
            assertFalse(canSaveRule(url, 0))
            assertFalse(canSaveTime(null, UrlTimeRule.TARGET_TYPE_GROUP, group.id))
        }
        with(policy(rule = url.copy(isLocked = true, lockEndTime = 101))) {
            assertFalse(canSaveTime(time, UrlTimeRule.TARGET_TYPE_GROUP, group.id))
            assertFalse(canSaveGroup(group))
        }
    }

    @Test
    fun staleRowsCannotOverwriteNewerChangesAndLocksExpireAtDeadline() {
        assertFalse(policy(rule = url.copy(enabled = false)).canSaveRule(url, group.id))
        assertFalse(policy(child = time.copy(enabled = true)).canSaveTime(time, time.targetType, url.id))
        assertFalse(policy(parent = group.copy(name = "changed")).canSaveGroup(group))
        assertTrue(policy(child = time.copy(isLocked = true, lockEndTime = 100)).canSaveRule(url, 0))
    }

    @Test
    fun scheduleChangesKeepIdentityAndStateAndRequireValidWeekdays() {
        val expired = time.copy(isLocked = true, lockEndTime = 99)
        val updated = expired.withSchedule("09:00", "10:00", listOf(1, 7), true)
        assertEquals(expired.copy(startTime = "09:00", daysOfWeek = "1,7", isAllowMode = true), updated)
        assertTrue(validUrlDays(updated.getDaysOfWeekList()))
        assertFalse(validUrlDays(time.copy(daysOfWeek = "").getDaysOfWeekList()))
        assertFalse(validUrlDays(listOf(0, 8)))
    }

    @Test
    fun quickTemplateAndManualLockCoverEntireTwoHourSession() {
        val template = FocusRule(
            name = "focus", ruleType = FocusRule.RULE_TYPE_QUICK_START, durationMinutes = 120,
        ).withTemplateLock(true)
        assertTrue(template.isLocked)
        assertEquals(120, template.lockDurationMinutes)
        val end = 120 * 60_000L
        assertEquals(end, focusLockDeadline(template.isLocked, end))
        assertEquals(0L, focusLockDeadline(false, end))
        assertFalse(template.withTemplateLock(false).isLocked)
    }

    @Test
    fun scheduledRulesCannotBeEditedDuringLockOrThroughStaleForm() {
        val before = FocusRule(id = 1, name = "focus")
        val locked = before.copy(isLocked = true, lockEndTime = 101)
        assertFalse(canEditFocusRule(before, locked, 100))
        assertFalse(canEditFocusRule(locked, locked, 100))
        assertFalse(canEditFocusRule(before, null, 100))
        assertTrue(canEditFocusRule(locked, locked, 101))
    }

    @Test
    fun destinationScheduleLockDoesNotFreezeTheSourceOrOtherChoices() {
        val destination = group.copy(id = 7)
        val lock = time.copy(
            targetType = UrlTimeRule.TARGET_TYPE_GROUP, targetId = 7, isLocked = true, lockEndTime = 101,
        )
        with(UrlEditPolicy(false, listOf(group, destination), listOf(url), listOf(lock), 100)) {
            assertEquals(UrlEditError.DESTINATION_LOCKED, ruleError(null, 7))
            assertEquals(UrlEditError.DESTINATION_LOCKED, ruleError(url, 7))
            assertEquals(UrlEditError.STALE, ruleError(url, 8))
            assertTrue(canSaveRule(url, group.id))
            assertTrue(canSaveRule(url, 0))
            assertTrue(canSaveRule(null, 0))
        }
    }

    @Test
    fun disabledNewestRowDoesNotHideTheOlderRowOrCollideWithGroupOfSameId() {
        val newer = time.copy(id = 4, createdAt = 20)
        val older = time.copy(enabled = true)
        val groupTime = time.copy(id = 5, targetType = UrlTimeRule.TARGET_TYPE_GROUP)
        val rows = listOf(newer, groupTime, older)
        for (current in listOf(url, url.copy(groupId = 0))) {
            with(UrlEditPolicy(false, listOf(group), listOf(current), rows, 100)) {
                assertTrue(canSaveRule(current, if (current.groupId == 0L) group.id else 0))
                assertEquals(listOf(newer, older), timesFor(UrlTimeRule.TARGET_TYPE_RULE, current.id))
                assertEquals(listOf(groupTime), timesFor(UrlTimeRule.TARGET_TYPE_GROUP, current.id))
                assertTrue(canSaveTime(older, older.targetType, current.id))
                assertEquals(UrlEditError.STALE, timeError(older.copy(enabled = false), older.targetType, current.id))
                assertEquals(UrlEditError.STALE, timeError(newer, newer.targetType, current.id + 1))
            }
        }
    }

    @Test
    fun staleSecondDisableIsRejectedBeforeChargingAgain() {
        var charges = 0
        var current = url
        repeat(2) {
            val access = policy(rule = current)
            val allowed = canToggleUrl(access.ruleError(url, url.groupId), url.enabled) {
                charges++
                true
            }
            if (allowed) current = current.copy(enabled = false)
        }
        assertEquals(1, charges)
        assertEquals(UrlEditError.STALE, policy(rule = current).ruleError(url, 0))
        assertEquals(UrlEditError.LOCKED, policy(global = true).ruleError(url, 0))
    }
}
