package io.github.wskeei.swipegap.a11y

import android.content.Intent
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.data.SleepModePolicy
import io.github.wskeei.swipegap.policy.DecisionReplay
import io.github.wskeei.swipegap.policy.DecisionSource
import io.github.wskeei.swipegap.policy.ExecutionOutcome
import io.github.wskeei.swipegap.policy.InterventionVerdict
import io.github.wskeei.swipegap.policy.RuntimeSnapshot
import io.github.wskeei.swipegap.policy.decide
import io.github.wskeei.swipegap.service.AppBlockerOverlayService
import io.github.wskeei.swipegap.service.FocusOverlayService
import io.github.wskeei.swipegap.service.InterceptOverlayService
import io.github.wskeei.swipegap.service.SleepModeOverlayService
import io.github.wskeei.swipegap.service.UsageGuardRequestOverlayService
import io.github.wskeei.swipegap.service.UsageGuardTimeoutOverlayService
import io.github.wskeei.swipegap.store.sleepModeFlow
import io.github.wskeei.swipegap.util.AppBlockerDecision
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One clock sample per synchronous dispatch. Re-sample after suspending Room reads. */
class ForegroundFrame internal constructor(
    packageName: String,
    internal val source: DecisionSource = DecisionSource.Foreground,
) {
    private val now = System.currentTimeMillis()
    internal val localTime: LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), ZoneId.systemDefault())
    internal val sleep = sleepModeFlow.value
    internal val focus = FocusModeEngine.focusAt(localTime, now)
    private val sleeping = SleepModePolicy.isSessionActiveAt(sleep, now)
    private val base = RuntimeSnapshot(
        packageName = packageName,
        activity = topActivityFlow.value.takeIf { it.appId == packageName }?.activityId,
        nowMs = now,
        minuteOfDay = localTime.hour * 60 + localTime.minute,
        interactive = isInteractive,
        sleepUntilMs = if (sleeping) sleep.activeEndEpochMs else 0,
        inCall = sleeping && SleepModeEngine.shouldSuspendForCall(sleep, packageName),
        scheduleLocked = SleepModePolicy.isLockedAt(sleep, now) ||
            focus.session?.let { it.isLocked && it.lockEndTime > now } == true ||
            focus.rule?.let { it.isLocked && it.lockEndTime > now } == true,
        focusActive = focus.active,
        whitelisted = focus.active && packageName in focus.whitelistSet,
    )

    // Avoid touching the quota tracker while sleep/focus already owns the intervention.
    internal val appDecision = if (decide(base) == InterventionVerdict.Allow) {
        AppBlockerEngine.evaluate(packageName, localTime)
    } else AppBlockerDecision.EngineDisabled

    internal val snapshot = base.copy(appBlocked = appDecision is AppBlockerDecision.Block)
    internal val verdict by lazy(LazyThreadSafetyMode.NONE) { InterventionExecutor.evaluate(snapshot, source) }
}

internal object InterventionExecutor {
    const val EXTRA_LAUNCH_TOKEN = "intervention_launch_token"

    private val arbiter = InterventionArbiter(
        currentOwnerGeneration = { sdpRuntimeFeatureCoordinator.currentOwner()?.generation },
        currentForegroundPackage = { topActivityFlow.value.appId },
        onPreempt = ::stopOverlayForSlot,
        onAbortStaleLaunch = ::stopOverlayForSlot,
    )

    fun evaluate(
        snapshot: RuntimeSnapshot,
        source: DecisionSource = DecisionSource.Foreground,
    ): InterventionVerdict =
        decide(snapshot).also {
            DecisionRecorder.record(
                snapshot = snapshot,
                result = it,
                source = source,
                visitSeq = sdpRuntimeFeatureCoordinator.currentVisitSeq(),
            )
        }

    fun isOccupiedAtOrAbove(verdict: InterventionVerdict): Boolean =
        arbiter.isOccupiedAtOrAbove(verdict)

    fun launch(
        verdict: InterventionVerdict,
        expected: InterventionVerdict,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner?,
        intent: Intent,
        expectedPackage: String? = null,
        visitToken: Long? = null,
        isVisitValid: (Long) -> Boolean = { true },
        snapshot: RuntimeSnapshot? = null,
        source: DecisionSource = DecisionSource.Foreground,
    ): OverlayLaunchResult {
        val result = arbiter.tryLaunch(
            verdict = verdict,
            expected = expected,
            ownerGeneration = owner?.generation,
            expectedPackage = expectedPackage,
            visitToken = visitToken,
            isVisitValid = isVisitValid,
        ) { launchToken ->
            intent.putExtra(EXTRA_LAUNCH_TOKEN, launchToken)
            selfControlOverlayLauncher.launch(intent)
        }
        if (snapshot != null && result.outcome != ExecutionOutcome.NotApplicable) {
            DecisionRecorder.record(
                snapshot = snapshot,
                result = verdict,
                source = source,
                visitSeq = sdpRuntimeFeatureCoordinator.currentVisitSeq(),
                outcome = result.outcome,
            )
        }
        if (result.launchResult == OverlayLaunchResult.Accepted) {
            MorningWakeCoordinator.yieldToIntervention()
        }
        return result.launchResult
    }

    fun release(
        verdict: InterventionVerdict,
        launchToken: Long? = null,
        mountFailed: Boolean = false,
    ) {
        if (launchToken != null && launchToken <= 0L) return
        val released = arbiter.release(verdict, launchToken)
        if (released && DecisionRecorder.active.value) {
            val top = topActivityFlow.value
            val now = System.currentTimeMillis()
            val local = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
            val snapshot = RuntimeSnapshot(
                packageName = top.appId,
                activity = top.activityId,
                nowMs = now,
                minuteOfDay = local.hour * 60 + local.minute,
                interactive = isInteractive,
            )
            DecisionRecorder.record(
                snapshot = snapshot,
                result = decide(snapshot),
                source = DecisionSource.Foreground,
                visitSeq = sdpRuntimeFeatureCoordinator.currentVisitSeq(),
                outcome = if (mountFailed) ExecutionOutcome.MountFailed else ExecutionOutcome.Released,
            )
        }
    }

    fun onOwnerDetached(ownerGeneration: Long) {
        arbiter.onOwnerDetached(ownerGeneration)
    }

    fun home(controller: SystemActionController): Boolean {
        val top = topActivityFlow.value
        val time = System.currentTimeMillis()
        val local = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault())
        val snapshot = RuntimeSnapshot(
            top.appId, top.activityId, time, local.hour * 60 + local.minute, isInteractive, homeRequested = true,
        )
        return evaluate(snapshot, DecisionSource.Home) == InterventionVerdict.Home && controller.performHome()
    }

    private fun stopOverlayForSlot(slot: InterventionSlot) {
        when (slot.verdict) {
            InterventionVerdict.Sleep -> {
                selfControlOverlayLauncher.stop(Intent(app, SleepModeOverlayService::class.java))
            }
            InterventionVerdict.Focus -> {
                selfControlOverlayLauncher.stop(Intent(app, FocusOverlayService::class.java))
            }
            InterventionVerdict.BlockApp -> {
                selfControlOverlayLauncher.stop(Intent(app, AppBlockerOverlayService::class.java))
            }
            InterventionVerdict.BlockUrl -> {
                selfControlOverlayLauncher.stop(Intent(app, InterceptOverlayService::class.java))
            }
            InterventionVerdict.Request -> {
                selfControlOverlayLauncher.stop(Intent(app, UsageGuardRequestOverlayService::class.java))
                selfControlOverlayLauncher.stop(Intent(app, UsageGuardTimeoutOverlayService::class.java))
            }
            else -> Unit
        }
    }
}

internal object DecisionRecorder {
    private val rows = ArrayDeque<String>()
    private var origin = 0L
    private var sequence = 0L
    private val enabled = MutableStateFlow(false)
    val active = enabled.asStateFlow()

    @Synchronized fun start() {
        rows.clear()
        origin = System.currentTimeMillis()
        sequence = 0L
        enabled.value = true
    }

    fun record(
        snapshot: RuntimeSnapshot,
        result: InterventionVerdict,
        source: DecisionSource = DecisionSource.Foreground,
        visitSeq: Long = 0L,
        outcome: ExecutionOutcome = ExecutionOutcome.NotApplicable,
    ) {
        if (!enabled.value) return
        synchronized(this) {
            if (!enabled.value) return
            if (rows.size == 256) rows.removeFirst()
            sequence += 1L
            rows.addLast(
                DecisionReplay.encodeV2(
                    seq = sequence,
                    visitSeq = visitSeq.coerceAtLeast(0L),
                    source = source,
                    s = snapshot,
                    originMs = origin,
                    result = result,
                    outcome = outcome,
                ),
            )
        }
    }

    @Synchronized fun finish(): String {
        enabled.value = false
        sequence = 0L
        return rows.joinToString("\n").also { rows.clear() }
    }
}
