package io.github.wskeei.swipegap.a11y

import org.junit.Assert.*
import org.junit.Test

class SelectorEventIndexTest {
    private val top = TopActivity("app", "Home")
    private val empty = SelectorEventIndex(top, false)

    @Test fun onlyStableContentWithNoPotentialMatchCanSkip() {
        assertTrue(empty.canSkip(CONTENT_CHANGED, "app", top, true, true, 0))
        assertFalse(empty.canSkip(STATE_CHANGED, "app", top, true, true, 0))
        assertFalse(empty.canSkip(CONTENT_CHANGED, "next", top, true, true, 0))
        assertFalse(empty.canSkip(CONTENT_CHANGED, "app", top.copy(activityId = "Detail"), true, true, 0))
        assertFalse(empty.canSkip(CONTENT_CHANGED, "app", top, false, true, 0))
        assertFalse(empty.canSkip(CONTENT_CHANGED, "app", top, true, true, 1))
        val global = SelectorEventIndex(top, true)
        assertFalse(global.canSkip(CONTENT_CHANGED, "app", top, true, true, 0, hasAliveRules = { true }))
        assertTrue(global.canSkip(CONTENT_CHANGED, "app", top, true, true, 0, hasAliveRules = { false }))
        assertFalse(global.canSkip(STATE_CHANGED, "app", top, true, true, 0, hasAliveRules = { false }))
        assertFalse(global.canSkip(CONTENT_CHANGED, "next", top, true, true, 0, hasAliveRules = { false }))
        assertTrue(global.canSkip(CONTENT_CHANGED, "app", top, true, false, 0, hasAliveRules = { true }))
    }

    @Test fun onlyInspectRuleStatusForSettledEnabledCandidates() {
        val populated = SelectorEventIndex(top, true)
        var reads = 0
        val alive = { reads++; true }
        assertTrue(empty.canSkip(CONTENT_CHANGED, "app", top, true, true, 0, alive))
        assertTrue(populated.canSkip(CONTENT_CHANGED, "app", top, true, false, 0, alive))
        assertFalse(populated.canSkip(CONTENT_CHANGED, "next", top, true, true, 0, alive))
        assertFalse(populated.canSkip(CONTENT_CHANGED, "app", top, false, true, 0, alive))
        repeat(10_000) {
            assertFalse(populated.canSkip(CONTENT_CHANGED, "app", top, true, true, 1, alive))
        }
        assertEquals(0, reads)
        assertFalse(populated.canSkip(CONTENT_CHANGED, "app", top, true, true, 0, alive))
        assertEquals(1, reads)
    }
}
