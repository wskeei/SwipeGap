package io.github.wskeei.swipegap.ui.home

import kotlin.math.abs
import kotlin.math.exp

data class StickerPose(
    val focus: Float,
    val scale: Float,
    val rotationZ: Float,
    val rotationY: Float,
    val liftDp: Float,
    val elevationDp: Float,
)

object FilmPhysics {
    const val MAX_OVERSCROLL_DP = 44f
    private const val RUBBER_COEFF = 0.55f

    /**
     * Progressive asymptotic rubber-band resistance past [0, end].
     * Strictly monotonic with raw pull distance so dragging slowly past the edge
     * never drifts backward toward the boundary.
     */
    fun rubberBand(rawPosition: Float, end: Float, limit: Float = MAX_OVERSCROLL_DP): Float {
        val bound = rawPosition.coerceIn(0f, end)
        val excess = rawPosition - bound
        if (excess == 0f || limit <= 0f) return bound
        val sign = if (excess > 0f) 1f else -1f
        val d = abs(excess)
        val damped = (1f - 1f / ((d * RUBBER_COEFF / limit) + 1f)) * limit
        return bound + sign * damped
    }

    /** Maps a visible position back to its virtual raw position to pick up a drag smoothly. */
    fun inverseRubberBand(visiblePosition: Float, end: Float, limit: Float = MAX_OVERSCROLL_DP): Float {
        val bound = visiblePosition.coerceIn(0f, end)
        val damped = abs(visiblePosition - bound)
        if (damped == 0f || limit <= 0f) return bound
        val sign = if (visiblePosition > bound) 1f else -1f
        val clamped = damped.coerceAtMost(limit * 0.98f)
        val rawExcess = (clamped * limit) / (RUBBER_COEFF * (limit - clamped))
        return bound + sign * rawExcess
    }

    /**
     * Computes physical sticker focus, scale, subtle hand-placed tilt, gentle 3D reel
     * perspective, and elevation. In reduced-motion mode, drops tilt/perspective while
     * preserving clear static emphasis on the selected exposure.
     */
    fun stickerPose(
        index: Int,
        offsetDp: Float,
        isSelected: Boolean,
        velocityDpPerSec: Float,
        reduced: Boolean,
    ): StickerPose = withStickerPose(index, offsetDp, isSelected, velocityDpPerSec, reduced, ::StickerPose)

    /** Inline into graphicsLayer so each visible sticker needs no temporary pose per frame. */
    inline fun <T> withStickerPose(
        index: Int,
        offsetDp: Float,
        isSelected: Boolean,
        velocityDpPerSec: Float,
        reduced: Boolean,
        apply: (focus: Float, scale: Float, rotationZ: Float, rotationY: Float, liftDp: Float, elevationDp: Float) -> T,
    ): T {
        if (reduced) {
            return apply(
                if (isSelected) 1f else 0f,
                if (isSelected) 1f else 0.84f,
                0f,
                0f,
                if (isSelected) 2f else 0f,
                if (isSelected) 8f else 2f,
            )
        }
        val focus = exp(-(offsetDp * offsetDp) / 3600f)
        val baseAngle = (((index * 7 + 3) % 11) - 5) * 1.15f
        val inertialLean = (-velocityDpPerSec / 600f).coerceIn(-3.2f, 3.2f) * (0.35f + 0.65f * focus)
        val rotationZ = baseAngle * (1f - focus) + inertialLean
        val rotationY = (-offsetDp / 24f).coerceIn(-13f, 13f) * (1f - 0.55f * focus)
        return apply(focus, 0.78f + 0.25f * focus, rotationZ, rotationY, 3.5f * focus, 3f + 9f * focus)
    }

    /** Returns +1 when advancing chronologically (digits roll up), -1 when going backward. */
    fun rollDirection(previousIndex: Int, currentIndex: Int): Int =
        if (currentIndex >= previousIndex) 1 else -1

    /** Formats a positive 1-based film edge-code frame label (01, 01A, 02, ...). */
    fun edgeCodeLabel(halfStep: Int): String? {
        if (halfStep < 0) return null
        val frame = (halfStep / 2) + 1
        val num = frame.toString().padStart(2, '0')
        return if (halfStep % 2 == 0) "▶ $num" else "${num}A"
    }
}
