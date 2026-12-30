package io.github.wskeei.swipegap.a11y

import android.os.Build
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.SleepModePolicy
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
    val lastNativeShieldNotice: Int? = null,
)

internal object SleepNativeShield {
    private val mutex = Mutex()
    private val mutable = MutableStateFlow(SleepNativeShieldState())
    val state = mutable.asStateFlow()

    suspend fun reconcile() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val config = sleepModeFlow.value
            val active = SleepModePolicy.isSessionActiveAt(config, System.currentTimeMillis())
            val end = if (active) config.activeEndEpochMs else 0L
            val alarmOk = runCatching { SleepRecoveryReceiver.schedule(end) }.isSuccess
            val zen = active && alarmOk && config.nativeZenEnabled
            val freeze = active && config.shizukuFreezeEnabled
            fun syncZen() = runCatching {
                SleepNativeZenController.sync(zen, config.allowPhoneCalls)
            }.isSuccess
            fun syncFreeze() = runCatching {
                SleepAppSuspendController.sync(if (freeze && alarmOk) end else 0L)
            }.getOrDefault(false)

            // Each layer has an independent failure boundary, including missing or corrupt recovery files.
            val zenOk: Boolean
            val freezeOk: Boolean
            if (active) {
                zenOk = syncZen()
                freezeOk = syncFreeze()
            } else {
                freezeOk = syncFreeze()
                zenOk = syncZen()
            }
            val ledger = runCatching { SleepAppSuspendController.ledger() }.getOrNull()
            val count = ledger?.suspendedPackages?.size ?: 0
            mutable.value = SleepNativeShieldState(
                nativeZenEnabled = config.nativeZenEnabled,
                hasNotificationPolicyAccess = SleepNativeZenController.granted,
                shizukuFreezeEnabled = config.shizukuFreezeEnabled,
                isShizukuReady = SleepAppSuspendController.ready,
                activeNativeZen = zen && zenOk,
                activeFrozenCount = if (freeze) count else 0,
                pendingRecoveryFrozenCount = if (active) 0 else ledger?.outstanding?.size ?: 0,
                lastNativeShieldNotice = when {
                    !alarmOk -> R.string.sleep_shield_alarm_error
                    !zenOk && !freezeOk -> R.string.sleep_shield_both_error
                    !zenOk -> R.string.sleep_shield_zen_error
                    !freezeOk || ledger == null -> R.string.sleep_shield_freeze_error
                    else -> null
                },
            )
        }
    }
}
