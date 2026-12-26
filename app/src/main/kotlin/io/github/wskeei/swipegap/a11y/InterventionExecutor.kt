package io.github.wskeei.swipegap.a11y

import android.content.Intent
import io.github.wskeei.swipegap.data.SleepModePolicy
import io.github.wskeei.swipegap.policy.DecisionReplay
import io.github.wskeei.swipegap.policy.InterventionVerdict
import io.github.wskeei.swipegap.policy.RuntimeSnapshot
import io.github.wskeei.swipegap.policy.decide
import io.github.wskeei.swipegap.store.sleepModeFlow
import io.github.wskeei.swipegap.util.AppBlockerDecision
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One clock sample per synchronous dispatch. Re-sample after suspending Room reads. */
class ForegroundFrame internal constructor(packageName: String) {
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
        whitelisted = focus.active && packageName in focus.whitelist,
    )

    // Avoid touching the quota tracker while sleep/focus already owns the intervention.
    internal val appDecision = if (decide(base) == InterventionVerdict.Allow) {
        AppBlockerEngine.evaluate(packageName, localTime)
    } else AppBlockerDecision.EngineDisabled

    internal val snapshot = base.copy(appBlocked = appDecision is AppBlockerDecision.Block)
    internal val verdict by lazy(LazyThreadSafetyMode.NONE) { InterventionExecutor.evaluate(snapshot) }
}

internal object InterventionExecutor {
    fun evaluate(snapshot: RuntimeSnapshot): InterventionVerdict =
        decide(snapshot).also { DecisionRecorder.record(snapshot, it) }

    fun launch(
        verdict: InterventionVerdict,
        expected: InterventionVerdict,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner?,
        intent: Intent,
    ): OverlayLaunchResult {
        if (verdict != expected || (owner != null && !sdpRuntimeFeatureCoordinator.isCurrent(owner))) {
            return OverlayLaunchResult.RuntimeUnavailable
        }
        return selfControlOverlayLauncher.launch(intent)
    }

    fun home(controller: SystemActionController): Boolean {
        val top = topActivityFlow.value
        val time = System.currentTimeMillis()
        val local = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault())
        val snapshot = RuntimeSnapshot(
            top.appId, top.activityId, time, local.hour * 60 + local.minute, isInteractive, homeRequested = true,
        )
        return evaluate(snapshot) == InterventionVerdict.Home && controller.performHome()
    }
}

internal object DecisionRecorder {
    private val rows = ArrayDeque<String>()
    private var origin = 0L
    private val enabled = MutableStateFlow(false)
    val active = enabled.asStateFlow()

    @Synchronized fun start() {
        rows.clear()
        origin = System.currentTimeMillis()
        enabled.value = true
    }

    fun record(snapshot: RuntimeSnapshot, result: InterventionVerdict) {
        if (!enabled.value) return
        synchronized(this) {
            if (!enabled.value) return
            if (rows.size == 256) rows.removeFirst()
            rows.addLast(DecisionReplay.encode(snapshot, origin, result))
        }
    }

    @Synchronized fun finish(): String {
        enabled.value = false
        return rows.joinToString("\n").also { rows.clear() }
    }
}
