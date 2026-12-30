package io.github.wskeei.swipegap.data

import android.app.NotificationManager.Policy
import androidx.annotation.ChecksSdkIntAtLeast
import kotlinx.serialization.Serializable

internal data class SleepNativeZenPolicy(val sdk: Int, val allowCalls: Boolean) {
    val deviceEffects get() = sdk >= 35
    val allowAlarms get() = true
    val repeatCallers get() = allowCalls

    // NotificationManager.Policy category bits. Before P alarms are implicit in priority mode.
    @get:ChecksSdkIntAtLeast(api = 28)
    private val hasExplicitAlarmCategory get() = sdk >= 28

    val categories get() = (if (hasExplicitAlarmCategory) Policy.PRIORITY_CATEGORY_ALARMS else 0) or
        (if (allowCalls) Policy.PRIORITY_CATEGORY_CALLS or Policy.PRIORITY_CATEGORY_REPEAT_CALLERS else 0)

    companion object {
        fun edit(
            config: SleepModeConfig,
            now: Long,
            calls: Boolean? = null,
            zen: Boolean? = null,
            freeze: Boolean? = null,
        ): SleepModeConfig? {
            if (SleepModePolicy.isLockedAt(config, now)) return null
            if ((zen != null || freeze != null) && SleepModePolicy.isSessionActiveAt(config, now)) return null
            return config.copy(
                allowPhoneCalls = calls ?: config.allowPhoneCalls,
                nativeZenEnabled = zen ?: config.nativeZenEnabled,
                shizukuFreezeEnabled = freeze ?: config.shizukuFreezeEnabled,
            )
        }
    }
}

@Serializable
internal data class SleepZenBackup(
    val filter: Int,
    val categories: Int,
    val calls: Int,
    val messages: Int,
    val visual: Int,
    val conversations: Int?,
)

// Preserve the first snapshot across repeated call changes and process restarts.
internal fun SleepZenBackup.forSleep(plan: SleepNativeZenPolicy) = copy(
    categories = plan.categories,
    calls = Policy.PRIORITY_SENDERS_ANY,
)

internal fun SleepZenBackup.restoreVerified(
    writePolicy: (SleepZenBackup) -> Unit,
    writeFilter: (Int) -> Unit,
    readBack: () -> SleepZenBackup,
    clear: () -> Unit,
) {
    try {
        writePolicy(this)
    } finally {
        writeFilter(filter)
    }
    check(readBack() == this)
    clear()
}
