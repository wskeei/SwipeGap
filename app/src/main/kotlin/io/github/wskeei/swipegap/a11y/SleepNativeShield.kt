package io.github.wskeei.swipegap.a11y

import android.os.Build
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.SleepModePolicy
import io.github.wskeei.swipegap.data.SleepRecoverySchedule
import io.github.wskeei.swipegap.data.SleepNativeEndedSession
import io.github.wskeei.swipegap.data.SleepNativeSessionAuthorization
import io.github.wskeei.swipegap.data.SessionKind
import io.github.wskeei.swipegap.data.SleepModeConfig
import io.github.wskeei.swipegap.store.SleepRecoveryFile
import io.github.wskeei.swipegap.receiver.SleepRecoveryReceiver
import io.github.wskeei.swipegap.store.sleepModeFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class SleepNativeShieldState(
    val nativeZenEnabled: Boolean = true,
    val hasNotificationPolicyAccess: Boolean = false,
    val supportsZenDeviceEffects: Boolean = Build.VERSION.SDK_INT >= 35,
    val shizukuFreezeEnabled: Boolean = false,
    val isShizukuReady: Boolean = false,
    val activeNativeZen: Boolean = false,
    val activeFrozenCount: Int = 0,
    val pendingRecoveryFrozenCount: Int = 0,
    val pendingZenRecovery: Boolean = false,
    val lastNativeShieldNotice: Int? = null,
)

internal object SleepNativeShield {
    private val mutex = Mutex()
    private val mutable = MutableStateFlow(SleepNativeShieldState())
    val state = mutable.asStateFlow()
    private val endedSession by lazy { SleepRecoveryFile("sleep-native-ended.json", SleepNativeEndedSession.serializer()) }
    private val authorization by lazy { SleepRecoveryFile("sleep-native-authorization.json", SleepNativeSessionAuthorization.serializer()) }

    // Configuration/active timestamps can be restored by Android backup or a device
    // migration. Only a first successful mount on this device authorizes persistent
    // native restrictions. A missing/corrupt record still permits normal recovery.
    suspend fun authorizeFirstMount(config: SleepModeConfig) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val grant = SleepNativeSessionAuthorization(config.activeStartEpochMs, config.activeEndEpochMs)
            if (grant.matches(sleepModeFlow.value, System.currentTimeMillis())) authorization.save(grant)
        }
        reconcile()
    }

    // Store completion before removing the overlay or restoring durable OS restrictions.
    // The ordinary settings flow writes asynchronously, so it may still contain the old
    // active session after a sudden process death.
    fun recordEnd(start: Long, expectedEnd: Long, endedAt: Long) =
        endedSession.save(SleepNativeEndedSession(start, expectedEnd, endedAt))

    fun recordedEnd(config: SleepModeConfig): Long? = endedSession.read()?.takeIf { it.matches(config) }?.endedAt

    suspend fun reconcile() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val config = sleepModeFlow.value
            val now = System.currentTimeMillis()
            val sessionActive = SleepModePolicy.isSessionActiveAt(config, now)
            val active = sessionActive && runCatching {
                recordedEnd(config) == null && authorization.read()?.matches(config, now) == true
            }.getOrDefault(false)
            val end = if (active) config.activeEndEpochMs else 0L
            val priorFreeze = runCatching { SleepAppSuspendController.ledger() }.getOrNull()
            val priorZen = runCatching { SleepNativeZenController.hasRecovery() }.getOrDefault(true)
            // Leave a process-independent retry BEFORE attempting any restoration.
            // Cancellation must be the last step after verified recovery, not the first.
            val preflight = SleepRecoverySchedule.next(end, now, priorZen || priorFreeze == null ||
                priorFreeze.outstanding.isNotEmpty())
            val alarmOk = runCatching { SleepRecoveryReceiver.schedule(preflight) }.isSuccess
            fun stillActive() = active && SleepModeEngine.isActiveNow() &&
                sleepModeFlow.value.activeStartEpochMs == config.activeStartEpochMs &&
                sleepModeFlow.value.activeEndEpochMs == end
            val zen = stillActive() && alarmOk && config.nativeZenEnabled
            val freeze = stillActive() && alarmOk && config.shizukuFreezeEnabled
            fun syncZen() = runCatching {
                SleepNativeZenController.sync(zen, config.allowPhoneCalls)
            }.getOrDefault(false)
            val recoveringNap = !sessionActive && (config.pendingNap != null || config.sessionKind == SessionKind.NAP)
            val appliedZen = if (recoveringNap) null else syncZen()
            val freezeOk = runCatching {
                SleepAppSuspendController.sync(if (freeze && stillActive()) end else 0L)
            }.getOrDefault(false)
            val zenOk = appliedZen ?: syncZen()
            val ledger = runCatching { SleepAppSuspendController.ledger() }.getOrNull()
            val zenPending = runCatching { SleepNativeZenController.hasRecovery() }.getOrDefault(true)
            val count = ledger?.suspendedPackages?.size ?: 0
            val activeNow = stillActive()
            val needsRetry = (!activeNow || !freeze || !freezeOk) &&
                (ledger == null || ledger.outstanding.isNotEmpty()) ||
                (!activeNow || !zen || !zenOk) && zenPending
            // A timeout or partial Binder response leaves the journal and retry alarm
            // intact. Do not report "ready" for an unreadable recovery journal.
            val finalAlarmOk = runCatching {
                SleepRecoveryReceiver.schedule(
                    SleepRecoverySchedule.next(if (activeNow) end else 0L, System.currentTimeMillis(), needsRetry),
                )
            }.isSuccess
            mutable.value = SleepNativeShieldState(
                nativeZenEnabled = config.nativeZenEnabled,
                hasNotificationPolicyAccess = SleepNativeZenController.granted,
                shizukuFreezeEnabled = config.shizukuFreezeEnabled,
                isShizukuReady = SleepAppSuspendController.ready,
                activeNativeZen = activeNow && zen && zenOk,
                activeFrozenCount = if (activeNow && freeze && freezeOk) count else 0,
                pendingRecoveryFrozenCount = if (activeNow) 0 else ledger?.outstanding?.size ?: 0,
                pendingZenRecovery = zenPending && (!activeNow || !zenOk),
                lastNativeShieldNotice = when {
                    !alarmOk || !finalAlarmOk -> R.string.sleep_shield_alarm_error
                    !zenOk && !freezeOk -> R.string.sleep_shield_both_error
                    !zenOk -> R.string.sleep_shield_zen_error
                    !freezeOk || ledger == null -> R.string.sleep_shield_freeze_error
                    sessionActive && !active && (config.nativeZenEnabled || config.shizukuFreezeEnabled) ->
                        R.string.sleep_shield_session_unverified
                    else -> null
                },
            )
        }
    }
}
