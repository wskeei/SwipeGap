package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.util.SleepGuardWidgetPolicy.SleepGuardVisualMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class SleepGuardWidgetPolicyTest {
    private fun evaluate(
        timestamp: String,
        reminder: Int? = 23 * 60 + 45,
        target: Int? = null,
        activeFor: Long? = null,
        zone: String = "UTC",
    ): SleepGuardWidgetPolicy.SleepGuardEvaluation {
        val now = Instant.parse(timestamp).toEpochMilli()
        return SleepGuardWidgetPolicy.evaluate(
            now, ZoneId.of(zone), activeFor != null, now + (activeFor ?: 0), true,
            reminder != null, reminder ?: 0, 360, target != null, target ?: 0, 450,
        )
    }

    @Test
    fun includesBothWindowEdgesAcrossMidnight() {
        assertEquals(SleepGuardVisualMode.DAYTIME, evaluate("2026-01-01T23:14:59Z").mode)
        assertEquals(SleepGuardVisualMode.REMINDER_WINDOW, evaluate("2026-01-01T23:15:00Z").mode)
        assertEquals(SleepGuardVisualMode.REMINDER_WINDOW, evaluate("2026-01-02T01:15:00Z").mode)
        assertEquals(SleepGuardVisualMode.DAYTIME, evaluate("2026-01-02T01:15:01Z").mode)
        assertEquals(SleepGuardVisualMode.REMINDER_WINDOW, evaluate("2026-01-01T23:45:00Z", 15).mode)
    }

    @Test
    fun sleepPrecedesReminderUntilExactExpiry() {
        val now = "2026-01-01T23:45:00Z"
        val sleeping = evaluate(now, activeFor = 1)
        assertEquals(SleepGuardVisualMode.SLEEPING, sleeping.mode)
        assertTrue(sleeping.isScheduleLocked)
        assertEquals(450L, sleeping.lastNightDurationMinutes)
        val expired = evaluate(now, activeFor = 0)
        assertEquals(SleepGuardVisualMode.REMINDER_WINDOW, expired.mode)
        assertNull(expired.activeEndEpochMs)
        assertEquals(86_400_000L, expired.millisUntilTargetBedtime)
        assertEquals(900_000L, evaluate(now, target = 0).millisUntilTargetBedtime)
        assertNull(evaluate(now, null).nextTargetBedtimeEpochMs)
    }

    @Test
    fun resolvesSpringGapAndSecondOccurrenceOfRepeatedTime() {
        val zone = "America/New_York"
        val spring = evaluate("2026-03-08T06:30:00Z", null, 150, zone = zone)
        assertEquals(3_600_000L, spring.millisUntilTargetBedtime)
        val fall = evaluate("2026-11-01T05:45:00Z", null, 90, zone = zone)
        assertEquals(2_700_000L, fall.millisUntilTargetBedtime)
    }
}
