package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy.DurationQuotaCheck
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy.QuotaLimit
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy.QuotaUsage
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class UsageGuardQuotaPolicyTest {
    private val policy = UsageGuardQuotaPolicy
    private val zone = ZoneId.of("America/New_York")

    @Test
    fun overridesAndDefaultsNormalizeIndependently() {
        assertFalse(policy.effectiveLimit(null, 0, -1, null).hasAnyLimit)
        assertEquals(QuotaLimit(3, 20), policy.effectiveLimit(3, -1, 4, 20))
        val unlimited = policy.evaluate(QuotaLimit(), QuotaUsage(Int.MAX_VALUE, Int.MAX_VALUE), 0, zone)
        assertFalse(unlimited.isExhausted)
        assertNull(unlimited.remainingMinutes)
        assertNull(unlimited.remainingRequests)
    }

    @Test
    fun eitherBoundaryBlocksEvenWhenOtherLimitHasRoom() {
        for (limit in listOf(QuotaLimit(2), QuotaLimit(null, 10), QuotaLimit(2, 10))) {
            val exact = policy.evaluate(limit, QuotaUsage(2, 10), 0, zone)
            assertEquals(limit.maxRequests != null, exact.isCountExhausted)
            assertEquals(limit.maxMinutes != null, exact.isMinutesExhausted)
            assertEquals(DurationQuotaCheck.QuotaExhausted(exact), policy.checkRequestedDuration(1, exact))
        }
        val over = policy.evaluate(QuotaLimit(1, 10), QuotaUsage(Int.MAX_VALUE, 1), 0, zone)
        assertTrue(over.isExhausted)
        assertEquals(0, over.remainingRequests)
        assertEquals(9, over.remainingMinutes)
        val partial = policy.evaluate(QuotaLimit(3, 10), QuotaUsage(2, 7), 0, zone)
        assertEquals(DurationQuotaCheck.Allowed, policy.checkRequestedDuration(3, partial))
        assertEquals(DurationQuotaCheck.ExceedsRemainingMinutes(4, 3, partial), policy.checkRequestedDuration(4, partial))
    }

    @Test
    fun resetUsesExclusiveNextMidnightAcrossDstChanges() {
        for ((day, hours) in listOf("2026-03-08" to 23, "2026-11-01" to 25)) {
            val start = LocalDate.parse(day).atStartOfDay(zone).toInstant().toEpochMilli()
            val end = start + hours * 3600000L
            assertEquals(start to end, policy.localDayRange(end - 1, zone))
            assertEquals(end, policy.localDayRange(end, zone).first)
            assertEquals(end, policy.evaluate(QuotaLimit(), QuotaUsage(), start, zone).nextResetAt)
        }
    }

    @Test
    fun overlaySnapshotIsValidOnlyWithinItsLocalDayAndZone() {
        val midnight = LocalDate.parse("2026-03-09").atStartOfDay(zone).toInstant().toEpochMilli()
        val previous = policy.dayWindow(midnight - 1, zone)
        assertTrue(previous.covers(midnight - 1, zone))
        assertFalse(previous.covers(midnight, zone))
        assertFalse(previous.covers(previous.start - 1, zone))
        assertFalse(previous.covers(midnight - 1, ZoneId.of("UTC")))
        val next = policy.dayWindow(midnight, zone)
        assertTrue(next.covers(midnight, zone))
        assertFalse(next.covers(midnight - 1, zone))
    }

    @Test
    fun quickOptionsAppendOnlyWhenTruncatedOrEmpty() {
        val options = listOf(10, 5, 5, 20)
        assertEquals(options, policy.availableQuickDurations(options, null))
        assertTrue(policy.availableQuickDurations(options, 0).isEmpty())
        assertEquals(listOf(3), policy.availableQuickDurations(emptyList(), 3))
        assertEquals(listOf(3), policy.availableQuickDurations(options, 3))
        assertEquals(listOf(5, 8), policy.availableQuickDurations(options, 8))
        assertEquals(listOf(5, 10), policy.availableQuickDurations(options, 10))
        assertEquals(listOf(5, 10, 20), policy.availableQuickDurations(options, 30))
    }
}
