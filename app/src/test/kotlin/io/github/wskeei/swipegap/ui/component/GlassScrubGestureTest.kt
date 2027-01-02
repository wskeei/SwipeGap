package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.ui.style.DropletPoseOut
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassScrubGestureTest {
    @Test
    fun crossingFourBoundariesPreviewsAllFiveButOnlyDispatchesTheLast() {
        val gesture = GlassScrubGesture()
        val previews = listOf(1f, 19f, 27f, 41f, 65f, 84f, 108f)
            .mapNotNull { gesture.cross(it, 100f, 5) }
        assertEquals(listOf(0, 1, 2, 3, 4), previews)
        assertEquals(4, gesture.finish(true, selected = 0))
        assertNull(gesture.finish(true, selected = 0))
    }

    @Test
    fun cancelledAndAlreadySelectedGesturesDispatchNothing() {
        val gesture = GlassScrubGesture()
        assertEquals(2, gesture.cross(50f, 100f, 5))
        assertNull(gesture.finish(false, selected = 0))
        assertEquals(2, gesture.cross(50f, 100f, 5))
        assertNull(gesture.finish(true, selected = 2))
    }

    @Test
    fun scrubStateTracksTimedVelocityReleaseMomentumCancelAndRegrab() {
        val state = GlassScrubState(
            initialIndex = 0,
            itemCount = 4,
            role = LiquidGlassPolicy.DropletRole.BottomBarDroplet,
        )
        val widthPx = 960f // 4 slots * 240px (80dp at 3x)
        val density = 3f

        state.onPressChanged(true)
        assertTrue(state.pressed)

        // Start drag and scrub rightward at constant speed
        state.moveTimed(x = 120f, width = widthPx, count = 4, rtl = false, delta = 0f, uptimeMs = 1000L, density = density)
        state.moveTimed(x = 240f, width = widthPx, count = 4, rtl = false, delta = 24f, uptimeMs = 1010L, density = density)
        state.moveTimed(x = 360f, width = widthPx, count = 4, rtl = false, delta = 24f, uptimeMs = 1020L, density = density)
        assertTrue(state.dragging)
        assertTrue(state.velocityState.filteredVelocityDpPerSec > 200f)

        // Hover decay returns velocity toward zero after 250ms idle
        state.tickIdleDecay(1270L)
        assertEquals(0f, state.velocityState.filteredVelocityDpPerSec, 0.01f)

        // Commit release passes clamped slots/sec momentum in LTR
        var committed = -1
        state.finish(
            commit = true,
            selected = 0,
            velocityXPxPerSec = 1440f,
            slotWidthPx = 240f,
            rtl = false,
            onSelect = { committed = it },
        )
        assertFalse(state.dragging)
        assertEquals(1, committed)
        assertEquals(6f, state.releaseVelocitySlotsPerSec, 0.001f)

        // Re-grab mid-settle cleanly clears pending release momentum and settlingFrom
        state.moveTimed(x = 400f, width = widthPx, count = 4, rtl = false, delta = 0f, uptimeMs = 1300L, density = density)
        assertTrue(state.dragging)
        assertTrue(state.settlingFrom.isNaN())
        assertEquals(0f, state.releaseVelocitySlotsPerSec, 0f)

        // Cancel clears release velocity and dispatches nothing
        var cancelCalled = false
        state.finish(
            commit = false,
            selected = 1,
            velocityXPxPerSec = 2000f,
            slotWidthPx = 240f,
            rtl = false,
            onSelect = { cancelCalled = true },
        )
        assertFalse(cancelCalled)
        assertEquals(0f, state.releaseVelocitySlotsPerSec, 0f)
    }

    @Test
    fun rtlReversesReleaseVelocityOnceAndClampsPoseInsideTrack() {
        val state = GlassScrubState(
            initialIndex = 0,
            itemCount = 4,
            role = LiquidGlassPolicy.DropletRole.BottomBarDroplet,
        )
        val widthPx = 960f
        state.moveTimed(x = 840f, width = widthPx, count = 4, rtl = true, delta = 0f, uptimeMs = 2000L, density = 3f)
        state.moveTimed(x = 600f, width = widthPx, count = 4, rtl = true, delta = -48f, uptimeMs = 2010L, density = 3f)

        // Verify pose populates physically on the right half in RTL and stays bounded
        val pose = DropletPoseOut()
        state.populateDropletPose(
            out = pose,
            selectedIndex = 0,
            slotWidthPx = 240f,
            slotHeightPx = 156f,
            trackWidthPx = widthPx,
            safePadXDp = 4f,
            safePadYDp = 4f,
            density = 3f,
            rtl = true,
            reduceMotion = false,
            touchEngagement = 1f,
        )
        assertTrue("ScaleX should stretch during drag, got ${pose.scaleX}", pose.scaleX > 1.10f)
        val rightEdgePx = pose.centerXPx + 240f * pose.scaleX * 0.5f
        assertTrue("RTL right edge must not clip outer bar ($rightEdgePx)", rightEdgePx <= widthPx + 12.1f)

        // Dragging leftward (negative screen velocityX) in RTL moves toward higher logical indices (positive slots/s)
        state.finish(
            commit = true,
            selected = 0,
            velocityXPxPerSec = -960f,
            slotWidthPx = 240f,
            rtl = true,
            onSelect = {},
        )
        assertEquals(4f, state.releaseVelocitySlotsPerSec, 0.001f)
    }
}
