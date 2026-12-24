package io.github.wskeei.swipegap.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.data.AppBlockerLock
import io.github.wskeei.swipegap.data.AppBlockerWindowOverride
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.formatWeekdays
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.AppPickerDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassLayoutPolicy
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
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
import io.github.wskeei.swipegap.ui.home.AppBlockerAnalyticsPresentation
import io.github.wskeei.swipegap.ui.home.AppBlockerAnalyticsRoute
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow
import kotlinx.serialization.Serializable

private enum class AppBlockerTab { Groups, Apps }

@OptIn(ExperimentalMaterial3Api::class)
@Serializable
data object AppBlockerRoute : NavKey

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBlockerPage() {
    val pageResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<AppBlockerVm>()
    val allGroups by vm.allGroupsFlow.collectAsState()
    val allRules by vm.allRulesFlow.collectAsState()
    val globalLock by vm.globalLockFlow.collectAsState()
    val activeOverrides by vm.activeOverridesFlow.collectAsState()
    val todayUsageByTarget by vm.todayUsageByTargetFlow.collectAsState()
    val appInfoMap by appInfoMapFlow.collectAsState()

    var activeTab by rememberSaveable { mutableStateOf(AppBlockerTab.Groups) }
    var showGlobalLockSheet by remember { mutableStateOf(false) }
    var showGroupLockSheet by remember { mutableStateOf(false) }
    var showRuleLockSheet by remember { mutableStateOf(false) }
    var lockTargetGroup by remember { mutableStateOf<AppGroup?>(null) }
    var lockTargetRule by remember { mutableStateOf<BlockTimeRule?>(null) }

    val isGloballyLocked = globalLock?.isCurrentlyLocked == true
    val activeOverrideRuleIds = remember(activeOverrides) {
        activeOverrides.mapTo(mutableSetOf()) { it.ruleId }
    }
    val todayTotalMs = remember(todayUsageByTarget) {
        todayUsageByTarget.values.maxOfOrNull { it }?.let {
            // Sum per-target values for hero indicator; analytics detail shows exact deduplicated total.
            todayUsageByTarget.values.sum()
        } ?: 0L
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
                title = { Text(text = pageResources.getString(R.string.i18n_pages_app_blocking)) },
                actions = {
                    LiquidGlassContainer(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = pageResources.getString(R.string.i18n_pages_global_lock),
                                onClick = { showGlobalLockSheet = true },
                            ),
                        shape = CircleShape,
                        variant = LiquidGlassPolicy.GlassVariant.Regular,
                        elevation = 6.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.Lock,
                                contentDescription = null,
                                tint = if (isGloballyLocked) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = pageResources.getString(
                                    if (isGloballyLocked) R.string.i18n_pages_locked
                                    else R.string.i18n_pages_global_lock,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isGloballyLocked) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        val appRules = remember(allRules) {
            allRules.filter { it.targetType == BlockTimeRule.TARGET_TYPE_APP }
        }
        val rulesByApp = remember(appRules) { appRules.groupBy { it.targetId } }

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 36.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "large_title") {
                BlockerCenteredSlot {
                    LiquidGlassLargeTitle(
                        title = pageResources.getString(R.string.i18n_pages_app_blocking),
                        collapseFraction = { largeTitleCollapse },
                    )
                }
            }

            item(key = "self_control_runtime_status") {
                BlockerCenteredSlot {
                    SelfControlRuntimeStatusCard()
                }
            }

            item(key = "hero_summary") {
                BlockerCenteredSlot {
                    AppBlockerHeroCard(
                        activeGroupCount = allGroups.count { it.enabled },
                        activeRuleCount = allRules.count { it.enabled },
                        todayTotalMs = todayTotalMs,
                        globalLock = globalLock,
                        onOpenAnalytics = {
                            mainVm.navigatePage(
                                AppBlockerAnalyticsRoute(
                                    initialRange = DigitalSelfDisciplineReviewPolicy.Range.SevenDays,
                                    initialFilter = AppBlockerAnalyticsPolicy.TargetFilter.All,
                                ),
                            )
                        },
                        onLockClick = { showGlobalLockSheet = true },
                    )
                }
            }

            item(key = "auto_reenable_notice") {
                BlockerCenteredSlot {
                    LiquidGlassGroupedCard {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_automatic_re_enabling_is_always_on),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_interval_0_240_minutes_you_can),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item(key = "tab_selector") {
                BlockerCenteredSlot {
                    val tabs = listOf(
                        AppBlockerTab.Groups to "${pageResources.getString(R.string.app_blocker_tab_groups)} (${allGroups.size})",
                        AppBlockerTab.Apps to "${pageResources.getString(R.string.app_blocker_tab_apps)} (${rulesByApp.size})",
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
                AppBlockerTab.Groups -> {
                    item(key = "groups_header") {
                        BlockerCenteredSlot {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_app_groups, allGroups.size.toString()),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.semantics { heading() },
                                )
                                LiquidGlassTonalButton(
                                    enabled = !isGloballyLocked,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                                    onClick = {
                                        vm.resetGroupForm()
                                        vm.showGroupEditor = true
                                    },
                                ) {
                                    PerfIcon(
                                        imageVector = PerfIcon.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(pageResources.getString(R.string.i18n_pages_add))
                                }
                            }
                        }
                    }

                    if (allGroups.isEmpty()) {
                        item(key = "no_groups") {
                            BlockerCenteredSlot {
                                BlockerEmptyCard(
                                    icon = PerfIcon.Layers,
                                    title = pageResources.getString(R.string.app_blocker_empty_groups_title),
                                    description = pageResources.getString(R.string.app_blocker_empty_groups_desc),
                                    actionLabel = pageResources.getString(R.string.app_blocker_add_first_group),
                                    enabled = !isGloballyLocked,
                                    onAction = {
                                        vm.resetGroupForm()
                                        vm.showGroupEditor = true
                                    },
                                )
                            }
                        }
                    } else {
                        items(allGroups, key = { "group_${it.id}" }) { group ->
                            BlockerCenteredSlot {
                                AppGroupCard(
                                    group = group,
                                    rules = allRules.filter {
                                        it.targetType == BlockTimeRule.TARGET_TYPE_GROUP &&
                                            it.targetId == group.id.toString()
                                    },
                                    globalLock = globalLock,
                                    todayUsedMs = todayUsageByTarget[BlockTimeRule.TARGET_TYPE_GROUP to group.id.toString()] ?: 0L,
                                    endedEarlyRuleIds = activeOverrideRuleIds,
                                    appNameResolver = { pkg -> appInfoMap[pkg]?.name },
                                    onToggleEnabled = { vm.toggleGroupEnabled(group) },
                                    onEditGroup = { vm.loadGroupForEdit(group) },
                                    onDeleteGroup = { vm.deleteGroup(group) },
                                    onLockGroup = {
                                        lockTargetGroup = group
                                        showGroupLockSheet = true
                                    },
                                    onAddRule = {
                                        vm.resetRuleForm()
                                        vm.ruleTargetType = BlockTimeRule.TARGET_TYPE_GROUP
                                        vm.ruleTargetId = group.id.toString()
                                        vm.showRuleEditor = true
                                    },
                                    onAddApps = {
                                        vm.loadGroupForEdit(group, AppBlockerVm.GroupEditorMode.AppendApps)
                                    },
                                    onToggleRuleEnabled = { vm.toggleGroupRuleEnabled(it) },
                                    onEditRule = { vm.loadRuleForEdit(it) },
                                    onDeleteRule = { vm.deleteRule(it) },
                                    onLockRule = {
                                        lockTargetRule = it
                                        showRuleLockSheet = true
                                    },
                                )
                            }
                        }
                    }
                }

                AppBlockerTab.Apps -> {
                    item(key = "app_rules_header") {
                        BlockerCenteredSlot {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${pageResources.getString(R.string.i18n_pages_individual_apps)} (${rulesByApp.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.semantics { heading() },
                                )
                                LiquidGlassTonalButton(
                                    enabled = !isGloballyLocked,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                                    onClick = {
                                        vm.resetRuleForm()
                                        vm.ruleTargetType = BlockTimeRule.TARGET_TYPE_APP
                                        vm.showRuleEditor = true
                                    },
                                ) {
                                    PerfIcon(
                                        imageVector = PerfIcon.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(pageResources.getString(R.string.i18n_pages_add))
                                }
                            }
                        }
                    }

                    if (rulesByApp.isEmpty()) {
                        item(key = "no_app_rules") {
                            BlockerCenteredSlot {
                                BlockerEmptyCard(
                                    icon = PerfIcon.Apps,
                                    title = pageResources.getString(R.string.app_blocker_empty_apps_title),
                                    description = pageResources.getString(R.string.app_blocker_empty_apps_desc),
                                    actionLabel = pageResources.getString(R.string.app_blocker_add_first_app_rule),
                                    enabled = !isGloballyLocked,
                                    onAction = {
                                        vm.resetRuleForm()
                                        vm.ruleTargetType = BlockTimeRule.TARGET_TYPE_APP
                                        vm.showRuleEditor = true
                                    },
                                )
                            }
                        }
                    } else {
                        rulesByApp.forEach { (packageName, rules) ->
                            item(key = "app_$packageName") {
                                BlockerCenteredSlot {
                                    AppRulesCard(
                                        packageName = packageName,
                                        appName = appInfoMap[packageName]?.name,
                                        rules = rules,
                                        globalLock = globalLock,
                                        todayUsedMs = todayUsageByTarget[BlockTimeRule.TARGET_TYPE_APP to packageName] ?: 0L,
                                        endedEarlyRuleIds = activeOverrideRuleIds,
                                        onToggleEnabled = { vm.toggleRuleEnabled(it) },
                                        onEdit = { vm.loadRuleForEdit(it) },
                                        onDelete = { vm.deleteRule(it) },
                                        onLock = {
                                            lockTargetRule = it
                                            showRuleLockSheet = true
                                        },
                                        onAddRuleForApp = {
                                            vm.resetRuleForm()
                                            vm.ruleTargetType = BlockTimeRule.TARGET_TYPE_APP
                                            vm.ruleTargetId = packageName
                                            vm.showRuleEditor = true
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 应用组编辑器
    if (vm.showGroupEditor) {
        val isLocked = isGloballyLocked || vm.editingGroup?.isCurrentlyLocked == true
        GroupEditorSheet(
            vm = vm,
            isLocked = isLocked,
            onDismiss = { vm.resetGroupForm() },
            onSave = { vm.saveGroup() },
        )
    }

    // 规则编辑器
    if (vm.showRuleEditor) {
        val targetIsLocked = if (vm.ruleTargetType == BlockTimeRule.TARGET_TYPE_GROUP) {
            allGroups.find { it.id == vm.ruleTargetId.toLongOrNull() }?.isCurrentlyLocked == true
        } else false
        val isLocked = isGloballyLocked || vm.editingRule?.isCurrentlyLocked == true || targetIsLocked
        RuleEditorSheet(
            vm = vm,
            allGroups = allGroups,
            isLocked = isLocked,
            onDismiss = { vm.resetRuleForm() },
            onSave = { vm.saveRule() },
        )
    }

    // 全局锁定 Sheet
    if (showGlobalLockSheet) {
        BlockerLockSheet(
            title = if (isGloballyLocked) pageResources.getString(R.string.i18n_pages_extend_global_lock) else pageResources.getString(R.string.i18n_pages_global_lock),
            description = pageResources.getString(R.string.i18n_pages_while_locked_you_can_add_apps),
            currentLockEndTime = globalLock?.lockEndTime,
            state = vm.lockState,
            onDismiss = { showGlobalLockSheet = false },
            onLock = {
                vm.lockGlobal()
                showGlobalLockSheet = false
            },
        )
    }

    // 应用组锁定 Sheet
    if (showGroupLockSheet && lockTargetGroup != null) {
        BlockerLockSheet(
            title = if (lockTargetGroup!!.isCurrentlyLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_lock_app_group),
            description = pageResources.getString(R.string.i18n_pages_while_locked_this_app_group_cannot),
            currentLockEndTime = if (lockTargetGroup!!.isCurrentlyLocked) lockTargetGroup!!.lockEndTime else null,
            state = vm.lockState,
            onDismiss = {
                showGroupLockSheet = false
                lockTargetGroup = null
            },
            onLock = {
                vm.lockGroup(lockTargetGroup!!)
                showGroupLockSheet = false
                lockTargetGroup = null
            },
        )
    }

    // 规则锁定 Sheet
    if (showRuleLockSheet && lockTargetRule != null) {
        BlockerLockSheet(
            title = if (lockTargetRule!!.isCurrentlyLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_lock_rule),
            description = pageResources.getString(R.string.i18n_pages_while_locked_this_rule_cannot_be),
            currentLockEndTime = if (lockTargetRule!!.isCurrentlyLocked) lockTargetRule!!.lockEndTime else null,
            state = vm.lockState,
            onDismiss = {
                showRuleLockSheet = false
                lockTargetRule = null
            },
            onLock = {
                vm.lockRule(lockTargetRule!!)
                showRuleLockSheet = false
                lockTargetRule = null
            },
        )
    }
}

@Composable
private fun BlockerCenteredSlot(content: @Composable () -> Unit) {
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
private fun AppBlockerHeroCard(
    activeGroupCount: Int,
    activeRuleCount: Int,
    todayTotalMs: Long,
    globalLock: AppBlockerLock?,
    onOpenAnalytics: () -> Unit,
    onLockClick: () -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val isLocked = globalLock?.isCurrentlyLocked == true

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = resources.getString(R.string.app_blocker_hero_today_used),
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                    )
                    Text(
                        text = AppBlockerAnalyticsPresentation.formatDuration(resources, todayTotalMs),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = cs.onSurface,
                    )
                }
                LiquidGlassTonalButton(
                    onClick = onOpenAnalytics,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Analytics,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(resources.getString(R.string.app_blocker_hero_view_analytics))
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OverlayStatusPill(
                    text = resources.getString(R.string.app_blocker_hero_active_groups, activeGroupCount),
                    containerColor = cs.primaryContainer,
                    contentColor = cs.onPrimaryContainer,
                    leadingIcon = PerfIcon.Layers,
                )
                OverlayStatusPill(
                    text = resources.getString(R.string.app_blocker_hero_active_rules, activeRuleCount),
                    containerColor = cs.secondaryContainer,
                    contentColor = cs.onSecondaryContainer,
                    leadingIcon = PerfIcon.Schedule,
                )
            }

            if (globalLock != null && globalLock.isCurrentlyLocked) {
                val remainingMinutes = ((globalLock.lockEndTime - System.currentTimeMillis()) / 60000).coerceAtLeast(0)
                val remainingStr = if (remainingMinutes >= 60) {
                    resources.getString(
                        R.string.i18n_pages_h_min,
                        (remainingMinutes / 60).toString(),
                        (remainingMinutes % 60).toString(),
                    )
                } else {
                    resources.getString(R.string.i18n_pages_min, remainingMinutes.toString())
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cs.errorContainer.copy(alpha = 0.65f))
                        .clickable(onClick = onLockClick)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Lock,
                        tint = cs.error,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "${resources.getString(R.string.i18n_pages_global_lock_active)} · ${
                            resources.getString(R.string.i18n_pages_remaining, remainingStr)
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Text(
                text = resources.getString(R.string.app_blocker_hero_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BlockerEmptyCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    actionLabel: String,
    enabled: Boolean,
    onAction: () -> Unit,
) {
    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = icon,
                    tint = MaterialTheme.colorScheme.primary,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(2.dp))
            LiquidGlassButton(
                enabled = enabled,
                onClick = onAction,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(actionLabel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
@android.annotation.SuppressLint("NonObservableLocale")
private fun AppGroupCard(
    group: AppGroup,
    rules: List<BlockTimeRule>,
    globalLock: AppBlockerLock?,
    todayUsedMs: Long,
    endedEarlyRuleIds: Set<Long>,
    appNameResolver: (String) -> String?,
    onToggleEnabled: () -> Unit,
    onEditGroup: () -> Unit,
    onDeleteGroup: () -> Unit,
    onLockGroup: () -> Unit,
    onAddRule: () -> Unit,
    onAddApps: () -> Unit,
    onToggleRuleEnabled: (BlockTimeRule) -> Unit,
    onEditRule: (BlockTimeRule) -> Unit,
    onDeleteRule: (BlockTimeRule) -> Unit,
    onLockRule: (BlockTimeRule) -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val isLocked = group.isCurrentlyLocked || globalLock?.isCurrentlyLocked == true
    val minCapMinutes = rules.filter { it.enabled && it.allowedDurationMinutes > 0 }
        .minOfOrNull { it.allowedDurationMinutes }

    LiquidGlassGroupedCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onEditGroup),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(cs.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Layers,
                        tint = cs.primary,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (group.isCurrentlyLocked) {
                            PerfIcon(
                                imageVector = PerfIcon.Lock,
                                contentDescription = pageResources.getString(R.string.i18n_pages_locked),
                                tint = cs.error,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Text(
                        text = "${
                            pageResources.getString(R.string.i18n_pages_apps, group.getAppList().size.toString())
                        } · ${pageResources.getString(R.string.app_blocker_group_shared_label)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    if (group.isCurrentlyLocked) {
                        val lockEndTime = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                            .format(java.util.Date(group.lockEndTime))
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_locked_until, lockEndTime),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.error,
                        )
                    }
                }
                PerfSwitch(
                    checked = group.enabled,
                    onCheckedChange = { onToggleEnabled() },
                    enabled = !isLocked,
                )
            }

            if (todayUsedMs > 0L || minCapMinutes != null) {
                Spacer(modifier = Modifier.height(10.dp))
                TargetTodayUsageBar(
                    todayUsedMs = todayUsedMs,
                    capMinutes = minCapMinutes,
                )
            }

            // Group status warnings
            val warningText = when {
                !group.enabled -> pageResources.getString(R.string.i18n_pages_app_group_off)
                rules.isEmpty() || rules.none { it.enabled } ->
                    pageResources.getString(R.string.i18n_pages_not_active_yet_add_a_time)
                rules.any {
                    it.enabled &&
                        (!AppBlockerDecisionPolicy.isValidTime(it.startTime) ||
                            !AppBlockerDecisionPolicy.isValidTime(it.endTime) ||
                            !AppBlockerDecisionPolicy.isValidDays(it.daysOfWeek))
                } -> pageResources.getString(R.string.i18n_pages_a_time_rule_has_an_invalid)
                else -> null
            }
            if (warningText != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = warningText,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.error,
                )
            }

            // Apps chips
            val appList = group.getAppList()
            if (appList.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    appList.forEach { packageName ->
                        val label = appNameResolver(packageName)?.takeIf { it.isNotBlank() }
                            ?: resolveAppLabelFallback(packageName)
                        LiquidGlassChip(
                            label = label,
                            selected = true,
                            onClick = onEditGroup,
                            enabled = true,
                        )
                    }
                }
            }

            // Interactive time rules list inside the group card
            if (rules.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_time_rules, rules.size.toString()),
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                    )
                    Text(
                        text = pageResources.getString(R.string.app_blocker_edit_rule_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                rules.forEachIndexed { idx, rule ->
                    RuleItemRow(
                        rule = rule,
                        parentLocked = isLocked,
                        endedEarly = rule.id in endedEarlyRuleIds,
                        onToggleEnabled = { onToggleRuleEnabled(rule) },
                        onEdit = { onEditRule(rule) },
                        onDelete = { onDeleteRule(rule) },
                        onLock = { onLockRule(rule) },
                    )
                    if (idx != rules.lastIndex) {
                        LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
            Spacer(modifier = Modifier.height(6.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!isLocked) {
                    TextButton(onClick = onAddApps) {
                        PerfIcon(PerfIcon.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_add_app))
                    }
                    TextButton(onClick = onAddRule) {
                        PerfIcon(PerfIcon.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_add_rule))
                    }
                }
                TextButton(onClick = onLockGroup) {
                    PerfIcon(
                        PerfIcon.Lock,
                        contentDescription = null,
                        tint = if (group.isCurrentlyLocked) cs.error else cs.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        pageResources.getString(
                            if (group.isCurrentlyLocked) R.string.i18n_pages_extend_lock
                            else R.string.i18n_pages_lock,
                        ),
                    )
                }
                if (!isLocked) {
                    TextButton(onClick = { showDeleteConfirm = true }) {
                        PerfIcon(
                            PerfIcon.Delete,
                            contentDescription = null,
                            tint = cs.error,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            pageResources.getString(R.string.i18n_pages_delete),
                            color = cs.error,
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_delete_app_group)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_the_app_group_and_its, group.name)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteGroup()
                    showDeleteConfirm = false
                }) {
                    Text(pageResources.getString(R.string.i18n_pages_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            },
        )
    }
}

@Composable
private fun AppRulesCard(
    packageName: String,
    appName: String?,
    rules: List<BlockTimeRule>,
    globalLock: AppBlockerLock?,
    todayUsedMs: Long,
    endedEarlyRuleIds: Set<Long>,
    onToggleEnabled: (BlockTimeRule) -> Unit,
    onEdit: (BlockTimeRule) -> Unit,
    onDelete: (BlockTimeRule) -> Unit,
    onLock: (BlockTimeRule) -> Unit,
    onAddRuleForApp: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val displayName = appName?.takeIf { it.isNotBlank() } ?: resolveAppLabelFallback(packageName)
    val isGloballyLocked = globalLock?.isCurrentlyLocked == true
    val minCapMinutes = rules.filter { it.enabled && it.allowedDurationMinutes > 0 }
        .minOfOrNull { it.allowedDurationMinutes }

    LiquidGlassGroupedCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                AppIcon(appId = packageName, modifier = Modifier.size(40.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_enabled_rules, rules.count { it.enabled }.toString()),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                if (!isGloballyLocked) {
                    TextButton(onClick = onAddRuleForApp) {
                        PerfIcon(PerfIcon.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(pageResources.getString(R.string.i18n_pages_add_rule))
                    }
                }
            }

            if (todayUsedMs > 0L || minCapMinutes != null) {
                Spacer(modifier = Modifier.height(10.dp))
                TargetTodayUsageBar(
                    todayUsedMs = todayUsedMs,
                    capMinutes = minCapMinutes,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
            Spacer(modifier = Modifier.height(4.dp))

            rules.forEachIndexed { idx, rule ->
                RuleItemRow(
                    rule = rule,
                    parentLocked = isGloballyLocked,
                    endedEarly = rule.id in endedEarlyRuleIds,
                    onToggleEnabled = { onToggleEnabled(rule) },
                    onEdit = { onEdit(rule) },
                    onDelete = { onDelete(rule) },
                    onLock = { onLock(rule) },
                )
                if (idx != rules.lastIndex) {
                    LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                }
            }
        }
    }
}

@Composable
private fun TargetTodayUsageBar(
    todayUsedMs: Long,
    capMinutes: Int?,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(cs.surfaceContainerLow)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = resources.getString(
                    R.string.app_blocker_today_used_badge,
                    AppBlockerAnalyticsPresentation.formatDuration(resources, todayUsedMs),
                ),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurface,
            )
            if (capMinutes != null) {
                Text(
                    text = resources.getString(
                        R.string.app_blocker_rule_cap_badge,
                        AppBlockerAnalyticsPresentation.formatMinutes(resources, capMinutes),
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                )
            }
        }
        if (capMinutes != null && capMinutes > 0) {
            val fraction = (todayUsedMs.toFloat() / (capMinutes * 60_000f)).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = if (fraction >= 0.9f) cs.error else cs.primary,
                trackColor = cs.surfaceContainerHighest,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
@android.annotation.SuppressLint("NonObservableLocale")
private fun RuleItemRow(
    rule: BlockTimeRule,
    parentLocked: Boolean,
    endedEarly: Boolean,
    onToggleEnabled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val ruleLocked = parentLocked || rule.isCurrentlyLocked

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(vertical = 8.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = rule.formatTimeRange(),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = cs.onSurface,
                )
                Text(
                    text = rule.formatDaysOfWeek(),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OverlayStatusPill(
                    text = if (rule.isAllowMode) {
                        pageResources.getString(R.string.i18n_pages_allowed_time_window)
                    } else {
                        pageResources.getString(R.string.i18n_pages_blocked_time_window)
                    },
                    containerColor = if (rule.isAllowMode) cs.primaryContainer else cs.secondaryContainer,
                    contentColor = if (rule.isAllowMode) cs.onPrimaryContainer else cs.onSecondaryContainer,
                )
                OverlayStatusPill(
                    text = if (rule.allowedDurationMinutes > 0) {
                        pageResources.getString(
                            R.string.app_blocker_rule_cap_badge,
                            AppBlockerAnalyticsPresentation.formatMinutes(pageResources, rule.allowedDurationMinutes),
                        )
                    } else {
                        pageResources.getString(R.string.app_blocker_rule_no_cap_badge)
                    },
                    containerColor = cs.surfaceContainerHigh,
                    contentColor = cs.onSurfaceVariant,
                    leadingIcon = PerfIcon.Schedule,
                )
                if (endedEarly) {
                    OverlayStatusPill(
                        text = pageResources.getString(R.string.app_blocker_rule_ended_early_badge),
                        containerColor = cs.errorContainer,
                        contentColor = cs.onErrorContainer,
                    )
                }
            }

            if (rule.isCurrentlyLocked) {
                val lockEndTime = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                    .format(java.util.Date(rule.lockEndTime))
                Text(
                    text = pageResources.getString(R.string.i18n_pages_locked_until, lockEndTime),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.error,
                )
            }
        }

        IconButton(onClick = onLock) {
            PerfIcon(
                imageVector = PerfIcon.Lock,
                contentDescription = if (rule.isCurrentlyLocked) {
                    pageResources.getString(R.string.i18n_pages_extend_lock)
                } else {
                    pageResources.getString(R.string.i18n_pages_lock)
                },
                tint = if (rule.isCurrentlyLocked) cs.error else cs.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        if (!ruleLocked) {
            IconButton(onClick = { showDeleteConfirm = true }) {
                PerfIcon(
                    imageVector = PerfIcon.Delete,
                    contentDescription = pageResources.getString(R.string.i18n_pages_delete),
                    tint = cs.error,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        PerfSwitch(
            checked = rule.enabled,
            onCheckedChange = { onToggleEnabled() },
            enabled = !ruleLocked || !rule.enabled,
        )
    }

    if (showDeleteConfirm) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_delete_rule)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_this_time_rule)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
                    showDeleteConfirm = false
                }) {
                    Text(pageResources.getString(R.string.i18n_pages_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            },
        )
    }
}

private fun resolveAppLabelFallback(packageName: String): String {
    return try {
        val info = app.packageManager.getApplicationInfo(packageName, 0)
        app.packageManager.getApplicationLabel(info).toString()
    } catch (_: Exception) {
        packageName.split(".").lastOrNull()?.takeIf { it.isNotBlank() } ?: packageName
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun GroupEditorSheet(
    vm: AppBlockerVm,
    isLocked: Boolean = false,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val pageResources = LocalResources.current
    var showAppPicker by remember { mutableStateOf(false) }
    val pickerConfig = remember(vm.groupApps, vm.groupEditorMode) {
        AppBlockerVm.buildGroupPickerConfig(
            currentApps = vm.groupApps,
            mode = vm.groupEditorMode,
        )
    }
    val isAppendMode = vm.groupEditorMode == AppBlockerVm.GroupEditorMode.AppendApps
    val isExistingGroup = vm.editingGroup != null
    val appsReadOnly = isExistingGroup
    val canOpenAppPicker = !isLocked && (!isExistingGroup || isAppendMode)
    val scrollState = rememberScrollState()
    val blockTopEdgeUpwardSwipe = remember(scrollState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (
                    source == NestedScrollSource.UserInput &&
                    AppBlockerEditorPolicy.shouldConsumeTopEdgeUpwardSwipe(
                        firstVisibleItemIndex = 0,
                        firstVisibleItemScrollOffset = scrollState.value,
                        availableY = available.y,
                    )
                ) {
                    return Offset(x = 0f, y = available.y)
                }
                return Offset.Zero
            }
        }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(blockTopEdgeUpwardSwipe)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Text(
                text = when {
                    vm.editingGroup == null -> pageResources.getString(R.string.i18n_pages_add_app_group)
                    isLocked -> pageResources.getString(R.string.i18n_pages_view_app_group_locked)
                    isAppendMode -> pageResources.getString(R.string.i18n_pages_add_app)
                    else -> pageResources.getString(R.string.i18n_pages_edit_app_group)
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            Spacer(modifier = Modifier.height(18.dp))

            LiquidGlassTextField(
                value = vm.groupName,
                onValueChange = { vm.groupName = it },
                label = { Text(pageResources.getString(R.string.i18n_pages_app_group_name)) },
                placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_entertainment)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !isLocked && !isAppendMode,
            )

            if (isExistingGroup) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = pageResources.getString(R.string.i18n_pages_existing_apps_cannot_be_removed_individually),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_apps_511acd, vm.groupApps.size.toString()),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                if (canOpenAppPicker) {
                    TextButton(onClick = { showAppPicker = true }) {
                        Text(
                            if (isAppendMode) pageResources.getString(R.string.i18n_pages_add_app)
                            else pageResources.getString(R.string.i18n_pages_select),
                        )
                    }
                }
            }

            if (vm.groupApps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    vm.groupApps.forEach { packageName ->
                        val appName = remember(packageName) { resolveAppLabelFallback(packageName) }
                        LiquidGlassChip(
                            label = appName,
                            selected = true,
                            onClick = {
                                if (!appsReadOnly && !isLocked) {
                                    vm.removeAppFromGroup(packageName)
                                }
                            },
                            enabled = !isLocked && !appsReadOnly,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (!isLocked) {
                LiquidGlassButton(
                    onClick = onSave,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_save))
                }
            } else {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_ok))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            currentApps = pickerConfig.initialSelection,
            excludedApps = pickerConfig.excludedApps,
            titleText = if (isAppendMode) pageResources.getString(R.string.i18n_pages_add_app) else pageResources.getString(R.string.i18n_pages_choose_apps),
            emptyText = if (isAppendMode) pageResources.getString(R.string.i18n_pages_no_more_apps_to_add) else pageResources.getString(R.string.i18n_pages_no_matching_apps),
            onDismiss = { showAppPicker = false },
            onConfirm = { selected ->
                vm.applyPickedApps(selected)
                showAppPicker = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RuleEditorSheet(
    vm: AppBlockerVm,
    allGroups: List<AppGroup>,
    isLocked: Boolean = false,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val pageResources = LocalResources.current
    var showAppPicker by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var customMinutesText by remember(vm.editingRule?.id, vm.showRuleEditor) {
        mutableStateOf(vm.ruleAllowedDurationMinutes.toString())
    }
    val parsedMinutes = customMinutesText.toIntOrNull()
    val durationValid = parsedMinutes != null && parsedMinutes in 1..1440

    val listState = rememberLazyListState()
    val blockTopEdgeUpwardSwipe = remember(listState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (
                    source == NestedScrollSource.UserInput &&
                    AppBlockerEditorPolicy.shouldConsumeTopEdgeUpwardSwipe(
                        firstVisibleItemIndex = listState.firstVisibleItemIndex,
                        firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset,
                        availableY = available.y,
                    )
                ) {
                    return Offset(x = 0f, y = available.y)
                }
                return Offset.Zero
            }
        }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(blockTopEdgeUpwardSwipe)
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            item {
                Text(
                    text = if (vm.editingRule != null) {
                        if (isLocked) pageResources.getString(R.string.i18n_pages_view_rule_locked)
                        else pageResources.getString(R.string.i18n_pages_edit_rule)
                    } else pageResources.getString(R.string.i18n_pages_add_rule),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )

                Spacer(modifier = Modifier.height(18.dp))

                // 1. Target type
                Text(
                    text = pageResources.getString(R.string.i18n_pages_block_target),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                val targetTypes = listOf(
                    BlockTimeRule.TARGET_TYPE_APP to pageResources.getString(R.string.i18n_pages_individual_apps),
                    BlockTimeRule.TARGET_TYPE_GROUP to pageResources.getString(R.string.i18n_pages_app_group),
                )
                LiquidGlassSegmentedControl(
                    items = targetTypes,
                    selectedIndex = targetTypes.indexOfFirst { it.first == vm.ruleTargetType }.coerceAtLeast(0),
                    labelProvider = { it.second },
                    onSelect = { _, (type, _) ->
                        if (!isLocked && vm.ruleTargetType != type) {
                            vm.ruleTargetType = type
                            vm.ruleTargetId = ""
                        }
                    },
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (vm.ruleTargetType == BlockTimeRule.TARGET_TYPE_APP) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (vm.ruleTargetId.isBlank()) {
                                pageResources.getString(R.string.i18n_pages_no_app_selected)
                            } else {
                                resolveAppLabelFallback(vm.ruleTargetId)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { showAppPicker = true },
                            enabled = !isLocked,
                        ) {
                            Text(pageResources.getString(R.string.i18n_pages_choose_app))
                        }
                    }
                } else {
                    if (allGroups.isEmpty()) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_no_app_groups_yet_create_one),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_choose_app_group),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            allGroups.forEach { group ->
                                LiquidGlassChip(
                                    label = group.name,
                                    selected = vm.ruleTargetId == group.id.toString(),
                                    onClick = { vm.ruleTargetId = group.id.toString() },
                                    enabled = !isLocked,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 2. Schedule mode (Blocked window vs Allowed window)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_rule_mode),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { showTemplateDialog = true },
                        enabled = !isLocked,
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_choose_template))
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                val modes = listOf(
                    false to pageResources.getString(R.string.i18n_pages_blocked_time_window),
                    true to pageResources.getString(R.string.i18n_pages_allowed_time_window_78bb3a),
                )
                LiquidGlassSegmentedControl(
                    items = modes,
                    selectedIndex = if (vm.ruleIsAllowMode) 1 else 0,
                    labelProvider = { it.second },
                    onSelect = { _, (allow, _) ->
                        if (!isLocked) vm.ruleIsAllowMode = allow
                    },
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = pageResources.getString(
                        if (vm.ruleIsAllowMode) R.string.i18n_pages_allow_use_only_during_this_window
                        else R.string.app_blocker_mode_block_desc,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(14.dp))

                // 3. Start / End Time
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    LiquidGlassTextField(
                        value = vm.ruleStartTime,
                        onValueChange = { vm.ruleStartTime = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_start_time)) },
                        placeholder = { Text("22:00") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        enabled = !isLocked,
                    )
                    LiquidGlassTextField(
                        value = vm.ruleEndTime,
                        onValueChange = { vm.ruleEndTime = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_end_time)) },
                        placeholder = { Text("08:00") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        enabled = !isLocked,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 4. Days of week
                Text(
                    text = pageResources.getString(R.string.i18n_pages_active_days),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val dayNames = listOf(
                        pageResources.getString(R.string.i18n_pages_mon),
                        pageResources.getString(R.string.i18n_pages_tue),
                        pageResources.getString(R.string.i18n_pages_wed),
                        pageResources.getString(R.string.i18n_pages_thu),
                        pageResources.getString(R.string.i18n_pages_fri),
                        pageResources.getString(R.string.i18n_pages_sat),
                        pageResources.getString(R.string.i18n_pages_sun),
                    )
                    (1..7).forEach { day ->
                        LiquidGlassChip(
                            label = pageResources.getString(R.string.i18n_pages_label, dayNames[day - 1]),
                            selected = vm.ruleDaysOfWeek.contains(day),
                            onClick = {
                                vm.ruleDaysOfWeek = if (vm.ruleDaysOfWeek.contains(day)) {
                                    vm.ruleDaysOfWeek - day
                                } else {
                                    (vm.ruleDaysOfWeek + day).sorted()
                                }
                            },
                            enabled = !isLocked,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // 5. Required allowed usage duration (for BOTH allow mode and block mode)
                Text(
                    text = pageResources.getString(R.string.app_blocker_allowed_duration_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = pageResources.getString(R.string.app_blocker_allowed_duration_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (vm.editingRuleHadNoDurationLimit) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = pageResources.getString(R.string.app_blocker_allowed_duration_legacy_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                val presets = listOf(
                    15 to pageResources.getString(R.string.app_blocker_duration_preset_min, 15),
                    30 to pageResources.getString(R.string.app_blocker_duration_preset_min, 30),
                    45 to pageResources.getString(R.string.app_blocker_duration_preset_min, 45),
                    60 to pageResources.getString(R.string.app_blocker_duration_preset_hour, 1),
                    90 to pageResources.getString(R.string.app_blocker_duration_preset_hour_half),
                    120 to pageResources.getString(R.string.app_blocker_duration_preset_hour, 2),
                    180 to pageResources.getString(R.string.app_blocker_duration_preset_hour, 3),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.forEach { (minutes, label) ->
                        LiquidGlassChip(
                            label = label,
                            selected = vm.ruleAllowedDurationMinutes == minutes && customMinutesText == minutes.toString(),
                            onClick = {
                                vm.ruleAllowedDurationMinutes = minutes
                                customMinutesText = minutes.toString()
                            },
                            enabled = !isLocked,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                LiquidGlassTextField(
                    value = customMinutesText,
                    onValueChange = { raw ->
                        val digits = raw.filter(Char::isDigit).take(4)
                        customMinutesText = digits
                        vm.ruleAllowedDurationMinutes = digits.toIntOrNull() ?: 0
                    },
                    label = { Text(pageResources.getString(R.string.app_blocker_allowed_duration_custom_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !isLocked,
                    isError = !durationValid,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!durationValid) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = pageResources.getString(R.string.app_blocker_allowed_duration_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                // Live natural-language rule preview
                if (durationValid) {
                    val validMinutes = parsedMinutes
                    Spacer(modifier = Modifier.height(12.dp))
                    OverlayInsetPanel(padding = 12.dp) {
                        val rangeLabel = "${vm.ruleStartTime}–${vm.ruleEndTime}"
                        val daysLabel = formatWeekdays(vm.ruleDaysOfWeek)
                        val durationLabel = AppBlockerAnalyticsPresentation.formatMinutes(pageResources, validMinutes)
                        Text(
                            text = if (vm.ruleIsAllowMode) {
                                pageResources.getString(
                                    R.string.app_blocker_rule_preview_allow,
                                    rangeLabel,
                                    daysLabel,
                                    durationLabel,
                                    vm.ruleEndTime,
                                )
                            } else {
                                pageResources.getString(
                                    R.string.app_blocker_rule_preview_block,
                                    rangeLabel,
                                    daysLabel,
                                    durationLabel,
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 6. Intercept message
                LiquidGlassTextField(
                    value = vm.ruleInterceptMessage,
                    onValueChange = { vm.ruleInterceptMessage = it },
                    label = { Text(pageResources.getString(R.string.i18n_pages_blocking_message)) },
                    placeholder = { Text(pageResources.getString(R.string.i18n_pages_does_this_really_matter)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !isLocked,
                )

                Spacer(modifier = Modifier.height(22.dp))

                if (!isLocked) {
                    LiquidGlassButton(
                        onClick = onSave,
                        enabled = durationValid,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_save))
                    }
                } else {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_ok))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            currentApps = if (vm.ruleTargetId.isBlank()) emptyList() else listOf(vm.ruleTargetId),
            onDismiss = { showAppPicker = false },
            onConfirm = { selected ->
                vm.ruleTargetId = selected.firstOrNull() ?: ""
                showAppPicker = false
            },
            singleSelect = true,
        )
    }

    if (showTemplateDialog) {
        TemplatePickerDialog(
            onDismiss = { showTemplateDialog = false },
            onSelect = { template ->
                vm.applyTemplate(template)
                showTemplateDialog = false
            },
        )
    }
}
