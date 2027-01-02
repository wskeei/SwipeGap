package io.github.wskeei.swipegap.ui.style

import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy.DropletRole
import kotlin.math.abs
import kotlin.math.roundToLong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DropletMotionPolicyTest {

    @Test
    fun constantSpeedVelocityIsInvariantAcrossRefreshRates() {
        val spec = DropletMotionPolicy.resolveMotionSpec(DropletRole.BottomBarDroplet)
        val density = 3f
        val targetDpPerSec = 600f
        val totalMs = 120L

        fun simulate(hz: Int): Float {
            var state = DropletVelocityState(0f, 1000L)
            val stepMs = 1000.0 / hz
            var steps = (totalMs / stepMs).toInt()
            if (steps < 1) steps = 1
            var prevMs = 1000L
            for (i in 1..steps) {
                val nowMs = 1000L + (i * stepMs).roundToLong()
                val dtSec = (nowMs - prevMs) / 1000f
                val deltaPx = targetDpPerSec * density * dtSec
                state = DropletMotionPolicy.updateVelocity(state, deltaPx, nowMs, density, spec)
                prevMs = nowMs
            }
            return state.filteredVelocityDpPerSec
        }

        val v60 = simulate(60)
        val v90 = simulate(90)
        val v120 = simulate(120)
        val v240 = simulate(240)

        assertTrue("Expected 60Hz convergence near 585 dp/s, got $v60", v60 in 560f..600f)
        assertTrue("90Hz diverged from 60Hz: $v90 vs $v60", abs(v90 - v60) / v60 < 0.03f)
        assertTrue("120Hz diverged from 60Hz: $v120 vs $v60", abs(v120 - v60) / v60 < 0.03f)
        assertTrue("240Hz diverged from 60Hz: $v240 vs $v60", abs(v240 - v60) / v60 < 0.03f)
    }

    @Test
    fun stationaryHoverDecaysNaturallyWithin60To120Ms() {
        val spec = DropletMotionPolicy.resolveMotionSpec(DropletRole.BottomBarDroplet)
        val state = DropletVelocityState(filteredVelocityDpPerSec = 800f, lastSampleUptimeMs = 5000L)

        val at0 = DropletMotionPolicy.decayVelocity(state, 5000L, spec)
        val at60 = DropletMotionPolicy.decayVelocity(state, 5060L, spec)
        val at90 = DropletMotionPolicy.decayVelocity(state, 5090L, spec)
        val at120 = DropletMotionPolicy.decayVelocity(state, 5120L, spec)
        val at260 = DropletMotionPolicy.decayVelocity(state, 5260L, spec)

        assertEquals(800f, at0, 0.01f)
        assertTrue("At 60ms should drop below 30% ($at60)", at60 in 160f..220f)
        assertTrue("At 90ms should drop below 15% ($at90)", at90 in 70f..120f)
        assertTrue("At 120ms should drop below 8% ($at120)", at120 in 35f..60f)
        assertEquals(0f, at260, 0f)
    }

    @Test
    fun reversalResetsMomentumAndGuardsAbnormalInputs() {
        val spec = DropletMotionPolicy.resolveMotionSpec(DropletRole.SegmentedDroplet)
        val positive = DropletVelocityState(filteredVelocityDpPerSec = 700f, lastSampleUptimeMs = 1000L)

        // Direction reversal drops old positive momentum before filtering negative impulse
        val reversed = DropletMotionPolicy.updateVelocity(
            state = positive,
            deltaPx = -30f,
            uptimeMs = 1010L,
            density = 3f,
            spec = spec,
        )
        assertTrue("Reversal must immediately turn negative, got ${reversed.filteredVelocityDpPerSec}", reversed.filteredVelocityDpPerSec < 0f)

        // Duplicate timestamp (dt == 0) keeps state unchanged without NaN
        val dup = DropletMotionPolicy.updateVelocity(positive, deltaPx = 15f, uptimeMs = 1000L, density = 3f, spec = spec)
        assertEquals(positive, dup)

        // Backward clock jump and stale gap (>120ms) reset to zero cleanly
        val backward = DropletMotionPolicy.updateVelocity(positive, deltaPx = 15f, uptimeMs = 990L, density = 3f, spec = spec)
        assertEquals(0f, backward.filteredVelocityDpPerSec, 0f)
        val stale = DropletMotionPolicy.updateVelocity(positive, deltaPx = 15f, uptimeMs = 1200L, density = 3f, spec = spec)
        assertEquals(0f, stale.filteredVelocityDpPerSec, 0f)

        // Non-finite or invalid density never leaks NaN/Infinity
        val nanDelta = DropletMotionPolicy.updateVelocity(positive, deltaPx = Float.NaN, uptimeMs = 1010L, density = 3f, spec = spec)
        assertEquals(0f, nanDelta.filteredVelocityDpPerSec, 0f)
        val zeroDensity = DropletMotionPolicy.updateVelocity(positive, deltaPx = 15f, uptimeMs = 1010L, density = 0f, spec = spec)
        assertEquals(0f, zeroDensity.filteredVelocityDpPerSec, 0f)
    }

    @Test
    fun projectedAreaIsConservedAcrossSpeedSweepAndClampsSafelyAtEnds() {
        val spec = DropletMotionPolicy.resolveMotionSpec(DropletRole.BottomBarDroplet)
        val liftSq = spec.activeLift * spec.activeLift

        listOf(0f, 120f, 450f, 900f, 1500f).forEach { speed ->
            val mid = DropletMotionPolicy.resolveDeformation(
                spec = spec,
                engagement = 1f,
                velocityDpPerSec = speed,
                slotWidthDp = 79.5f,
                slotHeightDp = 52f,
                trackWidthDp = 318f,
                rawCenterXDp = 159f,
                safePadXDp = 4f,
                safePadYDp = 4f,
                reduceMotion = false,
            )
            assertEquals("Projected area mismatch at $speed dp/s", liftSq, mid.scaleX * mid.scaleY, 0.001f)
            assertTrue("Height exceeds safe pad at $speed dp/s", mid.scaleY * 52f <= 60.01f)
        }

        // First slot (slot 0) visual center shifts inward so left lip never clips outer capsule
        val firstSlot = DropletMotionPolicy.resolveDeformation(
            spec = spec,
            engagement = 1f,
            velocityDpPerSec = 900f,
            slotWidthDp = 79.5f,
            slotHeightDp = 52f,
            trackWidthDp = 318f,
            rawCenterXDp = 39.75f,
            safePadXDp = 4f,
            safePadYDp = 4f,
            reduceMotion = false,
        )
        val leftEdge = firstSlot.clampedCenterXDp - (79.5f * firstSlot.scaleX) * 0.5f
        assertTrue("Left edge $leftEdge exceeded -safePadX (-4dp)", leftEdge >= -4.01f)

        // Last slot (slot 3) visual center shifts inward so right lip never clips outer capsule
        val lastSlot = DropletMotionPolicy.resolveDeformation(
            spec = spec,
            engagement = 1f,
            velocityDpPerSec = 900f,
            slotWidthDp = 79.5f,
            slotHeightDp = 52f,
            trackWidthDp = 318f,
            rawCenterXDp = 278.25f,
            safePadXDp = 4f,
            safePadYDp = 4f,
            reduceMotion = false,
        )
        val rightEdge = lastSlot.clampedCenterXDp + (79.5f * lastSlot.scaleX) * 0.5f
        assertTrue("Right edge $rightEdge exceeded track + safePadX (322dp)", rightEdge <= 322.01f)
    }

    @Test
    fun reduceMotionAndRtlReleaseVelocityAreStrictlyBounded() {
        val spec = DropletMotionPolicy.resolveMotionSpec(DropletRole.BottomBarDroplet)
        val reduced = DropletMotionPolicy.resolveDeformation(
            spec = spec,
            engagement = 1f,
            velocityDpPerSec = 900f,
            slotWidthDp = 80f,
            slotHeightDp = 52f,
            trackWidthDp = 320f,
            rawCenterXDp = 40f,
            safePadXDp = 4f,
            safePadYDp = 4f,
            reduceMotion = true,
        )
        assertEquals(1f, reduced.scaleX, 0f)
        assertEquals(1f, reduced.scaleY, 0f)
        assertEquals(40f, reduced.clampedCenterXDp, 0f)

        assertEquals(
            1f,
            DropletMotionPolicy.resolvePressLiftScale(DropletRole.FloatingChromeDroplet, pressed = true, reduceMotion = true),
            0f,
        )
        assertEquals(
            1.06f,
            DropletMotionPolicy.resolvePressLiftScale(DropletRole.FloatingChromeDroplet, pressed = true, reduceMotion = false),
            0.001f,
        )

        val ltr = DropletMotionPolicy.resolveReleaseVelocitySlotsPerSec(velocityPxPerSec = 960f, slotWidthPx = 240f, rtl = false)
        val rtl = DropletMotionPolicy.resolveReleaseVelocitySlotsPerSec(velocityPxPerSec = 960f, slotWidthPx = 240f, rtl = true)
        assertEquals(4f, ltr, 0.001f)
        assertEquals(-4f, rtl, 0.001f)

        val clamped = DropletMotionPolicy.resolveReleaseVelocitySlotsPerSec(velocityPxPerSec = 99999f, slotWidthPx = 100f, rtl = false)
        assertEquals(14f, clamped, 0.001f)

        // Flight engagement drops to zero at rest tail and caps at 0.88 in flight
        assertEquals(0f, DropletMotionPolicy.resolveFlightEngagement(5f, 0.005f, spec), 0f)
        assertEquals(0.88f, DropletMotionPolicy.resolveFlightEngagement(900f, 1.5f, spec), 0.001f)
    }
}
