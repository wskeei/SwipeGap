package io.github.wskeei.swipegap.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class ChartDragDecision {
    UNDECIDED,
    CLAIM_HORIZONTAL_SCRUB,
    YIELD_TO_VERTICAL_SCROLL,
}

internal object ChartScrubGesturePolicy {
    /**
     * Require clearly horizontal intent before intercepting a drag inside a vertically scrollable
     * screen, so casual one-handed vertical scrolling (which often drifts diagonally) passes
     * cleanly to the parent ScrollState without sticking or accidentally selecting controls.
     */
    const val HORIZONTAL_DOMINANCE_RATIO = 1.25f

    fun decide(totalDx: Float, totalDy: Float, touchSlop: Float): ChartDragDecision {
        val safeSlop = touchSlop.coerceAtLeast(1f)
        val distanceSq = totalDx * totalDx + totalDy * totalDy
        if (distanceSq < safeSlop * safeSlop) return ChartDragDecision.UNDECIDED
        return if (abs(totalDx) > abs(totalDy) * HORIZONTAL_DOMINANCE_RATIO) {
            ChartDragDecision.CLAIM_HORIZONTAL_SCRUB
        } else {
            ChartDragDecision.YIELD_TO_VERTICAL_SCROLL
        }
    }

    /** Maps a horizontal pointer coordinate along a padded track to a discrete integer step. */
    fun resolveDiscreteSliderStep(
        x: Float,
        width: Float,
        horizontalPadding: Float,
        minStep: Int,
        maxStep: Int,
    ): Int {
        if (maxStep <= minStep) return minStep
        val usableWidth = (width - horizontalPadding * 2f).coerceAtLeast(1f)
        val fraction = ((x - horizontalPadding) / usableWidth).coerceIn(0f, 1f)
        return (minStep + fraction * (maxStep - minStep)).roundToInt().coerceIn(minStep, maxStep)
    }
}

/**
 * Shared scroll-safe horizontal drag primitive for interactive controls inside vertically
 * scrollable pages (charts, segmented controls, switches, film reel, sliders).
 *
 * Guarantees:
 * - Never selects or consumes on raw finger DOWN.
 * - Yields vertical and casual diagonal-vertical drags unconsumed to enclosing vertical scroll.
 * - Always invokes fresh callbacks via rememberUpdatedState.
 */
@Composable
internal fun Modifier.directionLockedHorizontalDrag(
    vararg keys: Any?,
    enabled: Boolean = true,
    onPressChange: ((pressed: Boolean) -> Unit)? = null,
    onTap: ((position: Offset, size: IntSize) -> Unit)? = null,
    onDragStart: ((startPosition: Offset, size: IntSize) -> Unit)? = null,
    onDragStartTimed: ((startPosition: Offset, uptimeMillis: Long, size: IntSize) -> Unit)? = null,
    onHorizontalDrag: (position: Offset, deltaX: Float, size: IntSize) -> Unit,
    onHorizontalDragTimed: ((position: Offset, deltaX: Float, uptimeMillis: Long, size: IntSize) -> Unit)? = null,
    onDragEnd: ((velocityX: Float) -> Unit)? = null,
    onDragCancel: (() -> Unit)? = null,
): Modifier {
    if (!enabled) return this
    val latestOnPressChange by rememberUpdatedState(onPressChange)
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragStartTimed by rememberUpdatedState(onDragStartTimed)
    val latestOnHorizontalDrag by rememberUpdatedState(onHorizontalDrag)
    val latestOnHorizontalDragTimed by rememberUpdatedState(onHorizontalDragTimed)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)

    return pointerInput(*keys) {
        val touchSlop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val pointerId = down.id
            var totalDx = 0f
            var totalDy = 0f
            var decision = ChartDragDecision.UNDECIDED
            var cancelled = false
            var dragFinalized = false
            var pressActive = true
            val velocityTracker = VelocityTracker()
            latestOnPressChange?.invoke(true)

            try {
                while (true) {
                    val event = awaitPointerEvent()
                    if (decision == ChartDragDecision.UNDECIDED && event.changes.count { it.pressed } > 1) {
                        cancelled = true
                    }
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                    if (change.isConsumed && decision != ChartDragDecision.CLAIM_HORIZONTAL_SCRUB) {
                        cancelled = true
                        break
                    }
                    if (!change.pressed) {
                        if (pressActive) {
                            pressActive = false
                            latestOnPressChange?.invoke(false)
                        }
                        when (decision) {
                            ChartDragDecision.UNDECIDED -> {
                                if (!cancelled && !change.isConsumed) {
                                    if ((change.position - down.position).getDistance() <= touchSlop) {
                                        latestOnTap?.invoke(down.position, size)
                                    }
                                }
                            }
                            ChartDragDecision.CLAIM_HORIZONTAL_SCRUB -> {
                                dragFinalized = true
                                if (change.isConsumed) {
                                    latestOnDragCancel?.invoke()
                                } else {
                                    latestOnDragEnd?.invoke(velocityTracker.calculateVelocity().x)
                                }
                            }
                            ChartDragDecision.YIELD_TO_VERTICAL_SCROLL -> Unit
                        }
                        break
                    }
                    if (change.isConsumed && decision == ChartDragDecision.CLAIM_HORIZONTAL_SCRUB) {
                        dragFinalized = true
                        latestOnDragCancel?.invoke()
                        break
                    }
                    val delta = change.positionChange()
                    if (delta == Offset.Zero) continue

                    when (decision) {
                        ChartDragDecision.UNDECIDED -> {
                            totalDx += delta.x
                            totalDy += delta.y
                            decision = ChartScrubGesturePolicy.decide(totalDx, totalDy, touchSlop)
                            if (decision == ChartDragDecision.CLAIM_HORIZONTAL_SCRUB) {
                                change.consume()
                                velocityTracker.resetTracking()
                                velocityTracker.addPosition(down.uptimeMillis, down.position)
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                latestOnDragStart?.invoke(change.position, size)
                                latestOnDragStartTimed?.invoke(change.position, change.uptimeMillis, size)
                                latestOnHorizontalDrag(change.position, delta.x, size)
                                latestOnHorizontalDragTimed?.invoke(change.position, delta.x, change.uptimeMillis, size)
                            } else if (decision == ChartDragDecision.YIELD_TO_VERTICAL_SCROLL) {
                                if (pressActive) {
                                    pressActive = false
                                    latestOnPressChange?.invoke(false)
                                }
                                break
                            }
                        }
                        ChartDragDecision.CLAIM_HORIZONTAL_SCRUB -> {
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            latestOnHorizontalDrag(change.position, delta.x, size)
                            latestOnHorizontalDragTimed?.invoke(change.position, delta.x, change.uptimeMillis, size)
                        }
                        ChartDragDecision.YIELD_TO_VERTICAL_SCROLL -> break
                    }
                }
            } finally {
                if (pressActive) {
                    latestOnPressChange?.invoke(false)
                }
                if (decision == ChartDragDecision.CLAIM_HORIZONTAL_SCRUB && !dragFinalized) {
                    latestOnDragCancel?.invoke()
                }
            }
        }
    }
}

/**
 * Supports tap selection and direction-locked horizontal scrubbing on interactive charts without
 * blocking vertical scrolling of the enclosing page.
 */
@Composable
internal fun Modifier.chartHorizontalScrub(
    vararg keys: Any?,
    onSelectX: (x: Float, width: Int) -> Unit,
): Modifier {
    val latestOnSelectX by rememberUpdatedState(onSelectX)
    return directionLockedHorizontalDrag(
        *keys,
        onTap = { pos, size -> latestOnSelectX(pos.x, size.width) },
        // The claim event is already delivered as the first horizontal drag delta.
        onHorizontalDrag = { pos, _, size -> latestOnSelectX(pos.x, size.width) },
    )
}

/**
 * Discrete slider safe inside verticalScroll pages: never mutates on raw finger DOWN and yields
 * vertical or diagonal-vertical swipes cleanly to the parent scroll container.
 */
@Composable
internal fun ScrollSafeDiscreteSlider(
    value: Int,
    valueRange: IntRange,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val minStep = valueRange.first
    val maxStep = valueRange.last.coerceAtLeast(minStep)
    val clamped = value.coerceIn(minStep, maxStep)
    val steps = (maxStep - minStep).coerceAtLeast(1)
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val tickActiveColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.55f)
    val tickInactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val thumbHaloColor = activeColor.copy(alpha = 0.18f)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val horizontalPadPx = with(density) { 12.dp.toPx() }
    val view = LocalView.current
    val latestOnValueChange by rememberUpdatedState<(Int) -> Unit> { next ->
        if (next != clamped) {
            if (next == minStep || next == maxStep) LiquidGlassHaptics.boundary(view)
            else LiquidGlassHaptics.scrubTick(view)
        }
        onValueChange(next)
    }
    val position by animateFloatAsState(
        targetValue = clamped.toFloat(),
        animationSpec = LiquidGlassMotion.wheelSpring(LocalLiquidGlassAccessibility.current.reduceMotion),
        label = "discrete_slider",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = clamped.toFloat(),
                    range = minStep.toFloat()..maxStep.toFloat(),
                    steps = (maxStep - minStep - 1).coerceAtLeast(0),
                )
                setProgress { target ->
                    val next = target.roundToInt().coerceIn(minStep, maxStep)
                    latestOnValueChange(next)
                    true
                }
            }
            .chartHorizontalScrub(minStep, maxStep, horizontalPadPx) { x, width ->
                val next = ChartScrubGesturePolicy.resolveDiscreteSliderStep(
                    x = x,
                    width = width.toFloat(),
                    horizontalPadding = horizontalPadPx,
                    minStep = minStep,
                    maxStep = maxStep,
                )
                latestOnValueChange(next)
            },
    ) {
        val centerY = size.height / 2f
        val startX = horizontalPadPx
        val endX = (size.width - horizontalPadPx).coerceAtLeast(startX + 1f)
        val fraction = ((position - minStep) / steps.toFloat()).coerceIn(0f, 1f)
        val thumbX = startX + (endX - startX) * fraction
        val trackStroke = 4.dp.toPx()

        drawLine(
            color = inactiveColor,
            start = Offset(startX, centerY),
            end = Offset(endX, centerY),
            strokeWidth = trackStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = activeColor,
            start = Offset(startX, centerY),
            end = Offset(thumbX, centerY),
            strokeWidth = trackStroke,
            cap = StrokeCap.Round,
        )
        if (steps in 2..31) {
            val tickRadius = 1.4.dp.toPx()
            for (i in 0..steps) {
                val tx = startX + (endX - startX) * (i.toFloat() / steps.toFloat())
                drawCircle(
                    color = if (tx <= thumbX) tickActiveColor else tickInactiveColor,
                    radius = tickRadius,
                    center = Offset(tx, centerY),
                )
            }
        }
        drawCircle(
            color = thumbHaloColor,
            radius = 12.dp.toPx(),
            center = Offset(thumbX, centerY),
        )
        drawCircle(
            color = activeColor,
            radius = 8.dp.toPx(),
            center = Offset(thumbX, centerY),
        )
    }
}
