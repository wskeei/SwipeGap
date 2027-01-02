package io.github.wskeei.swipegap.ui.style

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset
import kotlin.math.abs

/**
 * Unified Apple Liquid Glass spring physics, gesture math, scroll-minimization policy,
 * and tiered haptic feedback system. Every motion spec automatically respects
 * [LiquidGlassPolicy.AccessibilityState.reduceMotion].
 */
object LiquidGlassMotion {
    fun <T> dropletPositionSpring(
        reduceMotion: Boolean = false,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (reduceMotion) snap() else spring(
        dampingRatio = 0.68f,
        stiffness = 460f,
        visibilityThreshold = visibilityThreshold,
    )

    fun <T> dropletSwitchSpring(
        reduceMotion: Boolean = false,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (reduceMotion) snap() else spring(
        dampingRatio = 0.66f,
        stiffness = 500f,
        visibilityThreshold = visibilityThreshold,
    )

    fun <T> dropletEngagementSpring(
        reduceMotion: Boolean = false,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (reduceMotion) snap() else spring(
        dampingRatio = 0.80f,
        stiffness = 620f,
        visibilityThreshold = visibilityThreshold,
    )

    fun <T> dropletDeformSpring(
        reduceMotion: Boolean = false,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (reduceMotion) snap() else spring(
        dampingRatio = 0.68f,
        stiffness = 480f,
        visibilityThreshold = visibilityThreshold,
    )


    fun <T> pressSpring(reduceMotion: Boolean): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else spring(dampingRatio = 0.82f, stiffness = 850f)

    fun <T> wheelSpring(reduceMotion: Boolean): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else spring(dampingRatio = 0.92f, stiffness = 680f)

    /** Snappy tactile spring for switches, pill presses, and micro-confirmations. */
    fun <T> snappySpring(
        reduceMotion: Boolean = false,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (reduceMotion) {
        snap()
    } else {
        spring(
            dampingRatio = 0.72f,
            stiffness = 520f,
            visibilityThreshold = visibilityThreshold,
        )
    }

    /** Fluid gel-like spring for gliding tab/segmented lenses and capsule morphing. */
    fun <T> fluidSpring(
        reduceMotion: Boolean = false,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (reduceMotion) {
        snap()
    } else {
        spring(
            dampingRatio = 0.78f,
            stiffness = 420f,
            visibilityThreshold = visibilityThreshold,
        )
    }

    /** Gentle settling spring for dialogs, bottom sheets, card expansions, and bar minimization. */
    fun <T> gentleSpring(
        reduceMotion: Boolean = false,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (reduceMotion) {
        snap()
    } else {
        spring(
            dampingRatio = 0.86f,
            stiffness = 300f,
            visibilityThreshold = visibilityThreshold,
        )
    }

    /** Critically damped Apple iOS push/pop route transition spring. */
    fun pageTransitionOffsetSpec(
        reduceMotion: Boolean = false,
    ): FiniteAnimationSpec<IntOffset> = if (reduceMotion) {
        snap()
    } else {
        spring(
            dampingRatio = 0.96f,
            stiffness = 390f,
            visibilityThreshold = IntOffset(1, 1),
        )
    }

    fun pageFadeSpec(
        reduceMotion: Boolean = false,
    ): FiniteAnimationSpec<Float> = if (reduceMotion) {
        snap()
    } else {
        tween(durationMillis = 260)
    }

    fun <T> colorTween(
        reduceMotion: Boolean = false,
        durationMillis: Int = 180,
    ): FiniteAnimationSpec<T> = if (reduceMotion) {
        snap()
    } else {
        tween(durationMillis = durationMillis)
    }

    fun floatSpring(
        dampingRatio: Float = Spring.DampingRatioNoBouncy,
        stiffness: Float = Spring.StiffnessMedium,
        reduceMotion: Boolean = false,
    ): FiniteAnimationSpec<Float> = if (reduceMotion) {
        snap()
    } else {
        spring(dampingRatio = dampingRatio, stiffness = stiffness)
    }

    // ---- Pure Kotlin gesture & scroll-minimization policies (JVM-testable) ----

    /**
     * Resolves whether the floating bottom Tab Bar should minimize on vertical scroll.
     * Negative [accumulatedScrollY] indicates scrolling down through content (finger moving up);
     * positive indicates scrolling back up.
     */
    fun resolveTabBarMinimized(
        currentMinimized: Boolean,
        accumulatedScrollY: Float,
        minimizeThresholdPx: Float,
        expandThresholdPx: Float,
        reduceMotion: Boolean,
    ): Boolean {
        if (reduceMotion) return false
        return when {
            !currentMinimized && accumulatedScrollY <= -minimizeThresholdPx -> true
            currentMinimized && accumulatedScrollY >= expandThresholdPx -> false
            else -> currentMinimized
        }
    }

    /** Maps a horizontal pointer coordinate inside a segmented track or tab bar to an index. */
    fun resolveScrubIndex(
        pointerX: Float,
        trackWidthPx: Float,
        itemCount: Int,
    ): Int {
        if (itemCount <= 1 || trackWidthPx <= 0f) return 0
        val ratio = (pointerX / trackWidthPx).coerceIn(0f, 0.9999f)
        return (ratio * itemCount).toInt().coerceIn(0, itemCount - 1)
    }

    /**
     * Computes subtle Liquid Glass gel stretch (scaleX, scaleY) during active lens scrubbing.
     * Returns (1f, 1f) immediately when [reduceMotion] is true or not dragging.
     */
    fun resolveGelStretchScale(
        dragDeltaPx: Float,
        isDragging: Boolean,
        reduceMotion: Boolean,
    ): Pair<Float, Float> {
        val amount = if (isDragging && !reduceMotion) 1f else 0f
        return withGelStretch(dragDeltaPx, amount) { x, y -> x to y }
    }

    internal inline fun <T> withGelStretch(deltaPx: Float, amount: Float, apply: (Float, Float) -> T): T {
        val speed = (abs(deltaPx) / 28f).coerceIn(0f, 1f)
        return apply(1f + (0.03f + speed * 0.05f) * amount, 1f + (0.03f - speed * 0.04f) * amount)
    }

    /** Resolves final boolean state after dragging a capsule switch thumb. */
    fun resolveSwitchDragChecked(
        progress: Float,
        velocityX: Float,
        currentChecked: Boolean,
    ): Boolean = when {
        velocityX > 320f -> true
        velocityX < -320f -> false
        progress >= 0.5f -> true
        progress < 0.5f -> false
        else -> currentChecked
    }
}

/**
 * Tiered Apple-style tactile feedback helper backed by [SwipeGapHaptics].
 * Renders calibrated LRA primitives / API 36+ envelopes with cadence-aware scrub coalescing,
 * honoring system touch-feedback settings and gracefully degrading to `View.performHapticFeedback`.
 */
object LiquidGlassHaptics {
    fun tapLight(view: View) = softTap(view)
    fun buttonPress(view: View) = softTap(view)
    fun tabSelect(view: View) = segmentTick(view)
    fun toggleOn(view: View) = toggle(view, true)
    fun toggleOff(view: View) = toggle(view, false)
    fun scrubTick(view: View) = segmentTick(view)
    fun wheelDetent(view: View) = scrubTick(view)
    fun success(view: View) = confirm(view)
    fun destructiveWarn(view: View) = reject(view)

    fun boundary(view: View) = pulse(view, SwipeGapHapticPolicy.HapticEffect.BOUNDARY)
    fun sheetSettle(view: View) = pulse(view, SwipeGapHapticPolicy.HapticEffect.SHEET_SETTLE)
    fun lockEngage(view: View) = pulse(view, SwipeGapHapticPolicy.HapticEffect.LOCK_ENGAGE)
    fun lockUnlock(view: View) = pulse(view, SwipeGapHapticPolicy.HapticEffect.LOCK_UNLOCK)

    private fun pulse(view: View, effect: SwipeGapHapticPolicy.HapticEffect) {
        SwipeGapHaptics.playViewInteraction(view, effect, HapticFeedbackConstants.CLOCK_TICK)
    }


    /**
     * Crisp watch-detent micro-tick when stepping or scrubbing across tabs, segments, or charts.
     * Automatically coalesces rapid bursts and lightens intensity during fast scrubbing.
     */
    fun segmentTick(view: View) {
        SwipeGapHaptics.playScrubTick(view)
    }

    /** Crisp light selection tap for filter chips and pill selectors. */
    fun selectionChip(view: View) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        SwipeGapHaptics.playViewInteraction(
            view = view,
            effect = SwipeGapHapticPolicy.HapticEffect.SELECTION_CHIP,
            fallbackViewConstant = fallback,
        )
    }

    /** Subtle neutral tap for secondary tonal actions and glass toolbar pills. */
    fun softTap(view: View) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CLOCK_TICK
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        SwipeGapHaptics.playViewInteraction(
            view = view,
            effect = SwipeGapHapticPolicy.HapticEffect.SOFT_TAP,
            fallbackViewConstant = fallback,
        )
    }

    /** Distinct rising snap for ON vs soft settling release for OFF on switches and checkboxes. */
    fun toggle(view: View, checked: Boolean) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (checked) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        SwipeGapHaptics.playViewInteraction(
            view = view,
            effect = if (checked) {
                SwipeGapHapticPolicy.HapticEffect.TOGGLE_ON
            } else {
                SwipeGapHapticPolicy.HapticEffect.TOGGLE_OFF
            },
            fallbackViewConstant = fallback,
        )
    }

    /** Assured double micro-pulse for primary confirmations and FAB triggers. */
    fun confirm(view: View) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        SwipeGapHaptics.playViewInteraction(
            view = view,
            effect = SwipeGapHapticPolicy.HapticEffect.CONFIRM,
            fallbackViewConstant = fallback,
        )
    }

    /** Crisp 3-beat tactile rejection cue for locked controls, validation errors, or destructive actions. */
    fun reject(view: View) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        SwipeGapHaptics.playViewInteraction(
            view = view,
            effect = SwipeGapHapticPolicy.HapticEffect.REJECT,
            fallbackViewConstant = fallback,
        )
    }

    /** Elastic detent when pull-to-refresh crosses the release threshold. */
    fun pullRefreshThreshold(view: View) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        SwipeGapHaptics.playViewInteraction(
            view = view,
            effect = SwipeGapHapticPolicy.HapticEffect.PULL_REFRESH_THRESHOLD,
            fallbackViewConstant = fallback,
        )
    }
}
