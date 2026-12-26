package io.github.wskeei.swipegap.ui

import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.ConstraintConfig
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.useListScrollState
import io.github.wskeei.swipegap.ui.component.waitResult
import io.github.wskeei.swipegap.ui.home.PauseSubscriptionPolicy
import io.github.wskeei.swipegap.ui.home.SubscriptionDetailTab
import io.github.wskeei.swipegap.ui.share.ListPlaceholder
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.AutoReenableDisableGuard
import io.github.wskeei.swipegap.util.ProjectLinks
import io.github.wskeei.swipegap.util.checkSubsUpdate
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.updateSubsMutex
import io.github.wskeei.swipegap.util.usedSubsEntriesFlow
import kotlinx.coroutines.delay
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

    var showPermissionDialog by remember { mutableStateOf(false) }
    var showPresetsSheet by remember { mutableStateOf(false) }
    var currentLockTarget by remember { mutableStateOf<LockTarget?>(null) }
    var currentRuleRequestTarget by remember { mutableStateOf<RuleUsageRequestTarget?>(null) }

    val resetKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, listState) = useListScrollState(resetKey)

    SubscriptionDialogs(
        vm, currentLockTarget, currentRuleRequestTarget, showPresetsSheet, showPermissionDialog,
        dismissLock = { currentLockTarget = null },
        dismissRequest = { currentRuleRequestTarget = null },
        dismissPresets = { showPresetsSheet = false },
        dismissPermission = { showPermissionDialog = false },
    )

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
            SubscriptionDetailTopBar(
                scrollBehavior = scrollBehavior,
                activity = activity,
                mainVm = mainVm,
                vm = vm,
                subsItem = subsItem,
                subscription = subscription,
                titleText = titleText,
                isProtectedFromDelete = isProtectedFromDelete,
                showSearchBar = showSearchBar,
                searchQuery = searchQuery,
                onShowSearchBarChange = { showSearchBar = it },
                onOpenPresets = { showPresetsSheet = true },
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

                        subscriptionDetailTabContent(
                            selectedTab = selectedTab,
                            subsItem = subsItem,
                            titleText = titleText,
                            state = state,
                            searchQuery = searchQuery,
                            expandedApps = expandedApps,
                            filteredApps = filteredApps,
                            filteredGlobalRules = filteredGlobalRules,
                            vm = vm,
                            mainVm = mainVm,
                            onOpenPresets = { showPresetsSheet = true },
                            onOpenLockTarget = { currentLockTarget = it },
                            onOpenRuleRequest = openRuleRequest,
                        )
                    }

                    item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}
