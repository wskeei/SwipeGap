package io.github.wskeei.swipegap.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassLayoutPolicy
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.util.UsageGuardLockPolicy
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.ruleSummaryFlow
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import java.time.LocalDate

internal sealed interface UsageGuardLockTarget {
    data class Global(val currentEndTime: Long) : UsageGuardLockTarget
    data class App(val appId: String, val appName: String, val currentEndTime: Long) : UsageGuardLockTarget
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Serializable
data object UsageGuardRoute : NavKey

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UsageGuardPage() {
    val pageResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<UsageGuardVm>()
    val settings by storeFlow.collectAsState()
    val appProfiles by vm.appProfilesFlow.collectAsState()
    val globalLock by vm.globalLockFlow.collectAsState()
    val todayUsageMap by vm.todayUsageByTargetFlow.collectAsState()
    val enabledRuleConfigs by vm.enabledRuleUsageConfigsFlow.collectAsState()
    val ruleSummary by ruleSummaryFlow.collectAsState()
    val tags by vm.tagsFlow.collectAsState()
    val durationOptions by vm.durationOptionsFlow.collectAsState()
    val appInfoMap by appInfoMapFlow.collectAsState()

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        vm.refreshTodayUsage()
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    var activeTab by rememberSaveable { mutableStateOf(UsageGuardTab.Apps) }
    var appFilter by rememberSaveable { mutableStateOf(UsageGuardAppFilter.All) }
    val history = if (activeTab == UsageGuardTab.History) vm.historyFlow.collectAsState().value else emptyList()
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showSelectedPicker by remember { mutableStateOf(false) }
    var showWhitelistPicker by remember { mutableStateOf(false) }
    var showOverridePicker by remember { mutableStateOf(false) }
    var appAction by remember { mutableStateOf<UsageGuardAppAction?>(null) }
    var lockTarget by remember { mutableStateOf<UsageGuardLockTarget?>(null) }
    var activePolicySheet by remember { mutableStateOf<UsageGuardPolicySheet?>(null) }

    LaunchedEffect(selectedDate) {
        vm.updateSelectedHistoryDate(selectedDate)
    }

    val globalLockEndTime = globalLock?.takeIf { it.isLocked }?.lockEndTime ?: 0L
    val isGloballyLocked = UsageGuardLockPolicy.isLocked(globalLockEndTime, nowMs)

    val profileMap = remember(appProfiles) { appProfiles.associateBy { it.appId } }
    val selectedTargetApps = remember(appProfiles) {
        appProfiles.filter { it.selectedTarget }.map { it.appId }
    }
    val whitelistApps = remember(appProfiles) {
        appProfiles.filter { it.globalWhitelist }.map { it.appId }
    }
    val modeOverrideApps = remember(appProfiles, settings.usageGuardDefaultGrantMode) {
        appProfiles.filter { !it.globalWhitelist && it.grantMode != settings.usageGuardDefaultGrantMode }
            .map { it.appId }
    }
    val globalOverrideApps = remember(appProfiles, settings.usageGuardDefaultGrantMode, nowMs) {
        appProfiles.filter {
            !it.globalWhitelist && (
                it.grantMode != settings.usageGuardDefaultGrantMode ||
                    it.dailyMaxRequests != null ||
                    it.dailyMaxMinutes != null ||
                    it.isCurrentlyLocked(nowMs) ||
                    it.requestWindowMode != UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT ||
                    it.allowedRequestWindowsJson.isNotBlank()
                )
        }.map { it.appId }
    }

    val ruleGroupNames = remember(ruleSummary) {
        buildMap {
            ruleSummary.globalGroups.forEach { group ->
                put(Triple(group.subscription.id, "", group.group.key), group.localizedName)
            }
            ruleSummary.appIdToAllGroups.forEach { (appId, groups) ->
                groups.forEach { group ->
                    put(Triple(group.subscription.id, appId, group.group.key), group.localizedName)
                }
            }
        }
    }

    val todayTotals = remember(todayUsageMap) {
        var requests = 0
        var minutes = 0
        todayUsageMap.values.forEach { row ->
            requests += row.requestCount
            minutes += row.totalMinutes
        }
        requests to minutes
    }

    val timedAppCount = remember(
        selectedTargetApps,
        globalOverrideApps,
        profileMap,
        settings.usageGuardScopeMode,
        settings.usageGuardDefaultAllowedRequestWindows,
        nowMs / 60_000L,
    ) {
        val apps = if (settings.usageGuardScopeMode == UsageGuardPolicy.SCOPE_SELECTED_ONLY) {
            selectedTargetApps
        } else {
            globalOverrideApps
        }
        apps.count { id ->
            val p = profileMap[id]
            UsageGuardRequestWindowPolicy.evaluate(
                appMode = p?.requestWindowMode ?: UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT,
                appWindows = p?.allowedRequestWindows.orEmpty(),
                defaultWindows = settings.usageGuardDefaultAllowedRequestWindows,
                nowEpochMs = nowMs,
            ).isRestricted
        }
    }

    val filteredSelectedApps = remember(
        selectedTargetApps,
        appFilter,
        profileMap,
        settings.usageGuardDefaultGrantMode,
        settings.usageGuardDefaultAllowedRequestWindows,
        nowMs / 60_000L,
    ) {
        selectedTargetApps.filter { appId ->
            val profile = profileMap[appId]
            val mode = profile?.grantMode ?: settings.usageGuardDefaultGrantMode
            when (appFilter) {
                UsageGuardAppFilter.All -> true
                UsageGuardAppFilter.Strict -> mode == UsageGuardPolicy.GRANT_MODE_STRICT
                UsageGuardAppFilter.Standard -> mode != UsageGuardPolicy.GRANT_MODE_STRICT
                UsageGuardAppFilter.Timed -> UsageGuardRequestWindowPolicy.evaluate(
                    appMode = profile?.requestWindowMode ?: UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT,
                    appWindows = profile?.allowedRequestWindows.orEmpty(),
                    defaultWindows = settings.usageGuardDefaultAllowedRequestWindows,
                    nowEpochMs = nowMs,
                ).isRestricted
                UsageGuardAppFilter.Locked -> profile?.isCurrentlyLocked(nowMs) == true
            }
        }
    }

    val listState = rememberLazyListState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val density = LocalDensity.current
    val collapseRangePx = remember(density) { with(density) { 44.dp.toPx() } }
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val largeTitleCollapse by remember(listState, collapseRangePx, reduceMotion) {
        derivedStateOf {
            val offset = if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset.toFloat()
            } else {
                collapseRangePx
            }
            LiquidGlassLayoutPolicy.resolveLargeTitleCollapseFraction(
                scrollOffsetPx = offset,
                collapseRangePx = collapseRangePx,
                reduceMotion = reduceMotion,
            )
        }
    }

    val defaultQuotaSummary = formatQuotaLimitText(
        maxRequests = settings.usageGuardDefaultDailyMaxRequests,
        maxMinutes = settings.usageGuardDefaultDailyMaxMinutes,
    )
    val defaultWindowsStatus = remember(settings.usageGuardDefaultAllowedRequestWindows, nowMs / 30_000L) {
        UsageGuardRequestWindowPolicy.evaluate(
            appMode = UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT,
            appWindows = emptyList(),
            defaultWindows = settings.usageGuardDefaultAllowedRequestWindows,
            nowEpochMs = nowMs,
        )
    }

    LiquidGlassScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                inlineTitleAlpha = { largeTitleCollapse },
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        onClick = { mainVm.popPage() },
                    )
                },
                title = { Text(pageResources.getString(R.string.i18n_pages_usage_requests)) },
                actions = {
                    TopBarLockPill(
                        isLocked = isGloballyLocked,
                        onClick = { lockTarget = UsageGuardLockTarget.Global(globalLockEndTime) },
                    )
                },
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "large_title") {
                CenteredPageSlot {
                    LiquidGlassLargeTitle(
                        title = pageResources.getString(R.string.i18n_pages_usage_requests),
                        collapseFraction = { largeTitleCollapse },
                    )
                }
            }

            item(key = "hero_card") {
                CenteredPageSlot {
                    ProtectionHeroCard(
                        enabled = settings.usageGuardEnabled,
                        scopeMode = settings.usageGuardScopeMode,
                        selectedAppCount = selectedTargetApps.size,
                        whitelistCount = whitelistApps.size,
                        todayRequests = todayTotals.first,
                        todayMinutes = todayTotals.second,
                        defaultWindowCount = settings.usageGuardDefaultAllowedRequestWindows.size,
                        timedAppCount = timedAppCount,
                        isGloballyLocked = isGloballyLocked,
                        globalLockEndTime = globalLockEndTime,
                        nowMs = nowMs,
                        onEnabledChange = vm::updateEnabled,
                        onLockClick = { lockTarget = UsageGuardLockTarget.Global(globalLockEndTime) },
                    )
                }
            }

            item(key = "workspace_tabs") {
                CenteredPageSlot {
                    val tabs = listOf(
                        UsageGuardTab.Apps to pageResources.getString(R.string.i18n_pages_usage_tab_apps),
                        UsageGuardTab.Policy to pageResources.getString(R.string.i18n_pages_usage_tab_policy),
                        UsageGuardTab.History to pageResources.getString(R.string.i18n_pages_usage_tab_history),
                    )
                    LiquidGlassSegmentedControl(
                        items = tabs,
                        selectedIndex = tabs.indexOfFirst { it.first == activeTab }.coerceAtLeast(0),
                        labelProvider = { it.second },
                        onSelect = { _, (tab, _) -> activeTab = tab },
                    )
                }
            }

            when (activeTab) {
                UsageGuardTab.Apps -> usageGuardAppsTab(
                    settings = settings,
                    selectedTargetApps = selectedTargetApps,
                    filteredSelectedApps = filteredSelectedApps,
                    whitelistApps = whitelistApps,
                    globalOverrideApps = globalOverrideApps,
                    enabledRuleConfigs = enabledRuleConfigs,
                    profileMap = profileMap,
                    todayUsageMap = todayUsageMap,
                    appInfoMap = appInfoMap,
                    ruleGroupNames = ruleGroupNames,
                    appFilter = appFilter,
                    isGloballyLocked = isGloballyLocked,
                    nowMs = nowMs,
                    onAppFilterChange = { appFilter = it },
                    onOpenSelectedPicker = { showSelectedPicker = true },
                    onOpenWhitelistPicker = { showWhitelistPicker = true },
                    onOpenOverridePicker = { showOverridePicker = true },
                    onAppAction = { appAction = it },
                )

                UsageGuardTab.Policy -> usageGuardPolicyTab(
                    settings = settings,
                    defaultQuotaSummary = defaultQuotaSummary,
                    defaultWindowsStatus = defaultWindowsStatus,
                    durationOptions = durationOptions,
                    tagsCount = tags.size,
                    isGloballyLocked = isGloballyLocked,
                    globalLockEndTime = globalLockEndTime,
                    nowMs = nowMs,
                    onScopeModeChange = vm::updateScopeMode,
                    onDefaultGrantModeChange = vm::updateDefaultGrantMode,
                    onOpenPolicySheet = { activePolicySheet = it },
                    onOpenGlobalLock = { lockTarget = UsageGuardLockTarget.Global(globalLockEndTime) },
                )

                UsageGuardTab.History -> {
                    usageHistory(history, selectedDate, appInfoMap) { selectedDate = it }
                }
            }
        }
    }

    UsageGuardDialogsHost(
        vm = vm,
        settings = settings,
        selectedTargetApps = selectedTargetApps,
        whitelistApps = whitelistApps,
        modeOverrideApps = modeOverrideApps,
        profileMap = profileMap,
        todayUsageMap = todayUsageMap,
        appInfoMap = appInfoMap,
        tags = tags,
        durationOptions = durationOptions,
        isGloballyLocked = isGloballyLocked,
        globalLockEndTime = globalLockEndTime,
        nowMs = nowMs,
        showSelectedPicker = showSelectedPicker,
        showWhitelistPicker = showWhitelistPicker,
        showOverridePicker = showOverridePicker,
        appAction = appAction,
        activePolicySheet = activePolicySheet,
        lockTarget = lockTarget,
        onDismissSelectedPicker = { showSelectedPicker = false },
        onDismissWhitelistPicker = { showWhitelistPicker = false },
        onDismissOverridePicker = { showOverridePicker = false },
        onDismissAppAction = { appAction = null },
        onDismissPolicySheet = { activePolicySheet = null },
        onSetLockTarget = { lockTarget = it },
        onClockUpdated = { nowMs = it },
    )
}
