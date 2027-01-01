package io.github.wskeei.swipegap.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UrlRuleGroup
import io.github.wskeei.swipegap.data.UrlTimeRule
import io.github.wskeei.swipegap.ui.component.LiquidGlassActionCluster
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassLayoutPolicy
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSectionHeader
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import kotlinx.serialization.Serializable

@OptIn(ExperimentalMaterial3Api::class)
@Serializable
data object UrlBlockRoute : NavKey

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UrlBlockPage() {
    val pageResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<UrlBlockVm>()
    val tones = rememberUrlRulesTonePalette()

    val allGroups by vm.allGroupsFlow.collectAsState()
    val allUrlRules by vm.allUrlRulesFlow.collectAsState()
    val allTimeRules by vm.allTimeRulesFlow.collectAsState()
    val globalLock by vm.globalLockFlow.collectAsState()
    val browsers by vm.browsersFlow.collectAsState()
    val nowEpochMs = rememberPeriodicEpochMillis(30_000L)
    val isGloballyLocked = globalLock?.let { it.isLocked && it.lockEndTime > nowEpochMs } == true
    val access = remember(isGloballyLocked, allGroups, allUrlRules, allTimeRules, nowEpochMs) {
        UrlEditPolicy(isGloballyLocked, allGroups, allUrlRules, allTimeRules, nowEpochMs)
    }

    var expandedGroupIds by rememberSaveable(
        stateSaver = listSaver<Set<Long>, Long>(
            save = { it.toList() },
            restore = { it.toSet() },
        ),
    ) {
        mutableStateOf(emptySet())
    }

    var showGlobalLockSheet by remember { mutableStateOf(false) }
    var showGroupLockSheet by remember { mutableStateOf(false) }
    var showTimeRuleLockSheet by remember { mutableStateOf(false) }
    var showUrlRuleLockSheet by remember { mutableStateOf(false) }

    var lockTargetGroup by remember { mutableStateOf<UrlRuleGroup?>(null) }
    var lockTargetTimeRule by remember { mutableStateOf<UrlTimeRule?>(null) }
    var lockTargetUrlRule by remember { mutableStateOf<UrlBlockRule?>(null) }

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

    val standaloneRules = access.children(0L)
    val isCompletelyEmpty = allGroups.isEmpty() && standaloneRules.isEmpty()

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
                title = { Text(text = pageResources.getString(R.string.i18n_pages_url_blocking)) },
                actions = {
                    LiquidGlassActionCluster {
                        PerfIconButton(
                            imageVector = PerfIcon.Apps,
                            contentDescription = pageResources.getString(R.string.i18n_pages_browser_compatibility),
                            onClick = { vm.showBrowserList = true },
                        )
                        PerfIconButton(
                            imageVector = PerfIcon.Lock,
                            contentDescription = pageResources.getString(
                                if (isGloballyLocked) R.string.i18n_pages_extend_global_lock
                                else R.string.i18n_pages_global_lock,
                            ),
                            colors = IconButtonDefaults.iconButtonColors(
                                contentColor = if (isGloballyLocked) {
                                    tones.redInk
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            ),
                            onClick = { showGlobalLockSheet = true },
                        )
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 40.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "large_title") {
                BlockerCenteredSlot {
                    LiquidGlassLargeTitle(
                        title = pageResources.getString(R.string.i18n_pages_url_blocking),
                        collapseFraction = { largeTitleCollapse },
                    )
                }
            }

            item(key = "hero_summary") {
                BlockerCenteredSlot {
                    UrlBlockerHeroCard(
                        enabledGroupCount = allGroups.count { it.enabled },
                        totalGroupCount = allGroups.size,
                        enabledUrlCount = allUrlRules.count { it.enabled },
                        totalUrlCount = allUrlRules.size,
                        enabledBrowserCount = browsers.count { it.enabled },
                        totalBrowserCount = browsers.size,
                        globalLock = globalLock,
                        nowEpochMs = nowEpochMs,
                        onOpenBrowsers = { vm.showBrowserList = true },
                        onOpenGlobalLock = { showGlobalLockSheet = true },
                    )
                }
            }

            if (isCompletelyEmpty) {
                item(key = "empty_state") {
                    BlockerCenteredSlot {
                        UrlBlockerEmptyCard(
                            onAddUrl = {
                                vm.resetUrlForm()
                                vm.showUrlEditor = true
                            },
                            onCreateGroup = {
                                vm.resetGroupForm()
                                vm.showGroupEditor = true
                            },
                        )
                    }
                }
            } else {
                // ================== 规则组 ==================
                item(key = "groups_header") {
                    UrlSectionHeaderRow(
                        title = pageResources.getString(R.string.i18n_pages_rule_groups, allGroups.size.toString()),
                        actionLabel = pageResources.getString(R.string.url_rules_new_group),
                        onAction = {
                            vm.resetGroupForm()
                            vm.showGroupEditor = true
                        },
                    )
                }

                if (allGroups.isEmpty()) {
                    item(key = "no_groups") {
                        BlockerCenteredSlot {
                            LiquidGlassGroupedCard {
                                Text(
                                    text = pageResources.getString(R.string.url_rules_no_groups_inline),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    }
                } else {
                    items(allGroups, contentType = { "allGroups" }, key = { "group_${it.id}" }) { group ->
                        val isExpanded = group.id in expandedGroupIds
                        BlockerCenteredSlot {
                            UrlGroupCard(
                                group = group,
                                rules = access.timesFor(UrlTimeRule.TARGET_TYPE_GROUP, group.id),
                                urlRules = access.children(group.id),
                                expanded = isExpanded,
                                nowEpochMs = nowEpochMs,
                                onToggleExpanded = {
                                    expandedGroupIds = if (isExpanded) {
                                        expandedGroupIds - group.id
                                    } else {
                                        expandedGroupIds + group.id
                                    }
                                },
                                onAddOwnTime = vm::addOwnTime,
                                access = access,
                                onToggleEnabled = { vm.toggleGroupEnabled(group) },
                                onEdit = {
                                    vm.loadGroupForEdit(group)
                                    vm.showGroupEditor = true
                                },
                                onDelete = { vm.deleteGroup(group) },
                                onLock = {
                                    lockTargetGroup = group
                                    showGroupLockSheet = true
                                },
                                onAddTimeRule = {
                                    vm.resetTimeRuleForm()
                                    vm.timeRuleTargetType = UrlTimeRule.TARGET_TYPE_GROUP
                                    vm.timeRuleTargetId = group.id
                                    vm.showTimeRuleEditor = true
                                },
                                onTimeRuleEdit = { tr ->
                                    vm.loadTimeRuleForEdit(tr)
                                    vm.showTimeRuleEditor = true
                                },
                                onTimeRuleDelete = { vm.deleteTimeRule(it) },
                                onTimeRuleLock = { tr ->
                                    lockTargetTimeRule = tr
                                    showTimeRuleLockSheet = true
                                },
                                onAddUrlRule = {
                                    vm.resetUrlForm()
                                    vm.urlGroupId = group.id
                                    vm.showUrlEditor = true
                                },
                                onEditUrlRule = { rule ->
                                    vm.loadUrlForEdit(rule)
                                },
                                onDeleteUrlRule = { rule ->
                                    vm.deleteUrlRule(rule)
                                },
                                onLockUrlRule = { rule ->
                                    lockTargetUrlRule = rule
                                    showUrlRuleLockSheet = true
                                },
                            )
                        }
                    }
                }

                // ================== 单独网址规则 ==================
                item(key = "rules_header") {
                    UrlSectionHeaderRow(
                        title = pageResources.getString(R.string.url_rules_standalone_section, standaloneRules.size),
                        actionLabel = pageResources.getString(R.string.url_rules_empty_add_url),
                        onAction = {
                            vm.resetUrlForm()
                            vm.showUrlEditor = true
                        },
                    )
                }

                if (standaloneRules.isEmpty()) {
                    item(key = "no_rules") {
                        BlockerCenteredSlot {
                            LiquidGlassGroupedCard {
                                Text(
                                    text = pageResources.getString(R.string.url_rules_no_standalone_inline),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    }
                } else {
                    items(standaloneRules, contentType = { "standaloneRules" }, key = { "rule_${it.id}" }) { rule ->
                        BlockerCenteredSlot {
                            UrlItemCard(
                                rule = rule,
                                timeRules = access.timesFor(UrlTimeRule.TARGET_TYPE_RULE, rule.id),
                                nowEpochMs = nowEpochMs,
                                access = access,
                                onToggleEnabled = { vm.toggleUrlRuleEnabled(rule) },
                                onEdit = {
                                    vm.loadUrlForEdit(rule)
                                },
                                onDelete = { vm.deleteUrlRule(rule) },
                                onAddTimeRule = { vm.addOwnTime(rule) },
                                onTimeRuleEdit = { tr ->
                                    vm.loadTimeRuleForEdit(tr)
                                    vm.showTimeRuleEditor = true
                                },
                                onTimeRuleDelete = { vm.deleteTimeRule(it) },
                                onTimeRuleLock = { tr ->
                                    lockTargetTimeRule = tr
                                    showTimeRuleLockSheet = true
                                },
                                onLock = {
                                    lockTargetUrlRule = rule
                                    showUrlRuleLockSheet = true
                                },
                            )
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // ================== Editors ==================

    if (vm.showGroupEditor) {
        val sourceError = access.groupError(vm.editingGroup)
        UrlGroupEditorSheet(
            vm = vm,
            sourceError = sourceError,
            onDismiss = { if (!vm.saving) vm.showGroupEditor = false },
            onSave = { vm.saveGroup() },
        )
    }

    if (vm.showUrlEditor) {
        val editingRule = vm.editingUrlRule
        val sourceError = access.ruleError(editingRule, editingRule?.groupId ?: 0L)
        UrlRuleEditorSheet(
            vm = vm,
            allGroups = allGroups,
            access = access,
            sourceError = sourceError,
            onDismiss = { if (!vm.saving) vm.showUrlEditor = false },
            onSave = { vm.saveUrlRule() },
        )
    }

    if (vm.showTimeRuleEditor) {
        val editingTimeRule = vm.editingTimeRule
        val sourceError = access.timeError(editingTimeRule, vm.timeRuleTargetType, vm.timeRuleTargetId)
        TimeRuleEditorSheet(
            vm = vm,
            sourceError = sourceError,
            onDismiss = { if (!vm.saving) vm.showTimeRuleEditor = false },
            onSave = { vm.saveTimeRule() },
        )
    }

    if (vm.showBrowserList) {
        BrowserListSheet(
            locked = isGloballyLocked,
            browsers = browsers,
            onDismiss = { vm.showBrowserList = false },
            onAdd = {
                vm.resetBrowserForm()
                vm.showBrowserEditor = true
            },
            onEdit = { browser ->
                vm.loadBrowserForEdit(browser)
                vm.showBrowserEditor = true
            },
            onDelete = { vm.deleteBrowser(it) },
            onToggle = { vm.toggleBrowserEnabled(it) },
        )
    }

    if (vm.showBrowserEditor) {
        BrowserEditSheet(
            vm = vm,
            onDismiss = { if (!vm.saving) vm.showBrowserEditor = false },
            onSave = { vm.saveBrowser() },
        )
    }

    // ================== Locking Sheets ==================

    if (showGlobalLockSheet) {
        BlockerLockSheet(
            title = if (isGloballyLocked) {
                pageResources.getString(R.string.i18n_pages_extend_global_lock)
            } else {
                pageResources.getString(R.string.i18n_pages_global_lock)
            },
            description = pageResources.getString(R.string.i18n_pages_while_locked_you_can_add_rules),
            currentLockEndTime = if (isGloballyLocked) globalLock?.lockEndTime else null,
            state = vm.lockState,
            onDismiss = { showGlobalLockSheet = false },
            onLock = {
                vm.lockGlobal()
                showGlobalLockSheet = false
            },
        )
    }

    if (showGroupLockSheet && lockTargetGroup != null) {
        BlockerLockSheet(
            title = if (lockTargetGroup!!.isCurrentlyLocked) {
                pageResources.getString(R.string.i18n_pages_extend_lock)
            } else {
                pageResources.getString(R.string.i18n_pages_lock_rule_group)
            },
            description = pageResources.getString(R.string.i18n_pages_while_locked_this_rule_group_cannot),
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

    if (showTimeRuleLockSheet && lockTargetTimeRule != null) {
        BlockerLockSheet(
            title = if (lockTargetTimeRule!!.isCurrentlyLocked) {
                pageResources.getString(R.string.i18n_pages_extend_lock)
            } else {
                pageResources.getString(R.string.i18n_pages_lock_time_rule)
            },
            description = pageResources.getString(R.string.i18n_pages_while_locked_this_time_rule_cannot),
            currentLockEndTime = if (lockTargetTimeRule!!.isCurrentlyLocked) lockTargetTimeRule!!.lockEndTime else null,
            state = vm.lockState,
            onDismiss = {
                showTimeRuleLockSheet = false
                lockTargetTimeRule = null
            },
            onLock = {
                vm.lockTimeRule(lockTargetTimeRule!!)
                showTimeRuleLockSheet = false
                lockTargetTimeRule = null
            },
        )
    }

    if (showUrlRuleLockSheet && lockTargetUrlRule != null) {
        BlockerLockSheet(
            title = if (lockTargetUrlRule!!.isCurrentlyLocked) {
                pageResources.getString(R.string.i18n_pages_extend_lock)
            } else {
                pageResources.getString(R.string.i18n_pages_lock_rule)
            },
            description = pageResources.getString(R.string.i18n_pages_while_locked_this_rule_cannot_be_c9a939),
            currentLockEndTime = if (lockTargetUrlRule!!.isCurrentlyLocked) lockTargetUrlRule!!.lockEndTime else null,
            state = vm.lockState,
            onDismiss = {
                showUrlRuleLockSheet = false
                lockTargetUrlRule = null
            },
            onLock = {
                vm.lockUrlRule(lockTargetUrlRule!!)
                showUrlRuleLockSheet = false
                lockTargetUrlRule = null
            },
        )
    }
}

@Composable
private fun UrlSectionHeaderRow(
    title: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val density = LocalDensity.current
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (density.fontScale > 1.55f) {
            Column(
                modifier = Modifier.liquidGlassContentWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LiquidGlassSectionHeader(
                    title = title,
                    modifier = Modifier.semantics { heading() },
                )
                LiquidGlassTonalButton(
                    onClick = onAction,
                    modifier = Modifier
                        .padding(horizontal = itemHorizontalPadding)
                        .defaultMinSize(minHeight = 44.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(actionLabel)
                }
            }
        } else {
            Row(
                modifier = Modifier.liquidGlassContentWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassSectionHeader(
                    title = title,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                LiquidGlassTonalButton(
                    onClick = onAction,
                    modifier = Modifier
                        .padding(end = itemHorizontalPadding, top = 6.dp)
                        .defaultMinSize(minHeight = 44.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(actionLabel)
                }
            }
        }
    }
}
