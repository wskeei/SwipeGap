package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.FocusSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZonedDateTime

class HomeFocusSummaryPolicyTest {
    private val policy = HomeFocusSummaryPolicy
    private val night = FocusRule(
        name = "Night", startTime = "22:30", endTime = "07:00", daysOfWeek = "1",
        whitelistApps = """["sample.one","sample.two"]""",
    )

    private fun at(
        time: String,
        rules: List<FocusRule> = listOf(night),
        session: FocusSession? = null,
    ): HomeFocusSummary? {
        val now = ZonedDateTime.parse(time)
        return policy.resolve(session, rules, now.toLocalDateTime(), now.toInstant().toEpochMilli(), now.zone)
    }

    @Test
    fun sessionWinsOnlyDuringItsHalfOpenInterval() {
        val start = Instant.parse("2026-01-05T23:00:00Z").toEpochMilli()
        val session = FocusSession(
            isActive = true, isManual = true, startTime = start, endTime = start + 120000,
            isLocked = true, lockEndTime = start + 60000, whitelistApps = """["sample.one"]""",
        )
        fun resolve(time: String) = at("2026-01-05T${time}Z", session = session)
        assertEquals("Night", resolve("22:59")?.ruleName)
        assertEquals(HomeFocusSummary(true, null, session.endTime, true, 1), resolve("23:00"))
        assertEquals(false, resolve("23:01")?.isLocked)
        assertEquals("Night", resolve("23:02")?.ruleName)
        assertNull(at("2026-01-05T23:00Z", emptyList(), session.copy(isActive = false)))
    }

    @Test
    fun overnightUsesStartWeekdayAndFirstMatchingRule() {
        val end = Instant.parse("2026-01-06T07:00:00Z").toEpochMilli()
        val rules = listOf(
            night.copy(enabled = false), night.copy(ruleType = FocusRule.RULE_TYPE_QUICK_START),
            night.copy(isLocked = true, lockEndTime = end), night.copy(name = "Later"),
        )
        val expected = HomeFocusSummary(false, "Night", end, true, 2)
        assertEquals(expected, at("2026-01-05T22:30Z", rules))
        assertEquals(expected, at("2026-01-06T06:59Z", rules))
        assertNull(at("2026-01-06T07:00Z"))
        assertNull(at("2026-01-05T06:00Z"))
        assertNull(at("2026-01-05T23:00Z", emptyList()))
    }

    @Test
    fun daytimeAndWholeDayFollowScheduleBoundaries() {
        fun end(start: String, end: String) = at(
            "2026-01-05T12:00+08:00", listOf(night.copy(startTime = start, endTime = end)),
        )?.endEpochMs
        val midnight = Instant.parse("2026-01-05T16:00:00Z").toEpochMilli()
        assertEquals(midnight, end("10:00", "10:00"))
        assertEquals(midnight, end("10:00", "23:59"))
        assertEquals(midnight - 3600000, end("10:00", "23:00"))
        assertNull(end("invalid", "23:00"))
    }

    @Test
    fun daylightSavingGapAndRepeatedHourUseTheNextRealBoundary() {
        fun check(time: String, end: String, expected: String) {
            val rule = night.copy(daysOfWeek = "6", endTime = end)
            assertEquals(
                Instant.parse(expected).toEpochMilli(),
                at("$time[America/New_York]", listOf(rule))?.endEpochMs,
            )
        }
        check("2026-03-07T23:00-05:00", "07:00", "2026-03-08T11:00:00Z")
        check("2026-03-08T01:00-05:00", "02:30", "2026-03-08T07:00:00Z")
        check("2026-11-01T01:10-04:00", "01:30", "2026-11-01T05:30:00Z")
        check("2026-11-01T01:10-05:00", "01:30", "2026-11-01T06:30:00Z")
    }

    @Test
    fun countdownClampsExpiredAndOverflowAndKeepsTotalHours() {
        assertEquals(0L, policy.remainingMillis(null, 5))
        assertEquals(0L, policy.remainingMillis(Long.MIN_VALUE, Long.MAX_VALUE))
        assertEquals(0L, policy.remainingMillis(5, 5))
        assertEquals(8L, policy.remainingMillis(5, -3))
        assertEquals(Long.MAX_VALUE, policy.remainingMillis(Long.MAX_VALUE, -1))
        assertEquals("00:00", policy.formatCountdown(-1))
        assertEquals("01:02", policy.formatCountdown(62000))
        assertEquals("59:59", policy.formatCountdown(3599999))
        assertEquals("1:00:00", policy.formatCountdown(3600000))
        assertEquals("25:01:02", policy.formatCountdown(90062000))
    }
}
