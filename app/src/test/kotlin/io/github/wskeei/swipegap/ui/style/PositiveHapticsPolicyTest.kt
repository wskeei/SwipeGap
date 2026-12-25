package io.github.wskeei.swipegap.ui.style

import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.HapticTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PositiveHapticsPolicyTest {
    @Test
    fun allTiersDefineValidCompositionStepsAndWaveforms() {
        for (tier in HapticTier.entries) {
            val steps = PositiveHapticsPolicy.compositionSteps(tier)
            assertTrue("composition steps missing for $tier", steps.isNotEmpty())
            assertEquals("first step should start immediately for $tier", 0, steps.first().delayMs)
            for (step in steps) {
                assertTrue("scale out of range for $tier", step.scale in 0.1f..1.0f)
                assertTrue("negative delay for $tier", step.delayMs >= 0)
            }

            val wave = PositiveHapticsPolicy.waveformSpec(tier)
            assertEquals("timings and amplitudes length mismatch for $tier", wave.timings.size, wave.amplitudes.size)
            assertTrue("waveform timings empty for $tier", wave.timings.size >= 4)
            assertTrue("fallback timings empty for $tier", wave.fallbackTimings.size >= 4)
            assertTrue("amplitudes out of range for $tier", wave.amplitudes.all { it in 0..255 })
            assertTrue("timings negative for $tier", wave.timings.all { it >= 0L })
            assertTrue("fallback timings negative for $tier", wave.fallbackTimings.all { it >= 0L })
        }
    }

    @Test
    fun calmSettleStaysGentlerThanCelebrationAndMilestone() {
        val calmMaxAmp = PositiveHapticsPolicy.waveformSpec(HapticTier.CALM_SETTLE).amplitudes.max()
        val chimeMaxAmp = PositiveHapticsPolicy.waveformSpec(HapticTier.CELEBRATION_CHIME).amplitudes.max()
        val fanfareMaxAmp = PositiveHapticsPolicy.waveformSpec(HapticTier.MILESTONE_FANFARE).amplitudes.max()
        assertTrue("calm settle max amplitude ($calmMaxAmp) should stay below chime ($chimeMaxAmp)", calmMaxAmp < chimeMaxAmp)
        assertTrue("milestone fanfare max amplitude ($fanfareMaxAmp) should be >= chime ($chimeMaxAmp)", fanfareMaxAmp >= chimeMaxAmp)

        val calmMaxScale = PositiveHapticsPolicy.compositionSteps(HapticTier.CALM_SETTLE).maxOf { it.scale }
        val fanfareMaxScale = PositiveHapticsPolicy.compositionSteps(HapticTier.MILESTONE_FANFARE).maxOf { it.scale }
        assertTrue("calm settle max scale ($calmMaxScale) should stay gentle", calmMaxScale <= 0.6f)
        assertTrue("fanfare should reach full peak ($fanfareMaxScale)", fanfareMaxScale >= 0.95f)
    }

    @Test
    fun milestoneFanfareHasMoreBeatsThanGentleSpark() {
        val sparkBeats = PositiveHapticsPolicy.compositionSteps(HapticTier.GENTLE_SPARK).size
        val chimeBeats = PositiveHapticsPolicy.compositionSteps(HapticTier.CELEBRATION_CHIME).size
        val fanfareBeats = PositiveHapticsPolicy.compositionSteps(HapticTier.MILESTONE_FANFARE).size
        assertTrue(sparkBeats < chimeBeats)
        assertTrue(chimeBeats < fanfareBeats)
    }
}
