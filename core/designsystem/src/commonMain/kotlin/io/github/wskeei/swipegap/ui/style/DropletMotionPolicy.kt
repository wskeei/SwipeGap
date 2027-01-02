package io.github.wskeei.swipegap.ui.style

import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy.DropletRole
import kotlin.math.abs
import kotlin.math.exp

data class DropletMotionSpec(
    val activeLift: Float,
    val maxStretchK: Float,
    val vRefDpPerSec: Float,
    val vDeadDpPerSec: Float,
    val velocityTauSec: Float,
    val idleDecayTauMs: Float,
    val pressAspectX: Float = 1f,
    val maxScaleX: Float = 1.32f,
)

data class DropletVelocityState(
    val filteredVelocityDpPerSec: Float = 0f,
    val lastSampleUptimeMs: Long = Long.MIN_VALUE,
)

data class DropletDeformation(
    val scaleX: Float,
    val scaleY: Float,
    val clampedCenterXDp: Float,
    val stretchRatio: Float,
    val velocityNorm: Float,
)

object DropletMotionPolicy {
    private val bottom = DropletMotionSpec(1.10f, 0.13f, 900f, 18f, 0.032f, 42f)
    private val segmented = DropletMotionSpec(1.08f, 0.11f, 850f, 18f, 0.032f, 42f)
    private val thumb = DropletMotionSpec(1.14f, 0.10f, 650f, 18f, 0.032f, 42f, 1.05f)
    private val chrome = DropletMotionSpec(1.06f, 0f, 600f, 18f, 0.032f, 42f)

    fun resolveMotionSpec(role: DropletRole): DropletMotionSpec = when (role) {
        DropletRole.BottomBarDroplet -> bottom
        DropletRole.SegmentedDroplet -> segmented
        DropletRole.SwitchThumbDroplet -> thumb
        DropletRole.FloatingChromeDroplet -> chrome
    }

    fun updateVelocity(
        state: DropletVelocityState,
        deltaPx: Float,
        uptimeMs: Long,
        density: Float,
        spec: DropletMotionSpec,
    ): DropletVelocityState {
        val last = state.lastSampleUptimeMs
        val dt = uptimeMs - last
        val old = state.filteredVelocityDpPerSec
        if (!old.isFinite() || !deltaPx.isFinite() || !density.isFinite() || density <= 0f ||
            last == Long.MIN_VALUE || uptimeMs < last || dt !in 0L..120L
        ) return DropletVelocityState(0f, uptimeMs)
        if (dt == 0L) return state
        val seconds = dt / 1000f
        val raw = (deltaPx / density / seconds).coerceIn(-4000f, 4000f)
        val base = if (old * raw < 0f) 0f else old
        val alpha = 1f - exp(-seconds / spec.velocityTauSec)
        return DropletVelocityState(base + (raw - base) * alpha, uptimeMs)
    }

    fun decayVelocity(state: DropletVelocityState, nowUptimeMs: Long, spec: DropletMotionSpec): Float {
        if (state.lastSampleUptimeMs == Long.MIN_VALUE) return 0f
        val elapsed = (nowUptimeMs - state.lastSampleUptimeMs).coerceAtLeast(0)
        val speed = state.filteredVelocityDpPerSec * exp(-elapsed / spec.idleDecayTauMs)
        return if (speed.isFinite() && abs(speed) >= 8f) speed else 0f
    }

    fun resolveFlightEngagement(
        velocityDpPerSec: Float,
        remainingSlots: Float,
        spec: DropletMotionSpec,
    ): Float {
        if (!velocityDpPerSec.isFinite() || !remainingSlots.isFinite()) return 0f
        if (abs(remainingSlots) < 0.015f && abs(velocityDpPerSec) < spec.vDeadDpPerSec) return 0f
        val denom = (spec.vRefDpPerSec * 0.45f).coerceAtLeast(1f)
        return (abs(velocityDpPerSec) / denom).coerceAtMost(0.88f)
    }

    fun resolveReleaseVelocitySlotsPerSec(
        velocityPxPerSec: Float,
        slotWidthPx: Float,
        rtl: Boolean,
        maxAbsSlotsPerSec: Float = 14f,
    ): Float {
        if (!velocityPxPerSec.isFinite() || !slotWidthPx.isFinite() ||
            !maxAbsSlotsPerSec.isFinite() || maxAbsSlotsPerSec <= 0f
        ) return 0f
        val logical = if (rtl) -velocityPxPerSec else velocityPxPerSec
        return (logical / slotWidthPx.coerceAtLeast(1f)).coerceIn(-maxAbsSlotsPerSec, maxAbsSlotsPerSec)
    }

    fun resolveDeformation(
        spec: DropletMotionSpec,
        engagement: Float,
        velocityDpPerSec: Float,
        slotWidthDp: Float,
        slotHeightDp: Float,
        trackWidthDp: Float,
        rawCenterXDp: Float,
        safePadXDp: Float,
        safePadYDp: Float,
        reduceMotion: Boolean,
    ): DropletDeformation = withDeformation(
        spec, engagement, velocityDpPerSec, slotWidthDp, slotHeightDp, trackWidthDp,
        rawCenterXDp, safePadXDp, safePadYDp, reduceMotion, ::DropletDeformation,
    )

    // Layer and draw callers can write directly to a retained pose.
    inline fun <T> withDeformation(
        spec: DropletMotionSpec,
        engagement: Float,
        velocityDpPerSec: Float,
        slotWidthDp: Float,
        slotHeightDp: Float,
        trackWidthDp: Float,
        rawCenterXDp: Float,
        safePadXDp: Float,
        safePadYDp: Float,
        reduceMotion: Boolean,
        apply: (Float, Float, Float, Float, Float) -> T,
    ): T {
        val center = if (rawCenterXDp.isFinite()) rawCenterXDp else 0f
        if (reduceMotion || !slotWidthDp.isFinite() || !slotHeightDp.isFinite() ||
            !trackWidthDp.isFinite() || !safePadXDp.isFinite() || !safePadYDp.isFinite() ||
            slotWidthDp <= 0f || slotHeightDp <= 0f || trackWidthDp <= 0f
        ) return apply(1f, 1f, center, 1f, 0f)
        val e = if (engagement.isFinite()) engagement.coerceIn(0f, 1f) else 0f
        val speed = if (velocityDpPerSec.isFinite()) abs(velocityDpPerSec) else 0f
        val span = (spec.vRefDpPerSec - spec.vDeadDpPerSec).coerceAtLeast(1f)
        val norm = ((speed - spec.vDeadDpPerSec) / span).coerceIn(0f, 1f)
        val lift = 1f + (spec.activeLift - 1f) * e
        val stretch = 1f + spec.maxStretchK * norm * e
        val pad = safePadXDp.coerceAtLeast(0f)
        val maxX = minOf(spec.maxScaleX, (trackWidthDp + 2f * pad) / slotWidthDp)
        val maxY = 1f + 2f * safePadYDp.coerceAtLeast(0f) / slotHeightDp
        val sx = minOf(maxX, lift * (1f + (spec.pressAspectX - 1f) * e) * stretch)
        val sy = minOf(maxY, lift / stretch)
        val minCenter = slotWidthDp * sx * 0.5f - pad
        val maxCenter = trackWidthDp - minCenter
        val x = if (minCenter <= maxCenter) center.coerceIn(minCenter, maxCenter) else trackWidthDp / 2f
        return apply(sx, sy, x, stretch, norm)
    }

    fun resolvePressLiftScale(role: DropletRole, pressed: Boolean, reduceMotion: Boolean): Float =
        if (pressed && !reduceMotion) resolveMotionSpec(role).activeLift else 1f
}
