package io.github.wskeei.swipegap.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.viewModelScope
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.MainViewModel
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.SubsItem
import io.github.wskeei.swipegap.ui.component.AnimatedIconButton
import io.github.wskeei.swipegap.ui.component.AppBarTextField
import io.github.wskeei.swipegap.ui.component.LiquidGlassActionCluster
import io.github.wskeei.swipegap.ui.component.LiquidGlassDropdownMenu
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.autoFocus
import io.github.wskeei.swipegap.ui.component.waitResult
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import io.github.wskeei.swipegap.util.checkSubsUpdate
import io.github.wskeei.swipegap.util.deleteSubscription
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.updateSubsMutex

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SubscriptionDetailTopBar(
    scrollBehavior: TopAppBarScrollBehavior,
    activity: MainActivity,
    mainVm: MainViewModel,
    vm: SubscriptionDetailVm,
    subsItem: SubsItem?,
    subscription: RawSubscription?,
    titleText: String,
    isProtectedFromDelete: Boolean,
    showSearchBar: Boolean,
    searchQuery: String,
    onShowSearchBarChange: (Boolean) -> Unit,
    onOpenPresets: () -> Unit,
) {
    val resources = LocalResources.current
    var showMoreMenu by remember { mutableStateOf(false) }

    PerfTopAppBar(
        scrollBehavior = scrollBehavior,
        navigationIcon = {
            PerfIconButton(
                imageVector = PerfIcon.ArrowBack,
                onClick = throttle(vm.viewModelScope.launchAsFn {
                    activity.hideSoftInput()
                    mainVm.popPage()
                }),
            )
        },
        title = {
            if (showSearchBar) {
                BackHandler {
                    if (!activity.justHideSoftInput()) {
                        onShowSearchBarChange(false)
                    }
                }
                AppBarTextField(
                    value = searchQuery,
                    onValueChange = { vm.searchQueryFlow.value = it },
                    hint = resources.getString(R.string.pause_subs_search_hint),
                    modifier = Modifier.autoFocus(),
                )
            } else {
                Text(
                    text = titleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        actions = {
            LiquidGlassActionCluster {
                AnimatedIconButton(
                    onClick = {
                        if (showSearchBar) {
                            if (searchQuery.isEmpty()) {
                                onShowSearchBarChange(false)
                            } else {
                                vm.searchQueryFlow.value = ""
                            }
                        } else {
                            onShowSearchBarChange(true)
                        }
                    },
                    id = R.drawable.ic_anim_search_close,
                    atEnd = showSearchBar,
                )
                if (subsItem != null) {
                    PerfIconButton(
                        imageVector = PerfIcon.History,
                        contentDescription = resources.getString(R.string.pause_subs_action_history),
                        onClick = throttle {
                            mainVm.navigatePage(ActionLogRoute(subsId = subsItem.id))
                        },
                    )
                }
            }
            if (subsItem != null) {
                PerfIconButton(
                    imageVector = PerfIcon.MoreVert,
                    contentDescription = resources.getString(R.string.i18n_home_more_actions),
                    onClick = { showMoreMenu = true },
                )
                Box(modifier = Modifier.wrapContentSize(Alignment.TopStart)) {
                    LiquidGlassDropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                    ) {
                        if (!subsItem.isLocal) {
                            DropdownMenuItem(
                                text = { Text(resources.getString(R.string.pause_subs_check_update_now)) },
                                leadingIcon = { PerfIcon(PerfIcon.Autorenew, contentDescription = null) },
                                onClick = throttle {
                                    showMoreMenu = false
                                    checkSubsUpdate(true)
                                },
                            )
                        }
                        if (!subsItem.isLocal && subsItem.updateUrl != null) {
                            DropdownMenuItem(
                                text = { Text(resources.getString(R.string.i18n_pages_edit_subscription_link)) },
                                leadingIcon = { PerfIcon(PerfIcon.Edit, contentDescription = null) },
                                onClick = throttle {
                                    showMoreMenu = false
                                    if (updateSubsMutex.mutex.isLocked) {
                                        toast(resources.getString(R.string.i18n_pages_refreshing_subscriptions_please_wait))
                                        return@throttle
                                    }
                                    mainVm.viewModelScope.launchTry {
                                        val url = mainVm.inputSubsLinkOption.getResult(initValue = subsItem.updateUrl)
                                            ?: return@launchTry
                                        mainVm.addOrModifySubs(url, subsItem)
                                    }
                                },
                            )
                        }
                        if (subsItem.id == LOCAL_SUBS_ID) {
                            DropdownMenuItem(
                                text = { Text(resources.getString(R.string.pause_add_builtin_presets_title)) },
                                leadingIcon = { PerfIcon(PerfIcon.Apps, contentDescription = null) },
                                onClick = throttle {
                                    showMoreMenu = false
                                    onOpenPresets()
                                },
                            )
                        }
                        if (subsItem.isLocal) {
                            DropdownMenuItem(
                                text = { Text(resources.getString(R.string.i18n_home_add_app_rule)) },
                                leadingIcon = { PerfIcon(PerfIcon.Add, contentDescription = null) },
                                onClick = throttle {
                                    showMoreMenu = false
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
                            DropdownMenuItem(
                                text = { Text(resources.getString(R.string.i18n_home_add_global_rule)) },
                                leadingIcon = { PerfIcon(PerfIcon.Layers, contentDescription = null) },
                                onClick = throttle {
                                    showMoreMenu = false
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
                        if (subscription != null && (subscription.categories.isNotEmpty() || subsItem.isLocal)) {
                            DropdownMenuItem(
                                text = { Text(resources.getString(R.string.i18n_pages_rule_categories)) },
                                leadingIcon = { PerfIcon(PerfIcon.FormatListBulleted, contentDescription = null) },
                                onClick = throttle {
                                    showMoreMenu = false
                                    mainVm.navigatePage(SubsCategoryRoute(subsItem.id))
                                },
                            )
                        }
                        if (!subsItem.isLocal && subscription?.supportUri != null) {
                            DropdownMenuItem(
                                text = { Text(resources.getString(R.string.pause_subs_support_link)) },
                                leadingIcon = { PerfIcon(PerfIcon.HelpOutline, contentDescription = null) },
                                onClick = throttle {
                                    showMoreMenu = false
                                    mainVm.textFlow.value = subscription.supportUri
                                },
                            )
                        }
                        if (subsItem.id != LOCAL_SUBS_ID) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isProtectedFromDelete) {
                                            resources.getString(R.string.pause_subs_delete_locked_hint)
                                        } else {
                                            resources.getString(R.string.i18n_pages_delete_subscription)
                                        },
                                        color = if (isProtectedFromDelete) {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        },
                                    )
                                },
                                enabled = !isProtectedFromDelete,
                                leadingIcon = {
                                    PerfIcon(
                                        imageVector = if (isProtectedFromDelete) PerfIcon.Lock else PerfIcon.Delete,
                                        contentDescription = null,
                                        tint = if (isProtectedFromDelete) {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        },
                                    )
                                },
                                onClick = throttle(
                                    vm.viewModelScope.launchAsFn {
                                        showMoreMenu = false
                                        mainVm.dialogFlow.waitResult(
                                            title = resources.getString(R.string.i18n_pages_delete_subscription),
                                            text = resources.getString(
                                                R.string.i18n_pages_delete_344703,
                                                subscription?.displayName ?: subsItem.id,
                                            ),
                                            error = true,
                                        )
                                        deleteSubscription(subsItem.id)
                                        mainVm.popPage()
                                    },
                                ),
                            )
                        }
                    }
                }
            }
        },
    )
}
