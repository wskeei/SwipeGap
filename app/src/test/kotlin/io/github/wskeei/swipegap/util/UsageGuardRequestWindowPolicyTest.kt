package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy.AllowedRequestWindow
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy.WindowStatus
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy.WINDOW_MODE_ALWAYS_ALLOW
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy.WINDOW_MODE_ALWAYS_BLOCK
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy.WINDOW_MODE_CUSTOM
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy.isWindowRelaxation
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy.matchesWindow
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy.resolveEffectiveConfig
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class UsageGuardRequestWindowPolicyTest {
    private val monday = LocalDateTime.parse("2026-12-21T00:00")
    private val morning = AllowedRequestWindow("08:00", "10:00", "1")
    private val overnight = AllowedRequestWindow("23:00", "01:00", "7")
    private fun epoch(time: String) = Instant.parse(time).toEpochMilli()

    @Test
    fun normalizesAndRoundTripsOnlyValidWindows() = with(UsageGuardRequestWindowPolicy) {
        val invalid = listOf(
            morning.copy(startTime = "8:00"), morning.copy(endTime = "24:00"),
            morning.copy(endTime = "10:60"), morning.copy(daysOfWeek = "0,8,foo"),
        )
        assertFalse(invalid.any(::isValidWindow))
        assertEquals("", encodeWindows(invalid))
        for (raw in listOf("", "   ", "null", "[{}]", "bad", "[]")) assertTrue(decodeWindows(raw).isEmpty())
        val mixed = morning.copy(daysOfWeek = "7, 1,0,1,8,x")
        val windows = invalid + listOf(overnight, mixed, morning, morning, morning.copy(endTime = "09:00"))
        val expected = listOf(morning.copy(endTime = "09:00"), morning, mixed.copy(daysOfWeek = "1,7"), overnight)
        assertEquals(expected, decodeWindows(encodeWindows(windows)))
        assertEquals(encodeWindows(expected), encodeWindows(windows))
    }

    @Test
    fun weekdayBoundariesAndLastMinute() {
        assertTrue(matchesWindow(morning, monday.plusHours(8)))
        assertFalse(matchesWindow(morning, monday.plusHours(10)))
        assertFalse(matchesWindow(morning, monday.plusDays(1).plusHours(9)))
        assertTrue(matchesWindow(morning.copy(endTime = "23:59"), monday.plusDays(1).minusNanos(1)))
        assertTrue(matchesWindow(morning.copy(endTime = "08:00"), monday))
        assertFalse(matchesWindow(morning.copy(endTime = "08:00"), monday.plusDays(1)))
        assertTrue(matchesWindow(overnight, monday.minusHours(1)))
        assertTrue(matchesWindow(overnight, monday.plusMinutes(59)))
        assertFalse(matchesWindow(overnight, monday.plusHours(1)))
        assertFalse(matchesWindow(overnight, monday.plusHours(23)))
    }

    @Test
    fun modeResolutionAndFirstMatchingWindow() = with(UsageGuardRequestWindowPolicy) {
        val now = epoch("2026-12-21T09:00:00Z")
        fun status(mode: Int, windows: List<AllowedRequestWindow>, defaults: List<AllowedRequestWindow>) =
            evaluate(mode, windows, defaults, now, ZoneOffset.UTC)
        val unrestricted = status(WINDOW_MODE_ALWAYS_ALLOW, listOf(morning), listOf(morning))
        assertEquals(WindowStatus(true, false, false, WINDOW_MODE_ALWAYS_ALLOW, null, emptyList(), null), unrestricted)
        assertEquals(unrestricted, status(WINDOW_MODE_FOLLOW_DEFAULT, listOf(morning), emptyList()))
        val blocked = status(WINDOW_MODE_ALWAYS_BLOCK, listOf(morning), listOf(morning))
        assertEquals(WindowStatus(false, true, true, WINDOW_MODE_ALWAYS_BLOCK, null, emptyList(), null), blocked)
        assertEquals(blocked.copy(effectiveMode = WINDOW_MODE_CUSTOM), status(WINDOW_MODE_CUSTOM, emptyList(), listOf(morning)))
        val windows = listOf(morning.copy(startTime = "09:00"), morning)
        val custom = status(WINDOW_MODE_CUSTOM, windows, emptyList())
        assertEquals(WindowStatus(true, true, false, WINDOW_MODE_CUSTOM, morning, windows.reversed(), null), custom)
        assertEquals(custom, status(99, emptyList(), windows))
        assertEquals(custom, status(WINDOW_MODE_FOLLOW_DEFAULT, emptyList(), windows))
    }

    private fun next(now: String, vararg windows: AllowedRequestWindow, zone: ZoneId = ZoneOffset.UTC): Long? {
        val result = UsageGuardRequestWindowPolicy.evaluate(
            WINDOW_MODE_CUSTOM, windows.toList(), emptyList(), epoch(now), zone,
        )
        assertTrue(result.isRestricted)
        assertFalse(result.isAllowed)
        assertFalse(result.isAlwaysBlocked)
        assertNull(result.activeWindow)
        return result.nextAllowedAtEpochMs
    }

    @Test
    fun earliestStartAcrossDaysAndWeeks() {
        assertEquals(epoch("2026-12-21T08:00:00Z"), next("2026-12-21T01:00:00Z", overnight, morning))
        assertEquals(epoch("2026-12-28T08:00:00Z"), next("2026-12-21T10:00:00Z", morning))
        assertEquals(epoch("2026-12-27T23:00:00Z"), next("2026-12-21T10:00:00Z", morning, overnight))
        assertEquals(epoch("2026-12-21T00:00:00Z"),
            next("2026-12-20T23:59:59Z", morning.copy(endTime = "08:00")))
    }

    @Test
    fun dstGapsAndRepeatedHourUseRealInstants() {
        val zone = ZoneId.of("America/New_York")
        val spring = AllowedRequestWindow("02:30", "03:15", "7")
        assertEquals(epoch("2026-03-08T07:00:00Z"), next("2026-03-08T06:59:00Z", spring, zone = zone))
        val skipped = spring.copy(endTime = "02:45")
        for (beforeGap in listOf("2026-03-08T06:59:00Z", "2026-03-07T17:00:00Z")) {
            assertEquals(epoch("2026-03-15T06:30:00Z"), next(beforeGap, skipped, zone = zone))
        }
        val fall = AllowedRequestWindow("01:15", "01:30", "7")
        assertEquals(epoch("2026-11-01T06:15:00Z"), next("2026-11-01T05:45:00Z", fall, zone = zone))
        assertEquals(epoch("2026-11-01T06:00:00Z"),
            next("2026-11-01T05:45:00Z", fall.copy(startTime = "00:30"), zone = zone))
    }

    @Test
    fun relaxationComparesUnionIncludingSundayWrapAndSingleMinuteDifferences() {
        fun custom(vararg windows: AllowedRequestWindow) =
            resolveEffectiveConfig(WINDOW_MODE_CUSTOM, windows.toList(), emptyList())
        val all = resolveEffectiveConfig(WINDOW_MODE_ALWAYS_ALLOW, emptyList(), emptyList())
        val none = resolveEffectiveConfig(WINDOW_MODE_ALWAYS_BLOCK, emptyList(), emptyList())
        val split = custom(overnight.copy(endTime = "23:59"), morning.copy(startTime = "00:00", endTime = "01:00"))
        assertFalse(isWindowRelaxation(split, custom(overnight)))
        assertFalse(isWindowRelaxation(custom(overnight), split))
        assertFalse(isWindowRelaxation(all, split))
        assertTrue(isWindowRelaxation(split, all))
        assertFalse(isWindowRelaxation(none, custom()))
        assertTrue(isWindowRelaxation(none, split))
        assertFalse(isWindowRelaxation(split, none))
        assertFalse(isWindowRelaxation(custom(morning), custom(morning.copy(startTime = "08:01"))))
        assertTrue(isWindowRelaxation(custom(morning), custom(morning.copy(endTime = "10:01"))))
        assertTrue(isWindowRelaxation(custom(morning), custom(morning.copy(daysOfWeek = "2"))))
        assertFalse(isWindowRelaxation(custom(AllowedRequestWindow("08:00", "08:00")), all))
    }
}
