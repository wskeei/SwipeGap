package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.a11y.EffectiveFocus
import io.github.wskeei.swipegap.a11y.scheduledEntry
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.FocusSession
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.DurationBreakdown
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.HapticTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class PositiveReinforcementPolicyTest {
    private val policy = PositiveReinforcementPolicy
    private val today = LocalDate.of(2024, 3, 1)

    @Test
    fun dateUsesEventZone() {
        assertEquals("1969-12-31", policy.localDateString(0, ZoneOffset.ofHours(-1)))
        assertEquals("1970-01-01", policy.localDateString(0, ZoneOffset.UTC))
    }

    @Test
    fun streakIgnoresFutureDuplicatesAndMalformedDatesAndStopsAtGap() {
        val dates = listOf("2024-02-28", "2024-03-02", "2024-02-30", "bad", "2024-02-26", "2024-02-29", "2024-02-29")
        assertEquals(0, policy.computeStreakDays(dates, today))
        assertEquals(2, policy.computeActiveStreakDays(dates, today, allowYesterdayAnchor = true))
        assertEquals(3, policy.computeStreakDays(dates + today.toString(), today))
        assertEquals(0, policy.computeActiveStreakDays(dates, today.plusDays(4), true))
        assertEquals(0, policy.computeStreakDays(emptyList(), today))
    }

    @Test
    fun milestonesAndTierPriority() {
        for (count in 0..201) {
            assertEquals(count in listOf(1, 3, 5, 10, 20, 30, 50, 75, 100, 150, 200), policy.isMilestone(count, 1))
            assertEquals(count in listOf(3, 7, 14, 21, 30, 60, 100), policy.isMilestone(2, count))
        }
        assertTrue(policy.isMilestone(1000, 1))
        assertFalse(policy.isMilestone(-50, 0))
        for (type in 1..7) {
            val expected = if (type in 4..5) HapticTier.GENTLE_SPARK else HapticTier.CELEBRATION_CHIME
            assertEquals(expected, policy.resolveHapticTier(type, false))
            assertEquals(HapticTier.MILESTONE_FANFARE, policy.resolveHapticTier(type, true))
        }
    }

    @Test
    fun sleepAlwaysUsesCalmTier() {
        assertEquals(7, PositiveReinforcementEvent.TYPE_FOCUS_MODE_ENTERED)
        assertEquals(8, PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED)
        for (milestone in listOf(false, true)) {
            assertEquals(HapticTier.CALM_SETTLE, policy.resolveHapticTier(8, milestone))
        }
    }

    @Test
    fun sleepKeywordsMatchEitherFieldIgnoringCase() {
        for (keyword in listOf(
            "睡眠", "睡觉", "晚安", "就寝", "入睡", "助眠", "睡前",
            "Sleep", "BEDTIME", "GoodNight", "Wind Down", "Wind-Down",
        )) {
            assertTrue(keyword, policy.isSleepFocusMode("My $keyword session"))
            assertTrue(keyword, policy.isSleepFocusMode("Focus", "Time for $keyword!"))
        }
    }

    @Test
    fun sleepScheduleRequiresBothNightBoundaries() {
        fun sleep(start: String?, end: String?) = policy.isSleepFocusMode("Focus", "", start, end)
        assertTrue(sleep("21:00", "10:00"))
        assertTrue(sleep("23:30", "06:15"))
        assertFalse(sleep("20:59", "06:00"))
        assertFalse(sleep("22:00", "10:01"))
        assertFalse(sleep("09:00", "10:00"))
        assertFalse(sleep("22:00", null))
        assertFalse(sleep("24:00", "07:00"))
    }

    @Test
    fun scheduledDurationsWrapOnlyOvernight() {
        val duration = policy::scheduledWindowDurationMs
        assertEquals(75 * 60_000L, duration("09:30", "10:45"))
        assertEquals(465 * 60_000L, duration("23:30", "07:15"))
        assertEquals(0L, duration("08:00", "08:00"))
        assertEquals(0L, duration("bad", "08:00"))
        assertEquals(0L, duration("23:00", "07:60"))
    }

    @Test
    fun scheduledEntryRequiresObservedInactivity() {
        val inactive = EffectiveFocus()
        val rule = FocusRule(id = 1, name = "Example")
        val scheduled = EffectiveFocus(rule = rule)
        val manual = EffectiveFocus(session = FocusSession(isActive = true))
        assertNull(scheduledEntry(null, scheduled))
        assertNull(scheduledEntry(scheduled, scheduled))
        assertNull(scheduledEntry(manual, scheduled))
        assertNull(scheduledEntry(inactive, manual))
        assertNull(scheduledEntry(scheduled, inactive))
        assertEquals(rule, scheduledEntry(inactive, scheduled))
    }

    @Test
    fun blockerUsesSmallerOfQuotaAndTimeLeft() {
        val compute = policy::computeAppBlockerEarlyEndDurations
        assertEquals(DurationBreakdown(4, 6, 10), compute(4, 10, 100, 10))
        assertEquals(DurationBreakdown(4, 2, 10), compute(4, 10, 12, 10))
        assertEquals(DurationBreakdown(4, 0, 3), compute(4, 3, 12, 10))
        assertEquals(DurationBreakdown(4, 2, 6), compute(4, 0, 12, 10))
        assertEquals(DurationBreakdown(0, 0, 0), compute(-4, -1, 8, 10))
        assertEquals(Long.MAX_VALUE, compute(1, 0, Long.MAX_VALUE, Long.MIN_VALUE).plannedDurationMs)
    }

    @Test
    fun usageHandlesRollbackExpiryAndExtendedGrants() {
        val compute = policy::computeUsageGuardEarlyExitDurations
        assertEquals(DurationBreakdown(10, 90, 60000), compute(100, 200, 1, 110))
        assertEquals(DurationBreakdown(0, 150, 100), compute(100, 200, 0, 50))
        assertEquals(DurationBreakdown(100, 0, 100), compute(100, 200, 0, 201))
        assertEquals(DurationBreakdown(0, 0, 0), compute(100, 90, -1, 100))
        assertEquals(DurationBreakdown(10, 69990, 70000), compute(100, 70100, 1, 110))
        assertEquals(Int.MAX_VALUE * 60000L, compute(0, 1, Int.MAX_VALUE, 0).plannedDurationMs)
    }

    @Test
    fun summaryGroupsBothResistTypesAndKeepsYesterdayActive() {
        val events = (1..6).map {
            PositiveReinforcementEvent(
                eventType = it,
                targetKey = "example",
                targetLabel = "Example",
                savedDurationMs = it.toLong(),
                localDate = today.minusDays((it % 2).toLong()).toString(),
                occurredAt = 0,
            )
        }
        assertEquals(PositiveReinforcementPolicy.Summary(), policy.summarize(emptyList(), today))
        val expected = PositiveReinforcementPolicy.Summary(6, 3, 2, 21, 1, 1, 1, 2, 1)
        assertEquals(expected, policy.summarize(events, today))
        val entries = listOf(7, 8, 8).map { events.first().copy(eventType = it, savedDurationMs = 0L) }
        val summary = policy.summarize(events + entries, today)
        assertEquals(1, summary.focusEnteredCount)
        assertEquals(2, summary.sleepModeEnteredCount)
        assertEquals(1, summary.focusCompletedCount)
        assertEquals(21L, summary.totalSavedDurationMs)
        assertEquals(expected.copy(todaySuccessCount = 0), policy.summarize(events, today.plusDays(1)))
    }
}
