package io.github.wskeei.swipegap.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import io.github.wskeei.swipegap.MainViewModel
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.ConstraintConfig
import io.github.wskeei.swipegap.data.SubsItem
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.ShowGroupState
import io.github.wskeei.swipegap.ui.home.SubscriptionDetailTab
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.throttle
import kotlinx.coroutines.Dispatchers

internal fun LazyListScope.subscriptionDetailTabContent(
    selectedTab: SubscriptionDetailTab,
    subsItem: SubsItem,
    titleText: String,
    state: SubscriptionDetailUiState,
    searchQuery: String,
    expandedApps: Set<String>,
    filteredApps: List<DetailAppSection>,
    filteredGlobalRules: List<DetailRuleItem>,
    vm: SubscriptionDetailVm,
    mainVm: MainViewModel,
    onOpenPresets: () -> Unit,
    onOpenLockTarget: (LockTarget) -> Unit,
    onOpenRuleRequest: (RuleUsageRequestTarget) -> Unit,
) {
    when (selectedTab) {
        SubscriptionDetailTab.Apps -> {
            if (filteredApps.isEmpty()) {
                item(key = "empty_apps") {
                    val resources = LocalResources.current
                    DetailEmptyCard(
                        title = if (searchQuery.isNotBlank()) {
                            resources.getString(R.string.i18n_pages_no_results)
                        } else {
                            resources.getString(R.string.pause_subs_empty_apps_title)
                        },
                        subtitle = if (searchQuery.isNotBlank()) {
                            resources.getString(R.string.pause_subs_search_empty_subtitle)
                        } else if (subsItem.id == LOCAL_SUBS_ID) {
                            resources.getString(R.string.pause_subs_empty_local_subtitle)
                        } else {
                            resources.getString(R.string.i18n_pages_no_rules)
                        },
                        primaryActionLabel = if (searchQuery.isBlank() && subsItem.id == LOCAL_SUBS_ID) {
                            resources.getString(R.string.pause_add_builtin_presets_title)
                        } else {
                            null
                        },
                        onPrimaryAction = onOpenPresets,
                        secondaryActionLabel = if (searchQuery.isBlank() && subsItem.isLocal) {
                            resources.getString(R.string.i18n_home_add_app_rule)
                        } else {
                            null
                        },
                        onSecondaryAction = {
                            mainVm.navigatePage(
                                UpsertRuleGroupRoute(
                                    subsId = subsItem.id,
                                    groupKey = null,
                                    appId = "",
                                    forward = true,
                                ),
                            )
                        },
                    )
                }
            } else {
                detailAppItems(
                    keyPrefix = "app_",
                    filteredApps = filteredApps,
                    subsItem = subsItem,
                    forceExpanded = false,
                    searchQuery = searchQuery,
                    expandedApps = expandedApps,
                    vm = vm,
                    mainVm = mainVm,
                    onOpenLockTarget = onOpenLockTarget,
                    onOpenRuleRequest = onOpenRuleRequest,
                )
            }
        }

        SubscriptionDetailTab.GlobalRules -> {
            if (filteredGlobalRules.isEmpty()) {
                item(key = "empty_global") {
                    val resources = LocalResources.current
                    DetailEmptyCard(
                        title = if (searchQuery.isNotBlank()) {
                            resources.getString(R.string.i18n_pages_no_results)
                        } else {
                            resources.getString(R.string.pause_subs_empty_global_title)
                        },
                        subtitle = if (searchQuery.isNotBlank()) {
                            resources.getString(R.string.pause_subs_search_empty_subtitle)
                        } else {
                            resources.getString(R.string.pause_subs_empty_global_subtitle)
                        },
                        primaryActionLabel = if (searchQuery.isBlank() && subsItem.isLocal) {
                            resources.getString(R.string.i18n_home_add_global_rule)
                        } else {
                            null
                        },
                        onPrimaryAction = {
                            mainVm.navigatePage(
                                UpsertRuleGroupRoute(
                                    subsId = subsItem.id,
                                    groupKey = null,
                                    appId = null,
                                    forward = true,
                                ),
                            )
                        },
                    )
                }
            } else {
                item(key = "global_rules_card") {
                    val resources = LocalResources.current
                    LiquidGlassGroupedCard {
                        filteredGlobalRules.forEachIndexed { idx, rule ->
                            if (idx > 0) LiquidGlassInsetDivider()
                            DetailRuleRow(
                                rule = rule,
                                onToggleEnable = { enable -> vm.toggleRuleEnable(rule, enable) },
                                onOpenDetails = {
                                    mainVm.viewModelScope.launchTry(Dispatchers.Default) {
                                        rule.group.cacheStr
                                        mainVm.ruleGroupState.showGroupFlow.value = ShowGroupState(
                                            subsId = subsItem.id,
                                            appId = null,
                                            groupKey = rule.group.key,
                                            pageAppId = null,
                                        )
                                    }
                                },
                                onLockClick = {
                                    onOpenLockTarget(
                                        LockTarget(
                                            type = ConstraintConfig.TYPE_RULE_GROUP,
                                            subsId = subsItem.id,
                                            appId = null,
                                            groupKey = rule.group.key,
                                            name = rule.displayName,
                                            currentEndTime = rule.lockEndTime,
                                        ),
                                    )
                                },
                                onUsageRequestClick = {
                                    onOpenRuleRequest(
                                        RuleUsageRequestTarget(
                                            subsId = subsItem.id,
                                            appId = "",
                                            groupKey = rule.group.key,
                                            groupName = rule.displayName,
                                            config = rule.usageRequestConfig,
                                            isLocked = rule.isLocked,
                                        ),
                                    )
                                },
                            )
                        }
                        LiquidGlassInsetDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = throttle {
                                    mainVm.navigatePage(SubsGlobalGroupListRoute(subsItem.id))
                                })
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = resources.getString(R.string.pause_subs_manage_all_global_rules),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        SubscriptionDetailTab.Protected -> {
            if (filteredApps.isEmpty() && filteredGlobalRules.isEmpty()) {
                item(key = "empty_protected") {
                    val resources = LocalResources.current
                    DetailEmptyCard(
                        title = resources.getString(R.string.pause_subs_empty_protected_title),
                        subtitle = resources.getString(R.string.pause_subs_empty_protected_subtitle),
                        primaryActionLabel = resources.getString(R.string.pause_subs_lock_subscription),
                        onPrimaryAction = {
                            onOpenLockTarget(
                                LockTarget(
                                    type = ConstraintConfig.TYPE_SUBSCRIPTION,
                                    subsId = subsItem.id,
                                    appId = null,
                                    groupKey = null,
                                    name = titleText,
                                    currentEndTime = state.protectionSummary.subscriptionLockEndTime,
                                ),
                            )
                        },
                    )
                }
            } else {
                if (filteredGlobalRules.isNotEmpty()) {
                    item(key = "protected_global_card") {
                        val resources = LocalResources.current
                        LiquidGlassGroupedCard {
                            Text(
                                text = resources.getString(R.string.i18n_pages_global_rules),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                            )
                            filteredGlobalRules.forEachIndexed { idx, rule ->
                                if (idx > 0) LiquidGlassInsetDivider()
                                DetailRuleRow(
                                    rule = rule,
                                    onToggleEnable = { enable -> vm.toggleRuleEnable(rule, enable) },
                                    onOpenDetails = {
                                        mainVm.viewModelScope.launchTry(Dispatchers.Default) {
                                            rule.group.cacheStr
                                            mainVm.ruleGroupState.showGroupFlow.value = ShowGroupState(
                                                subsId = subsItem.id,
                                                appId = null,
                                                groupKey = rule.group.key,
                                                pageAppId = null,
                                            )
                                        }
                                    },
                                    onLockClick = {
                                        onOpenLockTarget(
                                            LockTarget(
                                                type = ConstraintConfig.TYPE_RULE_GROUP,
                                                subsId = subsItem.id,
                                                appId = null,
                                                groupKey = rule.group.key,
                                                name = rule.displayName,
                                                currentEndTime = rule.lockEndTime,
                                            ),
                                        )
                                    },
                                    onUsageRequestClick = {
                                        onOpenRuleRequest(
                                            RuleUsageRequestTarget(
                                                subsId = subsItem.id,
                                                appId = "",
                                                groupKey = rule.group.key,
                                                groupName = rule.displayName,
                                                config = rule.usageRequestConfig,
                                                isLocked = rule.isLocked,
                                            ),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
                detailAppItems(
                    keyPrefix = "protected_app_",
                    filteredApps = filteredApps,
                    subsItem = subsItem,
                    forceExpanded = true,
                    searchQuery = searchQuery,
                    expandedApps = expandedApps,
                    vm = vm,
                    mainVm = mainVm,
                    onOpenLockTarget = onOpenLockTarget,
                    onOpenRuleRequest = onOpenRuleRequest,
                )
            }
        }
    }
}

private fun LazyListScope.detailAppItems(
    keyPrefix: String,
    filteredApps: List<DetailAppSection>,
    subsItem: SubsItem,
    forceExpanded: Boolean,
    searchQuery: String,
    expandedApps: Set<String>,
    vm: SubscriptionDetailVm,
    mainVm: MainViewModel,
    onOpenLockTarget: (LockTarget) -> Unit,
    onOpenRuleRequest: (RuleUsageRequestTarget) -> Unit,
) {
    items(filteredApps, key = { "$keyPrefix${it.appId}" }) { appSection ->
        val isExpanded = forceExpanded || searchQuery.isNotBlank() || appSection.appId in expandedApps
        DetailAppCard(
            subsId = subsItem.id,
            appSection = appSection,
            isExpanded = isExpanded,
            onToggleExpand = { vm.toggleExpandApp(appSection.appId) },
            onToggleAppEnable = { enable -> vm.toggleAppEnable(appSection, enable) },
            onLockAppClick = {
                onOpenLockTarget(
                    LockTarget(
                        type = ConstraintConfig.TYPE_APP,
                        subsId = subsItem.id,
                        appId = appSection.appId,
                        groupKey = null,
                        name = appSection.appName,
                        currentEndTime = appSection.lockEndTime,
                    ),
                )
            },
            onAppUsageRequestClick = {
                onOpenRuleRequest(
                    RuleUsageRequestTarget(
                        subsId = subsItem.id,
                        appId = appSection.appId,
                        groupKey = null,
                        groupName = appSection.appName,
                        config = null,
                        isLocked = appSection.isLocked,
                        initialEnabled = appSection.allUsageRequestEnabled,
                    ),
                )
            },
            onOpenFullAppRules = throttle {
                mainVm.navigatePage(SubsAppGroupListRoute(subsItem.id, appSection.appId))
            },
            onToggleRuleEnable = { rule, enable -> vm.toggleRuleEnable(rule, enable) },
            onOpenRuleDetails = { rule ->
                mainVm.viewModelScope.launchTry(Dispatchers.Default) {
                    rule.group.cacheStr
                    mainVm.ruleGroupState.showGroupFlow.value = ShowGroupState(
                        subsId = subsItem.id,
                        appId = appSection.appId,
                        groupKey = rule.group.key,
                        pageAppId = appSection.appId,
                    )
                }
            },
            onLockRuleClick = { rule ->
                onOpenLockTarget(
                    LockTarget(
                        type = ConstraintConfig.TYPE_RULE_GROUP,
                        subsId = subsItem.id,
                        appId = appSection.appId,
                        groupKey = rule.group.key,
                        name = rule.displayName,
                        currentEndTime = rule.lockEndTime,
                    ),
                )
            },
            onRuleUsageRequestClick = { rule ->
                onOpenRuleRequest(
                    RuleUsageRequestTarget(
                        subsId = subsItem.id,
                        appId = appSection.appId,
                        groupKey = rule.group.key,
                        groupName = rule.displayName,
                        config = rule.usageRequestConfig,
                        isLocked = rule.isLocked,
                    ),
                )
            },
        )
    }
}
