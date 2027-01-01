package io.github.wskeei.swipegap.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassLayoutPolicy
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.home.AppBlockerAnalyticsRoute
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy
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
    val todayUsage by vm.todayUsageFlow.collectAsState()
    val todayUsageByTarget = remember(todayUsage) {
        todayUsage?.allItems.orEmpty().associate { (it.targetType to it.targetId) to it.currentMs }
    }
    val appInfoMap by appInfoMapFlow.collectAsState()

    var activeTab by rememberSaveable { mutableStateOf(AppBlockerTab.Groups) }
    var showGlobalLockSheet by remember { mutableStateOf(false) }
    var showGroupLockSheet by remember { mutableStateOf(false) }
    var showRuleLockSheet by remember { mutableStateOf(false) }
    var lockTargetGroup by remember { mutableStateOf<AppGroup?>(null) }
    var lockTargetRule by remember { mutableStateOf<BlockTimeRule?>(null) }

    val nowEpochMs = rememberPeriodicEpochMillis(30_000L)
    val isGloballyLocked = globalLock?.let { it.isLocked && it.lockEndTime > nowEpochMs } == true
    val activeOverrideRuleIds = remember(activeOverrides) {
        activeOverrides.mapTo(mutableSetOf()) { it.ruleId }
    }
    val todayTotalMs = todayUsage?.totalUsageMs ?: 0L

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
                        nowEpochMs = nowEpochMs,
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
                                    enabled = true,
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
                                    enabled = true,
                                    onAction = {
                                        vm.resetGroupForm()
                                        vm.showGroupEditor = true
                                    },
                                )
                            }
                        }
                    } else {
                        items(allGroups, contentType = { "allGroups" }, key = { "group_${it.id}" }) { group ->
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
                                    enabled = true,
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
                                    enabled = true,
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
                            item(key = "app_$packageName", contentType = "app_rules") {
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
        val isLocked = vm.editingGroup?.let { edited ->
            val current = allGroups.find { it.id == edited.id } ?: edited
            !AppBlockerEditorPolicy.canToggleGroup(current, isGloballyLocked, allRules.any {
                it.targetType == BlockTimeRule.TARGET_TYPE_GROUP &&
                    it.targetId == current.id.toString() && it.isCurrentlyLocked
            })
        } == true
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
        val isLocked = !canWriteBlocker(vm.editingRule == null, isGloballyLocked) ||
            vm.editingRule?.isCurrentlyLocked == true || targetIsLocked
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
