package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.util.WidgetRhythmPolicy.HourlyRhythmInput
import io.github.wskeei.swipegap.util.WidgetRhythmPolicy.RhythmBarKind
import io.github.wskeei.swipegap.util.WidgetRhythmPolicy.RhythmHighlightKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetRhythmPolicyTest {
    @Test
    fun fillsHoursAndMergesDuplicateBucketsWithoutOverflow() {
        val slots = WidgetRhythmPolicy.buildHourlySlots(listOf(
            HourlyRhythmInput(-1, 60, 0, 0, 0),
            HourlyRhythmInput(24, 0, 60, 0, 0),
            HourlyRhythmInput(0, -1, 0, -1, 0),
            HourlyRhythmInput(1, 30, 0, 0, 0),
            HourlyRhythmInput(2, 0, 10, 0, 0),
            HourlyRhythmInput(3, 0, 0, 1, 0),
            HourlyRhythmInput(4, 0, 0, 0, 1),
            HourlyRhythmInput(23, Int.MAX_VALUE, 0, 0, 0),
            HourlyRhythmInput(23, Int.MAX_VALUE, 5, 0, 0),
        ))
        assertEquals((0..23).toList(), slots.map { it.hour })
        assertEquals(RhythmBarKind.entries.toList(), slots.take(5).map { it.kind })
        assertEquals(0f, slots[0].intensity)
        assertEquals(.5f, slots[1].intensity)
        assertEquals(RhythmBarKind.PROTECTED_MIX, slots.last().kind)
        assertEquals(1f, slots.last().intensity)
        assertTrue(slots.all { it.intensity in 0f..1f })
    }

    @Test
    fun highlightsAndFormatsUsingSharedRatio() {
        fun metrics(saved: Long = 0, ratio: Boolean = false, wins: Int = 0, focus: Long = 0) =
            WidgetRhythmPolicy.summarize(
                emptyList(), if (ratio) listOf(UsageRequestRhythmPolicy.Sample(60_000, 2)) else emptyList(),
                wins, saved, focus, -1, -1,
            )
        val empty = metrics()
        assertEquals(24, empty.slots.size)
        assertTrue(empty.slots.all { it.kind == RhythmBarKind.EMPTY })
        assertNull(empty.formattedUsageRatio)
        assertEquals(0, empty.interruptionCount)
        assertEquals(0, empty.usageMinutes)
        assertEquals(RhythmHighlightKind.QUIET_DAY, empty.highlightKind)
        assertEquals(RhythmHighlightKind.FOCUS_TIME, metrics(focus = 60_000).highlightKind)
        assertEquals(Int.MAX_VALUE, metrics(focus = Long.MAX_VALUE).focusMinutes)
        assertEquals(RhythmHighlightKind.VOLUNTARY_WINS, metrics(wins = 1).highlightKind)
        assertEquals(RhythmHighlightKind.USAGE_RATIO, metrics(ratio = true).highlightKind)
        val saved = metrics(1, true, 2)
        assertEquals(RhythmHighlightKind.SAVED_TIME, saved.highlightKind)
        assertEquals(0.5, saved.averageUsageRatio)
        assertEquals("0.5", saved.formattedUsageRatio)
    }
}
