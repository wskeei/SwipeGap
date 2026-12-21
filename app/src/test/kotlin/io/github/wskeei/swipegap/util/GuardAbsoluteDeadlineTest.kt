package io.github.wskeei.swipegap.util

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GuardAbsoluteDeadlineTest {
    private val now = Instant.parse("2026-12-21T02:00:00Z").toEpochMilli()
    private val east = ZoneId.of("Asia/Shanghai")
    private val ny = ZoneId.of("America/New_York")

    private fun resolve(date: String, time: String, zone: ZoneId = east, current: Long = 0L, offset: ZoneOffset? = null) =
        GuardAbsoluteDeadline.resolve(date, time, zone, offset, now, current)

    @Test fun exactFutureInstantRoundTripsAtMinutePrecision() {
        val chosen = resolve("2028-02-29", "08:07").deadline!!
        assertEquals(Instant.parse("2028-02-29T00:07:00Z").toEpochMilli(), chosen)
        // Permission prompts, device time-zone changes and retries must not rebase this instant.
        assertNull(GuardAbsoluteDeadline.validate(chosen, now + 15_000L, 0L))
        assertEquals(GuardAbsoluteDeadline.Problem.NOT_FUTURE, GuardAbsoluteDeadline.validate(chosen, chosen, 0L))
    }

    @Test fun neverShortensOrRenewsAtSameDeadline() {
        val chosen = resolve("2028-02-29", "08:07").deadline!!
        assertEquals(GuardAbsoluteDeadline.Problem.NOT_LATER, resolve("2028-02-29", "08:07", current = chosen).problem)
        assertEquals(GuardAbsoluteDeadline.Problem.NOT_LATER, GuardAbsoluteDeadline.validate(chosen, now, chosen + 1))
        assertEquals(chosen, resolve("2028-02-29", "08:07", current = chosen - 1).deadline)
        assertEquals(GuardAbsoluteDeadline.Problem.NOT_FUTURE, resolve("2026-12-21", "10:00").problem)
    }

    @Test fun rejectsMalformedDatesAndUnrepresentableInstantsWithoutRollingThemOver() {
        listOf("2027-02-29" to "12:00", "2027-12-01" to "24:00", "2027-12-01" to "9:30",
            "999999999-12-31" to "23:59", "2027-12-01" to "00:60", "2027-13-05" to "15:00").forEach { (d,t) ->
            assertEquals(GuardAbsoluteDeadline.Problem.INVALID, resolve(d, t).problem)
        }
        assertEquals(Instant.parse("+010000-01-01T00:00:00Z").toEpochMilli(),
            resolve("10000-01-01", "00:00", ZoneOffset.UTC).deadline)
    }

    @Test fun dstGapIsRejectedAndOverlapAllowsBothDistinctOccurrences() {
        assertEquals(GuardAbsoluteDeadline.Problem.GAP, resolve("2027-03-14", "02:30", ny).problem)
        val ambiguous = resolve("2027-11-07", "01:30", ny)
        assertNull(ambiguous.deadline)
        assertEquals(GuardAbsoluteDeadline.Problem.AMBIGUOUS, ambiguous.problem)
        assertEquals(2, ambiguous.choices.size)
        for ((offset, instant) in ambiguous.choices) {
            assertEquals(instant, resolve("2027-11-07", "01:30", ny, offset = offset).deadline)
        }
        assertEquals(3_600_000L, ambiguous.choices.last().instant - ambiguous.choices.first().instant)
    }
}
