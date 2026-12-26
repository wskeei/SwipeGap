package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.store.intentReminder
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.AppInfo
import io.github.wskeei.swipegap.data.UsageGuardAppProfile
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.data.UsageGuardTag
import io.github.wskeei.swipegap.store.SettingsStore
import io.github.wskeei.swipegap.ui.component.AppPickerDialog

@Composable
internal fun UsageGuardDialogsHost(
    vm: UsageGuardVm,
    settings: SettingsStore,
    selectedTargetApps: List<String>,
    whitelistApps: List<String>,
    modeOverrideApps: List<String>,
    profileMap: Map<String, UsageGuardAppProfile>,
    todayUsageMap: Map<String, UsageGuardRecord.TargetDailyUsage>,
    appInfoMap: Map<String, AppInfo>,
    tags: List<UsageGuardTag>,
    durationOptions: List<Int>,
    isGloballyLocked: Boolean,
    globalLockEndTime: Long,
    nowMs: Long,
    showSelectedPicker: Boolean,
    showWhitelistPicker: Boolean,
    showOverridePicker: Boolean,
    appAction: UsageGuardAppAction?,
    activePolicySheet: UsageGuardPolicySheet?,
    lockTarget: UsageGuardLockTarget?,
    onDismissSelectedPicker: () -> Unit,
    onDismissWhitelistPicker: () -> Unit,
    onDismissOverridePicker: () -> Unit,
    onDismissAppAction: () -> Unit,
    onDismissPolicySheet: () -> Unit,
    onSetLockTarget: (UsageGuardLockTarget?) -> Unit,
    onClockUpdated: (Long) -> Unit,
) {
    val pageResources = LocalResources.current

    if (showSelectedPicker) {
        AppPickerDialog(
            currentApps = selectedTargetApps,
            onDismiss = onDismissSelectedPicker,
            onConfirm = {
                vm.saveSelectedTargets(it)
                onDismissSelectedPicker()
            },
        )
    }
    if (showWhitelistPicker) {
        AppPickerDialog(
            currentApps = whitelistApps,
            onDismiss = onDismissWhitelistPicker,
            onConfirm = {
                vm.saveWhitelist(it)
                onDismissWhitelistPicker()
            },
        )
    }
    if (showOverridePicker) {
        AppPickerDialog(
            currentApps = modeOverrideApps,
            excludedApps = whitelistApps.toSet(),
            onDismiss = onDismissOverridePicker,
            onConfirm = {
                vm.saveGrantModeOverrideApps(modeOverrideApps, it)
                onDismissOverridePicker()
            },
        )
    }

    appAction?.let { target ->
        val profile = profileMap[target.appId]
        val appName = appInfoMap[target.appId]?.name ?: target.appId
        val removeLabel = when (target.scope) {
            UsageGuardActionScope.Selected -> pageResources.getString(R.string.i18n_pages_remove_from_controlled_apps)
            UsageGuardActionScope.Whitelist -> pageResources.getString(R.string.i18n_pages_remove_from_allowlist)
            UsageGuardActionScope.Override -> pageResources.getString(R.string.i18n_pages_remove_mode_override)
        }
        AppPolicyBottomSheet(
            appId = target.appId,
            appName = appName,
            isWhitelistScope = target.scope == UsageGuardActionScope.Whitelist,
            removeLabel = removeLabel,
            profile = profile,
            settings = settings,
            todayUsage = todayUsageMap[target.appId],
            isGloballyLocked = isGloballyLocked,
            globalLockEndTime = globalLockEndTime,
            nowMs = nowMs,
            onDismiss = onDismissAppAction,
            onSelectGrantMode = { mode ->
                vm.moveSelectedAppToGrantMode(target.appId, mode)
            },
            onSaveRequestWindows = { mode, windows ->
                vm.saveAppRequestWindows(target.appId, mode, windows)
            },
            onSaveQuota = { maxReq, maxMin ->
                vm.saveAppQuota(
                    appId = target.appId,
                    dailyMaxRequests = maxReq,
                    dailyMaxMinutes = maxMin,
                )
            },
            onOpenAppLock = {
                val endTime = profile?.lockEndTime ?: 0L
                onDismissAppAction()
                onSetLockTarget(
                    UsageGuardLockTarget.App(
                        appId = target.appId,
                        appName = appName,
                        currentEndTime = endTime,
                    ),
                )
            },
            onRemove = {
                when (target.scope) {
                    UsageGuardActionScope.Selected -> vm.saveSelectedTargets(selectedTargetApps - target.appId)
                    UsageGuardActionScope.Whitelist -> vm.saveWhitelist(whitelistApps - target.appId)
                    UsageGuardActionScope.Override -> vm.clearAppGrantModeOverride(target.appId)
                }
                onDismissAppAction()
            },
        )
    }

    when (activePolicySheet) {
        UsageGuardPolicySheet.DefaultWindows -> DefaultAllowedWindowsSheet(
            currentWindows = settings.usageGuardDefaultAllowedRequestWindows,
            isGloballyLocked = isGloballyLocked,
            nowMs = nowMs,
            onDismiss = onDismissPolicySheet,
            onSave = { windows -> vm.updateDefaultAllowedRequestWindows(windows) },
        )

        UsageGuardPolicySheet.DefaultQuota -> DefaultQuotaSheet(
            currentMaxRequests = settings.usageGuardDefaultDailyMaxRequests,
            currentMaxMinutes = settings.usageGuardDefaultDailyMaxMinutes,
            isGloballyLocked = isGloballyLocked,
            onDismiss = onDismissPolicySheet,
            onSave = { maxReq, maxMin ->
                vm.updateDefaultDailyLimits(
                    maxRequests = maxReq,
                    maxMinutes = maxMin,
                )
            },
        )

        UsageGuardPolicySheet.IntentReminder -> IntentReminderSheet(
            settings.intentReminder, isGloballyLocked, onDismissPolicySheet,
        ) { vm.updateIntentReminderConfig(it) }

        UsageGuardPolicySheet.MinReason -> MinReasonLengthSheet(
            currentMinLength = settings.usageGuardMinReasonLength,
            isGloballyLocked = isGloballyLocked,
            onDismiss = onDismissPolicySheet,
            onSave = { minLen -> vm.updateMinReasonLength(minLen) },
        )

        UsageGuardPolicySheet.QuickDurations -> QuickDurationsSheet(
            currentOptions = durationOptions,
            isGloballyLocked = isGloballyLocked,
            onDismiss = onDismissPolicySheet,
            onSave = { options -> vm.updateDurationOptions(options) },
        )

        UsageGuardPolicySheet.Tags -> TagLibrarySheet(
            tags = tags,
            isGloballyLocked = isGloballyLocked,
            onDismiss = onDismissPolicySheet,
            onAddTag = vm::addCustomTag,
            onDeleteTag = vm::deleteCustomTag,
        )

        null -> Unit
    }

    lockTarget?.let { target ->
        UsageGuardLockSheet(
            target = target,
            nowMs = nowMs,
            onDismiss = { onSetLockTarget(null) },
            onConfirm = { preset, customDays, customHours ->
                when (target) {
                    is UsageGuardLockTarget.Global -> vm.lockGlobal(preset, customDays, customHours)
                    is UsageGuardLockTarget.App -> vm.lockApp(target.appId, preset, customDays, customHours)
                }
                onClockUpdated(System.currentTimeMillis())
                onSetLockTarget(null)
            },
        )
    }
}
