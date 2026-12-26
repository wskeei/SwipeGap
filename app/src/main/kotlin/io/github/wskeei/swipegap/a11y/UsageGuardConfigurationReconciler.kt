package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.util.UsageGuardIntentReminderPolicy.ReminderConfig
import io.github.wskeei.swipegap.store.intentReminder
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy
import io.github.wskeei.swipegap.data.UsageGuardAppProfile
import io.github.wskeei.swipegap.store.SettingsStore

/**
 * The part of Usage Guard configuration that changes whether the foreground
 * app is protected. Persistence timestamps and presentation-only settings are
 * intentionally excluded so an equivalent Room emission remains a no-op.
 */
internal data class UsageGuardRuntimeConfiguration(
    val enabled: Boolean,
    val scopeMode: Int,
    val defaultGrantMode: Int,
    val profiles: List<AppProfile>,
    val intentReminder: ReminderConfig = ReminderConfig(),
    val defaultDailyMaxRequests: Int? = null,
    val defaultDailyMaxMinutes: Int? = null,
    val defaultAllowedRequestWindows: List<UsageGuardRequestWindowPolicy.AllowedRequestWindow> = emptyList(),
) {
    data class AppProfile(
        val appId: String,
        val selectedTarget: Boolean,
        val globalWhitelist: Boolean,
        val grantMode: Int,
        val dailyMaxRequests: Int? = null,
        val dailyMaxMinutes: Int? = null,
        val requestWindowMode: Int = UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT,
        val allowedRequestWindowsJson: String = "",
    )

    companion object {
        fun from(
            settings: SettingsStore,
            profiles: List<UsageGuardAppProfile>,
        ): UsageGuardRuntimeConfiguration {
            return UsageGuardRuntimeConfiguration(
                intentReminder = settings.intentReminder,
                enabled = settings.usageGuardEnabled,
                scopeMode = settings.usageGuardScopeMode,
                defaultGrantMode = settings.usageGuardDefaultGrantMode,
                defaultDailyMaxRequests = settings.usageGuardDefaultDailyMaxRequests,
                defaultDailyMaxMinutes = settings.usageGuardDefaultDailyMaxMinutes,
                defaultAllowedRequestWindows = settings.usageGuardDefaultAllowedRequestWindows,
                profiles = profiles
                    .map { profile ->
                        AppProfile(
                            appId = profile.appId,
                            selectedTarget = profile.selectedTarget,
                            globalWhitelist = profile.globalWhitelist,
                            grantMode = profile.grantMode,
                            requestWindowMode = profile.requestWindowMode,
                            allowedRequestWindowsJson = profile.allowedRequestWindowsJson,
                            dailyMaxRequests = profile.dailyMaxRequests,
                            dailyMaxMinutes = profile.dailyMaxMinutes,
                        )
                    }
                    .sortedBy(AppProfile::appId),
            )
        }
    }
}

/**
 * Re-dispatches the current foreground app only when the effective policy
 * configuration changes. The first snapshot is meaningful: it closes the
 * initialization gap between Room, settings and runtime attachment.
 */
internal class UsageGuardConfigurationReconciler(
    private val reconcileCurrentApp: (reason: String) -> Unit,
) {
    private var lastConfiguration: UsageGuardRuntimeConfiguration? = null

    fun accept(configuration: UsageGuardRuntimeConfiguration) {
        if (lastConfiguration == configuration) return
        lastConfiguration = configuration
        reconcileCurrentApp("usage-guard-configuration-updated")
    }
}
