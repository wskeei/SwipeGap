package io.github.wskeei.swipegap.ui.style

import io.github.wskeei.swipegap.ui.style.SwipeGapHapticPolicy.EnvelopeLimits
import io.github.wskeei.swipegap.ui.style.SwipeGapHapticPolicy.HapticEffect
import io.github.wskeei.swipegap.ui.style.SwipeGapHapticPolicy.HapticPrimitive
import io.github.wskeei.swipegap.ui.style.SwipeGapHapticPolicy.HardwareTier
import io.github.wskeei.swipegap.ui.style.SwipeGapHapticPolicy.RenderStrategy
import io.github.wskeei.swipegap.ui.style.SwipeGapHapticPolicy.ScrubDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeGapHapticsPolicyTest {
    @Test
    fun systemGateSelectsOnlyTheApplicableSetting() {
        for (sdk in 26..37) {
            assertEquals(sdk >= 33, SwipeGapHapticPolicy.touchEnabled(sdk, 1, 0))
            assertEquals(sdk < 33, SwipeGapHapticPolicy.touchEnabled(sdk, 0, 1))
            assertTrue(SwipeGapHapticPolicy.touchEnabled(sdk, null, null))
            assertTrue(!SwipeGapHapticPolicy.touchEnabled(sdk, 0, 0))
        }
    }

    @Test
    fun microFallbackAndCadenceRespectExactBoundaries() {
        for (sdk in 26..37) {
            assertEquals(sdk >= 29, SwipeGapHapticPolicy.preferPredefined(sdk, HapticEffect.SCRUB_TICK_FAST))
            assertTrue(!SwipeGapHapticPolicy.preferPredefined(sdk, HapticEffect.POSITIVE_CALM_SETTLE))
        }
        assertEquals(ScrubDecision.DROP, SwipeGapHapticPolicy.evaluateScrubCadence(123, 100))
        assertEquals(ScrubDecision.FAST_TICK, SwipeGapHapticPolicy.evaluateScrubCadence(124, 100))
        assertEquals(ScrubDecision.FAST_TICK, SwipeGapHapticPolicy.evaluateScrubCadence(158, 100))
        assertEquals(ScrubDecision.CRISP_DETENT, SwipeGapHapticPolicy.evaluateScrubCadence(159, 100))
    }

    @Test
    fun lockAndSettleHaveDistinctMotorSignatures() {
        val engage = SwipeGapHapticPolicy.onsetSteps(HapticEffect.LOCK_ENGAGE)
        val release = SwipeGapHapticPolicy.onsetSteps(HapticEffect.LOCK_UNLOCK)
        assertEquals(HapticPrimitive.THUD, engage.last().primitive)
        assertEquals(HapticPrimitive.TICK, release.last().primitive)
        assertTrue(engage.last().scale > release.last().scale)
        assertTrue(SwipeGapHapticPolicy.onsetSteps(HapticEffect.SHEET_SETTLE).single().scale <
            SwipeGapHapticPolicy.onsetSteps(HapticEffect.BOUNDARY).single().scale)
        assertEquals(HapticPrimitive.QUICK_RISE, SwipeGapHapticPolicy.onsetSteps(HapticEffect.TOGGLE_ON).first().primitive)
    }

    @Test
    fun primitiveSupportRequiresAndroid12AndNewer() {
        assertTrue(!SwipeGapHapticPolicy.supportsReliablePrimitiveQuery(30))
        assertTrue(SwipeGapHapticPolicy.supportsReliablePrimitiveQuery(31))
        assertTrue(SwipeGapHapticPolicy.supportsReliablePrimitiveQuery(36))
    }

    @Test
    fun scrubAndOtherTransientCuesDoNotPreemptRewardButNextRewardCanPlay() {
        val protectedUntil = 1000L + SwipeGapHapticPolicy.positiveFeedbackProtectionMs(
            HapticEffect.POSITIVE_CALM_SETTLE,
        )
        assertTrue(SwipeGapHapticPolicy.shouldSuppressInteraction(HapticEffect.SCRUB_TICK_FAST, 1010L, protectedUntil))
        assertTrue(SwipeGapHapticPolicy.shouldSuppressInteraction(HapticEffect.OVERLAY_INTERRUPT, 1100L, protectedUntil))
        assertTrue(!SwipeGapHapticPolicy.shouldSuppressInteraction(HapticEffect.SEGMENT_TICK, protectedUntil, protectedUntil))
        assertTrue(!SwipeGapHapticPolicy.shouldSuppressInteraction(HapticEffect.POSITIVE_CELEBRATION_CHIME, 1050L, protectedUntil))
    }


    @Test
    fun allEffectsDefineValidOnsetStepsWaveformsAndStrategies() {
        val allPrimitives = HapticPrimitive.entries.toSet()
        for (effect in HapticEffect.entries) {
            val onset = SwipeGapHapticPolicy.onsetSteps(effect)
            assertTrue("onsetSteps empty for $effect", onset.isNotEmpty())
            assertEquals("first onset must be 0ms for $effect", 0, onset.first().onsetMs)
            var previousOnset = -1
            for (step in onset) {
                assertTrue("scale out of range for $effect", step.scale in 0.1f..1.0f)
                assertTrue("non-monotonic onset for $effect", step.onsetMs >= previousOnset)
                previousOnset = step.onsetMs
            }

            val pauses = SwipeGapHapticPolicy.resolveCompositionSteps(onset, allPrimitives)
            assertNotNull("pause steps missing for $effect", pauses)
            assertEquals("first pause must be 0ms for $effect", 0, pauses!!.first().pauseMs)
            assertTrue("negative pause for $effect", pauses.all { it.pauseMs >= 0 })

            val wave = SwipeGapHapticPolicy.waveformSpec(effect)
            assertEquals("waveform length mismatch for $effect", wave.timings.size, wave.amplitudes.size)
            assertTrue("waveform too short for $effect", wave.timings.size >= 2)
            assertTrue("fallback timings too short for $effect", wave.fallbackTimings.size >= 2)
            assertTrue("waveform amplitude out of bounds for $effect", wave.amplitudes.all { it in 0..255 })
            assertTrue("waveform timings negative for $effect", wave.timings.all { it >= 0L })

            if (SwipeGapHapticPolicy.renderStrategy(effect) == RenderStrategy.ENVELOPE_FIRST) {
                val env = SwipeGapHapticPolicy.envelopeSpec(effect)
                assertNotNull("ENVELOPE_FIRST effect $effect must provide EnvelopeSpec", env)
                assertTrue("initialSharpness out of bounds for $effect", env!!.initialSharpness in 0f..1f)
                assertTrue("envelope must end at 0 intensity to prevent motor ring for $effect", env.points.last().intensity == 0f)
                for (pt in env.points) {
                    assertTrue("intensity out of bounds for $effect", pt.intensity in 0f..1f)
                    assertTrue("sharpness out of bounds for $effect", pt.sharpness in 0f..1f)
                    assertTrue("point duration must be positive for $effect", pt.durationMs > 0L)
                }
            }
        }
    }

    @Test
    fun partialPrimitiveSupportSubstitutesGracefullyInsteadOfDroppingComposition() {
        val clickOnly = setOf(HapticPrimitive.CLICK)
        val tickOnly = setOf(HapticPrimitive.TICK)
        for (effect in HapticEffect.entries) {
            val onset = SwipeGapHapticPolicy.onsetSteps(effect)
            val fromClick = SwipeGapHapticPolicy.resolveCompositionSteps(onset, clickOnly)
            assertNotNull("click-only fallback failed for $effect", fromClick)
            assertTrue("all resolved primitives must be supported (clickOnly) for $effect", fromClick!!.all { it.primitive in clickOnly })

            val fromTick = SwipeGapHapticPolicy.resolveCompositionSteps(onset, tickOnly)
            assertNotNull("tick-only fallback failed for $effect", fromTick)
            assertTrue("all resolved primitives must be supported (tickOnly) for $effect", fromTick!!.all { it.primitive in tickOnly })
        }
        assertNull(
            SwipeGapHapticPolicy.resolveCompositionSteps(
                SwipeGapHapticPolicy.onsetSteps(HapticEffect.CONFIRM),
                emptySet(),
            ),
        )
    }

    @Test
    fun durationCompensationEliminatesDeadSilenceAfterRisePrimitives() {
        val steps = SwipeGapHapticPolicy.onsetSteps(HapticEffect.POSITIVE_CELEBRATION_CHIME)
        val customDurations = SwipeGapHapticPolicy.DEFAULT_PRIMITIVE_DURATIONS_MS +
            (HapticPrimitive.QUICK_RISE to 112)
        val resolved = SwipeGapHapticPolicy.resolveCompositionSteps(
            steps = steps,
            supported = HapticPrimitive.entries.toSet(),
            durationsMs = customDurations,
        )!!
        // Step 0 is QUICK_RISE (112ms), step 1 targets onset 116ms -> pause should be clamped to min 8ms, NOT 116ms
        assertEquals(0, resolved[0].pauseMs)
        assertTrue(
            "expected tight duration-compensated handoff after QUICK_RISE, got ${resolved[1].pauseMs}ms",
            resolved[1].pauseMs in 8..20,
        )
    }

    @Test
    fun envelopeFittingClampsDurationsAndRejectsUnsupportedLimits() {
        val spec = SwipeGapHapticPolicy.envelopeSpec(HapticEffect.POSITIVE_CALM_SETTLE)!!
        val generousLimits = EnvelopeLimits(
            maxSize = 32,
            minPointDurationMs = 15L,
            maxPointDurationMs = 1_000L,
            maxTotalDurationMs = 5_000L,
        )
        val fitted = SwipeGapHapticPolicy.fitEnvelopeToLimits(spec, generousLimits)
        assertNotNull(fitted)
        assertEquals(0f, fitted!!.points.last().intensity, 0.0001f)
        assertTrue(fitted.points.all { it.durationMs in 15L..1_000L })

        val tinySizeLimits = generousLimits.copy(maxSize = 2)
        assertNull(SwipeGapHapticPolicy.fitEnvelopeToLimits(spec, tinySizeLimits))

        val tinyDurationLimits = generousLimits.copy(maxTotalDurationMs = 100L)
        assertNull(SwipeGapHapticPolicy.fitEnvelopeToLimits(spec, tinyDurationLimits))
    }

    @Test
    fun scrubCadenceCoalescesBurstsAndAdaptsIntensity() {
        assertEquals(
            ScrubDecision.CRISP_DETENT,
            SwipeGapHapticPolicy.evaluateScrubCadence(nowElapsedMs = 1_000L, lastTickElapsedMs = 0L),
        )
        assertEquals(
            ScrubDecision.DROP,
            SwipeGapHapticPolicy.evaluateScrubCadence(nowElapsedMs = 1_012L, lastTickElapsedMs = 1_000L),
        )
        assertEquals(
            ScrubDecision.FAST_TICK,
            SwipeGapHapticPolicy.evaluateScrubCadence(nowElapsedMs = 1_036L, lastTickElapsedMs = 1_000L),
        )
        assertEquals(
            ScrubDecision.CRISP_DETENT,
            SwipeGapHapticPolicy.evaluateScrubCadence(nowElapsedMs = 1_120L, lastTickElapsedMs = 1_000L),
        )
        // Clock rollback degrades safely without locking out haptics
        assertEquals(
            ScrubDecision.CRISP_DETENT,
            SwipeGapHapticPolicy.evaluateScrubCadence(nowElapsedMs = 900L, lastTickElapsedMs = 1_000L),
        )
    }

    @Test
    fun sleepCalmSettleStaysGentlerThanCelebrationAcrossAllTiers() {
        val calmEnv = SwipeGapHapticPolicy.envelopeSpec(HapticEffect.POSITIVE_CALM_SETTLE)!!
        val chimeEnv = SwipeGapHapticPolicy.envelopeSpec(HapticEffect.POSITIVE_CELEBRATION_CHIME)!!
        val fanfareEnv = SwipeGapHapticPolicy.envelopeSpec(HapticEffect.POSITIVE_MILESTONE_FANFARE)!!

        assertTrue(calmEnv.points.maxOf { it.intensity } < chimeEnv.points.maxOf { it.intensity })
        assertTrue(calmEnv.points.maxOf { it.sharpness } < chimeEnv.points.maxOf { it.sharpness })
        assertTrue(fanfareEnv.points.maxOf { it.intensity } >= chimeEnv.points.maxOf { it.intensity })

        val toggleOn = SwipeGapHapticPolicy.onsetSteps(HapticEffect.TOGGLE_ON)
        val toggleOff = SwipeGapHapticPolicy.onsetSteps(HapticEffect.TOGGLE_OFF)
        assertNotEquals(toggleOn, toggleOff)
        assertTrue(toggleOn.size > toggleOff.size)
    }

    @Test
    fun hardwareTierResolutionCoversAllDeviceClasses() {
        assertEquals(
            HardwareTier.UNAVAILABLE,
            SwipeGapHapticPolicy.resolveHardwareTier(false, true, 8, true),
        )
        assertEquals(
            HardwareTier.ENVELOPE_HD,
            SwipeGapHapticPolicy.resolveHardwareTier(true, true, 8, true),
        )
        assertEquals(
            HardwareTier.LRA_PRIMITIVE,
            SwipeGapHapticPolicy.resolveHardwareTier(true, false, 5, true),
        )
        assertEquals(
            HardwareTier.AMPLITUDE_WAVEFORM,
            SwipeGapHapticPolicy.resolveHardwareTier(true, false, 0, true),
        )
        assertEquals(
            HardwareTier.BASIC_VIBRATOR,
            SwipeGapHapticPolicy.resolveHardwareTier(true, false, 0, false),
        )
    }
}
