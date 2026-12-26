package io.github.wskeei.swipegap.policy

import org.junit.Assert.*
import org.junit.Test

class WeeklyWindowTest {
    @Test fun sundayThroughMondayAndClockRollback() {
        fun blocked(day: Int, minute: Int) = matchesWeeklyWindow(day, minute, 1320, 60, listOf(7), false)
        assertFalse(blocked(7, 1319))
        assertTrue(blocked(7, 1320))
        assertTrue(blocked(1, 0))
        assertFalse(blocked(1, 60))
        assertTrue(blocked(1, 59))
        assertFalse(blocked(2, 0))
    }

    @Test fun allDayLastMinuteAndInvalidInversion() {
        assertTrue(matchesWeeklyWindow(2, 1439, 10, 1439, listOf(2), false))
        assertFalse(matchesWeeklyWindow(2, 0, 30, 30, listOf(2), true))
        assertFalse(matchesWeeklyWindow(2, 0, -1, 30, listOf(2), true))
    }
}
