package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.util.UsageGuardIntentReminderPolicy as Policy
import io.github.wskeei.swipegap.util.UsageGuardIntentReminderPolicy.ReminderConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageGuardIntentReminderPolicyTest {
    private val smart = ReminderConfig()
    private val interval = smart.copy(mode = Policy.MODE_INTERVAL)
    private fun times(minutes: Int, config: ReminderConfig = smart) =
        Policy.computeMilestones(123, 123 + minutes * 60_000L, config).map { (it.triggerAtMs - 123) / 1000 }

    @Test
    fun smartScheduleUsesGrantDuration() {
        assertTrue(times(1).isEmpty())
        assertTrue(times(3).isEmpty())
        assertEquals(listOf(120L), times(4))
        assertEquals(listOf(150L), times(5))
        assertEquals(listOf(270L), times(9))
        assertEquals(listOf(300L, 480L), times(10))
        assertEquals(listOf(450L, 780L), times(15))
        assertEquals(listOf(870L, 1620L), times(29))
        assertEquals(listOf(630L, 1260L, 1620L), times(30))
        assertEquals(listOf(1260L, 2520L, 3420L), times(60))
        assertTrue(times(60, smart.copy(mode = Policy.MODE_OFF)).isEmpty())
    }

    @Test
    fun closePairsKeepLaterNodeAndExactGapIsAllowed() {
        val nodes = Policy.computeMilestones(0, 600_000, smart)
        assertEquals(nodes, Policy.mergeNearby(nodes, 180_000))
        assertEquals(nodes.takeLast(1), Policy.mergeNearby(nodes, 180_001))
    }

    @Test
    fun intervalExcludesFinal45SecondsAndHandlesExtremeInputs() {
        assertEquals(listOf(300L, 600L), times(15, interval))
        assertTrue(Policy.computeMilestones(0, 345_000, interval).isEmpty())
        assertEquals(1, Policy.computeMilestones(0, 345_001, interval).size)
        assertTrue(Policy.computeMilestones(500, 0, interval).isEmpty())
        assertEquals(300_000L, Policy.computeMilestones(0, Long.MAX_VALUE, interval).first().triggerAtMs)
        assertEquals(interval, interval.copy(intervalMinutes = 0, autoDismissSeconds = -1).normalized())
    }

    @Test
    fun clockJumpSelectsOnlyNewestAndNeverBackfills() {
        val nodes = Policy.computeMilestones(0, 900_000, interval)
        fun due(now: Long, keys: Set<String> = emptySet()) = Policy.nextDueMilestone(nodes, keys, now, 900_000)
        assertNull(due(-1))
        assertEquals(nodes.first(), due(300_000))
        assertEquals(nodes.last(), due(854_999))
        assertNull(due(854_999, setOf(nodes.last().key)))
        assertNull(due(300_000, setOf(nodes.first().key)))
        assertNull(due(855_000))
    }

    @Test
    fun returnRequiresResumableDepartureAndCooldown() {
        fun eligible(
            left: Long? = 70_000, last: Long? = 40_000, expiry: Long = 145_001,
            config: ReminderConfig = smart, mode: Int = UsageGuardPolicy.GRANT_MODE_RESUMABLE,
        ) = Policy.shouldTriggerOnReturn(mode, left, 100_000, last, expiry, config)
        assertTrue(eligible())
        assertTrue(eligible(last = null))
        assertFalse(eligible(left = null))
        assertFalse(eligible(left = 70_001))
        assertFalse(eligible(last = 40_001))
        assertFalse(eligible(left = 100_001))
        assertFalse(eligible(expiry = 145_000))
        assertFalse(eligible(config = smart.copy(remindOnReturn = false)))
        assertFalse(eligible(config = smart.copy(mode = Policy.MODE_OFF)))
        assertFalse(eligible(mode = UsageGuardPolicy.GRANT_MODE_STRICT))
    }

    @Test
    fun lockRejectsRelaxation() {
        assertTrue(Policy.isConfigRelaxation(interval, interval.copy(intervalMinutes = 10)))
        assertFalse(Policy.isConfigRelaxation(interval, interval.copy(intervalMinutes = 3)))
        assertTrue(Policy.isConfigRelaxation(smart, smart.copy(remindOnReturn = false)))
        assertTrue(Policy.isConfigRelaxation(smart, smart.copy(autoDismissSeconds = 5)))
        assertTrue(Policy.isConfigRelaxation(smart.copy(style = Policy.STYLE_FOCUSED_CARD), smart))
        assertTrue(Policy.isConfigRelaxation(smart, interval))
    }
}
