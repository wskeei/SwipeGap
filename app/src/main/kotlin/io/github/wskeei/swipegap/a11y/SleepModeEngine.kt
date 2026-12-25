package io.github.wskeei.swipegap.a11y

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import android.telecom.TelecomManager
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.SleepEstimateRepository
import io.github.wskeei.swipegap.data.SleepModeConfig
import io.github.wskeei.swipegap.data.SleepModePolicy
import io.github.wskeei.swipegap.notif.sleepCompleteNotif
import io.github.wskeei.swipegap.notif.sleepReminderNotif
import io.github.wskeei.swipegap.service.AppBlockerOverlayService
import io.github.wskeei.swipegap.service.FocusOverlayService
import io.github.wskeei.swipegap.service.InterceptOverlayService
import io.github.wskeei.swipegap.service.SleepModeOverlayService
import io.github.wskeei.swipegap.service.UsageGuardCountdownOverlayService
import io.github.wskeei.swipegap.service.UsageGuardRequestOverlayService
import io.github.wskeei.swipegap.service.UsageGuardTimeoutOverlayService
import io.github.wskeei.swipegap.store.sleepModeFlow
import io.github.wskeei.swipegap.util.LogUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.atomic.AtomicBoolean

object SleepModeEngine {
    enum class StartSleepResult {
        STARTED,
        ALREADY_ACTIVE,
        MISSING_OVERLAY_PERMISSION,
        LAUNCH_FAILED,
    }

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
                            reconcileCallState(config, topActivityFlow.value.appId)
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
                        stopOverlay()
                    }
                }
            }
        }
    }

    fun startSleepMode(now: ZonedDateTime = ZonedDateTime.now()): StartSleepResult {
        if (!Settings.canDrawOverlays(app)) {
            return StartSleepResult.MISSING_OVERLAY_PERMISSION
        }
        val nowMs = now.toInstant().toEpochMilli()
        val current = sleepModeFlow.value
        if (SleepModePolicy.isSessionActiveAt(current, nowMs)) {
            ensureOverlayMounted(current)
            return StartSleepResult.ALREADY_ACTIVE
        }
        val started = SleepModePolicy.startSession(current, now)
        sleepModeFlow.value = started
        suspendedForCall = false
        stopCompetingOverlays()
        val result = launchOverlay(started)
        return when (result) {
            OverlayLaunchResult.Accepted -> StartSleepResult.STARTED
            OverlayLaunchResult.MissingPermission -> {
                sleepModeFlow.value = SleepModePolicy.clearSession(sleepModeFlow.value)
                StartSleepResult.MISSING_OVERLAY_PERMISSION
            }

            else -> {
                sleepModeFlow.value = SleepModePolicy.clearSession(sleepModeFlow.value)
                StartSleepResult.LAUNCH_FAILED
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
            if (!SleepModePolicy.canModifySchedule(current, nowEpochMs)) {
                return false
            }
            val updated = current.copy(
                reminderEnabled = reminderEnabled,
                reminderMinuteOfDay = Math.floorMod(reminderMinuteOfDay, 1440),
                autoExitMinuteOfDay = Math.floorMod(autoExitMinuteOfDay, 1440),
                allowPhoneCalls = allowPhoneCalls,
            )
            if (sleepModeFlow.compareAndSet(current, updated)) {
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

    fun onAppChanged(
        packageName: String,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
    ) {
        if (owner != null && !sdpRuntimeFeatureCoordinator.isCurrent(owner)) return
        checkReminderAndExpiry()
        val config = sleepModeFlow.value
        val nowMs = System.currentTimeMillis()
        if (!SleepModePolicy.isSessionActiveAt(config, nowMs)) {
            sdpRuntimeFeatureCoordinator.recordDecision(owner, "sleep-mode", packageName, "inactive")
            return
        }
        val shouldSuspend = shouldSuspendForCall(config, packageName)
        if (shouldSuspend) {
            suspendedForCall = true
            stopOverlay()
            sdpRuntimeFeatureCoordinator.recordDecision(owner, "sleep-mode", packageName, "suspended_for_call")
        } else {
            suspendedForCall = false
            val mounted = ensureOverlayMounted(config)
            sdpRuntimeFeatureCoordinator.recordDecision(
                owner,
                "sleep-mode",
                packageName,
                if (mounted) "overlay_enforced" else "overlay_failed",
            )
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

    fun onOverlayMountFailed() {
        appScope.launch(Dispatchers.Default) {
            delay(2_000L)
            val config = sleepModeFlow.value
            if (SleepModePolicy.isSessionActiveAt(config, System.currentTimeMillis()) &&
                !shouldSuspendForCall(config, topActivityFlow.value.appId)
            ) {
                launchOverlay(config)
            }
        }
    }

    private fun checkReminderAndExpiry() {
        val nowLocal = LocalDateTime.now()
        val nowMs = System.currentTimeMillis()
        val current = sleepModeFlow.value

        if (SleepModePolicy.hasExpiredSession(current, nowMs)) {
            appScope.launch(Dispatchers.Default) {
                finishExpiredSessionIfNeeded()
            }
            return
        }

        if (SleepModePolicy.shouldTriggerReminder(current, nowLocal, nowMs)) {
            val marked = SleepModePolicy.markReminderSent(current, nowLocal.toLocalDate())
            if (sleepModeFlow.compareAndSet(current, marked)) {
                runCatching { sleepReminderNotif.notifySelf() }
                    .onFailure { LogUtils.d("sleep reminder notif failed", it::class.java.simpleName) }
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
            ensureOverlayMounted(config)
        }
    }

    private fun shouldSuspendForCall(config: SleepModeConfig, foregroundPackage: String): Boolean {
        return SleepModePolicy.shouldSuspendOverlayForCall(
            allowPhoneCalls = config.allowPhoneCalls,
            foregroundPackage = foregroundPackage,
            defaultDialerPackage = resolveDefaultDialerPackage(),
            isInCallAudioMode = isInCallAudioMode(),
        )
    }

    private fun resolveDefaultDialerPackage(): String? = runCatching {
        app.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
    }.getOrNull()

    private fun isInCallAudioMode(): Boolean = runCatching {
        val mode = (app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.mode
        mode == AudioManager.MODE_RINGTONE || mode == AudioManager.MODE_IN_CALL
    }.getOrDefault(false)

    private fun ensureOverlayMounted(config: SleepModeConfig): Boolean {
        if (SleepModeOverlayService.isRunning.value) return true
        return launchOverlay(config) == OverlayLaunchResult.Accepted
    }

    private fun launchOverlay(config: SleepModeConfig): OverlayLaunchResult {
        val intent = Intent(app, SleepModeOverlayService::class.java).apply {
            putExtra(SleepModeOverlayService.EXTRA_START_EPOCH_MS, config.activeStartEpochMs)
            putExtra(SleepModeOverlayService.EXTRA_END_EPOCH_MS, config.activeEndEpochMs)
            putExtra(SleepModeOverlayService.EXTRA_ALLOW_PHONE_CALLS, config.allowPhoneCalls)
        }
        return selfControlOverlayLauncher.launch(intent)
    }

    private fun stopOverlay() {
        selfControlOverlayLauncher.stop(Intent(app, SleepModeOverlayService::class.java))
    }

    private fun stopCompetingOverlays() {
        arrayOf(
            FocusOverlayService::class.java,
            AppBlockerOverlayService::class.java,
            InterceptOverlayService::class.java,
            UsageGuardRequestOverlayService::class.java,
            UsageGuardTimeoutOverlayService::class.java,
            UsageGuardCountdownOverlayService::class.java,
        ).forEach { serviceClass ->
            runCatching { selfControlOverlayLauncher.stop(Intent(app, serviceClass)) }
        }
    }
}
