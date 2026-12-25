package io.github.wskeei.swipegap.ui.style

import android.content.Context
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.HapticTier

/**
 * Positive reinforcement haptic policy facade backed by the unified [SwipeGapHapticPolicy].
 * Preserves full compatibility for callers and unit tests while delegating choreography to
 * the multi-tier envelope / duration-compensated LRA primitive / shaped waveform engine.
 */
object PositiveHapticsPolicy {
    enum class HapticPrimitive {
        CLICK,
        THUD,
        QUICK_RISE,
        SLOW_RISE,
        QUICK_FALL,
        TICK,
        LOW_TICK,
    }

    data class CompositionStep(
        val primitive: HapticPrimitive,
        val scale: Float,
        val delayMs: Int,
    )

    data class WaveformSpec(
        val timings: LongArray,
        val amplitudes: IntArray,
        val fallbackTimings: LongArray,
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is WaveformSpec) return false
            return timings.contentEquals(other.timings) &&
                amplitudes.contentEquals(other.amplitudes) &&
                fallbackTimings.contentEquals(other.fallbackTimings)
        }

        override fun hashCode(): Int {
            var result = timings.contentHashCode()
            result = 31 * result + amplitudes.contentHashCode()
            result = 31 * result + fallbackTimings.contentHashCode()
            return result
        }
    }

    fun compositionSteps(tier: HapticTier): List<CompositionStep> {
        val effect = SwipeGapHapticPolicy.fromPositiveTier(tier)
        return SwipeGapHapticPolicy.defaultPauseSteps(effect).map { step ->
            CompositionStep(
                primitive = when (step.primitive) {
                    SwipeGapHapticPolicy.HapticPrimitive.CLICK -> HapticPrimitive.CLICK
                    SwipeGapHapticPolicy.HapticPrimitive.THUD -> HapticPrimitive.THUD
                    SwipeGapHapticPolicy.HapticPrimitive.QUICK_RISE -> HapticPrimitive.QUICK_RISE
                    SwipeGapHapticPolicy.HapticPrimitive.SLOW_RISE -> HapticPrimitive.SLOW_RISE
                    SwipeGapHapticPolicy.HapticPrimitive.QUICK_FALL -> HapticPrimitive.QUICK_FALL
                    SwipeGapHapticPolicy.HapticPrimitive.TICK,
                    SwipeGapHapticPolicy.HapticPrimitive.SPIN,
                    -> HapticPrimitive.TICK
                    SwipeGapHapticPolicy.HapticPrimitive.LOW_TICK -> HapticPrimitive.LOW_TICK
                },
                scale = step.scale,
                delayMs = step.pauseMs,
            )
        }
    }

    fun waveformSpec(tier: HapticTier): WaveformSpec {
        val spec = SwipeGapHapticPolicy.waveformSpec(SwipeGapHapticPolicy.fromPositiveTier(tier))
        return WaveformSpec(
            timings = spec.timings,
            amplitudes = spec.amplitudes,
            fallbackTimings = spec.fallbackTimings,
        )
    }
}

/**
 * Android hardware haptic player for SwipeGap positive reinforcement moments.
 * Delegates to the unified [SwipeGapHaptics] engine (API 36+ envelopes, API 30+ adaptive LRA
 * compositions, API 26–29 shaped waveforms).
 */
object PositiveHaptics {
    fun play(
        context: Context,
        tier: HapticTier,
        forcePlay: Boolean = false,
    ): Boolean = SwipeGapHaptics.playPositive(
        context = context,
        tier = tier,
        forcePlay = forcePlay,
    )
}
