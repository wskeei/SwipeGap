package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.AppBlockerWindowOverride
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.util.AppBlockerAllowedWindowPolicy.resolveAllowedWindow
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy.Snapshot
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class AppBlockerAllowedWindowPolicyTest {
    private val utc = ZoneOffset.UTC
    private val monday = LocalDateTime.parse("2026-08-03T00:00")
    private val daily = BlockTimeRule(1, 0, "a", "09:00", "18:00", "1,2,3,4,5,6,7")
    private fun at(h: Long, rule: BlockTimeRule = daily) = resolveAllowedWindow(rule, monday.plusHours(h), utc)

    @Test
    fun overnightGapSharesKeyAndResetsAtNextBlock() {
        val window = requireNotNull(at(18))
        assertEquals(window, at(32))
        assertEquals(monday.plusHours(18), window.windowStart)
        assertEquals(monday.plusHours(33), window.windowEnd)
        assertEquals("1:${window.windowStartEpochMs}", window.windowKey)
        assertNull(at(33))
        assertNotEquals(window.windowKey, at(42)?.windowKey)
    }

    @Test
    fun freeDaysResetAtLocalMidnight() {
        val weekdays = daily.copy(daysOfWeek = "1,2,3,4,5")
        for (day in 5L..6L) {
            val w = requireNotNull(at(day * 24, weekdays))
            assertEquals(monday.plusDays(day), w.windowStart)
            assertEquals(monday.plusDays(day + 1), w.windowEnd)
            assertEquals(w, at(day * 24 + 23, weekdays))
        }
    }

    @Test
    fun allowedOvernightUsesSelectedStartDay() {
        val rule = daily.copy(startTime = "22:00", endTime = "02:00", daysOfWeek = "1", isAllowMode = true)
        assertEquals(monday.plusHours(26), at(22, rule)?.windowEnd)
        assertEquals(at(22, rule), at(25, rule))
        assertNull(at(26, rule))
        assertNull(at(1, rule))
    }

    @Test
    fun midnightTemplatesAndInvalidInput() {
        val rule = daily.copy(isAllowMode = true)
        assertNull(at(18, rule))
        assertEquals(monday.plusHours(9), at(9, rule)?.windowStart)
        assertEquals(monday.plusDays(1), at(23, rule.copy(endTime = "23:59"))?.windowEnd)
        assertEquals(monday, at(2, rule.copy(startTime = rule.endTime))?.windowStart)
        assertNull(at(10, rule.copy(enabled = false)))
        assertNull(at(10, rule.copy(daysOfWeek = "1,x")))
        assertNull(at(10, rule.copy(endTime = "24:00")))
    }

    @Test
    fun splitUsesZonedMidnightsAndRejectsRollback() {
        val zone = ZoneId.of("America/New_York")
        val start = LocalDateTime.parse("2026-03-07T23:00").atZone(zone).toInstant().toEpochMilli()
        fun rows(hours: Long) = AppBlockerAllowedWindowPolicy.splitUsageByLocalDay(
            0, "a", "A", "a", 1, "key", start, start + hours * 3_600_000, zone,
        )
        assertEquals(listOf(1L, 23L, 1L), rows(25).map { it.durationMs / 3_600_000 })
        assertEquals(listOf("2026-03-07", "2026-03-08"), rows(24).map { it.localDate })
        assertTrue(rows(0).isEmpty())
        assertTrue(rows(-1).isEmpty())
    }

    @Test
    fun scheduleWinsThenExactOverrideThenQuota() {
        val rule = daily.copy(allowedDurationMinutes = 1)
        val w = requireNotNull(at(19))
        val now = monday.plusHours(19)
        val key = AppBlockerDecisionPolicy.usageKey(0, "a", w.windowKey)
        val row = AppBlockerWindowOverride(0, "a", 1, w.windowKey, w.windowStartEpochMs, w.windowEndEpochMs)
        val snapshot = Snapshot(listOf(rule), usageByWindowKey = mapOf(key to 60_000L), windowOverrides = listOf(row))
        fun reason(s: Snapshot) = (AppBlockerDecisionPolicy.decide("a", s, now, zoneId = utc) as? AppBlockerDecision.Block)?.reason
        assertEquals(AppBlockerBlockReason.WINDOW_ENDED_EARLY, reason(snapshot))
        for (other in listOf(row.copy(ruleId = 8), row.copy(targetType = 1), row.copy(targetId = "b"),
            row.copy(windowKey = "old"), row.copy(suppressedUntil = now.toInstant(utc).toEpochMilli()))) {
            assertEquals(AppBlockerBlockReason.QUOTA_EXHAUSTED, reason(snapshot.copy(windowOverrides = listOf(other))))
        }
        assertEquals(AppBlockerBlockReason.SCHEDULE, reason(snapshot.copy(rules = listOf(rule, daily.copy(id = 2, isAllowMode = true)))))
        assertNull(reason(snapshot.copy(windowOverrides = emptyList(), usageByWindowKey = mapOf(key to 59_999L))))
        assertNull(reason(snapshot.copy(windowOverrides = emptyList(), rules = listOf(daily))))
        assertTrue(AppBlockerDecisionPolicy.resolveActiveAllowedTargets("a", snapshot, now, utc).isEmpty())
    }

    @Test
    fun tightestQuotaThenGroupThenEarliestEnd() {
        val group = AppGroup(5, "G", "[\"a\"]")
        val shared = daily.copy(id = 2, targetType = 1, targetId = "5")
        fun primary(vararg rules: BlockTimeRule): ActiveAllowedTarget {
            val targets = AppBlockerDecisionPolicy.resolveActiveAllowedTargets(
                "a", Snapshot(rules.toList(), listOf(group)), monday.plusHours(20), utc,
            ) { "A" }
            return requireNotNull(AppBlockerDecisionPolicy.selectPrimaryAllowedTarget(targets))
        }
        assertNull(primary(daily, shared).remainingDurationMs)
        assertEquals("G", primary(daily, shared).targetLabel)
        assertEquals("A", primary(daily.copy(allowedDurationMinutes = 1), shared).targetLabel)
        assertEquals("G", primary(daily.copy(allowedDurationMinutes = 2), shared.copy(allowedDurationMinutes = 2)).targetLabel)
        assertEquals(3L, primary(shared, shared.copy(id = 3, startTime = "07:00")).rule.id)
        assertNull(AppBlockerDecisionPolicy.selectPrimaryAllowedTarget(emptyList()))
    }
}
