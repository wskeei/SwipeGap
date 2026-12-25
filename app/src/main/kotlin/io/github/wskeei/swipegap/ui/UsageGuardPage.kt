package io.github.wskeei.swipegap.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.AppInfo
import io.github.wskeei.swipegap.data.RuleUsageRequestConfig
import io.github.wskeei.swipegap.data.UsageGuardAppProfile
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.store.SettingsStore
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.AppPickerDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassLayoutPolicy
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSectionHeader
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.OverlayInsetPanel
import io.github.wskeei.swipegap.ui.component.OverlayStatusPill
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.overlaySemanticPositiveColor
import io.github.wskeei.swipegap.ui.component.overlaySemanticPositiveContainer
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningColor
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningContainer
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.UsageGuardLockPolicy
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy
import io.github.wskeei.swipegap.util.UsageGuardReviewPolicy
import io.github.wskeei.swipegap.util.UsageGuardUiStatePolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.ruleSummaryFlow
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private enum class UsageGuardTab { Apps, Policy, History }

private enum class UsageGuardAppFilter { All, Strict, Standard, Timed, Locked }

private enum class UsageGuardActionScope { Selected, Whitelist, Override }

private data class UsageGuardAppAction(val appId: String, val scope: UsageGuardActionScope)

private sealed interface UsageGuardLockTarget {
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
    val history by vm.historyFlow.collectAsState()
    val durationOptions by vm.durationOptionsFlow.collectAsState()
    val appInfoMap by appInfoMapFlow.collectAsState()
    val context = LocalContext.current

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
                    item(key = "history_date_bar") {
                        CenteredPageSlot {
                            val today = LocalDate.now()
                            val isToday = selectedDate == today
                            val totalMinutes = remember(history) { history.sumOf { it.requestedDurationMinutes } }
                            LiquidGlassGroupedCard {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        PerfIconButton(
                                            imageVector = PerfIcon.ArrowBack,
                                            contentDescription = pageResources.getString(R.string.i18n_pages_usage_history_prev_day),
                                            onClick = { selectedDate = selectedDate.minusDays(1) },
                                        )
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    DatePickerDialog(
                                                        context,
                                                        { _, year, month, dayOfMonth ->
                                                            selectedDate = LocalDate.of(year, month + 1, dayOfMonth)
                                                        },
                                                        selectedDate.year,
                                                        selectedDate.monthValue - 1,
                                                        selectedDate.dayOfMonth,
                                                    ).show()
                                                }
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                        ) {
                                            val friendly = when (selectedDate) {
                                                today -> "${pageResources.getString(R.string.i18n_pages_usage_history_today)} · ${selectedDate.format(usageGuardDateFormatter)}"
                                                today.minusDays(1) -> "${pageResources.getString(R.string.i18n_pages_usage_history_yesterday)} · ${selectedDate.format(usageGuardDateFormatter)}"
                                                else -> selectedDate.format(usageGuardDateFormatter)
                                            }
                                            Text(
                                                text = friendly,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFeatureSettings = "tnum",
                                                ),
                                                textAlign = TextAlign.Center,
                                            )
                                            Text(
                                                text = pageResources.getString(
                                                    R.string.i18n_pages_usage_history_summary,
                                                    history.size,
                                                    totalMinutes,
                                                ),
                                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                        PerfIconButton(
                                            imageVector = PerfIcon.ArrowForward,
                                            enabled = selectedDate < today,
                                            contentDescription = pageResources.getString(R.string.i18n_pages_usage_history_next_day),
                                            onClick = { if (selectedDate < today) selectedDate = selectedDate.plusDays(1) },
                                        )
                                    }
                                    if (!isToday) {
                                        LiquidGlassTonalButton(
                                            onClick = { selectedDate = today },
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                            modifier = Modifier.align(Alignment.CenterHorizontally),
                                        ) {
                                            Text(pageResources.getString(R.string.i18n_pages_usage_history_back_today))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "history_list") {
                        CenteredPageSlot {
                            LiquidGlassGroupedCard {
                                if (history.isEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 24.dp, vertical = 32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        PerfIcon(
                                            imageVector = PerfIcon.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(28.dp),
                                        )
                                        Text(
                                            text = pageResources.getString(R.string.i18n_pages_no_requests_on_this_date),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                } else {
                                    history.forEachIndexed { index, record ->
                                        val displayName = if (record.isRuleTarget) {
                                            record.appName.ifBlank { appInfoMap[record.appId]?.name ?: record.appId }
                                        } else {
                                            appInfoMap[record.appId]?.name ?: record.appName
                                        }
                                        HistoryTimelineRow(record = record, appName = displayName)
                                        if (index != history.lastIndex) {
                                            LiquidGlassInsetDivider(startIndent = 64.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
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

@Composable
private fun CenteredPageSlot(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = itemHorizontalPadding),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(modifier = Modifier.liquidGlassContentWidth()) {
            content()
        }
    }
}

@Composable
private fun TopBarLockPill(
    isLocked: Boolean,
    onClick: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val tint = if (isLocked) overlaySemanticWarningColor() else cs.primary
    val label = if (isLocked) {
        pageResources.getString(R.string.i18n_pages_usage_lock_pill_locked)
    } else {
        pageResources.getString(R.string.i18n_pages_usage_lock_pill_unlocked)
    }
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassContainer(
            modifier = Modifier.heightIn(min = 36.dp),
            shape = CircleShape,
            variant = LiquidGlassPolicy.GlassVariant.Regular,
            opticalRole = LiquidGlassPolicy.OpticalSurfaceRole.TopBarChrome,
            elevation = 6.dp,
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Lock,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = tint,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ProtectionHeroCard(
    enabled: Boolean,
    scopeMode: Int,
    selectedAppCount: Int,
    whitelistCount: Int,
    todayRequests: Int,
    todayMinutes: Int,
    defaultWindowCount: Int,
    timedAppCount: Int,
    isGloballyLocked: Boolean,
    globalLockEndTime: Long,
    nowMs: Long,
    onEnabledChange: (Boolean) -> Unit,
    onLockClick: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val positiveColor = overlaySemanticPositiveColor()

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (enabled) positiveColor else cs.outline),
                        )
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_require_usage_requests),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = if (enabled) {
                            pageResources.getString(R.string.i18n_pages_on_opening_a_controlled_app_requires)
                        } else {
                            pageResources.getString(R.string.i18n_pages_off_controlled_apps_will_not_be)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                PerfSwitch(
                    checked = enabled,
                    onCheckedChange = onEnabledChange,
                )
            }

            // Responsive 3-metric tabular strip (reflows before any count/duration value truncates)
            val targetsLabel = pageResources.getString(R.string.i18n_pages_usage_metric_targets)
            val targetsValue = if (scopeMode == UsageGuardPolicy.SCOPE_SELECTED_ONLY) {
                pageResources.getString(R.string.i18n_pages_usage_metric_apps_count, selectedAppCount)
            } else {
                pageResources.getString(R.string.i18n_pages_usage_metric_global_scope, whitelistCount)
            }
            val todayLabel = pageResources.getString(R.string.i18n_pages_usage_metric_today)
            val todayValue = pageResources.getString(
                R.string.i18n_pages_usage_metric_today_value,
                todayRequests,
                todayMinutes,
            )
            val windowsLabel = pageResources.getString(R.string.i18n_pages_usage_metric_windows)
            val windowsValue = when {
                defaultWindowCount > 0 -> pageResources.getString(
                    R.string.i18n_pages_usage_metric_windows_count,
                    defaultWindowCount,
                )
                timedAppCount > 0 -> pageResources.getString(
                    R.string.i18n_pages_usage_metric_windows_apps,
                    timedAppCount,
                )
                else -> pageResources.getString(R.string.i18n_pages_usage_metric_windows_all_day)
            }
            val textMeasurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val valueStyle = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            )
            OverlayInsetPanel(padding = 12.dp) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val availPx = with(density) { maxWidth.toPx() }
                    val gapPx = with(density) { 8.dp.toPx() }
                    val threeColPx = ((availPx - gapPx * 2f) / 3f).coerceAtLeast(0f)
                    val twoColPx = ((availPx - gapPx) / 2f).coerceAtLeast(0f)
                    val maxValPx = listOf(targetsValue, todayValue, windowsValue).maxOf {
                        textMeasurer.measure(it, style = valueStyle, maxLines = 1).size.width.toFloat()
                    }
                    val firstTwoMaxPx = maxOf(
                        textMeasurer.measure(targetsValue, style = valueStyle, maxLines = 1).size.width.toFloat(),
                        textMeasurer.measure(todayValue, style = valueStyle, maxLines = 1).size.width.toFloat(),
                    )
                    when {
                        density.fontScale <= 1.25f && maxValPx <= threeColPx -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HeroMetricCell(label = targetsLabel, value = targetsValue, modifier = Modifier.weight(1f))
                                HeroMetricCell(label = todayLabel, value = todayValue, modifier = Modifier.weight(1f))
                                HeroMetricCell(label = windowsLabel, value = windowsValue, modifier = Modifier.weight(1f))
                            }
                        }

                        firstTwoMaxPx <= twoColPx -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    HeroMetricCell(label = targetsLabel, value = targetsValue, modifier = Modifier.weight(1f))
                                    HeroMetricCell(label = todayLabel, value = todayValue, modifier = Modifier.weight(1f))
                                }
                                HeroMetricCell(label = windowsLabel, value = windowsValue, modifier = Modifier.fillMaxWidth())
                            }
                        }

                        else -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HeroMetricCell(label = targetsLabel, value = targetsValue, modifier = Modifier.fillMaxWidth())
                                HeroMetricCell(label = todayLabel, value = todayValue, modifier = Modifier.fillMaxWidth())
                                HeroMetricCell(label = windowsLabel, value = windowsValue, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }

            if (isGloballyLocked) {
                OverlayInsetPanel(
                    padding = 12.dp,
                    accentBorderColor = overlaySemanticWarningColor().copy(alpha = 0.55f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Lock,
                            contentDescription = null,
                            tint = overlaySemanticWarningColor(),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = formatLockActiveText(globalLockEndTime, nowMs),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = overlaySemanticWarningColor(),
                            modifier = Modifier.weight(1f),
                        )
                        LiquidGlassTonalButton(
                            onClick = onLockClick,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(pageResources.getString(R.string.i18n_pages_usage_lock_extend_action))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ControlledAppRow(
    appId: String,
    appName: String,
    profile: UsageGuardAppProfile?,
    todayUsage: UsageGuardRecord.TargetDailyUsage?,
    settings: SettingsStore,
    nowMs: Long,
    onClick: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val isLocked = profile?.isCurrentlyLocked(nowMs) == true
    val grantMode = profile?.grantMode ?: settings.usageGuardDefaultGrantMode
    val isStrict = grantMode == UsageGuardPolicy.GRANT_MODE_STRICT

    val windowStatus = remember(
        profile?.requestWindowMode,
        profile?.allowedRequestWindowsJson,
        settings.usageGuardDefaultAllowedRequestWindows,
        nowMs / 30_000L,
    ) {
        UsageGuardRequestWindowPolicy.evaluate(
            appMode = profile?.requestWindowMode ?: UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT,
            appWindows = profile?.allowedRequestWindows.orEmpty(),
            defaultWindows = settings.usageGuardDefaultAllowedRequestWindows,
            nowEpochMs = nowMs,
        )
    }

    val limit = UsageGuardQuotaPolicy.effectiveLimit(
        profile?.dailyMaxRequests,
        profile?.dailyMaxMinutes,
        settings.usageGuardDefaultDailyMaxRequests,
        settings.usageGuardDefaultDailyMaxMinutes,
    )
    val progressFraction = computeQuotaProgressFraction(todayUsage, limit)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            AppIcon(appId = appId, modifier = Modifier.size(40.dp))
            if (isLocked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(17.dp)
                        .clip(CircleShape)
                        .background(overlaySemanticWarningColor()),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Lock,
                        contentDescription = null,
                        tint = cs.surface,
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = appName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                val (modeBg, modeFg) = if (isStrict) {
                    overlaySemanticWarningContainer()
                } else {
                    cs.surfaceContainerHighest to cs.onSurfaceVariant
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(modeBg)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (isStrict) {
                            pageResources.getString(R.string.i18n_pages_usage_mode_strict_short)
                        } else {
                            pageResources.getString(R.string.i18n_pages_usage_mode_standard_short)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = modeFg,
                    )
                }
            }

            // Allowed Request Window live indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val dotColor = when {
                    !windowStatus.isRestricted -> cs.outline.copy(alpha = 0.6f)
                    windowStatus.isAllowed -> overlaySemanticPositiveColor()
                    else -> overlaySemanticWarningColor()
                }
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = formatWindowStatusCaption(windowStatus, nowMs),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = when {
                        windowStatus.isRestricted && !windowStatus.isAllowed -> overlaySemanticWarningColor()
                        windowStatus.isRestricted && windowStatus.isAllowed -> overlaySemanticPositiveColor()
                        else -> cs.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            if (limit.hasAnyLimit || (todayUsage?.requestCount ?: 0) > 0) {
                Text(
                    text = formatTodayProgressText(todayUsage, limit),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                )
                if (progressFraction != null) {
                    QuotaProgressBar(fraction = progressFraction)
                }
            }
        }

        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            contentDescription = null,
            tint = cs.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun WhitelistAppRow(
    appId: String,
    appName: String,
    onClick: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppIcon(appId = appId, modifier = Modifier.size(38.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = appName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_usage_whitelist_skip),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            contentDescription = null,
            tint = cs.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun EmptyAppsCard(
    enabled: Boolean,
    onAddClick: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Mindful,
                    contentDescription = null,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = pageResources.getString(R.string.i18n_pages_usage_empty_apps_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_usage_empty_apps_desc),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            LiquidGlassButton(
                enabled = enabled,
                onClick = onAddClick,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(pageResources.getString(R.string.i18n_pages_choose_controlled_apps))
            }
        }
    }
}

@Composable
private fun PolicyGroupTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(start = 6.dp, top = 4.dp, bottom = 2.dp)
            .semantics { heading() },
    )
}

@Composable
private fun SettingsDrillDownRow(
    icon: ImageVector,
    title: String,
    trailingValue: String,
    subtitle: String? = null,
    accentSubtitle: Boolean = false,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val trailingStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(cs.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            PerfIcon(
                imageVector = icon,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val availPx = with(density) { maxWidth.toPx() }
            val trailingW = textMeasurer.measure(trailingValue, style = trailingStyle, maxLines = 1).size.width.toFloat()
            val stackTrailing = density.fontScale >= 1.3f || trailingW > availPx * 0.44f
            if (stackTrailing) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = cs.onSurface,
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = if (accentSubtitle) overlaySemanticWarningColor() else cs.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = trailingValue,
                        style = trailingStyle,
                        color = cs.primary,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = cs.onSurface,
                        )
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = if (accentSubtitle) overlaySemanticWarningColor() else cs.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        text = trailingValue,
                        style = trailingStyle,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            contentDescription = null,
            tint = cs.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun RuleUsageConfigRow(
    config: RuleUsageRequestConfig,
    appInfoMap: Map<String, AppInfo>,
    ruleGroupNames: Map<Triple<Long, String, Int>, String>,
    defaultGrantMode: Int,
    todayUsage: UsageGuardRecord.TargetDailyUsage?,
) {
    val pageResources = LocalResources.current
    val resolvedAppName = config.appId.takeIf { it.isNotBlank() }?.let { appInfoMap[it]?.name ?: it }
    val groupName = ruleGroupNames[Triple(config.subsId, config.appId, config.groupKey)]
        ?: "#${config.groupKey}"
    val displayTitle = UsageGuardPolicy.formatRuleDisplayName(resolvedAppName, groupName)
    val effectiveMode = UsageGuardPolicy.resolveGrantMode(config.grantMode, defaultGrantMode)
    val modeLabel = if (effectiveMode == UsageGuardPolicy.GRANT_MODE_STRICT) {
        pageResources.getString(R.string.i18n_pages_strict_mode)
    } else {
        pageResources.getString(R.string.i18n_pages_standard_mode)
    }
    val quotaLimit = UsageGuardQuotaPolicy.effectiveLimit(
        config.dailyMaxRequests,
        config.dailyMaxMinutes,
        null,
        null,
    )
    val progressText = formatTodayProgressText(todayUsage, quotaLimit)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (config.appId.isNotBlank()) {
            AppIcon(appId = config.appId, modifier = Modifier.size(34.dp))
        } else {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Mindful,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$modeLabel · ${pageResources.getString(R.string.i18n_pages_usage_quota_today_progress, progressText)}",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HistoryTimelineRow(
    record: UsageGuardRecord,
    appName: String,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val requestedAt = remember(record.requestedAt) {
        Instant.ofEpochMilli(record.requestedAt).atZone(ZoneId.systemDefault()).toLocalDateTime()
    }
    val (stateBg, stateFg) = when (record.endReason) {
        UsageGuardRecord.END_REASON_ACTIVE -> overlaySemanticPositiveContainer()
        UsageGuardRecord.END_REASON_EXPIRED -> overlaySemanticWarningContainer()
        else -> cs.surfaceContainerHighest to cs.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (record.appId.isNotBlank()) {
            AppIcon(appId = record.appId, modifier = Modifier.size(36.dp))
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Mindful,
                    contentDescription = null,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = appName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (record.isRuleTarget) {
                        OverlayStatusPill(
                            text = pageResources.getString(R.string.i18n_pages_usage_rule_request_badge),
                            containerColor = cs.primaryContainer,
                            contentColor = cs.onPrimaryContainer,
                        )
                    }
                }
                Text(
                    text = requestedAt.format(usageGuardTimeFormatter),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                )
            }

            if (record.tagNames.isNotEmpty()) {
                Text(
                    text = record.tagNames.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                )
            }

            Text(
                text = record.reasonText,
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurface,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = pageResources.getString(
                        R.string.i18n_pages_requested_min_used,
                        record.requestedDurationMinutes.toString(),
                        UsageGuardReviewPolicy.formatUsedDuration(UsageGuardReviewPolicy.effectiveUsedSeconds(record)),
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(stateBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = record.endStateText(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = stateFg,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun UsageGuardLockSheet(
    target: UsageGuardLockTarget,
    nowMs: Long,
    onDismiss: () -> Unit,
    onConfirm: (preset: UsageGuardLockPolicy.LockPreset, customDays: Int, customHours: Int) -> Unit,
) {
    val pageResources = LocalResources.current
    val currentEndTime = when (target) {
        is UsageGuardLockTarget.Global -> target.currentEndTime
        is UsageGuardLockTarget.App -> target.currentEndTime
    }
    val alreadyLocked = UsageGuardLockPolicy.isLocked(currentEndTime, nowMs)
    var selectedPreset by remember(target) {
        mutableStateOf(
            if (alreadyLocked) UsageGuardLockPolicy.LockPreset.ONE_WEEK
            else UsageGuardLockPolicy.LockPreset.TODAY_END,
        )
    }
    var customDaysText by remember(target) { mutableStateOf("") }
    var customHoursText by remember(target) { mutableStateOf("") }

    val customDays = customDaysText.toIntOrNull() ?: 0
    val customHours = customHoursText.toIntOrNull() ?: 0
    val previewEndTime = UsageGuardLockPolicy.computeLockEndTime(
        preset = selectedPreset,
        currentLockEndTime = currentEndTime,
        nowEpochMs = nowMs,
        customDays = customDays,
        customHours = customHours,
    )

    val title = when (target) {
        is UsageGuardLockTarget.Global -> if (alreadyLocked) {
            pageResources.getString(R.string.i18n_pages_usage_lock_sheet_extend_title)
        } else {
            pageResources.getString(R.string.i18n_pages_usage_lock_sheet_title)
        }
        is UsageGuardLockTarget.App -> pageResources.getString(
            R.string.i18n_pages_usage_lock_sheet_app_title,
            target.appName,
        )
    }

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                if (alreadyLocked) {
                    Text(
                        text = formatLockActiveText(currentEndTime, nowMs),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = overlaySemanticWarningColor(),
                    )
                }
                Text(
                    text = pageResources.getString(R.string.i18n_pages_usage_lock_sheet_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_choose_duration),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val presets = listOf(
                        UsageGuardLockPolicy.LockPreset.TODAY_END to pageResources.getString(R.string.i18n_pages_usage_lock_preset_today),
                        UsageGuardLockPolicy.LockPreset.ONE_WEEK to pageResources.getString(R.string.i18n_pages_usage_lock_preset_week),
                        UsageGuardLockPolicy.LockPreset.ONE_MONTH to pageResources.getString(R.string.i18n_pages_usage_lock_preset_month),
                        UsageGuardLockPolicy.LockPreset.CUSTOM to pageResources.getString(R.string.i18n_pages_custom),
                    )
                    presets.forEach { (preset, label) ->
                        LiquidGlassChip(
                            label = label,
                            selected = selectedPreset == preset,
                            onClick = { selectedPreset = preset },
                        )
                    }
                }
            }

            if (selectedPreset == UsageGuardLockPolicy.LockPreset.CUSTOM) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LiquidGlassTextField(
                        value = customDaysText,
                        onValueChange = { value ->
                            if (value.all(Char::isDigit) && value.length <= 3) customDaysText = value
                        },
                        label = { Text(pageResources.getString(R.string.i18n_pages_days)) },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                    LiquidGlassTextField(
                        value = customHoursText,
                        onValueChange = { value ->
                            if (value.all(Char::isDigit) && value.length <= 3) customHoursText = value
                        },
                        label = { Text(pageResources.getString(R.string.i18n_pages_hours)) },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                }
            }

            previewEndTime?.let { deadline ->
                val formatted = Instant.ofEpochMilli(deadline)
                    .atZone(ZoneId.systemDefault())
                    .format(usageGuardLockDateTimeFormatter)
                OverlayInsetPanel(padding = 12.dp) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_usage_lock_preview, formatted),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            LiquidGlassButton(
                enabled = previewEndTime != null,
                onClick = { onConfirm(selectedPreset, customDays, customHours) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (alreadyLocked) {
                        pageResources.getString(R.string.i18n_pages_usage_lock_extend_action)
                    } else {
                        pageResources.getString(R.string.i18n_pages_confirm_lock)
                    },
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

private fun UsageGuardRecord.endStateText(): String {
    return when (endReason) {
        UsageGuardRecord.END_REASON_ACTIVE -> pagesText(R.string.i18n_pages_in_progress)
        UsageGuardRecord.END_REASON_EXPIRED -> pagesText(R.string.i18n_pages_expired)
        UsageGuardRecord.END_REASON_LEFT_APP -> pagesText(R.string.i18n_pages_ended_on_leaving_app)
        UsageGuardRecord.END_REASON_REPLACED -> pagesText(R.string.i18n_pages_replaced_by_a_new_request)
        UsageGuardRecord.END_REASON_HOME_BUTTON -> pagesText(R.string.i18n_pages_returned_to_home)
        UsageGuardRecord.END_REASON_USER_TERMINATED -> pagesText(R.string.i18n_pages_ended_manually)
        else -> pagesText(R.string.i18n_pages_unknown_status)
    }
}
