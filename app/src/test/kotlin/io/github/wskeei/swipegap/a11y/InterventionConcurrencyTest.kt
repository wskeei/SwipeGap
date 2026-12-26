package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.policy.DecisionSource
import io.github.wskeei.swipegap.policy.ExecutionOutcome
import io.github.wskeei.swipegap.policy.InterventionVerdict
import io.github.wskeei.swipegap.policy.RuntimeSnapshot
import io.github.wskeei.swipegap.policy.decide
import io.github.wskeei.swipegap.util.AutomatorModeOption
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Deterministic concurrency tests interleaving browser URL matches, delayed Room grant reads,
 * foreground transitions, runtime owner handoffs, duplicate callbacks, and mount failures.
 */
class InterventionConcurrencyTest {

    @Test
    fun urlInterceptPreemptsMountedUsageRequestAndBlocksLateUsageRequest() = runBlocking {
        val foreground = MutableStateFlow("com.example.browser")
        val job = Job()
        val coordinator = SdpRuntimeFeatureCoordinator(
            foregroundApps = foreground,
            scope = CoroutineScope(job + Dispatchers.Unconfined),
            handlers = emptyList(),
            foregroundDispatcher = Dispatchers.Unconfined,
        )
        try {
            val owner = coordinator.attach("a11y", AutomatorModeOption.A11yMode)
            val preempted = mutableListOf<InterventionSlot>()
            val mounted = mutableListOf<Pair<InterventionVerdict, Long>>()
            val arbiter = InterventionArbiter(
                currentOwnerGeneration = { coordinator.currentOwner()?.generation },
                currentForegroundPackage = { foreground.value },
                onPreempt = { preempted += it },
            )

            val now = 10_000L
            val browserVisitToken = 1L

            // Order 1: UsageGuard Room read finishes first and mounts Request.
            val reqSnapshot = RuntimeSnapshot(foreground.value, null, now, 600, true, protected = true)
            val reqRes = arbiter.tryLaunch(
                verdict = decide(reqSnapshot),
                expected = InterventionVerdict.Request,
                ownerGeneration = owner.generation,
                expectedPackage = foreground.value,
                visitToken = browserVisitToken,
            ) { token ->
                mounted += InterventionVerdict.Request to token
                OverlayLaunchResult.Accepted
            }
            assertEquals(OverlayLaunchResult.Accepted, reqRes.launchResult)
            assertEquals(ExecutionOutcome.Accepted, reqRes.outcome)

            // Delayed URL intercept arrives while Request is mounted -> BlockUrl preempts Request.
            val urlSnapshot = reqSnapshot.copy(urlMatched = true)
            val urlRes = arbiter.tryLaunch(
                verdict = decide(urlSnapshot),
                expected = InterventionVerdict.BlockUrl,
                ownerGeneration = owner.generation,
                expectedPackage = foreground.value,
            ) { token ->
                mounted += InterventionVerdict.BlockUrl to token
                OverlayLaunchResult.Accepted
            }
            assertEquals(OverlayLaunchResult.Accepted, urlRes.launchResult)
            assertEquals(ExecutionOutcome.Preempted, urlRes.outcome)
            assertEquals(listOf(InterventionVerdict.Request), preempted.map { it.verdict })
            assertEquals(InterventionVerdict.BlockUrl, arbiter.currentSlot()?.verdict)

            // Stale onDestroy from the preempted Request overlay MUST NOT release the active BlockUrl slot.
            assertFalse(arbiter.release(InterventionVerdict.Request, reqRes.launchToken))
            assertEquals(InterventionVerdict.BlockUrl, arbiter.currentSlot()?.verdict)

            // Order 2: A late UsageGuard Room callback arrives while BlockUrl is active -> suppressed.
            val lateReq = arbiter.tryLaunch(
                verdict = InterventionVerdict.Request,
                expected = InterventionVerdict.Request,
                ownerGeneration = owner.generation,
                expectedPackage = foreground.value,
                visitToken = browserVisitToken,
            ) { token ->
                mounted += InterventionVerdict.Request to token
                OverlayLaunchResult.Accepted
            }
            assertEquals(OverlayLaunchResult.RuntimeUnavailable, lateReq.launchResult)
            assertEquals(ExecutionOutcome.SuppressedOccupied, lateReq.outcome)
            assertEquals(2, mounted.size)
        } finally {
            job.cancel()
        }
    }

    @Test
    fun rapidForegroundSwitchAndStaleVisitCannotMountDelayedCallbacks() = runBlocking {
        val foreground = MutableStateFlow("com.example.social")
        val job = Job()
        val scope = CoroutineScope(job + Dispatchers.Unconfined)
        val coordinator = SdpRuntimeFeatureCoordinator(
            foregroundApps = foreground,
            scope = scope,
            handlers = emptyList(),
            foregroundDispatcher = Dispatchers.Unconfined,
        )
        try {
            val owner = coordinator.attach("a11y", AutomatorModeOption.A11yMode)
            val visitSeq = AtomicLong(1L)
            val launched = AtomicInteger(0)
            val arbiter = InterventionArbiter(
                currentOwnerGeneration = { coordinator.currentOwner()?.generation },
                currentForegroundPackage = { foreground.value },
            )

            // Suspend Room read for visit 1 on social app.
            val roomGate = CompletableDeferred<Unit>()
            val visit1Token = visitSeq.get()
            val delayedRoomJob = scope.launch {
                roomGate.await()
                val res = arbiter.tryLaunch(
                    verdict = InterventionVerdict.Request,
                    expected = InterventionVerdict.Request,
                    ownerGeneration = owner.generation,
                    expectedPackage = "com.example.social",
                    visitToken = visit1Token,
                    isVisitValid = { visitSeq.get() == it },
                ) {
                    launched.incrementAndGet()
                    OverlayLaunchResult.Accepted
                }
                assertEquals(OverlayLaunchResult.RuntimeUnavailable, res.launchResult)
            }

            // User rapidly switches A -> B -> A before Room returns.
            foreground.value = "com.example.notes"
            visitSeq.incrementAndGet()
            foreground.value = "com.example.social"
            val visit3Token = visitSeq.incrementAndGet()

            // Visit 1's Room callback finally resolves on the same package name, but stale visit token blocks it.
            roomGate.complete(Unit)
            delayedRoomJob.join()
            assertEquals(0, launched.get())
            assertNull(arbiter.currentSlot())

            // Visit 3's fresh callback succeeds.
            val fresh = arbiter.tryLaunch(
                verdict = InterventionVerdict.Request,
                expected = InterventionVerdict.Request,
                ownerGeneration = owner.generation,
                expectedPackage = "com.example.social",
                visitToken = visit3Token,
                isVisitValid = { visitSeq.get() == it },
            ) {
                launched.incrementAndGet()
                OverlayLaunchResult.Accepted
            }
            assertEquals(OverlayLaunchResult.Accepted, fresh.launchResult)
            assertEquals(1, launched.get())
        } finally {
            job.cancel()
        }
    }

    @Test
    fun ownerHandoffMidLaunchAbortsStaleOverlayAndProtectsNewOwner() = runBlocking {
        val foreground = MutableStateFlow("com.example.browser")
        val job = Job()
        val coordinator = SdpRuntimeFeatureCoordinator(
            foregroundApps = foreground,
            scope = CoroutineScope(job + Dispatchers.Unconfined),
            handlers = emptyList(),
            foregroundDispatcher = Dispatchers.Unconfined,
        )
        try {
            val a11y = coordinator.attach("a11y", AutomatorModeOption.A11yMode)
            val aborted = mutableListOf<InterventionSlot>()
            val arbiter = InterventionArbiter(
                currentOwnerGeneration = { coordinator.currentOwner()?.generation },
                currentForegroundPackage = { foreground.value },
                onAbortStaleLaunch = { aborted += it },
            )

            // Simulate owner switching from A11y -> Automation while startService() is executing.
            val staleResult = arbiter.tryLaunch(
                verdict = InterventionVerdict.BlockUrl,
                expected = InterventionVerdict.BlockUrl,
                ownerGeneration = a11y.generation,
                expectedPackage = foreground.value,
            ) {
                coordinator.attach("automation", AutomatorModeOption.AutomationMode)
                OverlayLaunchResult.Accepted
            }
            assertEquals(OverlayLaunchResult.RuntimeUnavailable, staleResult.launchResult)
            assertEquals(1, aborted.size)
            assertNull(arbiter.currentSlot())

            val automation = requireNotNull(coordinator.currentOwner())
            val newResult = arbiter.tryLaunch(
                verdict = InterventionVerdict.BlockUrl,
                expected = InterventionVerdict.BlockUrl,
                ownerGeneration = automation.generation,
                expectedPackage = foreground.value,
            ) { OverlayLaunchResult.Accepted }
            assertEquals(OverlayLaunchResult.Accepted, newResult.launchResult)

            // Detaching old A11y owner MUST NOT clear Automation's active slot.
            coordinator.detach(a11y)
            assertFalse(arbiter.onOwnerDetached(a11y.generation))
            assertEquals(automation.generation, arbiter.currentSlot()?.ownerGeneration)

            // Subsequent stale A11y callback is rejected.
            val rejected = arbiter.tryLaunch(
                verdict = InterventionVerdict.Focus,
                expected = InterventionVerdict.Focus,
                ownerGeneration = a11y.generation,
                expectedPackage = foreground.value,
            ) { OverlayLaunchResult.Accepted }
            assertEquals(OverlayLaunchResult.RuntimeUnavailable, rejected.launchResult)
            assertEquals(InterventionVerdict.BlockUrl, arbiter.currentSlot()?.verdict)
        } finally {
            job.cancel()
        }
    }

    @Test
    fun duplicateCallbacksLaunchOnceAndMountFailureReleasesForRetry() {
        val foreground = MutableStateFlow("com.example.video")
        var currentGen: Long? = 1L
        val launchAttempts = AtomicInteger(0)
        val arbiter = InterventionArbiter(
            currentOwnerGeneration = { currentGen },
            currentForegroundPackage = { foreground.value },
        )

        // First callback rejected by missing permission -> slot stays free, no cooldown committed.
        val missingPerm = arbiter.tryLaunch(
            verdict = InterventionVerdict.BlockApp,
            expected = InterventionVerdict.BlockApp,
            ownerGeneration = 1L,
            expectedPackage = foreground.value,
        ) {
            launchAttempts.incrementAndGet()
            OverlayLaunchResult.MissingPermission
        }
        assertEquals(OverlayLaunchResult.MissingPermission, missingPerm.launchResult)
        assertEquals(ExecutionOutcome.RejectedPermission, missingPerm.outcome)
        assertNull(arbiter.currentSlot())

        // Permission granted -> first launch accepted; duplicate callback suppressed.
        val first = arbiter.tryLaunch(
            verdict = InterventionVerdict.BlockApp,
            expected = InterventionVerdict.BlockApp,
            ownerGeneration = 1L,
            expectedPackage = foreground.value,
        ) {
            launchAttempts.incrementAndGet()
            OverlayLaunchResult.Accepted
        }
        val duplicate = arbiter.tryLaunch(
            verdict = InterventionVerdict.BlockApp,
            expected = InterventionVerdict.BlockApp,
            ownerGeneration = 1L,
            expectedPackage = foreground.value,
        ) {
            launchAttempts.incrementAndGet()
            OverlayLaunchResult.Accepted
        }
        assertEquals(OverlayLaunchResult.Accepted, first.launchResult)
        assertEquals(OverlayLaunchResult.RuntimeUnavailable, duplicate.launchResult)
        assertEquals(ExecutionOutcome.SuppressedOccupied, duplicate.outcome)
        assertEquals(2, launchAttempts.get())

        // Simulated WindowManager.addView mount failure releases the slot so retry succeeds.
        assertTrue(arbiter.release(InterventionVerdict.BlockApp, first.launchToken))
        assertNull(arbiter.currentSlot())

        val retry = arbiter.tryLaunch(
            verdict = InterventionVerdict.BlockApp,
            expected = InterventionVerdict.BlockApp,
            ownerGeneration = 1L,
            expectedPackage = foreground.value,
        ) {
            launchAttempts.incrementAndGet()
            OverlayLaunchResult.Accepted
        }
        assertEquals(OverlayLaunchResult.Accepted, retry.launchResult)
        assertNotNull(retry.launchToken)
        assertTrue(retry.launchToken!! > first.launchToken!!)

        // Stale release with old token must NOT disturb the active retry slot.
        assertFalse(arbiter.release(InterventionVerdict.BlockApp, first.launchToken))
        assertEquals(retry.launchToken, arbiter.currentSlot()?.launchToken)

        // Sleep survives owner detach because sleep is not tied to accessibility owner.
        val sleep = arbiter.tryLaunch(
            verdict = InterventionVerdict.Sleep,
            expected = InterventionVerdict.Sleep,
            ownerGeneration = null,
            expectedPackage = null,
        ) { OverlayLaunchResult.Accepted }
        assertEquals(OverlayLaunchResult.Accepted, sleep.launchResult)
        assertEquals(ExecutionOutcome.Preempted, sleep.outcome)
        currentGen = null
        assertFalse(arbiter.onOwnerDetached(1L))
        assertTrue(arbiter.isOccupiedAtOrAbove(InterventionVerdict.BlockUrl))
        assertEquals(InterventionVerdict.Sleep, arbiter.currentSlot()?.verdict)
    }

    @Test
    fun urlDelayedInterceptBlockedWhenFocusArrivesDuringRedirectWindow() = runBlocking {
        val foreground = MutableStateFlow("com.example.browser")
        val focusActive = MutableStateFlow(false)
        val arbiter = InterventionArbiter(
            currentOwnerGeneration = { 1L },
            currentForegroundPackage = { foreground.value },
        )
        val rule = UrlBlockRule(id = 42, pattern = "synthetic.invalid", showIntercept = true)
        val index = BrowserRuleIndex(listOf(rule), UrlSchedule(emptyList(), emptyList()))
        val now = LocalDateTime.parse("2026-12-14T10:00:00")

        // Address bar matches synthetic URL.
        val matched = index.match(now) { "https://synthetic.invalid/feed" }
        assertEquals(rule, matched)
        assertFalse(arbiter.isOccupiedAtOrAbove(InterventionVerdict.BlockUrl))

        // During the 300ms redirect delay, Focus Mode becomes active and mounts.
        focusActive.value = true
        val focusSnap = RuntimeSnapshot(foreground.value, null, 20_000L, 600, true, focusActive = true)
        val focusLaunch = arbiter.tryLaunch(
            verdict = decide(focusSnap),
            expected = InterventionVerdict.Focus,
            ownerGeneration = 1L,
            expectedPackage = foreground.value,
        ) { OverlayLaunchResult.Accepted }
        assertEquals(OverlayLaunchResult.Accepted, focusLaunch.launchResult)

        // When URL delayed intercept re-evaluates after 300ms, Focus outranks BlockUrl.
        val urlSnap = RuntimeSnapshot(
            foreground.value, null, 20_300L, 600, true,
            focusActive = focusActive.value, urlMatched = true,
        )
        val urlVerdict = decide(urlSnap)
        assertEquals(InterventionVerdict.Focus, urlVerdict)
        val urlLaunch = arbiter.tryLaunch(
            verdict = urlVerdict,
            expected = InterventionVerdict.BlockUrl,
            ownerGeneration = 1L,
            expectedPackage = foreground.value,
        ) { OverlayLaunchResult.Accepted }
        assertEquals(OverlayLaunchResult.RuntimeUnavailable, urlLaunch.launchResult)
        assertEquals(InterventionVerdict.Focus, arbiter.currentSlot()?.verdict)
    }

    @Test
    fun decisionRecorderCapturesV2ConcurrencySequenceWithoutSensitiveData() {
        DecisionRecorder.start()
        try {
            val base = RuntimeSnapshot("com.private.browser", "PrivateTab", 50_000L, 600, true, protected = true)
            DecisionRecorder.record(base, decide(base), DecisionSource.UsageGrant, visitSeq = 1, ExecutionOutcome.Accepted)
            val url = base.copy(nowMs = 50_300L, urlMatched = true)
            DecisionRecorder.record(url, decide(url), DecisionSource.Browser, visitSeq = 1, ExecutionOutcome.Preempted)
            val trace = DecisionRecorder.finish()
            assertFalse(trace.contains("private", ignoreCase = true))
            val report = io.github.wskeei.swipegap.policy.DecisionReplay.replayStream(trace.lineSequence())
            assertTrue(report.ok)
            assertEquals(listOf(InterventionVerdict.Request, InterventionVerdict.BlockUrl), report.verdicts)
        } finally {
            DecisionRecorder.finish()
        }
    }
}
