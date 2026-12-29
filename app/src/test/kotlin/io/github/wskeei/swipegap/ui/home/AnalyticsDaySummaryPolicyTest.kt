package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.util.AttentionRiverPolicy
import io.github.wskeei.swipegap.util.AttentionRiverPolicy.RiverKind
import io.github.wskeei.swipegap.util.AttentionRiverPolicy.RiverSegment
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsDaySummaryPolicyTest {

    @Test
    fun summarizesOverviewAndRanksTopDistractionsAcrossUsageGuardAndAppBlocker() {
        val date = LocalDate.of(2026, 12, 29)
        val dayStart = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val dayEnd = date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        val snapshot = AttentionRiverPolicy.AttentionRiverSnapshot(
            date = date,
            zoneId = ZoneOffset.UTC,
            dayStartAt = dayStart,
            dayEndAt = dayEnd,
            segments = listOf(
                RiverSegment(
                    id = "focus_1",
                    kind = RiverKind.DEEP_FOCUS,
                    startAt = dayStart + 3600_000L,
                    endAt = dayStart + 7200_000L,
                    startFraction = 0.04f,
                    endFraction = 0.08f,
                    label = "Deep Work",
                    durationMs = 3_600_000L,
                ),
                RiverSegment(
                    id = "res_1",
                    kind = RiverKind.VOLUNTARY_WIN,
                    startAt = dayStart + 8000_000L,
                    endAt = dayStart + 8000_000L,
                    startFraction = 0.1f,
                    endFraction = 0.1f,
                    label = "Video App",
                    targetKey = "com.video",
                    durationMs = 0L,
                    savedDurationMs = 600_000L,
                    endedEarly = true,
                ),
                RiverSegment(
                    id = "req_mark_1",
                    kind = RiverKind.USAGE_REQUEST,
                    startAt = dayStart + 9000_000L,
                    endAt = dayStart + 9000_000L,
                    startFraction = 0.12f,
                    endFraction = 0.12f,
                    label = "Video App",
                    targetKey = "com.video",
                    durationMs = 0L,
                ),
                RiverSegment(
                    id = "usage_1_9000000",
                    kind = RiverKind.ENTERTAINMENT,
                    startAt = dayStart + 9000_000L,
                    endAt = dayStart + 9600_000L,
                    startFraction = 0.12f,
                    endFraction = 0.13f,
                    label = "Video App",
                    targetKey = "com.video",
                    durationMs = 600_000L,
                ),
                RiverSegment(
                    id = "int_1",
                    kind = RiverKind.INTERCEPTION,
                    startAt = dayStart + 10000_000L,
                    endAt = dayStart + 10000_000L,
                    startFraction = 0.14f,
                    endFraction = 0.14f,
                    label = "Video App",
                    targetKey = "com.video",
                    durationMs = 0L,
                ),
                RiverSegment(
                    id = "blocker_1",
                    kind = RiverKind.ENTERTAINMENT,
                    startAt = dayStart + 11000_000L,
                    endAt = dayStart + 12200_000L,
                    startFraction = 0.16f,
                    endFraction = 0.18f,
                    label = "Short Video Group",
                    targetKey = "group:1",
                    windowTargets = listOf("group:1"),
                    durationMs = 1_200_000L,
                ),
                RiverSegment(
                    id = "int_2",
                    kind = RiverKind.INTERCEPTION,
                    startAt = dayStart + 13000_000L,
                    endAt = dayStart + 13000_000L,
                    startFraction = 0.2f,
                    endFraction = 0.2f,
                    label = "Web",
                    targetKey = "url:1",
                    durationMs = 0L,
                ),
            ),
            blankGaps = emptyList(),
            totalFocusMs = 3_600_000L,
            totalDeepFocusMs = 3_600_000L,
            totalEntertainmentMs = 1_800_000L,
            totalSocialMs = 0L,
            totalManagedUsageMs = 0L,
            totalSleepMs = 28_800_000L,
            totalRequestCount = 1,
            totalInterceptionCount = 2,
            totalVoluntaryWinCount = 1,
            coveredMs = 34_200_000L,
            unrecordedMs = 52_200_000L,
        )

        val overview = AnalyticsDaySummaryPolicy.summarizeOverview(snapshot)
        assertEquals(3_600_000L, overview.focusDurationMs)
        assertEquals(1, overview.restraintCount)
        assertEquals(600_000L, overview.savedDurationMs)
        // 1 request + 2 interceptions + 1 app-blocker window = 4 (usage_ span does not double-count req_mark_)
        assertEquals(4, overview.managedInteractionCount)

        val top = AnalyticsDaySummaryPolicy.topDistractions(snapshot, limit = 3)
        assertEquals(3, top.size)
        assertEquals("Video App", top[0].label)
        assertEquals(2, top[0].interactionCount)
        assertEquals(600_000L, top[0].durationMs)
        assertFalse(top[0].isAppBlocker)

        assertEquals("Short Video Group", top[1].label)
        assertEquals(1, top[1].interactionCount)
        assertEquals(1_200_000L, top[1].durationMs)
        assertTrue(top[1].isAppBlocker)

        assertEquals("Web", top[2].label)
        assertTrue(top[2].isInterceptionOnly)
    }
}
