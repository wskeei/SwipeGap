package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.a11y.EffectiveFocus
import io.github.wskeei.swipegap.a11y.canChangeFocusSession
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.FocusSession
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class FocusModePresentationTest {
    private val session = FocusSession(isActive = true, isManual = true, startTime = 10, endTime = 70_010)

    @Test
    fun lockDurationDoesNotWrapAtIntSecondsOrIgnoreInvalidFields() {
        val state = BlockerLockState().apply { isCustomLockDuration = true }
        state.customLockDaysText = "30000"
        assertEquals(30000L * 86400000L, state.durationMillis())
        state.customLockHoursText = "-1"
        assertEquals(0L, state.durationMillis())
        state.customLockHoursText = "9999999999999"
        assertEquals(0L, state.durationMillis())
    }

    @Test
    fun onlyTheDisplayedLiveUnlockedManualSessionCanChange() {
        assertTrue(canChangeFocusSession(session, 10, 10))
        assertFalse(canChangeFocusSession(session, 9, 10))
        assertFalse(canChangeFocusSession(session, 10, 70_010))
        assertFalse(canChangeFocusSession(session, 10, 9))
        assertFalse(canChangeFocusSession(session.copy(isManual = false), 10, 10))
        assertFalse(canChangeFocusSession(session.copy(isLocked = true, lockEndTime = 11), 10, 10))
    }

    @Test
    fun scheduleValidationIsIndependentOfTemplateDuration() {
        fun error(start: String, days: List<Int>) = focusRuleError("Test", 0, 0, start, "03:00", days)
        assertNull(error("23:00", listOf(1)))
        assertNull(error("03:00", listOf(1)))
        assertNotNull(error("25:00", listOf(1)))
        assertNotNull(error("22:00", emptyList()))
        assertNotNull(error("22:00", listOf(0)))
        assertNull(focusRuleError("Test", 1, 5, "", "", emptyList()))
        assertNotNull(focusRuleError("Test", 1, 4, "", "", emptyList()))
    }

    @Test
    fun scheduledSummaryAndManualCountdownUseEffectiveSession() {
        val rule = FocusRule(name = "Night", daysOfWeek = "3", startTime = "23:00", endTime = "01:00")
        val night = focusPresentation(EffectiveFocus(rule = rule), listOf(rule), 0, ZoneOffset.UTC)!!
        assertEquals("1:00:00", night.countdown)
        assertFalse(night.canStop)
        val manual = EffectiveFocus(session = session)
        assertTrue(focusPresentation(manual, emptyList(), 10, ZoneOffset.UTC)!!.canStop)
        assertEquals("00:01", focusPresentation(manual, emptyList(), 69_010, ZoneOffset.UTC)!!.countdown)
        assertNull(focusPresentation(manual, emptyList(), 70_010, ZoneOffset.UTC))
    }
}
