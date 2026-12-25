package io.github.wskeei.swipegap.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.ConstraintConfig
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.SubsItem
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.AnimatedIconButton
import io.github.wskeei.swipegap.ui.component.AppBarTextField
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.BuiltInPresetsSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassActionCluster
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassDropdownMenu
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.ShowGroupState
import io.github.wskeei.swipegap.ui.component.autoFocus
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.useListScrollState
import io.github.wskeei.swipegap.ui.component.waitResult
import io.github.wskeei.swipegap.ui.home.PauseSubscriptionPolicy
import io.github.wskeei.swipegap.ui.home.SubscriptionDetailTab
import io.github.wskeei.swipegap.ui.home.SubscriptionSourceKind
import io.github.wskeei.swipegap.ui.share.ListPlaceholder
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.AutoReenableDisableGuard
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import io.github.wskeei.swipegap.util.ProjectLinks
import io.github.wskeei.swipegap.util.checkSubsUpdate
import io.github.wskeei.swipegap.util.deleteSubscription
import io.github.wskeei.swipegap.util.formatTimeAgo
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.updateSubsMutex
import io.github.wskeei.swipegap.util.usedSubsEntriesFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data class SubscriptionDetailRoute(val subsItemId: Long) : NavKey

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubscriptionDetailPage(route: SubscriptionDetailRoute) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val activity = LocalActivity.current as MainActivity
    val mainVm = LocalMainViewModel.current
    val vm = viewModel(key = "sub_detail_${route.subsItemId}") { SubscriptionDetailVm(route) }
    val state by vm.uiStateFlow.collectAsState()
    val searchQuery by vm.searchQueryFlow.collectAsState()
    val selectedTab by vm.selectedTabFlow.collectAsState()
    val expandedApps by vm.expandedAppsFlow.collectAsState()
    val refreshing by updateSubsMutex.state.collectAsState()
    val scope = rememberCoroutineScope()

    val subsItem = state.subsItem
    val subscription = state.subscription

    // Keep remaining lock labels fresh without per-second recomposition.
    LaunchedEffect(state.protectionSummary.maxActiveLockEndTime) {
        val maxEnd = state.protectionSummary.maxActiveLockEndTime
        if (maxEnd <= 0L) return@LaunchedEffect
        while (true) {
            val now = System.currentTimeMillis()
            if (now >= maxEnd) {
                vm.refreshClock()
                break
            }
            val sleepMs = minOf(60_000L, (maxEnd - now).coerceAtLeast(1_000L))
            delay(sleepMs)
            vm.refreshClock()
        }
    }

    LaunchedEffect(state.availableTabs, selectedTab) {
        if (selectedTab !in state.availableTabs) {
            vm.selectedTabFlow.value = state.availableTabs.first()
        }
    }

    var showSearchBar by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showSearchBar) {
        if (!showSearchBar) {
            vm.searchQueryFlow.value = ""
        }
    }

    var showMoreMenu by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var showPresetsSheet by remember { mutableStateOf(false) }
    var currentLockTarget by remember { mutableStateOf<LockTarget?>(null) }
    var currentRuleRequestTarget by remember { mutableStateOf<RuleUsageRequestTarget?>(null) }

    val lockSheetState = rememberModalBottomSheetState()
    val ruleRequestSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val resetKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, listState) = useListScrollState(resetKey)

    if (currentLockTarget != null) {
        val target = currentLockTarget!!
        LiquidGlassModalBottomSheet(
            onDismissRequest = { currentLockTarget = null },
            sheetState = lockSheetState,
        ) {
            LockDurationSheet(
                targetName = target.name,
                currentEndTime = target.currentEndTime,
                lockState = vm.lockState,
                onConfirm = {
                    vm.lockTarget(
                        targetType = target.type,
                        appId = target.appId,
                        groupKey = target.groupKey,
                    )
                    scope.launch { lockSheetState.hide() }.invokeOnCompletion {
                        if (!lockSheetState.isVisible) currentLockTarget = null
                    }
                },
            )
        }
    }

    if (currentRuleRequestTarget != null) {
        val target = currentRuleRequestTarget!!
        LiquidGlassModalBottomSheet(
            onDismissRequest = { currentRuleRequestTarget = null },
            sheetState = ruleRequestSheetState,
        ) {
            RuleUsageRequestSheet(
                target = target,
                onConfirm = { enabled, grantMode, dailyMaxRequests, dailyMaxMinutes ->
                    if (target.groupKey != null) {
                        vm.updateRuleUsageRequestConfig(
                            appId = target.appId,
                            groupKey = target.groupKey,
                            enabled = enabled,
                            grantMode = grantMode,
                            dailyMaxRequests = dailyMaxRequests,
                            dailyMaxMinutes = dailyMaxMinutes,
                        )
                    } else {
                        vm.batchUpdateRuleUsageRequestConfig(
                            appId = target.appId,
                            enabled = enabled,
                            grantMode = grantMode,
                            dailyMaxRequests = dailyMaxRequests,
                            dailyMaxMinutes = dailyMaxMinutes,
                        )
                    }
                    scope.launch { ruleRequestSheetState.hide() }.invokeOnCompletion {
                        if (!ruleRequestSheetState.isVisible) currentRuleRequestTarget = null
                    }
                },
            )
        }
    }

    if (showPresetsSheet) {
        BuiltInPresetsSheet(
            onDismissRequest = { showPresetsSheet = false },
        )
    }

    if (showPermissionDialog) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            title = { Text(resources.getString(R.string.i18n_pages_display_over_other_apps_required)) },
            text = { Text(resources.getString(R.string.i18n_pages_full_screen_blocking_needs_permission_to)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPermissionDialog = false
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}"),
                            ),
                        )
                    },
                ) {
                    Text(resources.getString(R.string.i18n_pages_open_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDialog = false }) {
                    Text(resources.getString(R.string.i18n_pages_cancel))
                }
            },
        )
    }

    val openRuleRequest: (RuleUsageRequestTarget) -> Unit = { target ->
        if (!Settings.canDrawOverlays(context)) {
            showPermissionDialog = true
        } else {
            currentRuleRequestTarget = target
        }
    }

    val titleText = subscription?.displayName
        ?: subsItem?.let { resources.getString(R.string.i18n_pages_id_value, it.id.toString()) }
        ?: resources.getString(R.string.i18n_home_subscriptions)

    val isProtectedFromDelete = subsItem == null ||
        !PauseSubscriptionPolicy.canSelectForDeletion(
            subsId = subsItem.id,
            lockedSubsIds = if (state.protectionSummary.hasAnyActiveLock) setOf(subsItem.id) else emptySet(),
        )

    LiquidGlassScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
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
                                showSearchBar = false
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
                                        showSearchBar = false
                                    } else {
                                        vm.searchQueryFlow.value = ""
                                    }
                                } else {
                                    showSearchBar = true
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
                                            showPresetsSheet = true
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
        },
    ) { contentPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = contentPadding.calculateTopPadding()),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (state.loading) {
                Text(resources.getString(R.string.i18n_pages_loading), modifier = Modifier.padding(32.dp))
            } else if (subsItem == null) {
                Column(
                    modifier = Modifier
                        .liquidGlassContentWidth()
                        .padding(horizontal = itemHorizontalPadding, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = resources.getString(R.string.i18n_pages_file_not_found),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    LiquidGlassTonalButton(onClick = throttle { mainVm.popPage() }) {
                        Text(resources.getString(R.string.i18n_pages_back))
                    }
                }
            } else {
                val filteredApps = remember(state.apps, searchQuery, selectedTab) {
                    val onlyProtected = selectedTab == SubscriptionDetailTab.Protected
                    state.apps.mapNotNull { app ->
                        val appMatched = PauseSubscriptionPolicy.matchesSearch(searchQuery, app.appName, app.appId)
                        val matchingRules = app.rules.filter { rule ->
                            val matchesProtect = !onlyProtected || app.isLocked || rule.hasProtectionOrRequest
                            val matchesText = appMatched || PauseSubscriptionPolicy.matchesSearch(
                                searchQuery,
                                rule.displayName,
                                rule.displayDesc,
                            )
                            matchesProtect && matchesText
                        }
                        val includeApp = if (onlyProtected) {
                            (app.isLocked && (searchQuery.isBlank() || appMatched || matchingRules.isNotEmpty())) ||
                                matchingRules.isNotEmpty()
                        } else {
                            appMatched || matchingRules.isNotEmpty()
                        }
                        if (!includeApp) {
                            null
                        } else if (searchQuery.isBlank() && !onlyProtected) {
                            app
                        } else {
                            app.copy(rules = if (matchingRules.isNotEmpty()) matchingRules else app.rules)
                        }
                    }
                }

                val filteredGlobalRules = remember(state.globalRules, searchQuery, selectedTab) {
                    val onlyProtected = selectedTab == SubscriptionDetailTab.Protected
                    state.globalRules.filter { rule ->
                        val matchesProtect = !onlyProtected || rule.hasProtectionOrRequest
                        val matchesText = PauseSubscriptionPolicy.matchesSearch(
                            searchQuery,
                            rule.displayName,
                            rule.displayDesc,
                        )
                        matchesProtect && matchesText
                    }
                }

                val protectedCount = remember(state.apps, state.globalRules) {
                    state.apps.count { it.hasProtectionOrRequest } +
                        state.globalRules.count { it.hasProtectionOrRequest }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .liquidGlassContentWidth()
                        .fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = itemHorizontalPadding,
                        end = itemHorizontalPadding,
                        top = 12.dp,
                        bottom = contentPadding.calculateBottomPadding() + EmptyHeight,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 1. Hero Overview & Protection Control Card
                    item(key = "hero_card") {
                        SubscriptionHeroCard(
                            subsItem = subsItem,
                            subscription = subscription,
                            state = state,
                            refreshing = refreshing,
                            onToggleEnable = mainVm.viewModelScope.launchAsFn { checked ->
                                if (checked && storeFlow.value.subsPowerWarn && !subsItem.isLocal &&
                                    usedSubsEntriesFlow.value.any { !it.subsItem.isLocal }
                                ) {
                                    mainVm.dialogFlow.waitResult(
                                        title = resources.getString(R.string.i18n_home_battery_warning),
                                        textContent = {
                                            Column {
                                                Text(resources.getString(R.string.i18n_home_multiple_remote_subscriptions_may_run_duplicate_rules))
                                                Text(
                                                    text = resources.getString(R.string.i18n_home_read_about_battery_use),
                                                    modifier = Modifier.clickable(onClick = throttle {
                                                        mainVm.dialogFlow.value = null
                                                        mainVm.openUrl(ProjectLinks.PERFORMANCE)
                                                    }),
                                                    textDecoration = TextDecoration.Underline,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        },
                                        confirmText = resources.getString(R.string.i18n_home_enable_anyway),
                                        error = true,
                                    )
                                }
                                if (checked) {
                                    DbSet.subsItemDao.updateEnable(subsItem.id, true)
                                } else {
                                    val warning = DbSet.withTransaction {
                                        if (!DbSet.subsItemDao.canTurnOff(subsItem.id, System.currentTimeMillis())) {
                                            return@withTransaction resources.getString(R.string.pause_cannot_turn_off)
                                        }
                                        val attempt = AutoReenableDisableGuard.tryConsumeForDisable()
                                        if (!attempt.allowed) {
                                            return@withTransaction resources.getString(
                                                R.string.i18n_home_daily_disable_limit_reached_it_resets_at,
                                                attempt.limit.toString(),
                                            )
                                        }
                                        DbSet.subsItemDao.updateEnable(subsItem.id, false)
                                        null
                                    }
                                    if (warning != null) toast(warning)
                                }
                            },
                            onLockSubsClick = {
                                currentLockTarget = LockTarget(
                                    type = ConstraintConfig.TYPE_SUBSCRIPTION,
                                    subsId = subsItem.id,
                                    appId = null,
                                    groupKey = null,
                                    name = titleText,
                                    currentEndTime = state.protectionSummary.subscriptionLockEndTime,
                                )
                            },
                            onBatchUsageRequestClick = {
                                openRuleRequest(
                                    RuleUsageRequestTarget(
                                        subsId = subsItem.id,
                                        appId = null,
                                        groupKey = null,
                                        groupName = titleText,
                                        config = null,
                                        isLocked = state.protectionSummary.isSubscriptionLocked,
                                        initialEnabled = state.allUsageRequestEnabled,
                                    ),
                                )
                            },
                            onRetryUpdate = throttle { checkSubsUpdate(true) },
                            onViewUrl = { url -> mainVm.textFlow.value = url },
                            onOpenCategories = throttle {
                                mainVm.navigatePage(SubsCategoryRoute(subsItem.id))
                            },
                        )
                    }

                    // 2. Loading / missing file fallback
                    if (subscription == null) {
                        item(key = "missing_subscription") {
                            LiquidGlassGroupedCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    if (refreshing) {
                                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                        Text(
                                            text = resources.getString(R.string.i18n_pages_loading),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        Text(
                                            text = state.loadError?.message
                                                ?: resources.getString(R.string.i18n_pages_could_not_load_file_or_file),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                        LiquidGlassTonalButton(onClick = throttle { checkSubsUpdate(showToast = true) }) {
                                            Text(resources.getString(R.string.i18n_pages_reload))
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // 3. Segmented Tab Switcher
                        item(key = "detail_tabs") {
                            val tabItems = state.availableTabs
                            val selectedIndex = tabItems.indexOf(selectedTab).coerceAtLeast(0)
                            LiquidGlassSegmentedControl(
                                items = tabItems,
                                selectedIndex = selectedIndex,
                                labelProvider = { tab ->
                                    when (tab) {
                                        SubscriptionDetailTab.Apps ->
                                            resources.getString(R.string.pause_subs_tab_apps, state.apps.size)
                                        SubscriptionDetailTab.GlobalRules ->
                                            resources.getString(R.string.pause_subs_tab_global, state.globalRules.size)
                                        SubscriptionDetailTab.Protected ->
                                            resources.getString(R.string.pause_subs_tab_protected, protectedCount)
                                    }
                                },
                                onSelect = { _, tab -> vm.selectedTabFlow.value = tab },
                            )
                        }

                        // 4. Tab Content
                        when (selectedTab) {
                            SubscriptionDetailTab.Apps -> {
                                if (filteredApps.isEmpty()) {
                                    item(key = "empty_apps") {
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
                                            onPrimaryAction = { showPresetsSheet = true },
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
                                    items(filteredApps, key = { "app_${it.appId}" }) { appSection ->
                                        val isExpanded = searchQuery.isNotBlank() || appSection.appId in expandedApps
                                        DetailAppCard(
                                            subsId = subsItem.id,
                                            appSection = appSection,
                                            isExpanded = isExpanded,
                                            onToggleExpand = { vm.toggleExpandApp(appSection.appId) },
                                            onToggleAppEnable = { enable -> vm.toggleAppEnable(appSection, enable) },
                                            onLockAppClick = {
                                                currentLockTarget = LockTarget(
                                                    type = ConstraintConfig.TYPE_APP,
                                                    subsId = subsItem.id,
                                                    appId = appSection.appId,
                                                    groupKey = null,
                                                    name = appSection.appName,
                                                    currentEndTime = appSection.lockEndTime,
                                                )
                                            },
                                            onAppUsageRequestClick = {
                                                openRuleRequest(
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
                                                currentLockTarget = LockTarget(
                                                    type = ConstraintConfig.TYPE_RULE_GROUP,
                                                    subsId = subsItem.id,
                                                    appId = appSection.appId,
                                                    groupKey = rule.group.key,
                                                    name = rule.displayName,
                                                    currentEndTime = rule.lockEndTime,
                                                )
                                            },
                                            onRuleUsageRequestClick = { rule ->
                                                openRuleRequest(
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
                            }

                            SubscriptionDetailTab.GlobalRules -> {
                                if (filteredGlobalRules.isEmpty()) {
                                    item(key = "empty_global") {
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
                                                        currentLockTarget = LockTarget(
                                                            type = ConstraintConfig.TYPE_RULE_GROUP,
                                                            subsId = subsItem.id,
                                                            appId = null,
                                                            groupKey = rule.group.key,
                                                            name = rule.displayName,
                                                            currentEndTime = rule.lockEndTime,
                                                        )
                                                    },
                                                    onUsageRequestClick = {
                                                        openRuleRequest(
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
                                        DetailEmptyCard(
                                            title = resources.getString(R.string.pause_subs_empty_protected_title),
                                            subtitle = resources.getString(R.string.pause_subs_empty_protected_subtitle),
                                            primaryActionLabel = resources.getString(R.string.pause_subs_lock_subscription),
                                            onPrimaryAction = {
                                                currentLockTarget = LockTarget(
                                                    type = ConstraintConfig.TYPE_SUBSCRIPTION,
                                                    subsId = subsItem.id,
                                                    appId = null,
                                                    groupKey = null,
                                                    name = titleText,
                                                    currentEndTime = state.protectionSummary.subscriptionLockEndTime,
                                                )
                                            },
                                        )
                                    }
                                } else {
                                    if (filteredGlobalRules.isNotEmpty()) {
                                        item(key = "protected_global_card") {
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
                                                            currentLockTarget = LockTarget(
                                                                type = ConstraintConfig.TYPE_RULE_GROUP,
                                                                subsId = subsItem.id,
                                                                appId = null,
                                                                groupKey = rule.group.key,
                                                                name = rule.displayName,
                                                                currentEndTime = rule.lockEndTime,
                                                            )
                                                        },
                                                        onUsageRequestClick = {
                                                            openRuleRequest(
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
                                    items(filteredApps, key = { "protected_app_${it.appId}" }) { appSection ->
                                        DetailAppCard(
                                            subsId = subsItem.id,
                                            appSection = appSection,
                                            isExpanded = true,
                                            onToggleExpand = { vm.toggleExpandApp(appSection.appId) },
                                            onToggleAppEnable = { enable -> vm.toggleAppEnable(appSection, enable) },
                                            onLockAppClick = {
                                                currentLockTarget = LockTarget(
                                                    type = ConstraintConfig.TYPE_APP,
                                                    subsId = subsItem.id,
                                                    appId = appSection.appId,
                                                    groupKey = null,
                                                    name = appSection.appName,
                                                    currentEndTime = appSection.lockEndTime,
                                                )
                                            },
                                            onAppUsageRequestClick = {
                                                openRuleRequest(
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
                                                currentLockTarget = LockTarget(
                                                    type = ConstraintConfig.TYPE_RULE_GROUP,
                                                    subsId = subsItem.id,
                                                    appId = appSection.appId,
                                                    groupKey = rule.group.key,
                                                    name = rule.displayName,
                                                    currentEndTime = rule.lockEndTime,
                                                )
                                            },
                                            onRuleUsageRequestClick = { rule ->
                                                openRuleRequest(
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
                            }
                        }
                    }

                    item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SubscriptionHeroCard(
    subsItem: SubsItem,
    subscription: RawSubscription?,
    state: SubscriptionDetailUiState,
    refreshing: Boolean,
    onToggleEnable: (Boolean) -> Unit,
    onLockSubsClick: () -> Unit,
    onBatchUsageRequestClick: () -> Unit,
    onRetryUpdate: () -> Unit,
    onViewUrl: (String) -> Unit,
    onOpenCategories: () -> Unit,
) {
    val resources = LocalResources.current
    val summary = state.protectionSummary
    val sourceKind = PauseSubscriptionPolicy.sourceKind(subsItem.id)
    val isLocked = summary.hasAnyActiveLock

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SubscriptionSourceBadge(sourceKind = sourceKind)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = resources.getString(R.string.pause_subs_enable_this_subscription),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val authorOrSource = when (sourceKind) {
                        SubscriptionSourceKind.Local -> META.appName
                        SubscriptionSourceKind.TemporaryHttp -> resources.getString(R.string.pause_subs_source_temp)
                        SubscriptionSourceKind.Remote -> subscription?.author?.takeIf { it.isNotBlank() }
                    }
                    val versionAndTime = buildList {
                        if (sourceKind == SubscriptionSourceKind.Remote) {
                            subscription?.let { add("v${it.version}") }
                        }
                        add(formatTimeAgo(subsItem.mtime))
                    }.joinToString(" · ")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (!authorOrSource.isNullOrBlank()) {
                            Text(
                                text = authorOrSource,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = versionAndTime,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                PerfSwitch(
                    key = subsItem.id,
                    checked = subsItem.enable,
                    enabled = !subsItem.enable || !isLocked,
                    onCheckedChange = if (subsItem.enable && isLocked) null else throttle(fn = onToggleEnable),
                    thumbContent = if (isLocked) ({
                        PerfIcon(
                            imageVector = PerfIcon.Lock,
                            modifier = Modifier.size(8.dp),
                        )
                    }) else null,
                )
            }

            if (subscription != null) {
                val enabledAppRules = state.apps.sumOf { it.enabledRuleCount }
                val totalAppRules = state.apps.sumOf { it.totalRuleCount }
                val enabledGlobalRules = state.globalRules.count { it.enabled }
                val scaleText = if (state.globalRules.isNotEmpty()) {
                    resources.getString(
                        R.string.pause_subs_scale_with_global,
                        state.apps.size,
                        enabledAppRules,
                        totalAppRules,
                        enabledGlobalRules,
                        state.globalRules.size,
                    )
                } else {
                    resources.getString(
                        R.string.pause_subs_scale_apps_only,
                        state.apps.size,
                        enabledAppRules,
                        totalAppRules,
                    )
                }
                Text(
                    text = scaleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (state.refreshError != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(LiquidGlassShapes.Control)
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.WarningAmber,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                        contentDescription = null,
                    )
                    Text(
                        text = resources.getString(R.string.i18n_pages_update_error, state.refreshError.message),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!refreshing) {
                        TextButton(onClick = onRetryUpdate) {
                            Text(resources.getString(R.string.i18n_home_auto_actions_retry))
                        }
                    }
                }
            }

            if (subscription != null) {
                LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val lockLabel = if (summary.isSubscriptionLocked) {
                        resources.getString(
                            R.string.pause_subs_locked_extend_chip,
                            formatRemainingTime(summary.subscriptionLockEndTime - System.currentTimeMillis()),
                        )
                    } else {
                        resources.getString(R.string.pause_subs_lock_subscription)
                    }
                    ActionCapsuleButton(
                        icon = PerfIcon.Lock,
                        label = lockLabel,
                        active = summary.isSubscriptionLocked,
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.primary,
                        onClick = onLockSubsClick,
                        modifier = Modifier.weight(1f),
                    )
                    val reqLabel = if (summary.usageRequestRuleCount > 0) {
                        resources.getString(R.string.pause_subs_usage_request_count_chip, summary.usageRequestRuleCount)
                    } else {
                        resources.getString(R.string.pause_subs_batch_usage_request)
                    }
                    ActionCapsuleButton(
                        icon = PerfIcon.Mindful,
                        label = reqLabel,
                        active = summary.usageRequestRuleCount > 0,
                        activeContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.tertiary,
                        onClick = onBatchUsageRequestClick,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (!subsItem.isLocal && !subsItem.updateUrl.isNullOrBlank()) {
            LiquidGlassInsetDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = throttle { onViewUrl(subsItem.updateUrl) })
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = resources.getString(R.string.i18n_pages_subscription_link),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = subsItem.updateUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis,
                    )
                }
                PerfIcon(
                    imageVector = PerfIcon.OpenInNew,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                    contentDescription = null,
                )
            }
        }

        if (subscription != null && (subscription.categories.isNotEmpty() || subsItem.isLocal)) {
            LiquidGlassInsetDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenCategories)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = resources.getString(R.string.i18n_pages_rule_categories),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = if (subscription.categories.isNotEmpty()) {
                            resources.getString(R.string.i18n_pages_categories, subscription.categories.size.toString())
                        } else {
                            resources.getString(R.string.i18n_pages_none)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailAppCard(
    subsId: Long,
    appSection: DetailAppSection,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleAppEnable: (Boolean) -> Unit,
    onLockAppClick: () -> Unit,
    onAppUsageRequestClick: () -> Unit,
    onOpenFullAppRules: () -> Unit,
    onToggleRuleEnable: (DetailRuleItem, Boolean) -> Unit,
    onOpenRuleDetails: (DetailRuleItem) -> Unit,
    onLockRuleClick: (DetailRuleItem) -> Unit,
    onRuleUsageRequestClick: (DetailRuleItem) -> Unit,
) {
    val resources = LocalResources.current
    val requestCount = appSection.rules.count { it.usageRequestConfig?.enabled == true }

    LiquidGlassGroupedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIcon(appId = appSection.appId)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = appSection.appName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = resources.getString(
                        R.string.pause_subs_app_rules_progress,
                        appSection.enabledRuleCount,
                        appSection.totalRuleCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (appSection.isLocked || requestCount > 0) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (appSection.isLocked) {
                            CompactStatusBadge(
                                icon = PerfIcon.Lock,
                                text = resources.getString(
                                    R.string.i18n_pages_locked_remaining,
                                    formatRemainingTime(appSection.lockEndTime - System.currentTimeMillis()),
                                ),
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                contentColor = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (requestCount > 0) {
                            CompactStatusBadge(
                                icon = PerfIcon.Mindful,
                                text = resources.getString(R.string.pause_subs_usage_request_count_chip, requestCount),
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                                contentColor = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
            }
            PerfSwitch(
                key = "${subsId}_${appSection.appId}",
                checked = appSection.appEnabled,
                enabled = !appSection.appEnabled || appSection.disableLockEndTime == 0L,
                onCheckedChange = if (appSection.appEnabled && appSection.disableLockEndTime > 0L) null else throttle(fn = onToggleAppEnable),
                thumbContent = if (appSection.isLocked) ({
                    PerfIcon(
                        imageVector = PerfIcon.Lock,
                        modifier = Modifier.size(8.dp),
                    )
                }) else null,
            )
            PerfIcon(
                imageVector = if (isExpanded) PerfIcon.ArrowDownward else PerfIcon.KeyboardArrowRight,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
                contentDescription = null,
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                LiquidGlassInsetDivider()
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SmallActionChip(
                        icon = PerfIcon.Lock,
                        label = if (appSection.isLocked) {
                            resources.getString(R.string.pause_subs_extend_app_lock)
                        } else {
                            resources.getString(R.string.pause_subs_lock_app)
                        },
                        active = appSection.isLocked,
                        onClick = onLockAppClick,
                    )
                    SmallActionChip(
                        icon = PerfIcon.Mindful,
                        label = resources.getString(R.string.pause_subs_app_usage_request),
                        active = appSection.allUsageRequestEnabled,
                        onClick = onAppUsageRequestClick,
                    )
                    SmallActionChip(
                        icon = PerfIcon.OpenInNew,
                        label = resources.getString(R.string.pause_subs_manage_rules),
                        active = false,
                        onClick = onOpenFullAppRules,
                    )
                }

                appSection.rules.forEach { rule ->
                    LiquidGlassInsetDivider()
                    DetailRuleRow(
                        rule = rule,
                        onToggleEnable = { enable -> onToggleRuleEnable(rule, enable) },
                        onOpenDetails = { onOpenRuleDetails(rule) },
                        onLockClick = { onLockRuleClick(rule) },
                        onUsageRequestClick = { onRuleUsageRequestClick(rule) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailRuleRow(
    rule: DetailRuleItem,
    onToggleEnable: (Boolean) -> Unit,
    onOpenDetails: () -> Unit,
    onLockClick: () -> Unit,
    onUsageRequestClick: () -> Unit,
) {
    val resources = LocalResources.current
    val requestConfig = rule.usageRequestConfig
    val requestEnabled = requestConfig?.enabled == true

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetails)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = rule.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!rule.valid) {
                    Text(
                        text = rule.group.errorDesc ?: resources.getString(R.string.i18n_pages_unknown_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (!rule.displayDesc.isNullOrBlank()) {
                    Text(
                        text = rule.displayDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (rule.valid) {
                PerfSwitch(
                    key = "${rule.subsId}_${rule.appId.orEmpty()}_${rule.group.key}",
                    checked = rule.enabled,
                    enabled = !rule.enabled || !rule.isLocked,
                    onCheckedChange = if (rule.enabled && rule.isLocked) null else throttle(fn = onToggleEnable),
                    thumbContent = if (rule.isLocked) ({
                        PerfIcon(
                            imageVector = PerfIcon.Lock,
                            modifier = Modifier.size(8.dp),
                        )
                    }) else null,
                )
            }
        }

        // Explicit labeled actions for Lock & Usage Request — no cryptic icon-only controls.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val lockText = if (rule.isLocked) {
                val source = when (rule.lockedBy) {
                    2 -> resources.getString(R.string.i18n_pages_app)
                    3 -> resources.getString(R.string.i18n_pages_subscription)
                    else -> ""
                }
                val base = resources.getString(R.string.i18n_pages_locked_cc1633, source).trim()
                "$base · ${formatRemainingTime(rule.lockEndTime - System.currentTimeMillis())}"
            } else {
                resources.getString(R.string.pause_subs_rule_lock_action)
            }
            SmallActionChip(
                icon = PerfIcon.Lock,
                label = lockText,
                active = rule.isLocked,
                onClick = onLockClick,
            )

            val requestText = if (requestEnabled) {
                val quotaParts = buildList {
                    requestConfig.dailyMaxRequests?.let {
                        add(resources.getString(R.string.i18n_pages_usage_quota_count_unit, it))
                    }
                    requestConfig.dailyMaxMinutes?.let {
                        add(resources.getString(R.string.i18n_pages_usage_quota_minutes_unit, it))
                    }
                }
                if (quotaParts.isEmpty()) {
                    resources.getString(R.string.i18n_pages_rule_request_status_enabled)
                } else {
                    "${resources.getString(R.string.i18n_pages_rule_request_status_enabled)} (${quotaParts.joinToString(" · ")})"
                }
            } else {
                resources.getString(R.string.pause_subs_rule_request_action)
            }
            SmallActionChip(
                icon = PerfIcon.Mindful,
                label = requestText,
                active = requestEnabled,
                activeContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                activeContentColor = MaterialTheme.colorScheme.tertiary,
                onClick = onUsageRequestClick,
            )
        }
    }
}

@Composable
private fun DetailEmptyCard(
    title: String,
    subtitle: String,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (primaryActionLabel != null && onPrimaryAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                LiquidGlassButton(onClick = onPrimaryAction) {
                    Text(primaryActionLabel)
                }
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                LiquidGlassTonalButton(onClick = onSecondaryAction) {
                    Text(secondaryActionLabel)
                }
            }
        }
    }
}

@Composable
internal fun SubscriptionSourceBadge(
    sourceKind: SubscriptionSourceKind,
    modifier: Modifier = Modifier,
) {
    val (icon, bg, fg) = when (sourceKind) {
        SubscriptionSourceKind.Local -> Triple(
            PerfIcon.Layers,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.secondary,
        )
        SubscriptionSourceKind.TemporaryHttp -> Triple(
            PerfIcon.Api,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.tertiary,
        )
        SubscriptionSourceKind.Remote -> Triple(
            PerfIcon.Subscriptions,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary,
        )
    }
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        PerfIcon(
            imageVector = icon,
            tint = fg,
            modifier = Modifier.size(20.dp),
            contentDescription = null,
        )
    }
}

@Composable
private fun ActionCapsuleButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeContainerColor: Color,
    activeContentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (active) activeContainerColor else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
    val fg = if (active) activeContentColor else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        PerfIcon(
            imageVector = icon,
            tint = fg,
            modifier = Modifier.size(16.dp),
            contentDescription = null,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun CompactStatusBadge(
    icon: ImageVector,
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PerfIcon(
            imageVector = icon,
            tint = contentColor,
            modifier = Modifier.size(12.dp),
            contentDescription = null,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SmallActionChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    activeContainerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
    activeContentColor: Color = MaterialTheme.colorScheme.primary,
) {
    val bg = if (active) activeContainerColor else MaterialTheme.colorScheme.surfaceContainerHigh
    val fg = if (active) activeContentColor else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (active) {
        activeContentColor.copy(alpha = 0.25f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }
    val chipShape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(chipShape)
            .background(bg)
            .border(0.75.dp, borderColor, chipShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                stateDescription = label
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        PerfIcon(
            imageVector = icon,
            tint = fg,
            modifier = Modifier.size(14.dp),
            contentDescription = null,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = fg,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
