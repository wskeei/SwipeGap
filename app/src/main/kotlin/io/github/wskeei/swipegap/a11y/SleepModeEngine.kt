package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.widget.WidgetRefreshCoordinator
import io.github.wskeei.swipegap.widget.RefreshScope
import io.github.wskeei.swipegap.policy.DecisionSource
import io.github.wskeei.swipegap.policy.InterventionVerdict
import io.github.wskeei.swipegap.policy.RuntimeSnapshot
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.annotation.MainThread
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.SleepEstimateRepository
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.style.PositiveHaptics
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy
import io.github.wskeei.swipegap.data.SleepModeConfig
import io.github.wskeei.swipegap.data.SleepModePolicy
import io.github.wskeei.swipegap.notif.sleepCompleteNotif
import io.github.wskeei.swipegap.notif.sleepReminderNotif
import io.github.wskeei.swipegap.service.SleepModeOverlayService
import io.github.wskeei.swipegap.store.sleepModeFlow
import io.github.wskeei.swipegap.util.LogUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.atomic.AtomicBoolean

object SleepModeEngine {
    enum class StartSleepResult {
        STARTED,
        ALREADY_ACTIVE,
        MISSING_OVERLAY_PERMISSION,
        LAUNCH_FAILED,
        DEADLINE_CHANGED,
    }

    // UI and service callbacks run on Main. Only a successful addView commits a session.
    private var pending: SleepModeConfig? = null
    private val lastCompletion = MutableStateFlow(0L)
    val completion = lastCompletion.asStateFlow()
    private val initialized = AtomicBoolean(false)
    private val sleepRepository by lazy { SleepEstimateRepository(app) }
    @Volatile
    private var suspendedForCall = false

    val configFlow: StateFlow<SleepModeConfig> get() = sleepModeFlow

    fun isActiveNow(nowEpochMs: Long = System.currentTimeMillis()): Boolean =
        SleepModePolicy.isSessionActiveAt(sleepModeFlow.value, nowEpochMs)

    fun isLockedNow(nowEpochMs: Long = System.currentTimeMillis()): Boolean =
        SleepModePolicy.isLockedAt(sleepModeFlow.value, nowEpochMs)

    fun init() {
        if (!initialized.compareAndSet(false, true)) return

        appScope.launch(Dispatchers.Default) {
            checkReminderAndExpiry()
            scheduleClock.collectScheduleChanges { _, _ ->
                checkReminderAndExpiry()
            }
        }

        appScope.launch(Dispatchers.Default) {
            sleepModeFlow.collectLatest { config ->
                val nowMs = System.currentTimeMillis()
                when {
                    SleepModePolicy.isSessionActiveAt(config, nowMs) -> {
                        val callWatcher = launch {
                            while (true) {
                                reconcileCallState(config, topActivityFlow.value.appId)
                                delay(1_500L)
                            }
                        }
                        try {
                            scheduleClock.awaitDeadline(config.activeEndEpochMs)
                        } finally {
                            callWatcher.cancel()
                        }
                        withContext(NonCancellable) {
                            finishExpiredSessionIfNeeded()
                        }
                    }

                    SleepModePolicy.hasExpiredSession(config, nowMs) -> {
                        withContext(NonCancellable) {
                            finishExpiredSessionIfNeeded()
                        }
                    }

                    else -> {
                        suspendedForCall = false
                    }
                }
            }
        }
    }

    @MainThread
    fun startSleepMode(
        confirmedEndMs: Long,
        now: ZonedDateTime = ZonedDateTime.now(),
    ): StartSleepResult {
        if (!Settings.canDrawOverlays(app)) return StartSleepResult.MISSING_OVERLAY_PERMISSION
        val nowMs = now.toInstant().toEpochMilli()
        val current = sleepModeFlow.value
        if (SleepModePolicy.isSessionActiveAt(current, nowMs) || pending != null) {
            return StartSleepResult.ALREADY_ACTIVE
        }
        if (SleepModePolicy.hasExpiredSession(current, nowMs)) {
            checkAndFinishIfExpired()
            return StartSleepResult.LAUNCH_FAILED
        }
        val started = SleepModePolicy.startSession(current, now)
        if (started.activeEndEpochMs != confirmedEndMs) return StartSleepResult.DEADLINE_CHANGED
        pending = started
        val snapshot = RuntimeSnapshot(
            app.packageName, null, nowMs, now.hour * 60 + now.minute, isInteractive,
            sleepUntilMs = started.activeEndEpochMs,
        )
        val verdict = InterventionExecutor.evaluate(snapshot, DecisionSource.Manual)
        val result = launchOverlay(started, verdict, snapshot = snapshot, source = DecisionSource.Manual)
        if (result == OverlayLaunchResult.Accepted) {
            appScope.launch(Dispatchers.Main) {
                delay(10_000L)
                if (pending === started) pending = null
            }
            return StartSleepResult.STARTED
        }
        pending = null
        return if (result == OverlayLaunchResult.MissingPermission) {
            StartSleepResult.MISSING_OVERLAY_PERMISSION
        } else StartSleepResult.LAUNCH_FAILED
    }

    @MainThread
    internal fun takeLaunch(startMs: Long, endMs: Long): SleepModeConfig? {
        val nowMs = System.currentTimeMillis()
        val requested = pending
        if (requested != null && SleepModePolicy.matchesLaunch(requested, startMs, endMs, nowMs)) {
            pending = null
            return requested
        }
        val current = sleepModeFlow.value
        return current.takeIf {
            SleepModePolicy.matchesLaunch(it, startMs, endMs, nowMs) &&
                !shouldSuspendForCall(it, topActivityFlow.value.appId)
        }
    }

    @MainThread
    internal fun commitMount(session: SleepModeConfig): Boolean {
        while (true) {
            val current = sleepModeFlow.value
            val nowMs = System.currentTimeMillis()
            when (SleepModePolicy.classifyMount(current, session, nowMs)) {
                SleepModePolicy.MountDecision.REJECT -> return false
                SleepModePolicy.MountDecision.RESTORE -> return true
                SleepModePolicy.MountDecision.FIRST_MOUNT -> Unit
            }
            val updated = current.copy(
                activeStartEpochMs = session.activeStartEpochMs,
                activeEndEpochMs = session.activeEndEpochMs,
                activeZoneId = session.activeZoneId,
            )
            if (sleepModeFlow.compareAndSet(current, updated)) {
                WidgetRefreshCoordinator.requestRefresh(RefreshScope.SLEEP, RefreshScope.TILES)
                // Reward only the first successful mount; restoring after a call returns above.
                PositiveReinforcementDispatcher.dispatch(
                    eventType = PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED,
                    targetKey = "sleep_mode",
                    targetLabel = "",
                    occurredAt = updated.activeStartEpochMs,
                    plannedDurationMs = updated.activeEndEpochMs - updated.activeStartEpochMs,
                    allowOverlay = false,
                )
                if (storeFlow.value.enablePositiveReinforcement) {
                    PositiveHaptics.play(app, PositiveReinforcementPolicy.HapticTier.CALM_SETTLE)
                }
                return true
            }
        }
    }

    fun updateSchedule(
        reminderEnabled: Boolean,
        reminderMinuteOfDay: Int,
        autoExitMinuteOfDay: Int,
        allowPhoneCalls: Boolean,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Boolean {
        while (true) {
            val current = sleepModeFlow.value
            if (pending != null || !SleepModePolicy.canModifySchedule(current, nowEpochMs)) {
                return false
            }
            val updated = current.copy(
                reminderEnabled = reminderEnabled,
                reminderMinuteOfDay = Math.floorMod(reminderMinuteOfDay, 1440),
                autoExitMinuteOfDay = Math.floorMod(autoExitMinuteOfDay, 1440),
                allowPhoneCalls = allowPhoneCalls,
            )
            if (sleepModeFlow.compareAndSet(current, updated)) {
                WidgetRefreshCoordinator.requestRefresh(RefreshScope.SLEEP, RefreshScope.TILES)
                checkReminderAndExpiry()
                return true
            }
        }
    }

    fun lockSchedule(
        durationMillis: Long,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Boolean {
        if (durationMillis <= 0L) return false
        while (true) {
            val current = sleepModeFlow.value
            val newEnd = SleepModePolicy.computeLockEndTime(
                currentLockEndTime = current.lockEndTime,
                addDurationMillis = durationMillis,
                nowEpochMs = nowEpochMs,
            )
            if (sleepModeFlow.compareAndSet(current, current.copy(lockEndTime = newEnd))) {
                return true
            }
        }
    }

    internal fun onAppChanged(
        packageName: String,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner?,
        frame: ForegroundFrame,
    ) {
        if (owner != null && !sdpRuntimeFeatureCoordinator.isCurrent(owner)) return
        checkReminderAndExpiry()
        val config = frame.sleep
        if (config != sleepModeFlow.value || frame.snapshot.sleepUntilMs == 0L) {
            sdpRuntimeFeatureCoordinator.recordDecision(owner, "sleep-mode", packageName, "inactive")
            return
        }
        if (frame.snapshot.inCall) {
            suspendedForCall = true
            stopOverlay()
            sdpRuntimeFeatureCoordinator.recordDecision(owner, "sleep-mode", packageName, "suspended_for_call")
        } else {
            suspendedForCall = false
            val mounted = ensureOverlayMounted(
                config = config,
                verdict = frame.verdict,
                owner = owner,
                snapshot = frame.snapshot,
                source = frame.source,
            )
            sdpRuntimeFeatureCoordinator.recordDecision(
                owner,
                "sleep-mode",
                packageName,
                if (mounted) "overlay_requested_or_running" else "overlay_failed",
            )
        }
    }

    fun onBackgroundClockChanged() {
        if (sleepModeFlow.value.reminderEnabled || sleepModeFlow.value.activeEndEpochMs != 0L) {
            appScope.launch(Dispatchers.Default) { checkReminderAndExpiry() }
        }
    }

    fun onScreenInteractiveChanged(interactive: Boolean) {
        if (!interactive) return
        checkReminderAndExpiry()
        val config = sleepModeFlow.value
        if (SleepModePolicy.isSessionActiveAt(config, System.currentTimeMillis())) {
            reconcileCallState(config, topActivityFlow.value.appId)
        }
    }

    fun checkAndFinishIfExpired() {
        appScope.launch(Dispatchers.Default) {
            finishExpiredSessionIfNeeded()
        }
    }

    @Synchronized
    private fun checkReminderAndExpiry() {
        val current = sleepModeFlow.value
        if (!current.reminderEnabled && current.activeEndEpochMs == 0L) return
        val now = ZonedDateTime.now()
        val nowLocal = now.toLocalDateTime()
        val nowMs = now.toInstant().toEpochMilli()

        if (SleepModePolicy.hasExpiredSession(current, nowMs)) {
            appScope.launch(Dispatchers.Default) {
                finishExpiredSessionIfNeeded()
            }
            return
        }

        if (SleepModePolicy.shouldTriggerReminder(current, nowLocal, nowMs)) {
            val date = SleepModePolicy.reminderDate(current, nowLocal)
            val sent = runCatching { sleepReminderNotif.notifySelf() }
                .onFailure { LogUtils.d("sleep reminder notif failed", it::class.java.simpleName) }
                .getOrDefault(false)
            if (sent) {
                while (true) {
                    val latest = sleepModeFlow.value
                    if (sleepModeFlow.compareAndSet(latest, SleepModePolicy.markReminderSent(latest, date))) break
                }
            }
        }
    }

    private suspend fun finishExpiredSessionIfNeeded() {
        val nowMs = System.currentTimeMillis()
        var completed: Triple<Long, Long, ZoneId>? = null
        while (true) {
            val current = sleepModeFlow.value
            if (!SleepModePolicy.hasExpiredSession(current, nowMs)) break
            val cleared = SleepModePolicy.clearSession(current)
            if (sleepModeFlow.compareAndSet(current, cleared)) {
                val zone = current.activeZoneId
                    ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
                    ?: ZoneId.systemDefault()
                completed = Triple(current.activeStartEpochMs, current.activeEndEpochMs, zone)
                break
            }
        }
        val (startMs, endMs, zone) = completed ?: return
        suspendedForCall = false
        stopOverlay()
        runCatching {
            sleepRepository.recordSleepModeSession(startMs, endMs, zone)
        }.onFailure {
            LogUtils.d("sleep mode record save failed", it::class.java.simpleName)
        }
        sdpRuntimeFeatureCoordinator.reconcileSchedule { true }
        lastCompletion.value = endMs
        WidgetRefreshCoordinator.requestRefresh(RefreshScope.SLEEP, RefreshScope.TILES)
        runCatching {
            sleepCompleteNotif.notifySelf()
        }.onFailure {
            LogUtils.d("sleep complete notif failed", it::class.java.simpleName)
        }
    }

    private fun reconcileCallState(config: SleepModeConfig, foregroundPackage: String) {
        if (!SleepModePolicy.isSessionActiveAt(config, System.currentTimeMillis())) return
        val shouldSuspend = shouldSuspendForCall(config, foregroundPackage)
        if (shouldSuspend) {
            if (!suspendedForCall || SleepModeOverlayService.isRunning.value) {
                suspendedForCall = true
                stopOverlay()
            }
        } else {
            suspendedForCall = false
            val nowMs = System.currentTimeMillis()
            val local = java.time.Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault())
            val snapshot = RuntimeSnapshot(
                packageName = foregroundPackage.ifBlank { app.packageName },
                activity = topActivityFlow.value.takeIf { it.appId == foregroundPackage }?.activityId,
                nowMs = nowMs,
                minuteOfDay = local.hour * 60 + local.minute,
                interactive = isInteractive,
                sleepUntilMs = config.activeEndEpochMs,
                inCall = false,
                scheduleLocked = SleepModePolicy.isLockedAt(config, nowMs),
            )
            val verdict = InterventionExecutor.evaluate(snapshot, DecisionSource.SleepCall)
            ensureOverlayMounted(
                config = config,
                verdict = verdict,
                owner = null,
                snapshot = snapshot,
                source = DecisionSource.SleepCall,
            )
        }
    }

    internal fun shouldSuspendForCall(config: SleepModeConfig, foregroundPackage: String): Boolean {
        if (!config.allowPhoneCalls) return false
        val mode = runCatching { app.getSystemService(AudioManager::class.java)?.mode }.getOrNull()
        return SleepModePolicy.shouldSuspendOverlayForCall(
            allowPhoneCalls = config.allowPhoneCalls,
            foregroundPackage = foregroundPackage,
            defaultDialerPackage = resolveDefaultDialerPackage(),
            isInCallAudioMode = mode == AudioManager.MODE_IN_CALL,
            ringing = mode == AudioManager.MODE_RINGTONE,
            hasForegroundOwner = sdpRuntimeFeatureCoordinator.currentOwner() != null,
        )
    }

    private fun resolveDefaultDialerPackage(): String? = runCatching {
        app.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
    }.getOrNull()

    private fun ensureOverlayMounted(
        config: SleepModeConfig,
        verdict: InterventionVerdict = InterventionVerdict.Sleep,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
        snapshot: RuntimeSnapshot? = null,
        source: DecisionSource = DecisionSource.Foreground,
    ): Boolean {
        if (SleepModeOverlayService.isRunning.value) return true
        return launchOverlay(config, verdict, owner, snapshot, source) == OverlayLaunchResult.Accepted
    }

    private fun launchOverlay(
        config: SleepModeConfig,
        verdict: InterventionVerdict,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
        snapshot: RuntimeSnapshot? = null,
        source: DecisionSource = DecisionSource.Foreground,
    ): OverlayLaunchResult {
        val intent = Intent(app, SleepModeOverlayService::class.java).apply {
            putExtra(SleepModeOverlayService.EXTRA_START_EPOCH_MS, config.activeStartEpochMs)
            putExtra(SleepModeOverlayService.EXTRA_END_EPOCH_MS, config.activeEndEpochMs)
        }
        return InterventionExecutor.launch(
            verdict = verdict,
            expected = InterventionVerdict.Sleep,
            owner = owner,
            intent = intent,
            snapshot = snapshot,
            source = source,
        )
    }

    private fun stopOverlay() {
        selfControlOverlayLauncher.stop(Intent(app, SleepModeOverlayService::class.java))
        InterventionExecutor.release(InterventionVerdict.Sleep)
    }
}
