package io.github.wskeei.swipegap.ui.home

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.RequiresApi
import io.github.wskeei.swipegap.ui.style.SwipeGapHapticPolicy

/**
 * Pure Kotlin tactile choreography policy for the Morning Wake Check-In experience.
 *
 * Calibrated for linear resonant actuators (LRA) across Android 8–16 (API 26–37),
 * providing 7 distinct emotional signatures that remain subtle yet unmistakably tactile
 * in both in-app Dialogs and Service-hosted system overlays.
 */
object MorningWakeHapticPolicy {

    enum class Cue {
        /** Featherlight velvet pulse as the dawn sheet settles into view (never startling). */
        DAWN_ENTRANCE,

        /** Crisp watch-crown ratchet tick for quick wake offset chips. */
        OFFSET_CHIP,

        /** Finer mechanical micro-detent for inline hour/minute and +/-5m/15m stepping. */
        TIME_STEP,

        /** Muted soft thud when a time adjustment hits a boundary (00:00 / 23:59). */
        TIME_BOUNDARY,

        /** Signature Apple Health / Apple Pay rising double-beat for "Already awake". */
        SUNRISE_CONFIRM,

        /** Gentle descending double-breath pulse for "Sleep a bit more". */
        SLEEPY_LULLABY,

        /** Light neutral tap for Skip / Close. */
        DISMISS_SOFT,
    }

    enum class Primitive {
        LOW_TICK,
        TICK,
        CLICK,
        THUD,
        QUICK_RISE,
        QUICK_FALL,
    }

    data class PrimitiveStep(
        val primitive: Primitive,
        val scale: Float,
        val delayMs: Int,
    )

    data class WaveformSpec(
        val timings: LongArray,
        val amplitudes: IntArray,
        val oneShotDurationMs: Long,
        val fallbackTimings: LongArray,
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is WaveformSpec) return false
            return timings.contentEquals(other.timings) &&
                amplitudes.contentEquals(other.amplitudes) &&
                oneShotDurationMs == other.oneShotDurationMs &&
                fallbackTimings.contentEquals(other.fallbackTimings)
        }

        override fun hashCode(): Int {
            var result = timings.contentHashCode()
            result = 31 * result + amplitudes.contentHashCode()
            result = 31 * result + oneShotDurationMs.hashCode()
            result = 31 * result + fallbackTimings.contentHashCode()
            return result
        }
    }

    /** Ideal LRA primitive choreography for each morning wake cue. */
    fun idealSteps(cue: Cue): List<PrimitiveStep> = when (cue) {
        Cue.DAWN_ENTRANCE -> listOf(
            PrimitiveStep(Primitive.LOW_TICK, scale = 0.54f, delayMs = 0),
        )

        Cue.OFFSET_CHIP -> listOf(
            PrimitiveStep(Primitive.TICK, scale = 0.72f, delayMs = 0),
        )

        Cue.TIME_STEP -> listOf(
            PrimitiveStep(Primitive.LOW_TICK, scale = 0.62f, delayMs = 0),
        )

        Cue.TIME_BOUNDARY -> listOf(
            PrimitiveStep(Primitive.THUD, scale = 0.68f, delayMs = 0),
            PrimitiveStep(Primitive.LOW_TICK, scale = 0.36f, delayMs = 36),
        )

        // Crisp light lead-in -> ~65ms breath -> confident rising confirmation beat
        Cue.SUNRISE_CONFIRM -> listOf(
            PrimitiveStep(Primitive.TICK, scale = 0.64f, delayMs = 0),
            PrimitiveStep(Primitive.CLICK, scale = 0.96f, delayMs = 65),
        )

        // Soft settling tap -> ~88ms calm pause -> softer fading exhale
        Cue.SLEEPY_LULLABY -> listOf(
            PrimitiveStep(Primitive.THUD, scale = 0.48f, delayMs = 0),
            PrimitiveStep(Primitive.LOW_TICK, scale = 0.28f, delayMs = 88),
        )

        Cue.DISMISS_SOFT -> listOf(
            PrimitiveStep(Primitive.LOW_TICK, scale = 0.46f, delayMs = 0),
        )
    }

    /**
     * Resolves [idealSteps] against the set of hardware primitives supported by the active motor,
     * substituting unsupported primitives gracefully instead of degrading to coarse buzzes.
     */
    fun resolvePrimitiveSteps(
        cue: Cue,
        supported: Set<Primitive>,
    ): List<PrimitiveStep>? {
        if (supported.isEmpty()) return null
        val steps = idealSteps(cue)
        val resolved = ArrayList<PrimitiveStep>(steps.size)
        for (step in steps) {
            val mapped = substitute(step, supported) ?: return null
            resolved += mapped
        }
        return resolved
    }

    private fun substitute(
        step: PrimitiveStep,
        supported: Set<Primitive>,
    ): PrimitiveStep? {
        if (step.primitive in supported) return step
        return when (step.primitive) {
            Primitive.LOW_TICK -> when {
                Primitive.TICK in supported ->
                    step.copy(primitive = Primitive.TICK, scale = (step.scale * 0.72f).coerceIn(0.20f, 1.0f))
                Primitive.CLICK in supported ->
                    step.copy(primitive = Primitive.CLICK, scale = (step.scale * 0.50f).coerceIn(0.18f, 1.0f))
                else -> null
            }

            Primitive.TICK -> when {
                Primitive.LOW_TICK in supported ->
                    step.copy(primitive = Primitive.LOW_TICK, scale = (step.scale * 1.12f).coerceIn(0.25f, 1.0f))
                Primitive.CLICK in supported ->
                    step.copy(primitive = Primitive.CLICK, scale = (step.scale * 0.68f).coerceIn(0.22f, 1.0f))
                else -> null
            }

            Primitive.CLICK -> when {
                Primitive.TICK in supported ->
                    step.copy(primitive = Primitive.TICK, scale = (step.scale * 0.96f).coerceIn(0.30f, 1.0f))
                Primitive.THUD in supported ->
                    step.copy(primitive = Primitive.THUD, scale = (step.scale * 0.90f).coerceIn(0.30f, 1.0f))
                else -> null
            }

            Primitive.THUD -> when {
                Primitive.QUICK_FALL in supported ->
                    step.copy(primitive = Primitive.QUICK_FALL, scale = (step.scale * 0.90f).coerceIn(0.24f, 1.0f))
                Primitive.LOW_TICK in supported ->
                    step.copy(primitive = Primitive.LOW_TICK, scale = (step.scale * 0.95f).coerceIn(0.24f, 1.0f))
                Primitive.TICK in supported ->
                    step.copy(primitive = Primitive.TICK, scale = (step.scale * 0.78f).coerceIn(0.24f, 1.0f))
                Primitive.CLICK in supported ->
                    step.copy(primitive = Primitive.CLICK, scale = (step.scale * 0.68f).coerceIn(0.22f, 1.0f))
                else -> null
            }

            Primitive.QUICK_RISE -> when {
                Primitive.TICK in supported ->
                    step.copy(primitive = Primitive.TICK, scale = (step.scale * 0.80f).coerceIn(0.24f, 1.0f))
                Primitive.CLICK in supported ->
                    step.copy(primitive = Primitive.CLICK, scale = (step.scale * 0.70f).coerceIn(0.24f, 1.0f))
                else -> null
            }

            Primitive.QUICK_FALL -> when {
                Primitive.LOW_TICK in supported ->
                    step.copy(primitive = Primitive.LOW_TICK, scale = (step.scale * 0.85f).coerceIn(0.22f, 1.0f))
                Primitive.TICK in supported ->
                    step.copy(primitive = Primitive.TICK, scale = (step.scale * 0.70f).coerceIn(0.22f, 1.0f))
                Primitive.CLICK in supported ->
                    step.copy(primitive = Primitive.CLICK, scale = (step.scale * 0.55f).coerceIn(0.20f, 1.0f))
                else -> null
            }
        }
    }

    /**
     * Calibrated API 26–29 amplitude waveforms and non-amplitude fallback timings.
     * Short, actively damped transients avoid cheap buzzing on older ERM/LRA motors.
     */
    fun waveformSpec(cue: Cue): WaveformSpec = when (cue) {
        Cue.DAWN_ENTRANCE -> WaveformSpec(
            timings = longArrayOf(0L, 14L, 10L),
            amplitudes = intArrayOf(0, 82, 32),
            oneShotDurationMs = 14L,
            fallbackTimings = longArrayOf(0L, 14L),
        )

        Cue.OFFSET_CHIP -> WaveformSpec(
            timings = longArrayOf(0L, 12L),
            amplitudes = intArrayOf(0, 128),
            oneShotDurationMs = 12L,
            fallbackTimings = longArrayOf(0L, 12L),
        )

        Cue.TIME_STEP -> WaveformSpec(
            timings = longArrayOf(0L, 10L),
            amplitudes = intArrayOf(0, 96),
            oneShotDurationMs = 10L,
            fallbackTimings = longArrayOf(0L, 10L),
        )

        Cue.TIME_BOUNDARY -> WaveformSpec(
            timings = longArrayOf(0L, 18L, 38L, 12L),
            amplitudes = intArrayOf(0, 148, 0, 76),
            oneShotDurationMs = 20L,
            fallbackTimings = longArrayOf(0L, 16L, 38L, 12L),
        )

        Cue.SUNRISE_CONFIRM -> WaveformSpec(
            timings = longArrayOf(0L, 12L, 65L, 22L),
            amplitudes = intArrayOf(0, 132, 0, 228),
            oneShotDurationMs = 24L,
            fallbackTimings = longArrayOf(0L, 12L, 65L, 22L),
        )

        Cue.SLEEPY_LULLABY -> WaveformSpec(
            timings = longArrayOf(0L, 18L, 86L, 16L),
            amplitudes = intArrayOf(0, 96, 0, 48),
            oneShotDurationMs = 18L,
            fallbackTimings = longArrayOf(0L, 16L, 86L, 14L),
        )

        Cue.DISMISS_SOFT -> WaveformSpec(
            timings = longArrayOf(0L, 10L),
            amplitudes = intArrayOf(0, 76),
            oneShotDurationMs = 10L,
            fallbackTimings = longArrayOf(0L, 10L),
        )
    }

    fun viewFallback(cue: Cue, sdkInt: Int): Int = when (cue) {
        Cue.DAWN_ENTRANCE -> HapticFeedbackConstants.CLOCK_TICK
        Cue.OFFSET_CHIP ->
            if (sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.SEGMENT_TICK
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
        Cue.TIME_STEP ->
            if (sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
        Cue.TIME_BOUNDARY ->
            if (sdkInt >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
        Cue.SUNRISE_CONFIRM ->
            if (sdkInt >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
        Cue.SLEEPY_LULLABY ->
            if (sdkInt >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.GESTURE_END
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
        Cue.DISMISS_SOFT -> HapticFeedbackConstants.CLOCK_TICK
    }

    /**
     * System haptic gating policy:
     * - API 33+: `Settings.System.HAPTIC_FEEDBACK_ENABLED` is deprecated and frequently stale (0)
     *   on modern Pixel/HyperOS/OneUI/ColorOS ROMs. We honor the master `vibrate_on` toggle here
     *   and let `VibrationAttributes.USAGE_TOUCH` natively respect the OS touch-haptics setting.
     * - API 26–32: Honors `Settings.System.HAPTIC_FEEDBACK_ENABLED` (defaulting to enabled on read
     *   errors instead of silently muting all haptics).
     */
    fun shouldAllowHaptics(
        sdkInt: Int,
        masterVibrateOn: Int?,
        legacyTouchHapticsEnabled: Int?,
    ): Boolean = if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
        (masterVibrateOn ?: 1) != 0
    } else {
        (legacyTouchHapticsEnabled ?: 1) != 0
    }
}

/**
 * Reliable hardware haptic engine for the Morning Wake Check-In modal & overlay service.
 *
 * Works identically inside in-app Dialogs (`Activity` context) and `MorningWakeOverlayService`
 * (`Service` context):
 * 1. API 31+: `VibratorManager` (API 31+) / `Vibrator` `VibrationEffect.Composition` with
 *    `areAllPrimitivesSupported` probing and graceful per-primitive substitution.
 * 2. API 26–30 (or non-primitive motors): Calibrated `createWaveform` with amplitude control,
 *    or `createOneShot` / fallback waveform on basic motors.
 * 3. `View.performHapticFeedback` fallback (`CONFIRM` / `SEGMENT_TICK` / `CLOCK_TICK` / `REJECT`)
 *    if hardware vibration is unavailable or rejected by OEM policy.
 */
object MorningWakeHaptics {

    private data class CachedMotorCaps(
        val vibratorId: Int,
        val hasVibrator: Boolean,
        val hasAmplitudeControl: Boolean,
        val supportedPrimitives: Set<MorningWakeHapticPolicy.Primitive>,
    )

    @Volatile
    private var cachedCaps: CachedMotorCaps? = null

    fun play(
        context: Context,
        view: View?,
        cue: MorningWakeHapticPolicy.Cue,
    ): Boolean {
        if (view?.isHapticFeedbackEnabled == false || !isHapticsAllowed(context)) return false
        val hardwarePlayed = playHardware(context, cue)
        if (hardwarePlayed) return true
        return playViewFallback(view, cue)
    }

    private fun isHapticsAllowed(context: Context): Boolean {
        val resolver = context.contentResolver
        val masterVibrateOn = runCatching {
            Settings.System.getInt(resolver, "vibrate_on", 1)
        }.getOrNull()
        @Suppress("DEPRECATION")
        val legacyTouchEnabled = runCatching {
            Settings.System.getInt(resolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1)
        }.getOrNull()
        return MorningWakeHapticPolicy.shouldAllowHaptics(
            sdkInt = Build.VERSION.SDK_INT,
            masterVibrateOn = masterVibrateOn,
            legacyTouchHapticsEnabled = legacyTouchEnabled,
        )
    }

    private fun playHardware(
        context: Context,
        cue: MorningWakeHapticPolicy.Cue,
    ): Boolean = runCatching {
        val vibrator = resolveVibrator(context) ?: return@runCatching false
        val caps = resolveCaps(vibrator)
        if (!caps.hasVibrator) return@runCatching false
        val effect = buildVibrationEffect(caps, cue) ?: return@runCatching false
        vibrate(vibrator, effect)
        true
    }.getOrDefault(false)

    @Suppress("DEPRECATION")
    private fun resolveVibrator(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    private fun resolveCaps(vibrator: Vibrator): CachedMotorCaps {
        val id = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { vibrator.id }.getOrDefault(-1)
        } else {
            -1
        }
        cachedCaps?.let { existing ->
            if (existing.vibratorId == id) return existing
        }

        val hasVibrator = runCatching { vibrator.hasVibrator() }.getOrDefault(false)
        val hasAmplitude = if (hasVibrator) {
            runCatching { vibrator.hasAmplitudeControl() }.getOrDefault(false)
        } else {
            false
        }
        val primitives = if (hasVibrator && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SwipeGapHapticPolicy.supportsReliablePrimitiveQuery(Build.VERSION.SDK_INT)
        ) {
            querySupportedPrimitives(vibrator)
        } else {
            emptySet()
        }

        return CachedMotorCaps(
            vibratorId = id,
            hasVibrator = hasVibrator,
            hasAmplitudeControl = hasAmplitude,
            supportedPrimitives = primitives,
        ).also { cachedCaps = it }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun querySupportedPrimitives(
        vibrator: Vibrator,
    ): Set<MorningWakeHapticPolicy.Primitive> = buildSet {
        fun check(id: Int): Boolean =
            runCatching { vibrator.areAllPrimitivesSupported(id) }.getOrDefault(false)

        if (check(VibrationEffect.Composition.PRIMITIVE_CLICK)) {
            add(MorningWakeHapticPolicy.Primitive.CLICK)
        }
        if (check(VibrationEffect.Composition.PRIMITIVE_TICK)) {
            add(MorningWakeHapticPolicy.Primitive.TICK)
        }
        if (check(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE)) {
            add(MorningWakeHapticPolicy.Primitive.QUICK_RISE)
        }
        if (check(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL)) {
            add(MorningWakeHapticPolicy.Primitive.QUICK_FALL)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (check(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)) {
                add(MorningWakeHapticPolicy.Primitive.LOW_TICK)
            }
            if (check(VibrationEffect.Composition.PRIMITIVE_THUD)) {
                add(MorningWakeHapticPolicy.Primitive.THUD)
            }
        }
    }

    private fun buildVibrationEffect(
        caps: CachedMotorCaps,
        cue: MorningWakeHapticPolicy.Cue,
    ): VibrationEffect? {
        if (caps.supportedPrimitives.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            buildComposition(caps.supportedPrimitives, cue)?.let { return it }
        }
        val spec = MorningWakeHapticPolicy.waveformSpec(cue)
        if (caps.hasAmplitudeControl) {
            return VibrationEffect.createWaveform(spec.timings, spec.amplitudes, -1)
        }
        return if (spec.fallbackTimings.size <= 2) {
            VibrationEffect.createOneShot(spec.oneShotDurationMs, VibrationEffect.DEFAULT_AMPLITUDE)
        } else {
            VibrationEffect.createWaveform(spec.fallbackTimings, -1)
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun buildComposition(
        supported: Set<MorningWakeHapticPolicy.Primitive>,
        cue: MorningWakeHapticPolicy.Cue,
    ): VibrationEffect? {
        val steps = MorningWakeHapticPolicy.resolvePrimitiveSteps(cue, supported) ?: return null
        return runCatching {
            val composition = VibrationEffect.startComposition()
            for (step in steps) {
                val primitiveId = when (step.primitive) {
                    MorningWakeHapticPolicy.Primitive.CLICK ->
                        VibrationEffect.Composition.PRIMITIVE_CLICK
                    MorningWakeHapticPolicy.Primitive.TICK ->
                        VibrationEffect.Composition.PRIMITIVE_TICK
                    MorningWakeHapticPolicy.Primitive.QUICK_RISE ->
                        VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
                    MorningWakeHapticPolicy.Primitive.QUICK_FALL ->
                        VibrationEffect.Composition.PRIMITIVE_QUICK_FALL
                    MorningWakeHapticPolicy.Primitive.LOW_TICK ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                        } else {
                            VibrationEffect.Composition.PRIMITIVE_TICK
                        }
                    MorningWakeHapticPolicy.Primitive.THUD ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            VibrationEffect.Composition.PRIMITIVE_THUD
                        } else {
                            VibrationEffect.Composition.PRIMITIVE_CLICK
                        }
                }
                composition.addPrimitive(
                    primitiveId,
                    step.scale.coerceIn(0.15f, 1.0f),
                    step.delayMs.coerceAtLeast(0),
                )
            }
            composition.compose()
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun vibrate(vibrator: Vibrator, effect: VibrationEffect) {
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

    private fun playViewFallback(
        view: View?,
        cue: MorningWakeHapticPolicy.Cue,
    ): Boolean {
        if (view == null) return false
        val constant = MorningWakeHapticPolicy.viewFallback(cue, Build.VERSION.SDK_INT)
        return runCatching {
            view.performHapticFeedback(constant)
        }.getOrDefault(false)
    }
}
