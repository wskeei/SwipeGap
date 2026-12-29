package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.util.BehaviorFlowPolicy.FlowEvent
import io.github.wskeei.swipegap.util.BehaviorFlowPolicy.FlowPerspective
import io.github.wskeei.swipegap.util.BehaviorFlowPolicy.NodeCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BehaviorFlowPolicyTest {

    private val baseMs = 1_760_000_000_000L
    private fun minOffset(m: Long): Long = baseMs + m * 60_000L

    @Test
    fun `single or empty events produce empty diagrams safely`() {
        val empty = BehaviorFlowPolicy.analyze(emptyList())
        assertTrue(empty.isEmpty)
        assertEquals(0, empty.consecutiveBurstCount)
    }

    @Test
    fun `captures all four behavioral flow perspectives and Sankey geometry invariants`() {
        val events = listOf(
            // Focus -> Video (entertainment) -> Social (app switching) -> consecutive request -> early exit
            FlowEvent("1", minOffset(0), minOffset(45), "focus:work", "Deep Work", NodeCategory.FOCUS),
            FlowEvent("2", minOffset(50), minOffset(65), "app:video", "VideoApp", NodeCategory.ENTERTAINMENT, isEntertainment = true, isUsageRequest = true),
            FlowEvent("3", minOffset(68), minOffset(78), "app:social", "SocialApp", NodeCategory.SOCIAL, isUsageRequest = true),
            FlowEvent("4", minOffset(82), minOffset(92), "app:video", "VideoApp", NodeCategory.ENTERTAINMENT, isEntertainment = true, isUsageRequest = true, endedEarly = true),
            // Large gap (>30m) then entertainment -> focus
            FlowEvent("5", minOffset(200), minOffset(215), "app:video", "VideoApp", NodeCategory.ENTERTAINMENT, isEntertainment = true, isUsageRequest = true),
            FlowEvent("6", minOffset(220), minOffset(260), "focus:work", "Deep Work", NodeCategory.FOCUS),
        )

        val snap = BehaviorFlowPolicy.analyze(events)
        assertFalse(snap.isEmpty)

        // 1. Into entertainment includes both Focus -> VideoApp and SocialApp -> VideoApp and Idle -> VideoApp
        val ent = snap.diagramFor(FlowPerspective.INTO_ENTERTAINMENT)
        assertFalse(ent.isEmpty)
        assertTrue(ent.links.any { it.sourceLabel == "Deep Work" && it.targetLabel == "VideoApp" })
        assertTrue(ent.links.any { it.sourceLabel == "SocialApp" && it.targetLabel == "VideoApp" })

        // 2. App switching captures VideoApp <-> SocialApp
        val switching = snap.diagramFor(FlowPerspective.APP_SWITCHING)
        assertTrue(switching.links.any { it.sourceLabel == "VideoApp" && it.targetLabel == "SocialApp" })
        assertTrue(switching.links.any { it.sourceLabel == "SocialApp" && it.targetLabel == "VideoApp" })

        // 3. After usage captures early exit and returning to focus
        val after = snap.diagramFor(FlowPerspective.AFTER_USAGE)
        assertTrue(after.links.any { it.targetCategory == NodeCategory.VOLUNTARY_EXIT })
        assertTrue(after.links.any { it.targetCategory == NodeCategory.FOCUS })

        // 4. Consecutive triggers captures rapid <=15m follow-up requests
        val consecutive = snap.diagramFor(FlowPerspective.CONSECUTIVE_TRIGGERS)
        assertTrue(snap.consecutiveBurstCount >= 2)
        assertFalse(consecutive.isEmpty)

        // Sankey layout bounds invariant: all normalized coordinates stay within [0, 1] and bottom >= top
        snap.allTransitions.links.forEach { link ->
            assertTrue(link.sourceTopFraction in 0f..1f)
            assertTrue(link.sourceBottomFraction in link.sourceTopFraction..1f)
            assertTrue(link.targetTopFraction in 0f..1f)
            assertTrue(link.targetBottomFraction in link.targetTopFraction..1f)
        }
    }

    @Test
    fun `overlapping sessions do not invent sequential switches`() {
        val events = listOf(
            FlowEvent("1", minOffset(0), minOffset(20), "app:a", "A", NodeCategory.MANAGED_APP, isUsageRequest = true),
            FlowEvent("2", minOffset(5), minOffset(10), "app:b", "B", NodeCategory.MANAGED_APP, isUsageRequest = true),
        )
        val snap = BehaviorFlowPolicy.analyze(events)
        assertTrue(snap.diagramFor(FlowPerspective.APP_SWITCHING).isEmpty)
        assertEquals(0, snap.consecutiveBurstCount)
    }

    @Test
    fun differentTargetsOnOneAppDoNotInventAnAppSwitch() {
        val first = FlowEvent("a", minOffset(0), minOffset(5), "group:7", "Games", NodeCategory.ENTERTAINMENT,
            appKey = "app:one", appLabel = "One")
        val next = first.copy(id = "b", startAt = minOffset(6), endAt = minOffset(8), nodeKey = "group:8", label = "Videos")
        val result = BehaviorFlowPolicy.analyze(listOf(first, next))
        assertEquals(1, result.allTransitions.totalTransitions)
        assertEquals(0, result.appSwitching.totalTransitions)
    }
}
