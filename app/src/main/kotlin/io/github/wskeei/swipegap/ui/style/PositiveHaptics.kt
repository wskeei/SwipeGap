package io.github.wskeei.swipegap.ui.style

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RequiresApi
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.HapticTier

/**
 * Pure Kotlin tactile choreography definitions for positive reinforcement feedback.
 * Mirrors Duolingo-style rhythmic micro-compositions on API 30+ LRA motors with
 * graded amplitude waveforms on API 26–29 and safe basic waveforms on legacy motors.
 */
object PositiveHapticsPolicy {
    enum class HapticPrimitive {
        CLICK,
        THUD,
        QUICK_RISE,
        SLOW_RISE,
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

    fun compositionSteps(tier: HapticTier): List<CompositionStep> = when (tier) {
        HapticTier.GENTLE_SPARK -> listOf(
            CompositionStep(HapticPrimitive.LOW_TICK, 0.55f, 0),
            CompositionStep(HapticPrimitive.CLICK, 0.90f, 55),
        )

        HapticTier.CELEBRATION_CHIME -> listOf(
            CompositionStep(HapticPrimitive.QUICK_RISE, 0.72f, 0),
            CompositionStep(HapticPrimitive.TICK, 0.68f, 52),
            CompositionStep(HapticPrimitive.CLICK, 0.94f, 48),
            CompositionStep(HapticPrimitive.THUD, 1.00f, 70),
        )

        HapticTier.MILESTONE_FANFARE -> listOf(
            CompositionStep(HapticPrimitive.QUICK_RISE, 0.78f, 0),
            CompositionStep(HapticPrimitive.TICK, 0.72f, 44),
            CompositionStep(HapticPrimitive.TICK, 0.86f, 44),
            CompositionStep(HapticPrimitive.CLICK, 1.00f, 54),
            CompositionStep(HapticPrimitive.QUICK_RISE, 0.92f, 88),
            CompositionStep(HapticPrimitive.THUD, 1.00f, 42),
        )

        HapticTier.CALM_SETTLE -> listOf(
            CompositionStep(HapticPrimitive.LOW_TICK, 0.42f, 0),
            CompositionStep(HapticPrimitive.SLOW_RISE, 0.52f, 110),
            CompositionStep(HapticPrimitive.LOW_TICK, 0.34f, 130),
        )
    }

    fun waveformSpec(tier: HapticTier): WaveformSpec = when (tier) {
        HapticTier.GENTLE_SPARK -> WaveformSpec(
            timings = longArrayOf(0L, 18L, 48L, 32L),
            amplitudes = intArrayOf(0, 95, 0, 205),
            fallbackTimings = longArrayOf(0L, 18L, 48L, 30L),
        )

        HapticTier.CELEBRATION_CHIME -> WaveformSpec(
            timings = longArrayOf(0L, 22L, 42L, 26L, 46L, 36L, 62L, 50L),
            amplitudes = intArrayOf(0, 82, 0, 132, 0, 196, 0, 244),
            fallbackTimings = longArrayOf(0L, 22L, 42L, 32L, 55L, 48L),
        )

        HapticTier.MILESTONE_FANFARE -> WaveformSpec(
            timings = longArrayOf(0L, 22L, 38L, 24L, 38L, 30L, 48L, 40L, 76L, 56L),
            amplitudes = intArrayOf(0, 92, 0, 138, 0, 182, 0, 225, 0, 255),
            fallbackTimings = longArrayOf(0L, 22L, 40L, 28L, 44L, 38L, 72L, 55L),
        )

        HapticTier.CALM_SETTLE -> WaveformSpec(
            timings = longArrayOf(0L, 28L, 95L, 46L, 115L, 26L),
            amplitudes = intArrayOf(0, 62, 0, 96, 0, 48),
            fallbackTimings = longArrayOf(0L, 26L, 100L, 34L),
        )
    }
}

/**
 * Android hardware haptic player for SwipeGap positive reinforcement moments.
 * Respects user toggle, system touch-feedback attributes, and degrades gracefully across API 26–37.
 */
object PositiveHaptics {
    fun play(
        context: Context,
        tier: HapticTier,
        forcePlay: Boolean = false,
    ): Boolean {
        if (!forcePlay && !storeFlow.value.enablePositiveHaptics) return false
        return runCatching {
            val vibrator = resolveVibrator(context) ?: return@runCatching false
            if (!vibrator.hasVibrator()) return@runCatching false
            val effect = buildEffect(vibrator, tier)
            vibrateWithAttributes(vibrator, effect)
            true
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun resolveVibrator(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    private fun buildEffect(vibrator: Vibrator, tier: HapticTier): VibrationEffect {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            buildCompositionOrNull(vibrator, tier)?.let { return it }
        }
        val spec = PositiveHapticsPolicy.waveformSpec(tier)
        return if (vibrator.hasAmplitudeControl()) {
            VibrationEffect.createWaveform(spec.timings, spec.amplitudes, -1)
        } else {
            VibrationEffect.createWaveform(spec.fallbackTimings, -1)
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun buildCompositionOrNull(vibrator: Vibrator, tier: HapticTier): VibrationEffect? {
        val steps = PositiveHapticsPolicy.compositionSteps(tier)
        val supported = runCatching {
            steps.map { it.primitive }.distinct().all { isPrimitiveSupported(vibrator, it) }
        }.getOrDefault(false)
        if (!supported) return null
        val composition = VibrationEffect.startComposition()
        for (step in steps) {
            addStep(composition, step)
        }
        return composition.compose()
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun isPrimitiveSupported(
        vibrator: Vibrator,
        primitive: PositiveHapticsPolicy.HapticPrimitive,
    ): Boolean = when (primitive) {
        PositiveHapticsPolicy.HapticPrimitive.CLICK ->
            vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)

        PositiveHapticsPolicy.HapticPrimitive.TICK ->
            vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)

        PositiveHapticsPolicy.HapticPrimitive.QUICK_RISE ->
            vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE)

        PositiveHapticsPolicy.HapticPrimitive.SLOW_RISE ->
            vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE)

        PositiveHapticsPolicy.HapticPrimitive.THUD ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD)
            } else {
                vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)
            }

        PositiveHapticsPolicy.HapticPrimitive.LOW_TICK ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
            } else {
                vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)
            }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun addStep(
        composition: VibrationEffect.Composition,
        step: PositiveHapticsPolicy.CompositionStep,
    ) {
        when (step.primitive) {
            PositiveHapticsPolicy.HapticPrimitive.CLICK ->
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, step.scale, step.delayMs)

            PositiveHapticsPolicy.HapticPrimitive.TICK ->
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, step.scale, step.delayMs)

            PositiveHapticsPolicy.HapticPrimitive.QUICK_RISE ->
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, step.scale, step.delayMs)

            PositiveHapticsPolicy.HapticPrimitive.SLOW_RISE ->
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE, step.scale, step.delayMs)

            PositiveHapticsPolicy.HapticPrimitive.THUD ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, step.scale, step.delayMs)
                } else {
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, step.scale, step.delayMs)
                }

            PositiveHapticsPolicy.HapticPrimitive.LOW_TICK ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, step.scale, step.delayMs)
                } else {
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, step.scale, step.delayMs)
                }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateWithAttributes(vibrator: Vibrator, effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_TOUCH)
                .build()
            vibrator.vibrate(effect, attrs)
        } else {
            val attrs = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .build()
            vibrator.vibrate(effect, attrs)
        }
    }
}
