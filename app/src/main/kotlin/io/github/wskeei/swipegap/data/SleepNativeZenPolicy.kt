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
    filter = android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY,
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

/** A write-ahead record of precisely which global state this session may have changed. */
@Serializable
internal data class SleepZenRecovery(
    val original: SleepZenBackup,
    val intended: SleepZenBackup,
    val priorIntended: SleepZenBackup? = null,
) {
    private fun SleepZenBackup.samePolicy(other: SleepZenBackup) = copy(filter = other.filter) == other

    // A partially completed write can have either our intended value or the original
    // value. If settings changed independently, do not overwrite the user's policy.
    fun restoreTarget(current: SleepZenBackup): SleepZenBackup? {
        val known = listOfNotNull(original, intended, priorIntended)
        if (known.none { current.samePolicy(it) }) {
            // The user has already restored the original (off) filter, but edited
            // the priority policy. Leave those settings exactly as they are.
            return current.takeIf { it.filter == original.filter }
        }
        val filter = if (known.any { current.filter == it.filter }) original.filter else current.filter
        return original.copy(filter = filter)
    }

    fun canUpdate(current: SleepZenBackup) = current == intended
}

@Serializable
internal data class SleepRuleRecovery(val ruleId: String, val allowCalls: Boolean)

internal object SleepRecoverySchedule {
    // Inexact alarm: Android may deliver later. Preserve a bounded recovery attempt
    // after a reboot, failure or process death until the journals are verified clean.
    private const val RETRY_MS = 15L * 60 * 1000
    fun next(end: Long, now: Long, pendingRecovery: Boolean): Long {
        val active = end.takeIf { it > now }
        val retry = if (pendingRecovery) now + RETRY_MS else null
        return listOfNotNull(active, retry).minOrNull() ?: 0L
    }
}

@Serializable
internal data class SleepNativeEndedSession(val start: Long, val expectedEnd: Long, val endedAt: Long) {
    fun matches(config: SleepModeConfig) =
        config.activeStartEpochMs == start && config.activeEndEpochMs == expectedEnd
}

/** No-backup proof that this particular device mounted the session successfully. */
@Serializable
internal data class SleepNativeSessionAuthorization(val start: Long, val end: Long) {
    fun matches(config: SleepModeConfig, now: Long) = SleepModePolicy.matchesLaunch(config, start, end, now)
}
