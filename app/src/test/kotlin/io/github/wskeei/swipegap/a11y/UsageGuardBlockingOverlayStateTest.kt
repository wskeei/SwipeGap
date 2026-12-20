package io.github.wskeei.swipegap.a11y

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageGuardBlockingOverlayStateTest {
    @Test
    fun matchingRequestStopClearsStateEvenWithoutRuntimeContext() {
        val state = UsageGuardBlockingOverlayState()
        state.markRequestStarted("com.example.video")

        assertTrue(state.clearRequest("com.example.video"))
        assertFalse(state.hasBlockingOverlay)
        assertNull(state.requestAppId)
    }

    @Test
    fun staleStopFromAnotherAppDoesNotClearCurrentRequest() {
        val state = UsageGuardBlockingOverlayState()
        state.markRequestStarted("com.example.reader")

        assertFalse(state.clearRequest("com.example.old"))
        assertEquals("com.example.reader", state.requestAppId)
    }

    @Test
    fun unknownRequestStopClearsRequestState() {
        val state = UsageGuardBlockingOverlayState()
        state.markRequestStarted("com.example.reader")

        assertTrue(state.clearRequest(null))
        assertFalse(state.hasBlockingOverlay)
    }

    @Test
    fun matchingTimeoutStopClearsOnlyTimeoutState() {
        val state = UsageGuardBlockingOverlayState()
        state.markTimeoutStarted("com.example.video")

        assertTrue(state.clearTimeout("com.example.video"))
        assertFalse(state.hasBlockingOverlay)
        assertNull(state.timeoutAppId)
    }

    @Test
    fun staleTimeoutStopDoesNotClearCurrentTimeout() {
        val state = UsageGuardBlockingOverlayState()
        state.markTimeoutStarted("com.example.video")

        assertFalse(state.clearTimeout("com.example.old"))
        assertEquals("com.example.video", state.timeoutAppId)
    }

    @Test
    fun activeKindDescribesBlockingOverlayType() {
        val state = UsageGuardBlockingOverlayState()

        assertNull(state.activeKind)
        state.markRequestStarted("com.example.reader")
        assertEquals("request", state.activeKind)
        state.markTimeoutStarted("com.example.video")
        assertEquals("timeout", state.activeKind)
    }

    @Test
    fun runtimeDisconnectClearsBlockingState() {
        val state = UsageGuardBlockingOverlayState()
        state.markTimeoutStarted("com.example.video")

        state.clearAll()

        assertFalse(state.hasBlockingOverlay)
        assertNull(state.requestAppId)
        assertNull(state.timeoutAppId)
    }

    @Test
    fun successfulGrantCanClearRequestBeforeServiceDestroyCallback() {
        val state = UsageGuardBlockingOverlayState()
        state.markRequestStarted("com.example.reader")

        assertTrue(state.clearRequest("com.example.reader"))
        assertFalse(state.hasBlockingOverlay)
    }

    @Test
    fun startingTimeoutReplacesAnyRequestState() {
        val state = UsageGuardBlockingOverlayState()
        state.markRequestStarted("com.example.reader")

        state.markTimeoutStarted("com.example.video")

        assertNull(state.requestAppId)
        assertEquals("com.example.video", state.timeoutAppId)
    }

    @Test
    fun ruleDebounceIsPerTargetAndStartsAgainAtCancellation() {
        val state = UsageGuardBlockingOverlayState()
        val key = "rule:1:example:2"
        val other = "rule:1:example:3"
        assertTrue(state.canLaunchRule(key, 100))
        state.markRuleRequestStarted(key, 100)
        assertFalse(state.canLaunchRule(other, 3000))
        assertTrue(state.clearRequest(key))
        state.markRuleCancelled(key, 3000)
        assertTrue(state.canLaunchRule(other, 3100))
        assertFalse(state.canLaunchRule(key, 4499))
        assertTrue(state.canLaunchRule(key, 4500))
    }

    @Test
    fun failedMountDisconnectAndClockRollbackAllowRetry() {
        val state = UsageGuardBlockingOverlayState()
        val key = "rule:1::2"
        state.markRuleRequestStarted(key, 100)
        state.requestMountFailed(key)
        assertTrue(state.canLaunchRule(key, 101))
        state.markRuleRequestStarted(key, 200)
        state.clearAll()
        assertTrue(state.canLaunchRule(key, 201))
        state.markRuleCancelled(key, 300)
        assertTrue(state.canLaunchRule(key, 250))
    }
}
