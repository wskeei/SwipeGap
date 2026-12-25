package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation.CelebrationTheme
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation.DurationLabels
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation.EmblemKind
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation.MetricKind
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.HapticTier
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.Snapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PositiveReinforcementPresentationTest {
    private val labels = DurationLabels(
        seconds = { "${it}s" },
        minutes = { "${it}m" },
        hours = { "${it}h" },
        hoursMinutes = { h, m -> "${h}h ${m}m" },
        zero = "0m",
    )

    private fun sampleSnapshot(
        eventType: Int,
        isMilestone: Boolean = false,
        usedMs: Long = 0L,
        savedMs: Long = 0L,
        plannedMs: Long = 0L,
        totalSavedMs: Long = savedMs,
    ) = Snapshot(
        eventType = eventType,
        targetKey = "target",
        targetLabel = "Sample",
        usedDurationMs = usedMs,
        savedDurationMs = savedMs,
        plannedDurationMs = plannedMs,
        totalSuccessCount = if (isMilestone) 10 else 4,
        todaySuccessCount = 2,
        typeSuccessCount = 3,
        streakDays = if (isMilestone) 7 else 3,
        totalSavedDurationMs = totalSavedMs,
        isMilestone = isMilestone,
        hapticTier = if (eventType == PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED) {
            HapticTier.CALM_SETTLE
        } else if (isMilestone) {
            HapticTier.MILESTONE_FANFARE
        } else {
            HapticTier.CELEBRATION_CHIME
        },
        occurredAt = 1_700_000_000_000L,
    )

    @Test
    fun sleepModeAlwaysUsesIndigoMoonAndCalmStarlightEvenOnMilestone() {
        val snapshot = sampleSnapshot(
            eventType = PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED,
            isMilestone = true,
            plannedMs = 8L * 60L * 60_000L,
        )
        assertEquals(CelebrationTheme.INDIGO_SLEEP, PositiveReinforcementPresentation.resolveTheme(snapshot))
        assertEquals(EmblemKind.MOON_STARS, PositiveReinforcementPresentation.resolveEmblem(snapshot))
        assertTrue(PositiveReinforcementPresentation.isCalmStarlight(snapshot))
        val metrics = PositiveReinforcementPresentation.resolveMetrics(snapshot)
        assertEquals(listOf(MetricKind.PLANNED), metrics.map { it.kind })
    }

    @Test
    fun earlyExitShowsUsedSavedAndCumulativeSavedMetrics() {
        val snapshot = sampleSnapshot(
            eventType = PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT,
            usedMs = 4L * 60_000L,
            savedMs = 11L * 60_000L,
            plannedMs = 15L * 60_000L,
            totalSavedMs = 45L * 60_000L,
        )
        assertEquals(CelebrationTheme.EMERALD_WIN, PositiveReinforcementPresentation.resolveTheme(snapshot))
        assertEquals(EmblemKind.CHECK_SPARK, PositiveReinforcementPresentation.resolveEmblem(snapshot))
        assertFalse(PositiveReinforcementPresentation.isCalmStarlight(snapshot))
        val metrics = PositiveReinforcementPresentation.resolveMetrics(snapshot)
        assertEquals(listOf(MetricKind.USED, MetricKind.SAVED, MetricKind.TOTAL_SAVED), metrics.map { it.kind })
        assertTrue(metrics[1].emphasize)
    }

    @Test
    fun milestoneUpgradesDaytimeEventsToGoldTrophyAndLongerDismiss() {
        val standard = sampleSnapshot(PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END, isMilestone = false)
        val milestone = sampleSnapshot(PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END, isMilestone = true)
        assertEquals(CelebrationTheme.GOLD_MILESTONE, PositiveReinforcementPresentation.resolveTheme(milestone))
        assertEquals(EmblemKind.TROPHY_STAR, PositiveReinforcementPresentation.resolveEmblem(milestone))
        assertTrue(
            PositiveReinforcementPresentation.autoDismissDurationMs(milestone) >
                PositiveReinforcementPresentation.autoDismissDurationMs(standard),
        )
    }

    @Test
    fun focusStartAndCompletionUseSkyFocusThemeAndTargetMetrics() {
        val started = sampleSnapshot(
            eventType = PositiveReinforcementEvent.TYPE_FOCUS_MODE_ENTERED,
            plannedMs = 45L * 60_000L,
        )
        val completed = sampleSnapshot(
            eventType = PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED,
            usedMs = 45L * 60_000L,
            plannedMs = 45L * 60_000L,
        )
        assertEquals(CelebrationTheme.SKY_FOCUS, PositiveReinforcementPresentation.resolveTheme(started))
        assertEquals(EmblemKind.FOCUS_BOLT, PositiveReinforcementPresentation.resolveEmblem(started))
        assertEquals(listOf(MetricKind.PLANNED), PositiveReinforcementPresentation.resolveMetrics(started).map { it.kind })
        assertEquals(listOf(MetricKind.FOCUSED), PositiveReinforcementPresentation.resolveMetrics(completed).map { it.kind })
    }

    @Test
    fun formatDurationHandlesZeroSecondsMinutesAndHours() {
        assertEquals("0m", PositiveReinforcementPresentation.formatDuration(0L, labels))
        assertEquals("0m", PositiveReinforcementPresentation.formatDuration(-5_000L, labels))
        assertEquals("1s", PositiveReinforcementPresentation.formatDuration(400L, labels))
        assertEquals("42s", PositiveReinforcementPresentation.formatDuration(42_000L, labels))
        assertEquals("5m", PositiveReinforcementPresentation.formatDuration(5L * 60_000L, labels))
        assertEquals("2h", PositiveReinforcementPresentation.formatDuration(2L * 60L * 60_000L, labels))
        assertEquals("1h 25m", PositiveReinforcementPresentation.formatDuration(85L * 60_000L, labels))
    }

    @Test
    fun particleGenerationIsDeterministicForSameSeed() {
        val a = PositiveReinforcementPresentation.generateParticles(seed = 42L, count = 24, calmStarlight = false)
        val b = PositiveReinforcementPresentation.generateParticles(seed = 42L, count = 24, calmStarlight = false)
        assertEquals(24, a.size)
        assertEquals(a, b)
        assertTrue(PositiveReinforcementPresentation.generateParticles(seed = 42L, count = 0, calmStarlight = true).isEmpty())
    }
}
