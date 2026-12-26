package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation.CelebrationTheme
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation.DurationLabels
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation.EmblemKind
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation.MetricKind
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation.ParticleShape
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation.ParticleWave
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

    @Test
    fun daytimeCelebrationGeneratesMultiWaveFullScreenParticlesWithRibbonsAndDepth() {
        val standard = sampleSnapshot(PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END, isMilestone = false)
        val milestone = sampleSnapshot(PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END, isMilestone = true)
        val resisted = sampleSnapshot(PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED)

        assertTrue(PositiveReinforcementPresentation.particleCount(milestone) > PositiveReinforcementPresentation.particleCount(standard))
        assertTrue(PositiveReinforcementPresentation.particleCount(standard) > PositiveReinforcementPresentation.particleCount(resisted))
        assertTrue(
            PositiveReinforcementPresentation.particleAnimationDurationMs(milestone) >
                PositiveReinforcementPresentation.particleAnimationDurationMs(standard),
        )

        val particles = PositiveReinforcementPresentation.generateParticles(
            seed = 777L,
            count = PositiveReinforcementPresentation.particleCount(milestone),
            calmStarlight = false,
            isMilestone = true,
        )
        val waves = particles.map { it.wave }.toSet()
        assertTrue(ParticleWave.CENTER_BURST in waves)
        assertTrue(ParticleWave.LEFT_CANNON in waves)
        assertTrue(ParticleWave.RIGHT_CANNON in waves)
        assertTrue(ParticleWave.SECONDARY_BURST in waves)
        assertTrue(ParticleWave.TOP_SHOWER in waves)
        assertFalse(ParticleWave.CALM_STARLIGHT in waves)

        // Multi-wave staggered launch timings, curling ribbons, and foreground/background depth
        assertTrue(particles.any { it.shape == ParticleShape.RIBBON })
        assertTrue(particles.any { it.shape == ParticleShape.FOIL })
        assertTrue(particles.any { it.foreground })
        assertTrue(particles.any { !it.foreground })
        val minDelay = particles.minOf { it.delayFraction }
        val maxDelay = particles.maxOf { it.delayFraction }
        assertTrue("expected staggered multi-wave delays, got $minDelay..$maxDelay", maxDelay - minDelay >= 0.25f)
    }

    @Test
    fun fullScreenPhysicsSpansEntireViewportAcrossTime() {
        val particles = PositiveReinforcementPresentation.generateParticles(
            seed = 2026L,
            count = 112,
            calmStarlight = false,
            isMilestone = false,
        )
        val width = 1080f
        val height = 2400f
        val density = 3f

        var hitLeft = false
        var hitCenterX = false
        var hitRight = false
        var hitTop = false
        var hitMiddleY = false
        var hitBottom = false

        for (step in 1..19) {
            val progress = step / 20f
            for (p in particles) {
                val sample = PositiveReinforcementPresentation.sampleParticle(
                    particle = p,
                    globalProgress = progress,
                    widthPx = width,
                    heightPx = height,
                    density = density,
                ) ?: continue
                assertTrue(sample.x.isFinite())
                assertTrue(sample.y.isFinite())
                assertTrue(sample.alpha in 0f..1f)
                assertTrue(sample.tumbleCos in -1.001f..1.001f)
                if (sample.x in 0f..(width * 0.30f)) hitLeft = true
                if (sample.x in (width * 0.35f)..(width * 0.65f)) hitCenterX = true
                if (sample.x in (width * 0.70f)..width) hitRight = true
                if (sample.y in 0f..(height * 0.30f)) hitTop = true
                if (sample.y in (height * 0.35f)..(height * 0.65f)) hitMiddleY = true
                if (sample.y in (height * 0.70f)..height) hitBottom = true
            }
        }
        assertTrue("particles should reach left third", hitLeft)
        assertTrue("particles should reach center third", hitCenterX)
        assertTrue("particles should reach right third", hitRight)
        assertTrue("particles should reach top third", hitTop)
        assertTrue("particles should reach middle third", hitMiddleY)
        assertTrue("particles should reach bottom third", hitBottom)

        // Invalid viewport / out-of-window returns null safely
        val first = particles.first()
        assertEquals(null, PositiveReinforcementPresentation.sampleParticle(first, 0f, width, height, density))
        assertEquals(null, PositiveReinforcementPresentation.sampleParticle(first, 1f, width, height, density))
        assertEquals(null, PositiveReinforcementPresentation.sampleParticle(first, 0.5f, 0f, height, density))
        assertEquals(null, PositiveReinforcementPresentation.sampleParticle(first, 0.5f, width, height, 0f))
    }

    @Test
    fun sleepStarlightOnlyUsesCalmFullScreenWaveAndDriftsUpward() {
        val particles = PositiveReinforcementPresentation.generateParticles(
            seed = 99L,
            count = 56,
            calmStarlight = true,
        )
        assertTrue(particles.all { it.wave == ParticleWave.CALM_STARLIGHT })
        val p = particles.first()
        val early = PositiveReinforcementPresentation.sampleParticle(
            particle = p,
            globalProgress = p.delayFraction + p.durationFraction * 0.2f,
            widthPx = 1080f,
            heightPx = 2400f,
            density = 3f,
        )
        val late = PositiveReinforcementPresentation.sampleParticle(
            particle = p,
            globalProgress = p.delayFraction + p.durationFraction * 0.8f,
            widthPx = 1080f,
            heightPx = 2400f,
            density = 3f,
        )
        assertTrue("expected valid starlight samples", early != null && late != null)
        assertTrue("expected calm starlight to drift gently upward", late!!.y < early!!.y)
    }
}
