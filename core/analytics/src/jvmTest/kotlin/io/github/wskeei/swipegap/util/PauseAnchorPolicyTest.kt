package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.util.PauseAnchorPolicy.IntervalComparison
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PauseAnchorPolicyTest {
    @Test
    fun usesInclusiveExactThresholds() {
        fun compare(now: Long) = PauseAnchorPolicy.evaluate(now, 0, listOf(-1L, 0, 99, 101), null)
        assertEquals(2, compare(0).sampleCount)
        assertEquals(100L, compare(0).sevenDayAverageGapMs)
        assertEquals(IntervalComparison.BELOW_AVERAGE, compare(84).comparison)
        assertEquals(IntervalComparison.NEAR_AVERAGE, compare(85).comparison)
        assertEquals(IntervalComparison.NEAR_AVERAGE, compare(109).comparison)
        assertEquals(IntervalComparison.ABOVE_AVERAGE, compare(110).comparison)
    }

    @Test
    fun handlesMissingDataRollbackAndOverflow() {
        val empty = PauseAnchorPolicy.evaluate(1, null, listOf(5L), null)
        assertNull(empty.elapsedMs)
        assertEquals(IntervalComparison.NO_BASELINE, empty.comparison)
        val rollback = PauseAnchorPolicy.evaluate(1, 2, listOf(0L, -5), null)
        assertEquals(0L, rollback.elapsedMs)
        assertNull(rollback.sevenDayAverageGapMs)
        assertEquals(IntervalComparison.NO_BASELINE, rollback.comparison)
        val max = Long.MAX_VALUE
        val huge = PauseAnchorPolicy.evaluate(max, Long.MIN_VALUE, listOf(max, max), null)
        assertEquals(max, huge.elapsedMs)
        assertEquals(max, huge.sevenDayAverageGapMs)
        assertEquals(IntervalComparison.NEAR_AVERAGE, huge.comparison)
    }

    @Test
    fun chronometersAllowPreBootActivityAndSaturateCountdown() {
        assertEquals(-20L, PauseAnchorPolicy.chronometerBase(10, 30))
        assertEquals(10L, PauseAnchorPolicy.chronometerBase(10, -1))
        assertEquals(40L, PauseAnchorPolicy.countdownChronometerBase(10, 30))
        assertEquals(10L, PauseAnchorPolicy.countdownChronometerBase(10, -1))
        assertEquals(Long.MAX_VALUE, PauseAnchorPolicy.countdownChronometerBase(10, Long.MAX_VALUE))
    }

    @Test
    fun ignoresUnlimitedBudgetsAndClampsTheTighterRatio() {
        assertNull(PauseAnchorPolicy.computeRemainingFraction(null, null, 1, 0))
        assertEquals(.25f, PauseAnchorPolicy.computeRemainingFraction(2, 4, 15, 60))
        assertEquals(1f, PauseAnchorPolicy.computeRemainingFraction(3, 2, null, null))
        assertEquals(0f, PauseAnchorPolicy.computeRemainingFraction(-1, 2, 30, 60))
    }
}
