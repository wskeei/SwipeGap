package io.github.wskeei.swipegap.util

import org.junit.Assert.assertEquals
import org.junit.Test

class LockRemainingFormatterTest {
    @Test
    fun positiveSubMinuteLocksNeverShowZero() {
        assertEquals("0分钟", LockRemainingFormatter.formatRemaining(-1L))
        assertEquals("0分钟", LockRemainingFormatter.formatRemaining(0L))
        for (ms in listOf(1L, 59_000L, 59_999L)) {
            assertEquals("<1分钟", LockRemainingFormatter.formatRemaining(ms))
        }
        assertEquals("1分钟", LockRemainingFormatter.formatRemaining(60_000L))
        assertEquals("1分钟", LockRemainingFormatter.formatRemaining(119_999L))
    }

    @Test
    fun showsWholeUnitsAndOmitsZeroRemainders() {
        val hour = 3_600_000L
        assertEquals("1小时", LockRemainingFormatter.formatRemaining(hour))
        assertEquals("1小时30分钟", LockRemainingFormatter.formatRemaining(hour + 1_800_000L))
        assertEquals("1天", LockRemainingFormatter.formatRemaining(24 * hour))
        assertEquals("1天 1小时", LockRemainingFormatter.formatRemaining(25 * hour))
        assertEquals("106751991167天 7小时", LockRemainingFormatter.formatRemaining(Long.MAX_VALUE))
    }
}
