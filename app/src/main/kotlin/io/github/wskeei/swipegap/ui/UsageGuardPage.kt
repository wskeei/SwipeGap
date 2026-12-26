package io.github.wskeei.swipegap.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.AppPickerDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassLayoutPolicy
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSectionHeader
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.util.UsageGuardLockPolicy
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy
import io.github.wskeei.swipegap.util.UsageGuardUiStatePolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.ruleSummaryFlow
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import java.time.LocalDate

private enum class UsageGuardTab { Apps, Policy, History }

private enum class UsageGuardAppFilter { All, Strict, Standard, Timed, Locked }

private enum class UsageGuardActionScope { Selected, Whitelist, Override }

private data class UsageGuardAppAction(val appId: String, val scope: UsageGuardActionScope)

internal sealed interface UsageGuardLockTarget {
    data class Global(val currentEndTime: Long) : UsageGuardLockTarget
    data class App(val appId: String, val appName: String, val currentEndTime: Long) : UsageGuardLockTarget
}

private enum class UsageGuardPolicySheet {
    DefaultWindows,
    DefaultQuota,
    MinReason,
    QuickDurations,
    Tags,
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
                UsageGuardTab.Apps -> {
                    if (settings.usageGuardScopeMode == UsageGuardPolicy.SCOPE_SELECTED_ONLY) {
                        item(key = "apps_header") {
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
                                        onClick = { showSelectedPicker = true },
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
                                                onClick = { appFilter = filter },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "selected_apps_list") {
                            CenteredPageSlot {
                                if (selectedTargetApps.isEmpty()) {
                                    EmptyAppsCard(
                                        enabled = !isGloballyLocked,
                                        onAddClick = { showSelectedPicker = true },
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
                                                    appAction = UsageGuardAppAction(appId, UsageGuardActionScope.Selected)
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
                        // Global mode: Whitelist + Per-app Overrides
                        item(key = "global_whitelist_section") {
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
                                            onClick = { showWhitelistPicker = true },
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
                                                        appAction = UsageGuardAppAction(appId, UsageGuardActionScope.Whitelist)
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
                                            onClick = { showOverridePicker = true },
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
                                                        appAction = UsageGuardAppAction(appId, UsageGuardActionScope.Override)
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

                UsageGuardTab.Policy -> {
                    item(key = "policy_core") {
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
                                            onSelect = { _, (mode, _) -> vm.updateScopeMode(mode) },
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
                                            onSelect = { _, (mode, _) -> vm.updateDefaultGrantMode(mode) },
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
                                        onClick = { activePolicySheet = UsageGuardPolicySheet.DefaultWindows },
                                    )
                                    LiquidGlassInsetDivider()
                                    SettingsDrillDownRow(
                                        icon = PerfIcon.Equalizer,
                                        title = pageResources.getString(R.string.i18n_pages_usage_quota_default_title),
                                        trailingValue = defaultQuotaSummary,
                                        onClick = { activePolicySheet = UsageGuardPolicySheet.DefaultQuota },
                                    )
                                }
                            }
                        }
                    }

                    item(key = "policy_form") {
                        CenteredPageSlot {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                PolicyGroupTitle(pageResources.getString(R.string.i18n_pages_usage_policy_section_form))
                                LiquidGlassGroupedCard {
                                    SettingsDrillDownRow(
                                        icon = PerfIcon.TextFields,
                                        title = pageResources.getString(R.string.i18n_pages_reason_requirement),
                                        trailingValue = pageResources.getString(
                                            R.string.i18n_pages_usage_min_reason_value,
                                            settings.usageGuardMinReasonLength,
                                        ),
                                        onClick = { activePolicySheet = UsageGuardPolicySheet.MinReason },
                                    )
                                    LiquidGlassInsetDivider()
                                    SettingsDrillDownRow(
                                        icon = PerfIcon.Schedule,
                                        title = pageResources.getString(R.string.i18n_pages_four_quick_durations),
                                        trailingValue = durationOptions.joinToString("/") { "${it}m" },
                                        onClick = { activePolicySheet = UsageGuardPolicySheet.QuickDurations },
                                    )
                                    LiquidGlassInsetDivider()
                                    SettingsDrillDownRow(
                                        icon = PerfIcon.Layers,
                                        title = pageResources.getString(R.string.i18n_pages_frequently_used_tags),
                                        trailingValue = pageResources.getString(
                                            R.string.i18n_pages_usage_tags_count_value,
                                            tags.size,
                                        ),
                                        onClick = { activePolicySheet = UsageGuardPolicySheet.Tags },
                                    )
                                }
                            }
                        }
                    }

                    item(key = "policy_guard") {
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
                                        onClick = { lockTarget = UsageGuardLockTarget.Global(globalLockEndTime) },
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

                UsageGuardTab.History -> {
                    usageHistory(history, selectedDate, appInfoMap) { selectedDate = it }
                }
            }
        }
    }

    if (showSelectedPicker) {
        AppPickerDialog(
            currentApps = selectedTargetApps,
            onDismiss = { showSelectedPicker = false },
            onConfirm = {
                vm.saveSelectedTargets(it)
                showSelectedPicker = false
            },
        )
    }
    if (showWhitelistPicker) {
        AppPickerDialog(
            currentApps = whitelistApps,
            onDismiss = { showWhitelistPicker = false },
            onConfirm = {
                vm.saveWhitelist(it)
                showWhitelistPicker = false
            },
        )
    }
    if (showOverridePicker) {
        AppPickerDialog(
            currentApps = modeOverrideApps,
            excludedApps = whitelistApps.toSet(),
            onDismiss = { showOverridePicker = false },
            onConfirm = {
                vm.saveGrantModeOverrideApps(modeOverrideApps, it)
                showOverridePicker = false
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
            onDismiss = { appAction = null },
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
                appAction = null
                lockTarget = UsageGuardLockTarget.App(
                    appId = target.appId,
                    appName = appName,
                    currentEndTime = endTime,
                )
            },
            onRemove = {
                when (target.scope) {
                    UsageGuardActionScope.Selected -> vm.saveSelectedTargets(selectedTargetApps - target.appId)
                    UsageGuardActionScope.Whitelist -> vm.saveWhitelist(whitelistApps - target.appId)
                    UsageGuardActionScope.Override -> vm.clearAppGrantModeOverride(target.appId)
                }
                appAction = null
            },
        )
    }

    when (activePolicySheet) {
        UsageGuardPolicySheet.DefaultWindows -> DefaultAllowedWindowsSheet(
            currentWindows = settings.usageGuardDefaultAllowedRequestWindows,
            isGloballyLocked = isGloballyLocked,
            nowMs = nowMs,
            onDismiss = { activePolicySheet = null },
            onSave = { windows -> vm.updateDefaultAllowedRequestWindows(windows) },
        )

        UsageGuardPolicySheet.DefaultQuota -> DefaultQuotaSheet(
            currentMaxRequests = settings.usageGuardDefaultDailyMaxRequests,
            currentMaxMinutes = settings.usageGuardDefaultDailyMaxMinutes,
            isGloballyLocked = isGloballyLocked,
            onDismiss = { activePolicySheet = null },
            onSave = { maxReq, maxMin ->
                vm.updateDefaultDailyLimits(
                    maxRequests = maxReq,
                    maxMinutes = maxMin,
                )
            },
        )

        UsageGuardPolicySheet.MinReason -> MinReasonLengthSheet(
            currentMinLength = settings.usageGuardMinReasonLength,
            isGloballyLocked = isGloballyLocked,
            onDismiss = { activePolicySheet = null },
            onSave = { minLen -> vm.updateMinReasonLength(minLen) },
        )

        UsageGuardPolicySheet.QuickDurations -> QuickDurationsSheet(
            currentOptions = durationOptions,
            isGloballyLocked = isGloballyLocked,
            onDismiss = { activePolicySheet = null },
            onSave = { options -> vm.updateDurationOptions(options) },
        )

        UsageGuardPolicySheet.Tags -> TagLibrarySheet(
            tags = tags,
            isGloballyLocked = isGloballyLocked,
            onDismiss = { activePolicySheet = null },
            onAddTag = vm::addCustomTag,
            onDeleteTag = vm::deleteCustomTag,
        )

        null -> Unit
    }

    lockTarget?.let { target ->
        UsageGuardLockSheet(
            target = target,
            nowMs = nowMs,
            onDismiss = { lockTarget = null },
            onConfirm = { preset, customDays, customHours ->
                when (target) {
                    is UsageGuardLockTarget.Global -> vm.lockGlobal(preset, customDays, customHours)
                    is UsageGuardLockTarget.App -> vm.lockApp(target.appId, preset, customDays, customHours)
                }
                nowMs = System.currentTimeMillis()
                lockTarget = null
            },
        )
    }
}
