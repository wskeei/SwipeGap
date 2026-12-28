package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.util.AttentionRiverPolicy.RiverInputEvent
import io.github.wskeei.swipegap.util.AttentionRiverPolicy.RiverKind
import io.github.wskeei.swipegap.util.AttentionRiverPolicy.RiverViewport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class AttentionRiverPolicyTest {

    private val zone = ZoneId.of("UTC")
    private val date = LocalDate.of(2026, 10, 12)

    private fun at(hour: Int, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `empty day stays honestly blank with full 24h unrecorded gap`() {
        val snap = AttentionRiverPolicy.buildDayRiver(date, zone, emptyList())
        assertTrue(snap.isEmpty)
        assertEquals(0L, snap.coveredMs)
        assertEquals(24L * 3_600_000L, snap.unrecordedMs)
        assertEquals(1, snap.blankGaps.size)
    }

    @Test
    fun `promotes 45m+ focus to deep focus and preserves blank gaps between activities`() {
        val events = listOf(
            RiverInputEvent("sleep", RiverKind.SLEEP, at(0, 0), at(7, 30), "Sleep"),
            RiverInputEvent("wake", RiverKind.WAKE_ESTIMATE, at(7, 30), at(7, 30), "Wake"),
            RiverInputEvent("focus1", RiverKind.FOCUS, at(8, 0), at(8, 30), "Morning Focus"),
            RiverInputEvent("deep", RiverKind.FOCUS, at(13, 30), at(15, 0), "Deep Coding"),
            RiverInputEvent("ent", RiverKind.ENTERTAINMENT, at(18, 0), at(18, 40), "Video"),
        )
        val snap = AttentionRiverPolicy.buildDayRiver(date, zone, events)

        assertEquals(5, snap.segments.size)
        assertEquals(RiverKind.FOCUS, snap.segments.first { it.id == "focus1" }.kind)
        assertEquals(RiverKind.DEEP_FOCUS, snap.segments.first { it.id == "deep" }.kind)
        assertEquals(120L * 60_000L, snap.totalFocusMs)
        assertEquals(90L * 60_000L, snap.totalDeepFocusMs)
        assertEquals(40L * 60_000L, snap.totalEntertainmentMs)
        assertTrue("Blank gaps between recorded bands must stay explicit", snap.blankGaps.size >= 3)
    }

    @Test
    fun `pinch zoom and pan clamp cleanly within 0 to 1 normalized axis`() {
        val initial = RiverViewport(zoom = 1f, offsetFraction = 0f)
        val zoomed = AttentionRiverPolicy.transformViewport(initial, zoomFactor = 3f, panDeltaFraction = 0f, focalFraction = 0.5f)
        assertEquals(3f, zoomed.zoom, 0.001f)
        assertTrue(zoomed.startFraction in 0.30f..0.36f)
        assertEquals(1f / 3f, zoomed.visibleSpan, 0.001f)

        val overPanned = AttentionRiverPolicy.transformViewport(zoomed, zoomFactor = 1f, panDeltaFraction = -10f)
        assertEquals(1f, overPanned.endFraction, 0.001f)

        val cappedZoom = AttentionRiverPolicy.transformViewport(zoomed, zoomFactor = 10f, panDeltaFraction = 0f)
        assertEquals(AttentionRiverPolicy.MAX_ZOOM, cappedZoom.zoom, 0.001f)
    }

    @Test
    fun `hit testing selects segment containing tapped fraction and returns null in empty gap`() {
        val events = listOf(
            RiverInputEvent("focus1", RiverKind.FOCUS, at(9, 0), at(10, 0), "Focus"),
        )
        val snap = AttentionRiverPolicy.buildDayRiver(date, zone, events)
        val inside = AttentionRiverPolicy.hitTestSegment(snap, worldFraction = 9.5f / 24f)
        assertNotNull(inside)
        assertEquals("focus1", inside!!.id)

        val farBlank = AttentionRiverPolicy.hitTestSegment(snap, worldFraction = 20f / 24f)
        assertNull(farBlank)
    }

    @Test
    fun `usage category classification distinguishes social, entertainment, and general managed apps`() {
        assertEquals(RiverKind.SOCIAL, AttentionRiverPolicy.classifyUsageKind("WeChat", "com.tencent.mm"))
        assertEquals(RiverKind.ENTERTAINMENT, AttentionRiverPolicy.classifyUsageKind("Bilibili", "tv.danmaku.bili"))
        assertEquals(RiverKind.MANAGED_USAGE, AttentionRiverPolicy.classifyUsageKind("Banking", "com.example.bank"))
    }

    @Test
    fun `entering sleep mode is a marker not measured sleep`() {
        val events = listOf(RiverInputEvent("sleep-mode", RiverKind.PRE_SLEEP, at(23), at(23), "Sleep mode"))
        val snap = AttentionRiverPolicy.buildDayRiver(date, zone, events)
        assertEquals(0L, snap.totalSleepMs)
        assertEquals(0L, snap.coveredMs)
        assertEquals(1, snap.segments.size)
    }


    @Test
    fun `plot coordinates match insets and DST labels follow actual day`() {
        assertEquals(0f, AttentionRiverPolicy.plotFraction(16f, 460f, 16f), 0.0001f)
        assertEquals(1f, AttentionRiverPolicy.plotFraction(444f, 460f, 16f), 0.0001f)
        val useZone = ZoneId.of("America/New_York")
        val spring = LocalDate.of(2026, 3, 8)
        val start = spring.atStartOfDay(useZone).toInstant().toEpochMilli()
        val end = spring.plusDays(1).atStartOfDay(useZone).toInstant().toEpochMilli()
        val ticks = AttentionRiverPolicy.clockTicks(start, end, useZone, 1)
        assertEquals(24, ticks.size)
        assertTrue(ticks.none { it.label == "02:00" })
        assertEquals(2f / 23f, ticks.first { it.label == "03:00" }.fraction, 0.001f)
    }

    @Test
    fun `single finger drag yields to page vertical scroll at 1x and at zoomed boundaries`() {
        val unzoomed = RiverViewport(zoom = 1f, offsetFraction = 0f)
        assertFalse(AttentionRiverPolicy.shouldClaimSingleFingerDrag(unzoomed, totalDx = 0f, totalDy = -40f))
        assertFalse(AttentionRiverPolicy.shouldClaimSingleFingerDrag(unzoomed, totalDx = 0f, totalDy = 40f))

        val zoomedTop = RiverViewport(zoom = 2f, offsetFraction = 0f)
        assertFalse("Dragging down at top edge should yield to parent scroll", AttentionRiverPolicy.shouldClaimSingleFingerDrag(zoomedTop, totalDx = 0f, totalDy = 40f))
        assertTrue("Dragging up from top edge should pan river", AttentionRiverPolicy.shouldClaimSingleFingerDrag(zoomedTop, totalDx = 4f, totalDy = -40f))
        assertFalse("Horizontal drag should not be claimed by vertical river", AttentionRiverPolicy.shouldClaimSingleFingerDrag(zoomedTop, totalDx = 45f, totalDy = -10f))

        val zoomedBottom = RiverViewport(zoom = 2f, offsetFraction = 0.5f)
        assertFalse("Dragging up at bottom edge should yield to parent scroll", AttentionRiverPolicy.shouldClaimSingleFingerDrag(zoomedBottom, totalDx = 0f, totalDy = -40f))
        assertTrue("Dragging down from bottom edge should pan river", AttentionRiverPolicy.shouldClaimSingleFingerDrag(zoomedBottom, totalDx = 0f, totalDy = 40f))
    }

    @Test
    fun `pixel pan splits consumed travel and unconsumed overflow cleanly at river bounds`() {
        val unzoomed = RiverViewport(zoom = 1f, offsetFraction = 0f)
        val unzoomedRes = AttentionRiverPolicy.panViewportByPixels(unzoomed, panDeltaPx = -100f, plotHeightPx = 400f)
        assertEquals(0f, unzoomedRes.consumedPx, 0.001f)
        assertEquals(-100f, unzoomedRes.unconsumedPx, 0.001f)

        val nearBottom = RiverViewport(zoom = 2f, offsetFraction = 0.45f)
        val overflowRes = AttentionRiverPolicy.panViewportByPixels(nearBottom, panDeltaPx = -100f, plotHeightPx = 400f)
        assertEquals(0.5f, overflowRes.viewport.startFraction, 0.0001f)
        assertEquals(1f, overflowRes.viewport.endFraction, 0.0001f)
        assertEquals(-40f, overflowRes.consumedPx, 0.05f)
        assertEquals(-60f, overflowRes.unconsumedPx, 0.05f)

        val nearTop = RiverViewport(zoom = 2f, offsetFraction = 0.05f)
        val topOverflowRes = AttentionRiverPolicy.panViewportByPixels(nearTop, panDeltaPx = 100f, plotHeightPx = 400f)
        assertEquals(0f, topOverflowRes.viewport.startFraction, 0.0001f)
        assertEquals(40f, topOverflowRes.consumedPx, 0.05f)
        assertEquals(60f, topOverflowRes.unconsumedPx, 0.05f)
    }
}
