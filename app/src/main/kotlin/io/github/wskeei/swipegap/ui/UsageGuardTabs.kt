package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.store.intentReminder
import io.github.wskeei.swipegap.util.UsageGuardIntentReminderPolicy as Reminders
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.AppInfo
import io.github.wskeei.swipegap.data.RuleUsageRequestConfig
import io.github.wskeei.swipegap.data.UsageGuardAppProfile
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.store.SettingsStore
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassSectionHeader
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy
import io.github.wskeei.swipegap.util.UsageGuardUiStatePolicy

internal enum class UsageGuardTab { Apps, Policy, History }

internal enum class UsageGuardAppFilter { All, Strict, Standard, Timed, Locked }

internal enum class UsageGuardActionScope { Selected, Whitelist, Override }

internal data class UsageGuardAppAction(val appId: String, val scope: UsageGuardActionScope)

internal enum class UsageGuardPolicySheet {
    IntentReminder,
    DefaultWindows,
    DefaultQuota,
    MinReason,
    QuickDurations,
    Tags,
}

@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.usageGuardAppsTab(
    settings: SettingsStore,
    selectedTargetApps: List<String>,
    filteredSelectedApps: List<String>,
    whitelistApps: List<String>,
    globalOverrideApps: List<String>,
    enabledRuleConfigs: List<RuleUsageRequestConfig>,
    profileMap: Map<String, UsageGuardAppProfile>,
    todayUsageMap: Map<String, UsageGuardRecord.TargetDailyUsage>,
    appInfoMap: Map<String, AppInfo>,
    ruleGroupNames: Map<Triple<Long, String, Int>, String>,
    appFilter: UsageGuardAppFilter,
    isGloballyLocked: Boolean,
    nowMs: Long,
    onAppFilterChange: (UsageGuardAppFilter) -> Unit,
    onOpenSelectedPicker: () -> Unit,
    onOpenWhitelistPicker: () -> Unit,
    onOpenOverridePicker: () -> Unit,
    onAppAction: (UsageGuardAppAction) -> Unit,
) {
    if (settings.usageGuardScopeMode == UsageGuardPolicy.SCOPE_SELECTED_ONLY) {
        item(key = "apps_header") {
            val pageResources = LocalResources.current
            CenteredPageSlot {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${pageResources.getString(R.string.i18n_pages_selected_apps_only)} · ${selectedTargetApps.size}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() },
                    )
                    LiquidGlassTonalButton(
                        enabled = !isGloballyLocked,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                        onClick = onOpenSelectedPicker,
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(pageResources.getString(R.string.i18n_pages_choose_controlled_apps))
                    }
                }
            }
        }

        if (selectedTargetApps.isNotEmpty()) {
            item(key = "apps_filters") {
                val pageResources = LocalResources.current
                CenteredPageSlot {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val filters = listOf(
                            UsageGuardAppFilter.All to pageResources.getString(R.string.i18n_pages_usage_filter_all),
                            UsageGuardAppFilter.Strict to pageResources.getString(R.string.i18n_pages_usage_mode_strict_short),
                            UsageGuardAppFilter.Standard to pageResources.getString(R.string.i18n_pages_usage_mode_standard_short),
                            UsageGuardAppFilter.Timed to pageResources.getString(R.string.i18n_pages_usage_filter_window_restricted),
                            UsageGuardAppFilter.Locked to pageResources.getString(R.string.i18n_pages_usage_filter_locked),
                        )
                        filters.forEach { (filter, label) ->
                            LiquidGlassChip(
                                label = label,
                                selected = appFilter == filter,
                                onClick = { onAppFilterChange(filter) },
                            )
                        }
                    }
                }
            }
        }

        item(key = "selected_apps_list") {
            val pageResources = LocalResources.current
            CenteredPageSlot {
                if (selectedTargetApps.isEmpty()) {
                    EmptyAppsCard(
                        enabled = !isGloballyLocked,
                        onAddClick = onOpenSelectedPicker,
                    )
                } else if (filteredSelectedApps.isEmpty()) {
                    LiquidGlassGroupedCard {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_usage_empty_filter),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp),
                        )
                    }
                } else {
                    LiquidGlassGroupedCard {
                        filteredSelectedApps.forEachIndexed { index, appId ->
                            ControlledAppRow(
                                appId = appId,
                                appName = appInfoMap[appId]?.name ?: appId,
                                profile = profileMap[appId],
                                todayUsage = todayUsageMap[appId],
                                settings = settings,
                                nowMs = nowMs,
                                onClick = {
                                    onAppAction(UsageGuardAppAction(appId, UsageGuardActionScope.Selected))
                                },
                            )
                            if (index != filteredSelectedApps.lastIndex) {
                                LiquidGlassInsetDivider(startIndent = 70.dp)
                            }
                        }
                    }
                }
            }
        }
    } else {
        item(key = "global_whitelist_section") {
            val pageResources = LocalResources.current
            CenteredPageSlot {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${pageResources.getString(R.string.i18n_pages_allowed_apps_8a87de)} · ${whitelistApps.size}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { heading() },
                        )
                        LiquidGlassTonalButton(
                            enabled = !isGloballyLocked,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                            onClick = onOpenWhitelistPicker,
                        ) {
                            Text(pageResources.getString(R.string.i18n_pages_choose_allowed_apps_4adcd2))
                        }
                    }
                    LiquidGlassGroupedCard {
                        if (whitelistApps.isEmpty()) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_no_allowed_apps),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp),
                            )
                        } else {
                            whitelistApps.forEachIndexed { index, appId ->
                                WhitelistAppRow(
                                    appId = appId,
                                    appName = appInfoMap[appId]?.name ?: appId,
                                    onClick = {
                                        onAppAction(UsageGuardAppAction(appId, UsageGuardActionScope.Whitelist))
                                    },
                                )
                                if (index != whitelistApps.lastIndex) {
                                    LiquidGlassInsetDivider(startIndent = 66.dp)
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "global_override_section") {
            val pageResources = LocalResources.current
            CenteredPageSlot {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${pageResources.getString(R.string.i18n_pages_mode_overrides)} · ${globalOverrideApps.size}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { heading() },
                        )
                        LiquidGlassTonalButton(
                            enabled = !isGloballyLocked,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                            onClick = onOpenOverridePicker,
                        ) {
                            Text(pageResources.getString(R.string.i18n_pages_usage_override_add))
                        }
                    }
                    LiquidGlassGroupedCard {
                        if (globalOverrideApps.isEmpty()) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_no_mode_overrides),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp),
                            )
                        } else {
                            globalOverrideApps.forEachIndexed { index, appId ->
                                ControlledAppRow(
                                    appId = appId,
                                    appName = appInfoMap[appId]?.name ?: appId,
                                    profile = profileMap[appId],
                                    todayUsage = todayUsageMap[appId],
                                    settings = settings,
                                    nowMs = nowMs,
                                    onClick = {
                                        onAppAction(UsageGuardAppAction(appId, UsageGuardActionScope.Override))
                                    },
                                )
                                if (index != globalOverrideApps.lastIndex) {
                                    LiquidGlassInsetDivider(startIndent = 70.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    item(key = "rule_requests_section") {
        val pageResources = LocalResources.current
        CenteredPageSlot {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LiquidGlassSectionHeader(
                    title = pageResources.getString(R.string.i18n_pages_usage_rule_requests_section_title),
                    modifier = Modifier.padding(horizontal = 0.dp),
                )
                LiquidGlassGroupedCard {
                    if (enabledRuleConfigs.isEmpty()) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_usage_rule_requests_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    } else {
                        enabledRuleConfigs.forEachIndexed { index, config ->
                            RuleUsageConfigRow(
                                config = config,
                                appInfoMap = appInfoMap,
                                ruleGroupNames = ruleGroupNames,
                                defaultGrantMode = settings.usageGuardDefaultGrantMode,
                                todayUsage = todayUsageMap[UsageGuardPolicy.ruleTargetKey(config.subsId, config.appId, config.groupKey)],
                            )
                            if (index != enabledRuleConfigs.lastIndex) {
                                LiquidGlassInsetDivider(startIndent = 60.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun LazyListScope.usageGuardPolicyTab(
    settings: SettingsStore,
    defaultQuotaSummary: String,
    defaultWindowsStatus: UsageGuardRequestWindowPolicy.WindowStatus,
    durationOptions: List<Int>,
    tagsCount: Int,
    isGloballyLocked: Boolean,
    globalLockEndTime: Long,
    nowMs: Long,
    onScopeModeChange: (Int) -> Unit,
    onDefaultGrantModeChange: (Int) -> Unit,
    onOpenPolicySheet: (UsageGuardPolicySheet) -> Unit,
    onOpenGlobalLock: () -> Unit,
) {
    item(key = "policy_core") {
        val pageResources = LocalResources.current
        CenteredPageSlot {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PolicyGroupTitle(pageResources.getString(R.string.i18n_pages_usage_policy_section_core))
                LiquidGlassGroupedCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_scope),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val scopes = listOf(
                            UsageGuardPolicy.SCOPE_SELECTED_ONLY to pageResources.getString(R.string.i18n_pages_selected_apps_only),
                            UsageGuardPolicy.SCOPE_GLOBAL_EXCEPT_WHITELIST to pageResources.getString(R.string.i18n_pages_all_apps),
                        )
                        LiquidGlassSegmentedControl(
                            items = scopes,
                            selectedIndex = if (settings.usageGuardScopeMode == UsageGuardPolicy.SCOPE_SELECTED_ONLY) 0 else 1,
                            labelProvider = { it.second },
                            onSelect = { _, (mode, _) -> onScopeModeChange(mode) },
                        )
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_select_individual_apps_for_fine_grained),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LiquidGlassInsetDivider()
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_default_grant_mode_cb1d1e),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val grantModes = listOf(
                            UsageGuardPolicy.GRANT_MODE_STRICT to pageResources.getString(R.string.i18n_pages_strict_mode),
                            UsageGuardPolicy.GRANT_MODE_RESUMABLE to pageResources.getString(R.string.i18n_pages_standard_mode),
                        )
                        LiquidGlassSegmentedControl(
                            items = grantModes,
                            selectedIndex = if (settings.usageGuardDefaultGrantMode == UsageGuardPolicy.GRANT_MODE_STRICT) 0 else 1,
                            labelProvider = { it.second },
                            onSelect = { _, (mode, _) -> onDefaultGrantModeChange(mode) },
                        )
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_strict_grants_expire_when_you_leave),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LiquidGlassInsetDivider()
                    SettingsDrillDownRow(
                        icon = PerfIcon.Schedule,
                        title = pageResources.getString(R.string.i18n_pages_usage_window_default_title),
                        subtitle = formatWindowStatusCaption(defaultWindowsStatus, nowMs),
                        trailingValue = if (settings.usageGuardDefaultAllowedRequestWindows.isEmpty()) {
                            pageResources.getString(R.string.i18n_pages_usage_window_mode_always_allow)
                        } else {
                            pageResources.getString(
                                R.string.i18n_pages_usage_metric_windows_count,
                                settings.usageGuardDefaultAllowedRequestWindows.size,
                            )
                        },
                        accentSubtitle = defaultWindowsStatus.isRestricted && !defaultWindowsStatus.isAllowed,
                        onClick = { onOpenPolicySheet(UsageGuardPolicySheet.DefaultWindows) },
                    )
                    LiquidGlassInsetDivider()
                    SettingsDrillDownRow(
                        icon = PerfIcon.Equalizer,
                        title = pageResources.getString(R.string.i18n_pages_usage_quota_default_title),
                        trailingValue = defaultQuotaSummary,
                        onClick = { onOpenPolicySheet(UsageGuardPolicySheet.DefaultQuota) },
                    )
                }
            }
        }
    }

    item(key = "policy_form") {
        val pageResources = LocalResources.current
        CenteredPageSlot {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PolicyGroupTitle(pageResources.getString(R.string.i18n_pages_usage_policy_section_form))
                LiquidGlassGroupedCard {
                    val reminder = settings.intentReminder
                    val mode = when (reminder.mode) {
                        Reminders.MODE_OFF -> pageResources.getString(R.string.intent_reminder_off)
                        Reminders.MODE_INTERVAL -> pageResources.getString(R.string.intent_reminder_every, reminder.intervalMinutes)
                        else -> pageResources.getString(R.string.intent_reminder_smart)
                    }
                    val style = pageResources.getString(
                        if (reminder.style == Reminders.STYLE_BANNER) R.string.intent_reminder_banner else R.string.intent_reminder_card,
                    )
                    SettingsDrillDownRow(
                        icon = PerfIcon.Schedule,
                        title = pageResources.getString(R.string.intent_reminder_title),
                        trailingValue = if (reminder.mode == Reminders.MODE_OFF) mode else "$mode · $style",
                        onClick = { onOpenPolicySheet(UsageGuardPolicySheet.IntentReminder) },
                    )
                    LiquidGlassInsetDivider()
                    SettingsDrillDownRow(
                        icon = PerfIcon.TextFields,
                        title = pageResources.getString(R.string.i18n_pages_reason_requirement),
                        trailingValue = pageResources.getString(
                            R.string.i18n_pages_usage_min_reason_value,
                            settings.usageGuardMinReasonLength,
                        ),
                        onClick = { onOpenPolicySheet(UsageGuardPolicySheet.MinReason) },
                    )
                    LiquidGlassInsetDivider()
                    SettingsDrillDownRow(
                        icon = PerfIcon.Schedule,
                        title = pageResources.getString(R.string.i18n_pages_four_quick_durations),
                        trailingValue = durationOptions.joinToString("/") { "${it}m" },
                        onClick = { onOpenPolicySheet(UsageGuardPolicySheet.QuickDurations) },
                    )
                    LiquidGlassInsetDivider()
                    SettingsDrillDownRow(
                        icon = PerfIcon.Layers,
                        title = pageResources.getString(R.string.i18n_pages_frequently_used_tags),
                        trailingValue = pageResources.getString(
                            R.string.i18n_pages_usage_tags_count_value,
                            tagsCount,
                        ),
                        onClick = { onOpenPolicySheet(UsageGuardPolicySheet.Tags) },
                    )
                }
            }
        }
    }

    item(key = "policy_guard") {
        val pageResources = LocalResources.current
        CenteredPageSlot {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PolicyGroupTitle(pageResources.getString(R.string.i18n_pages_usage_policy_section_guard))
                LiquidGlassGroupedCard {
                    SettingsDrillDownRow(
                        icon = PerfIcon.Lock,
                        title = pageResources.getString(R.string.i18n_pages_usage_lock_status_title),
                        subtitle = if (isGloballyLocked) {
                            formatLockActiveText(globalLockEndTime, nowMs)
                        } else {
                            pageResources.getString(R.string.i18n_pages_usage_lock_unlocked_hint)
                        },
                        trailingValue = if (isGloballyLocked) {
                            pageResources.getString(R.string.i18n_pages_usage_lock_extend_action)
                        } else {
                            pageResources.getString(R.string.i18n_pages_usage_lock_action)
                        },
                        accentSubtitle = isGloballyLocked,
                        onClick = onOpenGlobalLock,
                    )
                }
                Text(
                    text = UsageGuardUiStatePolicy.protectionStatusAutoReenableMessage(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
        }
    }
}
