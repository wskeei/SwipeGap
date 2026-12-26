package io.github.wskeei.swipegap.ui.style

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.RequiresApi
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.HapticTier

/**
 * Pure Kotlin flagship tactile choreography engine for SwipeGap.
 *
 * Architecture:
 * 1. Continuous parametric envelopes (`BasicEnvelopeBuilder`, API 36+) for expressive swells,
 *    celebrations, pull-to-refresh tension, and calming sleep breathing.
 * 2. Duration-compensated, per-primitive adaptive LRA compositions (`VibrationEffect.Composition`,
 *    API 31–35+) that query hardware primitive durations and substitute unsupported primitives
 *    instead of dropping down to coarse buzzes.
 * 3. Active-braked attack-peak-decay amplitude micro-waveforms (API 26–29 & non-primitive motors).
 * 4. Cadence-aware scrub coalescing so rapid chart/tab/slider dragging feels like a watch crown
 *    instead of saturating the linear motor.
 */
object SwipeGapHapticPolicy {

    enum class HapticPrimitive {
        CLICK,
        TICK,
        LOW_TICK,
        THUD,
        QUICK_RISE,
        SLOW_RISE,
        QUICK_FALL,
        SPIN,
    }

    enum class HapticEffect {
        // Micro UI interactions
        SEGMENT_TICK,
        SCRUB_TICK_FAST,
        SELECTION_CHIP,
        SOFT_TAP,
        TOGGLE_ON,
        TOGGLE_OFF,
        CONFIRM,
        REJECT,
        PULL_REFRESH_THRESHOLD,
        OVERLAY_INTERRUPT,

        // Positive reinforcement choreographies
        POSITIVE_GENTLE_SPARK,
        POSITIVE_CELEBRATION_CHIME,
        POSITIVE_MILESTONE_FANFARE,
        POSITIVE_CALM_SETTLE,
    }

    enum class RenderStrategy {
        /** Micro-impulses: hardware resonant primitives beat envelope ramp latency. */
        PRIMITIVE_FIRST,

        /** Multi-phase swells & melodies: API 36+ continuous sharpness/intensity envelopes shine. */
        ENVELOPE_FIRST,
    }

    enum class HardwareTier {
        ENVELOPE_HD,
        LRA_PRIMITIVE,
        AMPLITUDE_WAVEFORM,
        BASIC_VIBRATOR,
        UNAVAILABLE,
    }

    enum class ScrubDecision {
        DROP,
        FAST_TICK,
        CRISP_DETENT,
    }

    data class OnsetStep(
        val primitive: HapticPrimitive,
        val scale: Float,
        val onsetMs: Int,
    )

    data class PauseStep(
        val primitive: HapticPrimitive,
        val scale: Float,
        val pauseMs: Int,
    )

    data class EnvelopePoint(
        val intensity: Float,
        val sharpness: Float,
        val durationMs: Long,
    )

    data class EnvelopeSpec(
        val initialSharpness: Float,
        val points: List<EnvelopePoint>,
    )

    data class EnvelopeLimits(
        val maxSize: Int,
        val minPointDurationMs: Long,
        val maxPointDurationMs: Long,
        val maxTotalDurationMs: Long,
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

    /** Realistic flagship X-axis LRA primitive durations used on fallback choreography estimates. */
    val DEFAULT_PRIMITIVE_DURATIONS_MS: Map<HapticPrimitive, Int> = mapOf(
        HapticPrimitive.LOW_TICK to 12,
        HapticPrimitive.TICK to 14,
        HapticPrimitive.CLICK to 18,
        HapticPrimitive.THUD to 26,
        HapticPrimitive.QUICK_FALL to 42,
        HapticPrimitive.QUICK_RISE to 108,
        HapticPrimitive.SLOW_RISE to 260,
        HapticPrimitive.SPIN to 88,
    )

    // Android 11 reports support for every primitive when any composition is supported.
    // Only Android 12+ can safely select a composition by individual primitive support.
    fun supportsReliablePrimitiveQuery(sdkInt: Int): Boolean = sdkInt >= 31

    fun positiveFeedbackProtectionMs(effect: HapticEffect): Long = when (effect) {
        HapticEffect.POSITIVE_GENTLE_SPARK -> 460L
        HapticEffect.POSITIVE_CELEBRATION_CHIME -> 780L
        HapticEffect.POSITIVE_MILESTONE_FANFARE -> 1_120L
        HapticEffect.POSITIVE_CALM_SETTLE -> 860L
        else -> 0L
    }

    fun shouldSuppressInteraction(effect: HapticEffect, nowElapsedMs: Long, protectedUntilElapsedMs: Long): Boolean =
        positiveFeedbackProtectionMs(effect) == 0L && nowElapsedMs < protectedUntilElapsedMs

    fun fromPositiveTier(tier: HapticTier): HapticEffect = when (tier) {
        HapticTier.GENTLE_SPARK -> HapticEffect.POSITIVE_GENTLE_SPARK
        HapticTier.CELEBRATION_CHIME -> HapticEffect.POSITIVE_CELEBRATION_CHIME
        HapticTier.MILESTONE_FANFARE -> HapticEffect.POSITIVE_MILESTONE_FANFARE
        HapticTier.CALM_SETTLE -> HapticEffect.POSITIVE_CALM_SETTLE
    }

    fun renderStrategy(effect: HapticEffect): RenderStrategy = when (effect) {
        HapticEffect.SEGMENT_TICK,
        HapticEffect.SCRUB_TICK_FAST,
        HapticEffect.SELECTION_CHIP,
        HapticEffect.SOFT_TAP,
        HapticEffect.TOGGLE_ON,
        HapticEffect.TOGGLE_OFF,
        HapticEffect.CONFIRM,
        HapticEffect.REJECT,
        -> RenderStrategy.PRIMITIVE_FIRST

        HapticEffect.PULL_REFRESH_THRESHOLD,
        HapticEffect.OVERLAY_INTERRUPT,
        HapticEffect.POSITIVE_GENTLE_SPARK,
        HapticEffect.POSITIVE_CELEBRATION_CHIME,
        HapticEffect.POSITIVE_MILESTONE_FANFARE,
        HapticEffect.POSITIVE_CALM_SETTLE,
        -> RenderStrategy.ENVELOPE_FIRST
    }

    fun resolveHardwareTier(
        hasVibrator: Boolean,
        supportsEnvelope: Boolean,
        supportedPrimitivesCount: Int,
        hasAmplitudeControl: Boolean,
    ): HardwareTier = when {
        !hasVibrator -> HardwareTier.UNAVAILABLE
        supportsEnvelope -> HardwareTier.ENVELOPE_HD
        supportedPrimitivesCount > 0 -> HardwareTier.LRA_PRIMITIVE
        hasAmplitudeControl -> HardwareTier.AMPLITUDE_WAVEFORM
        else -> HardwareTier.BASIC_VIBRATOR
    }

    /**
     * Cadence-aware rate limiter for continuous scrubbing (charts, segmented controls, tab bar).
     * Drops overcrowded bursts below [minIntervalMs] and lightens rapid scrubs to avoid motor buzz.
     */
    fun evaluateScrubCadence(
        nowElapsedMs: Long,
        lastTickElapsedMs: Long,
        minIntervalMs: Long = 24L,
        fastWindowMs: Long = 58L,
    ): ScrubDecision {
        if (lastTickElapsedMs <= 0L) return ScrubDecision.CRISP_DETENT
        val delta = nowElapsedMs - lastTickElapsedMs
        return when {
            delta < 0L -> ScrubDecision.CRISP_DETENT
            delta < minIntervalMs -> ScrubDecision.DROP
            delta <= fastWindowMs -> ScrubDecision.FAST_TICK
            else -> ScrubDecision.CRISP_DETENT
        }
    }

    /**
     * Target onset-timed primitive choreographies.
     * Positive reinforcement timings are phase-locked to `PositiveReinforcementFullScreenStage`:
     * medal spring (0ms) -> halo & emblem stroke (70–110ms) -> emblem lock & center burst (180–250ms)
     * -> twin full-screen cannon salvo (330–430ms) -> confetti & ribbon shower shimmer tail (500–880ms).
     */
    fun onsetSteps(effect: HapticEffect): List<OnsetStep> = when (effect) {
        HapticEffect.SEGMENT_TICK -> listOf(
            OnsetStep(HapticPrimitive.LOW_TICK, 0.46f, 0),
        )

        HapticEffect.SCRUB_TICK_FAST -> listOf(
            OnsetStep(HapticPrimitive.LOW_TICK, 0.30f, 0),
        )

        HapticEffect.SELECTION_CHIP -> listOf(
            OnsetStep(HapticPrimitive.TICK, 0.50f, 0),
        )

        HapticEffect.SOFT_TAP -> listOf(
            OnsetStep(HapticPrimitive.LOW_TICK, 0.48f, 0),
        )

        // Upward mechanical switch snap: subtle pre-load -> crisp click
        HapticEffect.TOGGLE_ON -> listOf(
            OnsetStep(HapticPrimitive.LOW_TICK, 0.32f, 0),
            OnsetStep(HapticPrimitive.CLICK, 0.78f, 22),
        )

        // Lower-pitched downward settling release
        HapticEffect.TOGGLE_OFF -> listOf(
            OnsetStep(HapticPrimitive.QUICK_FALL, 0.52f, 0),
        )

        // Assured double micro-pulse
        HapticEffect.CONFIRM -> listOf(
            OnsetStep(HapticPrimitive.TICK, 0.46f, 0),
            OnsetStep(HapticPrimitive.CLICK, 0.84f, 34),
        )

        // Authentic iOS-style 3-beat staccato rejection warning
        HapticEffect.REJECT -> listOf(
            OnsetStep(HapticPrimitive.THUD, 0.78f, 0),
            OnsetStep(HapticPrimitive.THUD, 0.94f, 64),
            OnsetStep(HapticPrimitive.QUICK_FALL, 0.72f, 130),
        )

        // Elastic pull-to-refresh threshold detent
        HapticEffect.PULL_REFRESH_THRESHOLD -> listOf(
            OnsetStep(HapticPrimitive.QUICK_RISE, 0.44f, 0),
            OnsetStep(HapticPrimitive.TICK, 0.72f, 112),
        )

        // Calm, grounded tactile boundary when interception/timeout overlay mounts
        HapticEffect.OVERLAY_INTERRUPT -> listOf(
            OnsetStep(HapticPrimitive.THUD, 0.62f, 0),
            OnsetStep(HapticPrimitive.LOW_TICK, 0.36f, 68),
        )

        // "微光轻跃" — Resisted usage request: airy 5-beat crystalline bloom + twin-cannon sparkle echo
        HapticEffect.POSITIVE_GENTLE_SPARK -> listOf(
            OnsetStep(HapticPrimitive.LOW_TICK, 0.36f, 0),
            OnsetStep(HapticPrimitive.TICK, 0.62f, 84),
            OnsetStep(HapticPrimitive.CLICK, 0.92f, 158),
            OnsetStep(HapticPrimitive.LOW_TICK, 0.44f, 268),
            OnsetStep(HapticPrimitive.LOW_TICK, 0.24f, 362),
        )

        // "清脆跃升凯旋" — Full-screen celebration: rising swell -> emblem strokes -> center burst crest
        // -> twin full-screen cannon boom -> cascading confetti shimmer tail
        HapticEffect.POSITIVE_CELEBRATION_CHIME -> listOf(
            OnsetStep(HapticPrimitive.QUICK_RISE, 0.66f, 0),
            OnsetStep(HapticPrimitive.TICK, 0.66f, 116),
            OnsetStep(HapticPrimitive.TICK, 0.84f, 182),
            OnsetStep(HapticPrimitive.CLICK, 0.98f, 248),
            OnsetStep(HapticPrimitive.THUD, 0.94f, 344),
            OnsetStep(HapticPrimitive.TICK, 0.56f, 434),
            OnsetStep(HapticPrimitive.LOW_TICK, 0.38f, 524),
            OnsetStep(HapticPrimitive.LOW_TICK, 0.24f, 616),
        )

        // "里程碑荣耀乐章" — Full-screen milestone: rising fanfare -> accelerando triplet -> golden crest
        // -> twin heavy cannon salvo -> grand resonant bass -> triple cascading ribbon shimmer
        HapticEffect.POSITIVE_MILESTONE_FANFARE -> listOf(
            OnsetStep(HapticPrimitive.QUICK_RISE, 0.76f, 0),
            OnsetStep(HapticPrimitive.TICK, 0.66f, 112),
            OnsetStep(HapticPrimitive.TICK, 0.82f, 170),
            OnsetStep(HapticPrimitive.TICK, 0.94f, 224),
            OnsetStep(HapticPrimitive.CLICK, 1.00f, 284),
            OnsetStep(HapticPrimitive.QUICK_RISE, 0.88f, 378),
            OnsetStep(HapticPrimitive.THUD, 1.00f, 502),
            OnsetStep(HapticPrimitive.CLICK, 0.72f, 608),
            OnsetStep(HapticPrimitive.LOW_TICK, 0.46f, 704),
            OnsetStep(HapticPrimitive.LOW_TICK, 0.30f, 796),
            OnsetStep(HapticPrimitive.LOW_TICK, 0.18f, 886),
        )

        // "月光呼吸引导" — Sleep mode: pure low-frequency inhale/exhale with zero harsh clicks
        HapticEffect.POSITIVE_CALM_SETTLE -> listOf(
            OnsetStep(HapticPrimitive.SLOW_RISE, 0.42f, 0),
            OnsetStep(HapticPrimitive.LOW_TICK, 0.32f, 284),
            OnsetStep(HapticPrimitive.QUICK_FALL, 0.36f, 438),
            OnsetStep(HapticPrimitive.LOW_TICK, 0.20f, 598),
        )
    }

    /**
     * Continuous intensity + sharpness envelope specs for API 36+ (`BasicEnvelopeBuilder`).
     * Every envelope terminates cleanly at `intensity = 0f` to prevent LRA motor ring.
     */
    fun envelopeSpec(effect: HapticEffect): EnvelopeSpec? = when (effect) {
        HapticEffect.PULL_REFRESH_THRESHOLD -> EnvelopeSpec(
            initialSharpness = 0.28f,
            points = listOf(
                EnvelopePoint(intensity = 0.34f, sharpness = 0.42f, durationMs = 42L),
                EnvelopePoint(intensity = 0.72f, sharpness = 0.82f, durationMs = 28L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.60f, durationMs = 22L),
            ),
        )

        HapticEffect.OVERLAY_INTERRUPT -> EnvelopeSpec(
            initialSharpness = 0.18f,
            points = listOf(
                EnvelopePoint(intensity = 0.58f, sharpness = 0.22f, durationMs = 26L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.14f, durationMs = 34L),
                EnvelopePoint(intensity = 0.30f, sharpness = 0.30f, durationMs = 20L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.18f, durationMs = 28L),
            ),
        )

        HapticEffect.POSITIVE_GENTLE_SPARK -> EnvelopeSpec(
            initialSharpness = 0.30f,
            points = listOf(
                // Airy entrance
                EnvelopePoint(intensity = 0.34f, sharpness = 0.42f, durationMs = 28L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.36f, durationMs = 46L),
                // Rising spark
                EnvelopePoint(intensity = 0.64f, sharpness = 0.70f, durationMs = 28L),
                EnvelopePoint(intensity = 0.10f, sharpness = 0.62f, durationMs = 38L),
                // Crystalline peak & shield lock
                EnvelopePoint(intensity = 0.92f, sharpness = 0.92f, durationMs = 30L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.50f, durationMs = 64L),
                // Side cannon sparkle pop
                EnvelopePoint(intensity = 0.42f, sharpness = 0.72f, durationMs = 24L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.44f, durationMs = 54L),
                // Soft ribbon drift echo
                EnvelopePoint(intensity = 0.20f, sharpness = 0.56f, durationMs = 22L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.24f, durationMs = 32L),
            ),
        )

        HapticEffect.POSITIVE_CELEBRATION_CHIME -> EnvelopeSpec(
            initialSharpness = 0.24f,
            points = listOf(
                // Silky rising swell
                EnvelopePoint(intensity = 0.58f, sharpness = 0.58f, durationMs = 88L),
                EnvelopePoint(intensity = 0.08f, sharpness = 0.54f, durationMs = 26L),
                // Checkmark stroke pulse
                EnvelopePoint(intensity = 0.72f, sharpness = 0.74f, durationMs = 26L),
                EnvelopePoint(intensity = 0.08f, sharpness = 0.68f, durationMs = 34L),
                // Halo bloom accent
                EnvelopePoint(intensity = 0.86f, sharpness = 0.86f, durationMs = 26L),
                EnvelopePoint(intensity = 0.12f, sharpness = 0.80f, durationMs = 30L),
                // Emblem lock-in & center burst crest
                EnvelopePoint(intensity = 0.98f, sharpness = 0.96f, durationMs = 30L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.44f, durationMs = 56L),
                // Twin full-screen cannon resonant bass bloom
                EnvelopePoint(intensity = 0.90f, sharpness = 0.26f, durationMs = 46L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.34f, durationMs = 48L),
                // Secondary cannon & top confetti shimmer cascade
                EnvelopePoint(intensity = 0.48f, sharpness = 0.78f, durationMs = 24L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.54f, durationMs = 54L),
                EnvelopePoint(intensity = 0.30f, sharpness = 0.82f, durationMs = 22L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.50f, durationMs = 48L),
                EnvelopePoint(intensity = 0.18f, sharpness = 0.72f, durationMs = 20L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.34f, durationMs = 30L),
            ),
        )

        HapticEffect.POSITIVE_MILESTONE_FANFARE -> EnvelopeSpec(
            initialSharpness = 0.26f,
            points = listOf(
                // Opening swell
                EnvelopePoint(intensity = 0.70f, sharpness = 0.60f, durationMs = 92L),
                EnvelopePoint(intensity = 0.06f, sharpness = 0.55f, durationMs = 24L),
                // Ascending accelerando triplet
                EnvelopePoint(intensity = 0.72f, sharpness = 0.72f, durationMs = 24L),
                EnvelopePoint(intensity = 0.08f, sharpness = 0.66f, durationMs = 28L),
                EnvelopePoint(intensity = 0.86f, sharpness = 0.84f, durationMs = 24L),
                EnvelopePoint(intensity = 0.10f, sharpness = 0.80f, durationMs = 26L),
                // Golden crest burst
                EnvelopePoint(intensity = 1.00f, sharpness = 0.98f, durationMs = 34L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.50f, durationMs = 58L),
                // Second full-screen cannon lift
                EnvelopePoint(intensity = 0.86f, sharpness = 0.88f, durationMs = 86L),
                EnvelopePoint(intensity = 0.10f, sharpness = 0.38f, durationMs = 28L),
                // Grand warm bass resolve
                EnvelopePoint(intensity = 0.98f, sharpness = 0.24f, durationMs = 50L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.36f, durationMs = 54L),
                // Secondary airburst accent + golden ribbon shimmer finish
                EnvelopePoint(intensity = 0.62f, sharpness = 0.86f, durationMs = 26L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.62f, durationMs = 56L),
                EnvelopePoint(intensity = 0.36f, sharpness = 0.84f, durationMs = 22L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.60f, durationMs = 52L),
                EnvelopePoint(intensity = 0.20f, sharpness = 0.78f, durationMs = 20L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.40f, durationMs = 30L),
            ),
        )

        HapticEffect.POSITIVE_CALM_SETTLE -> EnvelopeSpec(
            initialSharpness = 0.10f,
            points = listOf(
                // Gentle breath in (low frequency warmth)
                EnvelopePoint(intensity = 0.26f, sharpness = 0.18f, durationMs = 150L),
                EnvelopePoint(intensity = 0.40f, sharpness = 0.24f, durationMs = 120L),
                // Soft stillness pause
                EnvelopePoint(intensity = 0.12f, sharpness = 0.16f, durationMs = 110L),
                // Slow calming exhale
                EnvelopePoint(intensity = 0.28f, sharpness = 0.14f, durationMs = 120L),
                EnvelopePoint(intensity = 0.08f, sharpness = 0.10f, durationMs = 110L),
                EnvelopePoint(intensity = 0.0f, sharpness = 0.08f, durationMs = 90L),
            ),
        )

        else -> null
    }

    /**
     * Validates and adapts an [EnvelopeSpec] to device hardware limits.
     * Returns `null` if hardware limits cannot faithfully express the envelope.
     */
    fun fitEnvelopeToLimits(
        spec: EnvelopeSpec,
        limits: EnvelopeLimits,
    ): EnvelopeSpec? {
        if (spec.points.isEmpty() || limits.maxSize < 2 || limits.maxTotalDurationMs <= 0L) {
            return null
        }
        val minPoint = limits.minPointDurationMs.coerceAtLeast(1L)
        val maxPoint = limits.maxPointDurationMs.coerceAtLeast(minPoint)
        val adapted = spec.points.map { point ->
            EnvelopePoint(
                intensity = point.intensity.coerceIn(0f, 1f),
                sharpness = point.sharpness.coerceIn(0f, 1f),
                durationMs = point.durationMs.coerceIn(minPoint, maxPoint),
            )
        }.toMutableList()
        if (adapted.last().intensity > 0f) {
            adapted += EnvelopePoint(
                intensity = 0f,
                sharpness = adapted.last().sharpness,
                durationMs = minPoint.coerceAtLeast(20L).coerceAtMost(maxPoint),
            )
        }
        if (adapted.size > limits.maxSize) return null
        val totalDuration = adapted.sumOf { it.durationMs }
        if (totalDuration > limits.maxTotalDurationMs) return null
        return EnvelopeSpec(
            initialSharpness = spec.initialSharpness.coerceIn(0f, 1f),
            points = adapted,
        )
    }

    /**
     * Resolves an onset-timed choreography into duration-compensated pause steps using
     * per-primitive hardware support. Substitutes unsupported primitives gracefully instead of
     * discarding the entire LRA composition.
     */
    fun resolveCompositionSteps(
        steps: List<OnsetStep>,
        supported: Set<HapticPrimitive>,
        durationsMs: Map<HapticPrimitive, Int> = DEFAULT_PRIMITIVE_DURATIONS_MS,
    ): List<PauseStep>? {
        if (steps.isEmpty() || supported.isEmpty()) return null
        val expanded = mutableListOf<OnsetStep>()
        for (step in steps) {
            val mapped = substitutePrimitive(step, supported) ?: return null
            expanded.addAll(mapped)
        }
        if (expanded.isEmpty()) return null

        val result = ArrayList<PauseStep>(expanded.size)
        var cursorMs = 0
        for ((index, step) in expanded.withIndex()) {
            val pauseMs = if (index == 0) {
                step.onsetMs.coerceAtLeast(0)
            } else {
                (step.onsetMs - cursorMs).coerceAtLeast(8)
            }
            val duration = (durationsMs[step.primitive]
                ?: DEFAULT_PRIMITIVE_DURATIONS_MS[step.primitive]
                ?: 18).coerceAtLeast(1)
            result += PauseStep(
                primitive = step.primitive,
                scale = step.scale.coerceIn(0.12f, 1.0f),
                pauseMs = pauseMs,
            )
            cursorMs = if (index == 0) {
                pauseMs + duration
            } else {
                cursorMs + pauseMs + duration
            }
        }
        return result
    }

    private fun substitutePrimitive(
        step: OnsetStep,
        supported: Set<HapticPrimitive>,
    ): List<OnsetStep>? {
        if (step.primitive in supported) return listOf(step)
        return when (step.primitive) {
            HapticPrimitive.LOW_TICK -> when {
                HapticPrimitive.TICK in supported ->
                    listOf(step.copy(primitive = HapticPrimitive.TICK, scale = (step.scale * 0.66f).coerceIn(0.16f, 1f)))
                HapticPrimitive.CLICK in supported ->
                    listOf(step.copy(primitive = HapticPrimitive.CLICK, scale = (step.scale * 0.45f).coerceIn(0.14f, 1f)))
                else -> null
            }

            HapticPrimitive.TICK -> when {
                HapticPrimitive.LOW_TICK in supported ->
                    listOf(step.copy(primitive = HapticPrimitive.LOW_TICK, scale = (step.scale * 1.15f).coerceIn(0.2f, 1f)))
                HapticPrimitive.CLICK in supported ->
                    listOf(step.copy(primitive = HapticPrimitive.CLICK, scale = (step.scale * 0.62f).coerceIn(0.18f, 1f)))
                else -> null
            }

            HapticPrimitive.CLICK -> when {
                HapticPrimitive.TICK in supported ->
                    listOf(step.copy(primitive = HapticPrimitive.TICK, scale = (step.scale * 0.96f).coerceIn(0.25f, 1f)))
                HapticPrimitive.THUD in supported ->
                    listOf(step.copy(primitive = HapticPrimitive.THUD, scale = (step.scale * 0.90f).coerceIn(0.25f, 1f)))
                else -> null
            }

            HapticPrimitive.THUD -> when {
                HapticPrimitive.QUICK_FALL in supported ->
                    listOf(step.copy(primitive = HapticPrimitive.QUICK_FALL, scale = (step.scale * 0.92f).coerceIn(0.25f, 1f)))
                HapticPrimitive.CLICK in supported ->
                    listOf(step.copy(primitive = HapticPrimitive.CLICK, scale = (step.scale * 0.92f).coerceIn(0.25f, 1f)))
                HapticPrimitive.TICK in supported ->
                    listOf(step.copy(primitive = HapticPrimitive.TICK, scale = step.scale.coerceIn(0.25f, 1f)))
                else -> null
            }

            HapticPrimitive.QUICK_FALL -> when {
                HapticPrimitive.LOW_TICK in supported ->
                    listOf(step.copy(primitive = HapticPrimitive.LOW_TICK, scale = (step.scale * 0.85f).coerceIn(0.2f, 1f)))
                HapticPrimitive.TICK in supported ->
                    listOf(step.copy(primitive = HapticPrimitive.TICK, scale = (step.scale * 0.68f).coerceIn(0.18f, 1f)))
                HapticPrimitive.CLICK in supported ->
                    listOf(step.copy(primitive = HapticPrimitive.CLICK, scale = (step.scale * 0.50f).coerceIn(0.16f, 1f)))
                else -> null
            }

            HapticPrimitive.QUICK_RISE -> when {
                HapticPrimitive.SLOW_RISE in supported ->
                    listOf(step.copy(primitive = HapticPrimitive.SLOW_RISE, scale = (step.scale * 0.88f).coerceIn(0.25f, 1f)))
                HapticPrimitive.TICK in supported -> listOf(
                    OnsetStep(HapticPrimitive.TICK, (step.scale * 0.48f).coerceIn(0.18f, 1f), step.onsetMs),
                    OnsetStep(HapticPrimitive.TICK, (step.scale * 0.82f).coerceIn(0.24f, 1f), step.onsetMs + 42),
                )
                HapticPrimitive.CLICK in supported -> listOf(
                    OnsetStep(HapticPrimitive.CLICK, (step.scale * 0.42f).coerceIn(0.18f, 1f), step.onsetMs),
                    OnsetStep(HapticPrimitive.CLICK, (step.scale * 0.72f).coerceIn(0.24f, 1f), step.onsetMs + 44),
                )
                else -> null
            }

            HapticPrimitive.SLOW_RISE -> when {
                HapticPrimitive.QUICK_RISE in supported ->
                    listOf(step.copy(primitive = HapticPrimitive.QUICK_RISE, scale = (step.scale * 0.66f).coerceIn(0.18f, 0.70f)))
                HapticPrimitive.LOW_TICK in supported -> listOf(
                    OnsetStep(HapticPrimitive.LOW_TICK, (step.scale * 0.65f).coerceIn(0.16f, 0.55f), step.onsetMs),
                    OnsetStep(HapticPrimitive.LOW_TICK, (step.scale * 0.90f).coerceIn(0.20f, 0.60f), step.onsetMs + 95),
                )
                HapticPrimitive.TICK in supported -> listOf(
                    OnsetStep(HapticPrimitive.TICK, (step.scale * 0.45f).coerceIn(0.16f, 0.50f), step.onsetMs),
                    OnsetStep(HapticPrimitive.TICK, (step.scale * 0.65f).coerceIn(0.18f, 0.55f), step.onsetMs + 95),
                )
                HapticPrimitive.CLICK in supported -> listOf(
                    OnsetStep(HapticPrimitive.CLICK, (step.scale * 0.35f).coerceIn(0.15f, 0.45f), step.onsetMs),
                )
                else -> null
            }

            HapticPrimitive.SPIN -> when {
                HapticPrimitive.TICK in supported -> listOf(
                    OnsetStep(HapticPrimitive.TICK, (step.scale * 0.60f).coerceIn(0.2f, 1f), step.onsetMs),
                    OnsetStep(HapticPrimitive.TICK, (step.scale * 0.42f).coerceIn(0.18f, 1f), step.onsetMs + 32),
                )
                HapticPrimitive.CLICK in supported ->
                    listOf(step.copy(primitive = HapticPrimitive.CLICK, scale = (step.scale * 0.52f).coerceIn(0.18f, 1f)))
                else -> null
            }
        }
    }

    /**
     * Active-braked attack-peak-decay waveforms for API 26–29 & non-primitive motors.
     * Short 10–14ms transients with crisp zero-amplitude valleys keep older motors tight, not buzzy.
     */
    fun waveformSpec(effect: HapticEffect): WaveformSpec = when (effect) {
        HapticEffect.SEGMENT_TICK -> WaveformSpec(
            timings = longArrayOf(0L, 10L),
            amplitudes = intArrayOf(0, 76),
            fallbackTimings = longArrayOf(0L, 10L),
        )

        HapticEffect.SCRUB_TICK_FAST -> WaveformSpec(
            timings = longArrayOf(0L, 8L),
            amplitudes = intArrayOf(0, 52),
            fallbackTimings = longArrayOf(0L, 8L),
        )

        HapticEffect.SELECTION_CHIP -> WaveformSpec(
            timings = longArrayOf(0L, 11L),
            amplitudes = intArrayOf(0, 88),
            fallbackTimings = longArrayOf(0L, 11L),
        )

        HapticEffect.SOFT_TAP -> WaveformSpec(
            timings = longArrayOf(0L, 12L),
            amplitudes = intArrayOf(0, 82),
            fallbackTimings = longArrayOf(0L, 12L),
        )

        HapticEffect.TOGGLE_ON -> WaveformSpec(
            timings = longArrayOf(0L, 8L, 14L, 14L),
            amplitudes = intArrayOf(0, 62, 0, 168),
            fallbackTimings = longArrayOf(0L, 10L, 16L, 14L),
        )

        HapticEffect.TOGGLE_OFF -> WaveformSpec(
            timings = longArrayOf(0L, 12L, 8L),
            amplitudes = intArrayOf(0, 104, 42),
            fallbackTimings = longArrayOf(0L, 12L),
        )

        HapticEffect.CONFIRM -> WaveformSpec(
            timings = longArrayOf(0L, 10L, 22L, 16L),
            amplitudes = intArrayOf(0, 92, 0, 188),
            fallbackTimings = longArrayOf(0L, 10L, 24L, 16L),
        )

        HapticEffect.REJECT -> WaveformSpec(
            timings = longArrayOf(0L, 18L, 42L, 22L, 42L, 16L),
            amplitudes = intArrayOf(0, 172, 0, 220, 0, 138),
            fallbackTimings = longArrayOf(0L, 18L, 42L, 22L, 42L, 16L),
        )

        HapticEffect.PULL_REFRESH_THRESHOLD -> WaveformSpec(
            timings = longArrayOf(0L, 16L, 18L, 16L, 14L),
            amplitudes = intArrayOf(0, 62, 110, 0, 178),
            fallbackTimings = longArrayOf(0L, 14L, 24L, 16L),
        )

        HapticEffect.OVERLAY_INTERRUPT -> WaveformSpec(
            timings = longArrayOf(0L, 20L, 44L, 12L),
            amplitudes = intArrayOf(0, 132, 0, 74),
            fallbackTimings = longArrayOf(0L, 18L, 46L, 12L),
        )

        HapticEffect.POSITIVE_GENTLE_SPARK -> WaveformSpec(
            timings = longArrayOf(0L, 12L, 58L, 14L, 52L, 18L, 74L, 12L, 62L, 10L),
            amplitudes = intArrayOf(0, 68, 0, 136, 0, 214, 0, 96, 0, 52),
            fallbackTimings = longArrayOf(0L, 12L, 56L, 16L, 54L, 20L, 72L, 12L),
        )

        HapticEffect.POSITIVE_CELEBRATION_CHIME -> WaveformSpec(
            timings = longArrayOf(
                0L, 18L, 22L, 24L, 26L, 14L, 40L, 16L, 40L, 22L, 62L, 36L,
                56L, 14L, 58L, 12L, 54L, 10L,
            ),
            amplitudes = intArrayOf(
                0, 58, 98, 144, 0, 138, 0, 184, 0, 234, 0, 246,
                0, 124, 0, 82, 0, 50,
            ),
            fallbackTimings = longArrayOf(0L, 20L, 42L, 16L, 42L, 24L, 60L, 36L, 58L, 14L),
        )

        HapticEffect.POSITIVE_MILESTONE_FANFARE -> WaveformSpec(
            timings = longArrayOf(
                0L, 18L, 22L, 24L, 26L,
                14L, 36L, 16L, 34L, 18L, 36L, 24L, 58L,
                20L, 24L, 22L, 34L, 42L, 58L, 18L, 54L, 14L, 50L, 10L,
            ),
            amplitudes = intArrayOf(
                0, 64, 108, 152, 0,
                142, 0, 182, 0, 218, 0, 250, 0,
                96, 158, 212, 0, 255, 0, 148, 0, 96, 0, 52,
            ),
            fallbackTimings = longArrayOf(0L, 20L, 36L, 16L, 36L, 20L, 38L, 26L, 62L, 42L, 58L, 16L),
        )

        HapticEffect.POSITIVE_CALM_SETTLE -> WaveformSpec(
            timings = longArrayOf(0L, 32L, 44L, 48L, 96L, 22L, 96L, 30L, 84L, 16L),
            amplitudes = intArrayOf(0, 38, 66, 92, 0, 62, 0, 72, 0, 36),
            fallbackTimings = longArrayOf(0L, 24L, 105L, 28L, 105L, 18L),
        )
    }

    /**
     * Legacy [PositiveHapticsPolicy.CompositionStep] compatibility projection for unit tests
     * and diagnostics.
     */
    fun defaultPauseSteps(effect: HapticEffect): List<PauseStep> {
        val allSupported = HapticPrimitive.entries.toSet()
        return resolveCompositionSteps(onsetSteps(effect), allSupported) ?: emptyList()
    }
}

/**
 * Unified Android hardware haptic player for SwipeGap.
 *
 * - Caches vibrator hardware capabilities per vibrator ID (zero repeated binder queries).
 * - Renders through the highest fidelity path supported by the device:
 *   API 36+ `BasicEnvelopeBuilder` <-> API 31+ duration-compensated LRA `Composition`
 *   -> API 26+ shaped amplitude `Waveform` -> predefined / basic fallback.
 * - Honors system touch-haptic settings and SwipeGap's positive-haptics toggle.
 */
object SwipeGapHaptics {

    private data class VibratorCapabilities(
        val vibratorId: Int,
        val hasVibrator: Boolean,
        val supportsEnvelope: Boolean,
        val envelopeLimits: SwipeGapHapticPolicy.EnvelopeLimits?,
        val supportedPrimitives: Set<SwipeGapHapticPolicy.HapticPrimitive>,
        val primitiveDurationsMs: Map<SwipeGapHapticPolicy.HapticPrimitive, Int>,
        val hasAmplitudeControl: Boolean,
        val hardwareTier: SwipeGapHapticPolicy.HardwareTier,
    )

    @Volatile
    private var cachedCapabilities: VibratorCapabilities? = null

    @Volatile
    private var lastScrubTickElapsedMs: Long = 0L

    private var protectedUntilElapsedMs = 0L

    fun detectHardwareTier(context: Context): SwipeGapHapticPolicy.HardwareTier = runCatching {
        val vibrator = resolveVibrator(context) ?: return@runCatching SwipeGapHapticPolicy.HardwareTier.UNAVAILABLE
        resolveCapabilities(vibrator).hardwareTier
    }.getOrDefault(SwipeGapHapticPolicy.HardwareTier.UNAVAILABLE)

    fun playPositive(
        context: Context,
        tier: HapticTier,
        forcePlay: Boolean = false,
    ): Boolean {
        if (!forcePlay && !storeFlow.value.enablePositiveHaptics) return false
        return play(
            context = context,
            effect = SwipeGapHapticPolicy.fromPositiveTier(tier),
            respectSystemTouchSetting = true,
        )
    }

    fun playOverlayCue(
        context: Context,
        effect: SwipeGapHapticPolicy.HapticEffect = SwipeGapHapticPolicy.HapticEffect.OVERLAY_INTERRUPT,
    ): Boolean = play(
        context = context,
        effect = effect,
        respectSystemTouchSetting = true,
    )

    fun playViewInteraction(
        view: View,
        effect: SwipeGapHapticPolicy.HapticEffect,
        fallbackViewConstant: Int,
    ): Boolean {
        if (!view.isHapticFeedbackEnabled) return false
        val played = play(
            context = view.context,
            effect = effect,
            respectSystemTouchSetting = true,
        )
        if (!played) {
            return runCatching { view.performHapticFeedback(fallbackViewConstant) }.getOrDefault(false)
        }
        return true
    }

    fun playScrubTick(
        view: View,
        minIntervalMs: Long = 24L,
    ): Boolean {
        if (!view.isHapticFeedbackEnabled) return false
        val now = SystemClock.elapsedRealtime()
        val decision = SwipeGapHapticPolicy.evaluateScrubCadence(
            nowElapsedMs = now,
            lastTickElapsedMs = lastScrubTickElapsedMs,
            minIntervalMs = minIntervalMs,
        )
        if (decision == SwipeGapHapticPolicy.ScrubDecision.DROP) return false
        lastScrubTickElapsedMs = now

        val effect = when (decision) {
            SwipeGapHapticPolicy.ScrubDecision.FAST_TICK -> SwipeGapHapticPolicy.HapticEffect.SCRUB_TICK_FAST
            SwipeGapHapticPolicy.ScrubDecision.CRISP_DETENT -> SwipeGapHapticPolicy.HapticEffect.SEGMENT_TICK
            SwipeGapHapticPolicy.ScrubDecision.DROP -> return false
        }
        val fallbackConstant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (decision == SwipeGapHapticPolicy.ScrubDecision.FAST_TICK) {
                HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
            } else {
                HapticFeedbackConstants.SEGMENT_TICK
            }
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        return playViewInteraction(view, effect, fallbackConstant)
    }

    @Synchronized
    fun play(
        context: Context,
        effect: SwipeGapHapticPolicy.HapticEffect,
        respectSystemTouchSetting: Boolean = true,
    ): Boolean {
        if (respectSystemTouchSetting && !isSystemTouchHapticsEnabled(context)) return false
        // Returning handled prevents the View fallback from interrupting the current reward.
        if (SwipeGapHapticPolicy.shouldSuppressInteraction(effect, SystemClock.elapsedRealtime(), protectedUntilElapsedMs)) return true
        return runCatching {
            val vibrator = resolveVibrator(context) ?: return@runCatching false
            val caps = resolveCapabilities(vibrator)
            if (!caps.hasVibrator) return@runCatching false
            val vibrationEffect = buildEffect(caps, effect) ?: return@runCatching false
            vibrateWithAttributes(vibrator, vibrationEffect)
            val protection = SwipeGapHapticPolicy.positiveFeedbackProtectionMs(effect)
            if (protection > 0L) protectedUntilElapsedMs = SystemClock.elapsedRealtime() + protection
            true
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun isSystemTouchHapticsEnabled(context: Context): Boolean {
        // Also honor the user's explicit touch-feedback toggle before touching hardware.
        return runCatching {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                1,
            ) != 0
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun resolveVibrator(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    private fun resolveCapabilities(vibrator: Vibrator): VibratorCapabilities {
        val id = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { vibrator.id }.getOrDefault(-1)
        } else {
            -1
        }
        cachedCapabilities?.let { cached ->
            if (cached.vibratorId == id) return cached
        }

        val hasVibrator = runCatching { vibrator.hasVibrator() }.getOrDefault(false)
        val hasAmplitudeControl = if (hasVibrator) {
            runCatching { vibrator.hasAmplitudeControl() }.getOrDefault(false)
        } else {
            false
        }

        val supportsEnvelope = if (hasVibrator && Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            runCatching { vibrator.areEnvelopeEffectsSupported() }.getOrDefault(false)
        } else {
            false
        }
        val envelopeLimits = if (supportsEnvelope && Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            runCatching {
                val info = vibrator.envelopeEffectInfo
                SwipeGapHapticPolicy.EnvelopeLimits(
                    maxSize = info.maxSize,
                    minPointDurationMs = info.minControlPointDurationMillis,
                    maxPointDurationMs = info.maxControlPointDurationMillis,
                    maxTotalDurationMs = info.maxDurationMillis,
                )
            }.getOrNull()
        } else {
            null
        }

        val supportedPrimitives = if (hasVibrator && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SwipeGapHapticPolicy.supportsReliablePrimitiveQuery(Build.VERSION.SDK_INT)
        ) {
            querySupportedPrimitives(vibrator)
        } else {
            emptySet()
        }

        val primitiveDurationsMs = if (
            supportedPrimitives.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            queryPrimitiveDurations(vibrator, supportedPrimitives)
        } else {
            SwipeGapHapticPolicy.DEFAULT_PRIMITIVE_DURATIONS_MS
        }

        val tier = SwipeGapHapticPolicy.resolveHardwareTier(
            hasVibrator = hasVibrator,
            supportsEnvelope = supportsEnvelope && envelopeLimits != null,
            supportedPrimitivesCount = supportedPrimitives.size,
            hasAmplitudeControl = hasAmplitudeControl,
        )

        return VibratorCapabilities(
            vibratorId = id,
            hasVibrator = hasVibrator,
            supportsEnvelope = supportsEnvelope && envelopeLimits != null,
            envelopeLimits = envelopeLimits,
            supportedPrimitives = supportedPrimitives,
            primitiveDurationsMs = primitiveDurationsMs,
            hasAmplitudeControl = hasAmplitudeControl,
            hardwareTier = tier,
        ).also { cachedCapabilities = it }
    }

    private fun buildEffect(
        caps: VibratorCapabilities,
        effect: SwipeGapHapticPolicy.HapticEffect,
    ): VibrationEffect? {
        val strategy = SwipeGapHapticPolicy.renderStrategy(effect)
        if (strategy == SwipeGapHapticPolicy.RenderStrategy.ENVELOPE_FIRST) {
            if (caps.supportsEnvelope && Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                buildEnvelopeOrNull(caps, effect)?.let { return it }
            }
            if (caps.supportedPrimitives.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                buildCompositionOrNull(caps, effect)?.let { return it }
            }
        } else {
            if (caps.supportedPrimitives.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                buildCompositionOrNull(caps, effect)?.let { return it }
            }
            if (caps.supportsEnvelope && Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                buildEnvelopeOrNull(caps, effect)?.let { return it }
            }
        }

        val spec = SwipeGapHapticPolicy.waveformSpec(effect)
        if (caps.hasAmplitudeControl) {
            return VibrationEffect.createWaveform(spec.timings, spec.amplitudes, -1)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            buildPredefinedFallbackOrNull(effect)?.let { return it }
        }
        return VibrationEffect.createWaveform(spec.fallbackTimings, -1)
    }

    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    private fun buildEnvelopeOrNull(
        caps: VibratorCapabilities,
        effect: SwipeGapHapticPolicy.HapticEffect,
    ): VibrationEffect? {
        val limits = caps.envelopeLimits ?: return null
        val rawSpec = SwipeGapHapticPolicy.envelopeSpec(effect) ?: return null
        val fitted = SwipeGapHapticPolicy.fitEnvelopeToLimits(rawSpec, limits) ?: return null
        return runCatching {
            val builder = VibrationEffect.BasicEnvelopeBuilder()
                .setInitialSharpness(fitted.initialSharpness)
            for (point in fitted.points) {
                builder.addControlPoint(point.intensity, point.sharpness, point.durationMs)
            }
            builder.build()
        }.getOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun buildCompositionOrNull(
        caps: VibratorCapabilities,
        effect: SwipeGapHapticPolicy.HapticEffect,
    ): VibrationEffect? {
        val onsetSteps = SwipeGapHapticPolicy.onsetSteps(effect)
        val pauseSteps = SwipeGapHapticPolicy.resolveCompositionSteps(
            steps = onsetSteps,
            supported = caps.supportedPrimitives,
            durationsMs = caps.primitiveDurationsMs,
        ) ?: return null
        return runCatching {
            val composition = VibrationEffect.startComposition()
            for (step in pauseSteps) {
                addPrimitiveStep(composition, step)
            }
            composition.compose()
        }.getOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun buildPredefinedFallbackOrNull(
        effect: SwipeGapHapticPolicy.HapticEffect,
    ): VibrationEffect? = when (effect) {
        SwipeGapHapticPolicy.HapticEffect.SEGMENT_TICK,
        SwipeGapHapticPolicy.HapticEffect.SCRUB_TICK_FAST,
        SwipeGapHapticPolicy.HapticEffect.SELECTION_CHIP,
        SwipeGapHapticPolicy.HapticEffect.SOFT_TAP,
        -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)

        SwipeGapHapticPolicy.HapticEffect.TOGGLE_ON,
        SwipeGapHapticPolicy.HapticEffect.TOGGLE_OFF,
        SwipeGapHapticPolicy.HapticEffect.CONFIRM,
        -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)

        SwipeGapHapticPolicy.HapticEffect.REJECT ->
            VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)

        SwipeGapHapticPolicy.HapticEffect.OVERLAY_INTERRUPT ->
            VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)

        else -> null
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun querySupportedPrimitives(
        vibrator: Vibrator,
    ): Set<SwipeGapHapticPolicy.HapticPrimitive> = buildSet {
        if (runCatching { vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK) }.getOrDefault(false)) {
            add(SwipeGapHapticPolicy.HapticPrimitive.CLICK)
        }
        if (runCatching { vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK) }.getOrDefault(false)) {
            add(SwipeGapHapticPolicy.HapticPrimitive.TICK)
        }
        if (runCatching { vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE) }.getOrDefault(false)) {
            add(SwipeGapHapticPolicy.HapticPrimitive.QUICK_RISE)
        }
        if (runCatching { vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE) }.getOrDefault(false)) {
            add(SwipeGapHapticPolicy.HapticPrimitive.SLOW_RISE)
        }
        if (runCatching { vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL) }.getOrDefault(false)) {
            add(SwipeGapHapticPolicy.HapticPrimitive.QUICK_FALL)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (runCatching { vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK) }.getOrDefault(false)) {
                add(SwipeGapHapticPolicy.HapticPrimitive.LOW_TICK)
            }
            if (runCatching { vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD) }.getOrDefault(false)) {
                add(SwipeGapHapticPolicy.HapticPrimitive.THUD)
            }
            if (runCatching { vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_SPIN) }.getOrDefault(false)) {
                add(SwipeGapHapticPolicy.HapticPrimitive.SPIN)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun queryPrimitiveDurations(
        vibrator: Vibrator,
        supported: Set<SwipeGapHapticPolicy.HapticPrimitive>,
    ): Map<SwipeGapHapticPolicy.HapticPrimitive, Int> {
        val map = SwipeGapHapticPolicy.DEFAULT_PRIMITIVE_DURATIONS_MS.toMutableMap()
        fun readDuration(primitive: SwipeGapHapticPolicy.HapticPrimitive, duration: Int?) {
            if (duration != null && duration > 0) {
                map[primitive] = duration
            }
        }
        if (SwipeGapHapticPolicy.HapticPrimitive.CLICK in supported) {
            readDuration(
                SwipeGapHapticPolicy.HapticPrimitive.CLICK,
                runCatching { vibrator.getPrimitiveDurations(VibrationEffect.Composition.PRIMITIVE_CLICK).firstOrNull() }.getOrNull(),
            )
        }
        if (SwipeGapHapticPolicy.HapticPrimitive.TICK in supported) {
            readDuration(
                SwipeGapHapticPolicy.HapticPrimitive.TICK,
                runCatching { vibrator.getPrimitiveDurations(VibrationEffect.Composition.PRIMITIVE_TICK).firstOrNull() }.getOrNull(),
            )
        }
        if (SwipeGapHapticPolicy.HapticPrimitive.LOW_TICK in supported) {
            readDuration(
                SwipeGapHapticPolicy.HapticPrimitive.LOW_TICK,
                runCatching { vibrator.getPrimitiveDurations(VibrationEffect.Composition.PRIMITIVE_LOW_TICK).firstOrNull() }.getOrNull(),
            )
        }
        if (SwipeGapHapticPolicy.HapticPrimitive.THUD in supported) {
            readDuration(
                SwipeGapHapticPolicy.HapticPrimitive.THUD,
                runCatching { vibrator.getPrimitiveDurations(VibrationEffect.Composition.PRIMITIVE_THUD).firstOrNull() }.getOrNull(),
            )
        }
        if (SwipeGapHapticPolicy.HapticPrimitive.QUICK_RISE in supported) {
            readDuration(
                SwipeGapHapticPolicy.HapticPrimitive.QUICK_RISE,
                runCatching { vibrator.getPrimitiveDurations(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE).firstOrNull() }.getOrNull(),
            )
        }
        if (SwipeGapHapticPolicy.HapticPrimitive.SLOW_RISE in supported) {
            readDuration(
                SwipeGapHapticPolicy.HapticPrimitive.SLOW_RISE,
                runCatching { vibrator.getPrimitiveDurations(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE).firstOrNull() }.getOrNull(),
            )
        }
        if (SwipeGapHapticPolicy.HapticPrimitive.QUICK_FALL in supported) {
            readDuration(
                SwipeGapHapticPolicy.HapticPrimitive.QUICK_FALL,
                runCatching { vibrator.getPrimitiveDurations(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL).firstOrNull() }.getOrNull(),
            )
        }
        if (SwipeGapHapticPolicy.HapticPrimitive.SPIN in supported) {
            readDuration(
                SwipeGapHapticPolicy.HapticPrimitive.SPIN,
                runCatching { vibrator.getPrimitiveDurations(VibrationEffect.Composition.PRIMITIVE_SPIN).firstOrNull() }.getOrNull(),
            )
        }
        return map
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun addPrimitiveStep(
        composition: VibrationEffect.Composition,
        step: SwipeGapHapticPolicy.PauseStep,
    ) {
        when (step.primitive) {
            SwipeGapHapticPolicy.HapticPrimitive.CLICK ->
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, step.scale, step.pauseMs)

            SwipeGapHapticPolicy.HapticPrimitive.TICK ->
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, step.scale, step.pauseMs)

            SwipeGapHapticPolicy.HapticPrimitive.QUICK_RISE ->
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, step.scale, step.pauseMs)

            SwipeGapHapticPolicy.HapticPrimitive.SLOW_RISE ->
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE, step.scale, step.pauseMs)

            SwipeGapHapticPolicy.HapticPrimitive.QUICK_FALL ->
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, step.scale, step.pauseMs)

            SwipeGapHapticPolicy.HapticPrimitive.LOW_TICK ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, step.scale, step.pauseMs)
                } else {
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, step.scale, step.pauseMs)
                }

            SwipeGapHapticPolicy.HapticPrimitive.THUD ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, step.scale, step.pauseMs)
                } else {
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, step.scale, step.pauseMs)
                }

            SwipeGapHapticPolicy.HapticPrimitive.SPIN ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_SPIN, step.scale, step.pauseMs)
                } else {
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, step.scale, step.pauseMs)
                }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateWithAttributes(vibrator: Vibrator, effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)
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
