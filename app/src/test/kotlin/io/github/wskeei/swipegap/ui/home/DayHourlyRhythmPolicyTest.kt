package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.SleepEstimateDay
import io.github.wskeei.swipegap.data.SleepEstimateSource
import io.github.wskeei.swipegap.util.AttentionRiverPolicy
import io.github.wskeei.swipegap.util.AttentionRiverPolicy.RiverInputEvent
import io.github.wskeei.swipegap.util.AttentionRiverPolicy.RiverKind
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DayHourlyRhythmPolicyTest {
    private val date = LocalDate.of(2026, 1, 15)
    private val midnight = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    private val minute = 60_000L

    private fun event(
        id: String,
        kind: RiverKind,
        start: Int,
        end: Int = start,
        target: String = "app:a",
        count: Int = 1,
    ) = RiverInputEvent(
        id, kind, midnight + start * minute, midnight + end * minute,
        label = "Example · Window", targetKey = target, count = count,
    )

    private fun model(vararg events: RiverInputEvent) = DayHourlyRhythmPolicy.build(
        AttentionRiverPolicy.buildDayRiver(date, ZoneOffset.UTC, events.toList()),
    )

    @Test
    fun emptyDayHasAllSlotsButNoSpotlight() {
        val day = model()
        assertEquals((0..23).toList(), day.hours.map { it.hour })
        assertFalse(day.hasAnyData)
        assertEquals(R.string.analytics_day_rhythm_empty_hint, day.emptyActivityHintRes)
        assertNull(day.peakHour)
    }

    @Test
    fun overnightSleepClipsAtMidnightAndStaysOffActivityTrack() {
        val day = model(
            event("night", RiverKind.SLEEP, -25, 435),
            event("wake", RiverKind.WAKE_ESTIMATE, 435),
            event("bed", RiverKind.PRE_SLEEP, 1380),
        )
        assertTrue(day.hasAnyData)
        assertFalse(day.hasAnyNonSleepActivity)
        assertEquals(435 * minute, day.sleepSpans.single().durationMs)
        assertEquals(435 * minute, day.hours.sumOf { it.sleepMs })
        assertEquals(15 * minute, day.hours[7].sleepMs)
        assertEquals("07:15", day.wakeClockLabel)
        assertEquals("23:00", day.bedtimeClockLabel)
        assertNull(day.peakHour)
    }

    @Test
    fun previousNightCaptionUsesFullEstimateWhileBandAndBucketsStayClipped() {
        val snapshot = AttentionRiverPolicy.buildDayRiver(
            date, ZoneOffset.UTC, listOf(event("night", RiverKind.SLEEP, -25, 435)),
        )
        val estimate = SleepEstimateDay(
            wakeDate = date,
            bedtime = Instant.ofEpochMilli(midnight - 25 * minute),
            wakeTime = Instant.ofEpochMilli(midnight + 435 * minute),
            source = SleepEstimateSource.AUTOMATIC,
            zoneId = ZoneOffset.UTC,
        )
        val day = DayHourlyRhythmPolicy.build(snapshot, estimate)
        assertEquals(460 * minute, day.totalSleepMs)
        assertEquals(R.string.analytics_day_rhythm_adjust_hint, day.emptyActivityHintRes)
        assertEquals("23:35", day.bedtimeClockLabel)
        assertEquals("07:15", day.wakeClockLabel)
        assertEquals(R.string.analytics_day_sleep_band_previous_night, day.sleepCaptionRes)
        assertEquals(0f, day.sleepSpans.single().startFraction, 0f)
        assertEquals(435 * minute, day.hours.sumOf { it.sleepMs })

        val fallback = DayHourlyRhythmPolicy.build(snapshot, estimate.copy(wakeDate = date.minusDays(1)))
        assertEquals(435 * minute, fallback.totalSleepMs)
        assertEquals(R.string.analytics_day_rhythm_empty_hint, fallback.emptyActivityHintRes)
        assertEquals("00:00", fallback.bedtimeClockLabel)
        assertEquals(R.string.analytics_day_sleep_band_span, fallback.sleepCaptionRes)
    }

    @Test
    fun manualBedtimeAfterMidnightOverridesMarkersWithoutPreviousNightLabel() {
        val snapshot = AttentionRiverPolicy.buildDayRiver(
            date, ZoneOffset.UTC, listOf(
                event("night", RiverKind.SLEEP, 30, 435),
                event("bed", RiverKind.PRE_SLEEP, 1380),
            ),
        )
        val estimate = SleepEstimateDay(
            wakeDate = date,
            bedtime = Instant.ofEpochMilli(midnight + 30 * minute),
            wakeTime = Instant.ofEpochMilli(midnight + 435 * minute),
            source = SleepEstimateSource.MANUAL,
            zoneId = ZoneOffset.UTC,
        )
        val day = DayHourlyRhythmPolicy.build(snapshot, estimate)
        assertEquals(405 * minute, day.totalSleepMs)
        assertEquals("00:30", day.bedtimeClockLabel)
        assertEquals("07:15", day.wakeClockLabel)
        assertEquals(R.string.analytics_day_sleep_band_span, day.sleepCaptionRes)
    }

    @Test
    fun overlappingFocusAndGroupedWindowsSplitAtExactHourEdges() {
        val day = model(
            event("deep", RiverKind.DEEP_FOCUS, 580, 610),
            event("focus", RiverKind.FOCUS, 550, 600),
            event("blocker_a", RiverKind.ENTERTAINMENT, 625, 665, "group:1"),
            event("blocker_b", RiverKind.MANAGED_USAGE, 666, 670, "group:1"),
            event("blocker_c", RiverKind.SOCIAL, 670, 675, "group:2"),
        )
        assertEquals(50 * minute, day.hours[9].focusMs)
        assertEquals(10 * minute, day.hours[10].focusMs)
        assertEquals(35 * minute, day.hours[10].managedMs)
        assertEquals(14 * minute, day.hours[11].managedMs)
        val groups = day.hours[11].groupedEvents
        assertEquals(listOf(2, 1), groups.map { it.count })
        assertEquals(9 * minute, groups.first().durationMs)
        assertEquals("Example", groups.first().label)
        assertEquals(9, day.peakHour)
    }

    @Test
    fun rapidReopensAndSplitGrantsCountOnceEachWithoutSwallowingWindowUsage() {
        val hour = model(
            event("req_mark_1", RiverKind.USAGE_REQUEST, 720),
            event("usage_1_720", RiverKind.MANAGED_USAGE, 720, 721),
            event("req_mark_2", RiverKind.USAGE_REQUEST, 722),
            event("usage_2_722", RiverKind.SOCIAL, 722, 723),
            event("usage_2_723", RiverKind.SOCIAL, 723, 725),
            event("blocker_a", RiverKind.ENTERTAINMENT, 725, 726),
        ).hours[12]
        assertEquals(2, hour.requestCount)
        assertEquals(3, hour.groupedEvents.single().count)
        assertEquals(5 * minute, hour.managedMs)
        assertEquals(hour.managedMs, hour.groupedEvents.single().durationMs)
        assertEquals("usage_2_723", hour.groupedEvents.single().representative.id)
    }

    @Test
    fun simultaneousBurstsKeepSeparateOutcomesAndExcludeNextMidnight() {
        val day = model(
            event("a", RiverKind.INTERCEPTION, 659),
            event("b", RiverKind.INTERCEPTION, 660, count = 3),
            event("c", RiverKind.INTERCEPTION, 660),
            event("cancel", RiverKind.VOLUNTARY_WIN, 660),
            event("early", RiverKind.VOLUNTARY_WIN, 661).copy(endedEarly = true, savedDurationMs = minute),
            event("next", RiverKind.INTERCEPTION, 1440),
        )
        val hour = day.hours[11]
        assertEquals(5, day.totalInterceptions)
        assertEquals(2, day.totalRestraints)
        assertEquals(4, hour.interceptionCount)
        assertEquals(listOf(4, 2), hour.groupedEvents.map { it.count })
        assertTrue(hour.hasEventMarkers)
        assertFalse(hour.hasBar)
        assertEquals(11, day.peakHour)
    }

    @Test
    fun daylightSavingsUsesElapsedSlotsAndDistinctRepeatedHours() {
        val zone = ZoneId.of("America/New_York")
        val shortDate = LocalDate.of(2026, 3, 8)
        val start = shortDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val focus = RiverInputEvent("focus", RiverKind.FOCUS, start + 120 * minute,
            start + 180 * minute, label = "Focus")
        val short = DayHourlyRhythmPolicy.build(AttentionRiverPolicy.buildDayRiver(shortDate, zone, listOf(focus)))
        assertEquals(23, short.hours.size)
        assertEquals("03:00", short.hours[2].startClock)
        assertEquals(60 * minute, short.hours[2].focusMs)
        assertEquals(2, DayHourlyRhythmPolicy.hourAtX(25f, 230f, short.hours))

        val longDate = LocalDate.of(2026, 11, 1)
        val fallStart = longDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val repeated = RiverInputEvent("focus", RiverKind.FOCUS, fallStart + 60 * minute,
            fallStart + 180 * minute, label = "Focus")
        val long = DayHourlyRhythmPolicy.build(AttentionRiverPolicy.buildDayRiver(longDate, zone, listOf(repeated)))
        assertEquals(25, long.hours.size)
        assertEquals("01:00", long.hours[1].startClock)
        assertEquals("01:00", long.hours[2].startClock)
        assertTrue(long.hours[1].rangeLabel != long.hours[2].rangeLabel)
        assertEquals(60 * minute, long.hours[1].focusMs)
        assertEquals(60 * minute, long.hours[2].focusMs)
        assertEquals(24, DayHourlyRhythmPolicy.hourAtX(250f, 250f, long.hours))
    }

    @Test
    fun overlappingDetailsUseUnionAndDoNotScaleObservedDurations() {
        val day = model(
            event("focus", RiverKind.FOCUS, 600, 660),
            event("usage_1_a", RiverKind.MANAGED_USAGE, 610, 650),
            event("usage_2_b", RiverKind.MANAGED_USAGE, 630, 660),
        )
        val hour = day.hours[10]
        assertEquals(60 * minute, hour.focusMs)
        assertEquals(50 * minute, hour.managedMs)
        assertEquals(50 * minute, hour.groupedEvents.first { it.key.startsWith("managed|") }.durationMs)
    }

    @Test
    fun scrubClampsAtEdgesAndRepeatedTapClearsSelection() {
        with(DayHourlyRhythmPolicy) {
            assertEquals(0, hourAtX(-1f, 240f))
            assertEquals(0, hourAtX(0f, 0f))
            assertEquals(10, hourAtX(109.9f, 240f))
            assertEquals(11, hourAtX(110f, 240f))
            assertEquals(23, hourAtX(240f, 240f))
            assertEquals(23, hourAtX(300f, 240f))
            assertEquals(11, toggleHour(null, 11))
            assertEquals(12, toggleHour(11, 12))
            assertNull(toggleHour(12, 12))
        }
    }
}
