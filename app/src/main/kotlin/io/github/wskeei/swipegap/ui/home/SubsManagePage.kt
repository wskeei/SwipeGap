package io.github.wskeei.swipegap.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.AppRulePreset
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.store.switchStoreEnableMatch
import io.github.wskeei.swipegap.ui.SlowGroupRoute
import io.github.wskeei.swipegap.ui.UpsertRuleGroupRoute
import io.github.wskeei.swipegap.ui.component.BuiltInPresetsSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassActionCluster
import io.github.wskeei.swipegap.ui.component.LiquidGlassDropdownMenu
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassPullToRefreshBox
import io.github.wskeei.swipegap.ui.component.LiquidGlassSectionHeader
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.RotatingLoadingIcon
import io.github.wskeei.swipegap.ui.component.ScaffoldDialog
import io.github.wskeei.swipegap.ui.component.SubsItemCard
import io.github.wskeei.swipegap.ui.component.TextMenu
import io.github.wskeei.swipegap.ui.component.TextSwitch
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.rememberProtectedSubscriptions
import io.github.wskeei.swipegap.ui.component.usePinnedScrollBehaviorState
import io.github.wskeei.swipegap.ui.component.waitResult
import io.github.wskeei.swipegap.ui.rememberPauseControls
import io.github.wskeei.swipegap.ui.share.ListPlaceholder
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.AutoReenableDisableGuard
import io.github.wskeei.swipegap.util.FocusLockUtils
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import io.github.wskeei.swipegap.util.ProjectLinks
import io.github.wskeei.swipegap.util.UpdateTimeOption
import io.github.wskeei.swipegap.util.checkSubsUpdate
import io.github.wskeei.swipegap.util.deleteSubscription
import io.github.wskeei.swipegap.util.findOption
import io.github.wskeei.swipegap.util.getUpDownTransform
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.mapState
import io.github.wskeei.swipegap.util.ruleSummaryFlow
import io.github.wskeei.swipegap.util.subsItemsFlow
import io.github.wskeei.swipegap.util.subsMapFlow
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.updateSubsMutex
import io.github.wskeei.swipegap.util.usedSubsEntriesFlow
import kotlinx.coroutines.flow.update
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun useSubsManagePage(): ScaffoldExt {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current

    val vm = viewModel<HomeVm>()
    val subItems by subsItemsFlow.collectAsState()
    val subsIdToRaw by subsMapFlow.collectAsState()
    val allConstraints by FocusLockUtils.allConstraintsFlow.collectAsState()
    val allRuleUsageRequests by remember {
        DbSet.ruleUsageRequestConfigDao.queryAll()
    }.collectAsState(initial = emptyList())

    var orderSubItems by remember {
        mutableStateOf(subItems)
    }
    LaunchedEffect(subItems) {
        orderSubItems = subItems
    }

    val refreshing by updateSubsMutex.state.collectAsState()
    val pullToRefreshState = rememberPullToRefreshState()
    var isManageMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<Long>()) }

    LaunchedEffect(key1 = isManageMode) {
        if (!isManageMode && selectedIds.isNotEmpty()) {
            selectedIds = emptySet()
        }
    }
    BackHandler(isManageMode) {
        isManageMode = false
    }
    LaunchedEffect(key1 = subItems.size) {
        if (subItems.size <= 1) {
            isManageMode = false
        }
    }

    var showSettingsDlg by remember { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showBuiltInPresetsSheet by remember { mutableStateOf(false) }

    val installedPresetCount = remember(subsIdToRaw[LOCAL_SUBS_ID]) {
        val localRaw = subsIdToRaw[LOCAL_SUBS_ID] ?: return@remember 0
        AppRulePreset.entries.count { preset ->
            localRaw.apps.any { app ->
                app.id == preset.appId && app.groups.any(preset::isPreset)
            }
        }
    }

    if (showSettingsDlg) {
        ScaffoldDialog(
            onClose = { showSettingsDlg = false },
            title = homeResources.getString(R.string.i18n_home_subscription_settings),
            content = {
                val store by storeFlow.collectAsState()
                TextSwitch(
                    title = homeResources.getString(R.string.i18n_home_rule_matching),
                    subtitle = homeResources.getString(R.string.pause_subs_rule_matching_subtitle),
                    checked = store.enableMatch,
                    onCheckedChange = throttle<Boolean> { switchStoreEnableMatch() },
                )
                TextMenu(
                    title = homeResources.getString(R.string.i18n_home_update_subscriptions),
                    option = UpdateTimeOption.objects.findOption(store.updateSubsInterval),
                ) {
                    storeFlow.update { s -> s.copy(updateSubsInterval = it.value) }
                }
                TextSwitch(
                    title = homeResources.getString(R.string.i18n_home_battery_warning),
                    subtitle = homeResources.getString(R.string.i18n_home_ask_before_enabling_multiple_subscriptions),
                    checked = store.subsPowerWarn,
                    onCheckedChange = throttle<Boolean> {
                        storeFlow.update { s -> s.copy(subsPowerWarn = it) }
                    },
                )
            },
        )
    }

    if (showAddSheet) {
        AddRuleOrSubscriptionSheet(
            installedPresetCount = installedPresetCount,
            totalPresetCount = AppRulePreset.entries.size,
            onDismissRequest = { showAddSheet = false },
            onSelectBuiltInPresets = {
                showAddSheet = false
                showBuiltInPresetsSheet = true
            },
            onSelectRemoteLink = {
                showAddSheet = false
                if (updateSubsMutex.mutex.isLocked) {
                    toast(homeResources.getString(R.string.i18n_home_refreshing_subscriptions_try_again_shortly_alt))
                } else {
                    mainVm.viewModelScope.launchTry {
                        val url = mainVm.inputSubsLinkOption.getResult() ?: return@launchTry
                        mainVm.addOrModifySubs(url)
                    }
                }
            },
            onSelectNewAppRule = {
                showAddSheet = false
                mainVm.navigatePage(
                    UpsertRuleGroupRoute(
                        subsId = LOCAL_SUBS_ID,
                        groupKey = null,
                        appId = "",
                        forward = true,
                    ),
                )
            },
            onSelectNewGlobalRule = {
                showAddSheet = false
                mainVm.navigatePage(
                    UpsertRuleGroupRoute(
                        subsId = LOCAL_SUBS_ID,
                        groupKey = null,
                        appId = null,
                        forward = true,
                    ),
                )
            },
        )
    }

    if (showBuiltInPresetsSheet) {
        BuiltInPresetsSheet(
            onDismissRequest = { showBuiltInPresetsSheet = false },
        )
    }

    val scrollKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, lazyListState) = usePinnedScrollBehaviorState(scrollKey)
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val largeTitleCollapse by rememberHomeTitleCollapse { rangePx ->
        if (lazyListState.firstVisibleItemIndex > 0) rangePx else lazyListState.firstVisibleItemScrollOffset.toFloat()
    }
    LaunchedEffect(null) {
        mainVm.resetPageScrollEvent.collect {
            if (it == BottomNavItem.SubsManage) {
                scrollKey.intValue++
            }
        }
    }

    val lockedIds by rememberProtectedSubscriptions()

    return ScaffoldExt(
        navItem = BottomNavItem.SubsManage,
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            val view = LocalView.current
            LaunchedEffect(isManageMode) {
                if (isManageMode) {
                    LiquidGlassHaptics.confirm(view)
                }
            }
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                inlineTitleAlpha = { if (isManageMode) 1f else largeTitleCollapse },
                navigationIcon = {
                    AnimatedContent(
                        targetState = isManageMode,
                        transitionSpec = {
                            if (reduceMotion) {
                                fadeIn(LiquidGlassMotion.colorTween(true)) togetherWith
                                    fadeOut(LiquidGlassMotion.colorTween(true))
                            } else {
                                (fadeIn(LiquidGlassMotion.colorTween(false, 160)) +
                                    scaleIn(
                                        initialScale = 0.85f,
                                        animationSpec = LiquidGlassMotion.snappySpring(false),
                                    )) togetherWith fadeOut(LiquidGlassMotion.colorTween(false, 120))
                            }
                        },
                        label = "subs_nav_morph",
                    ) { managing ->
                        if (managing) {
                            PerfIconButton(
                                imageVector = PerfIcon.Close,
                                contentDescription = homeResources.getString(R.string.i18n_home_clear_selection),
                                onClick = { isManageMode = false },
                            )
                        }
                    }
                },
                title = {
                    AnimatedContent(
                        targetState = isManageMode to selectedIds.size,
                        transitionSpec = {
                            fadeIn(LiquidGlassMotion.colorTween(reduceMotion, 160)) togetherWith
                                fadeOut(LiquidGlassMotion.colorTween(reduceMotion, 120))
                        },
                        label = "subs_title_morph",
                    ) { (managing, count) ->
                        if (managing) {
                            Text(
                                text = if (count > 0) {
                                    homeResources.getString(R.string.i18n_home_selected_alt_alt, count.toString())
                                } else {
                                    homeResources.getString(R.string.pause_subs_manage_title)
                                },
                            )
                        } else {
                            Text(text = BottomNavItem.SubsManage.label)
                        }
                    }
                },
                actions = {
                    var manageMenuExpanded by remember { mutableStateOf(false) }
                    AnimatedContent(
                        targetState = isManageMode,
                        transitionSpec = { getUpDownTransform() },
                        contentAlignment = Alignment.TopEnd,
                        label = "subs_actions_morph",
                    ) { managing ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (managing) {
                                val canDeleteIds = PauseSubscriptionPolicy.deletableSelection(selectedIds, lockedIds)
                                if (canDeleteIds.isNotEmpty()) {
                                    val text = homeResources.getString(
                                        R.string.i18n_home_delete_the_selected_subscriptions,
                                        canDeleteIds.size.toString(),
                                    ).let { s ->
                                        if (canDeleteIds.size < selectedIds.size) {
                                            s + "\n\n" + homeResources.getString(R.string.pause_protected_subscriptions_kept)
                                        } else {
                                            s
                                        }
                                    }
                                    PerfIconButton(
                                        imageVector = PerfIcon.Delete,
                                        contentDescription = homeResources.getString(R.string.i18n_home_delete_selected_subscriptions),
                                        onClick = vm.viewModelScope.launchAsFn {
                                            mainVm.dialogFlow.waitResult(
                                                title = homeResources.getString(R.string.i18n_home_delete_subscriptions),
                                                text = text,
                                                error = true,
                                            )
                                            deleteSubscription(*canDeleteIds.toLongArray())
                                            selectedIds = selectedIds - canDeleteIds
                                        },
                                    )
                                }
                                PerfIconButton(
                                    imageVector = PerfIcon.MoreVert,
                                    contentDescription = homeResources.getString(R.string.i18n_home_more_actions),
                                    onClick = { manageMenuExpanded = true },
                                )
                                Box(modifier = Modifier.wrapContentSize(Alignment.TopStart)) {
                                    LiquidGlassDropdownMenu(
                                        expanded = manageMenuExpanded,
                                        onDismissRequest = { manageMenuExpanded = false },
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(homeResources.getString(R.string.i18n_home_select_all)) },
                                            onClick = {
                                                manageMenuExpanded = false
                                                selectedIds = subItems
                                                    .filter { PauseSubscriptionPolicy.canSelectForDeletion(it.id, lockedIds) }
                                                    .map { it.id }
                                                    .toSet()
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(homeResources.getString(R.string.i18n_home_invert_selection)) },
                                            onClick = {
                                                manageMenuExpanded = false
                                                val deletableAll = subItems
                                                    .filter { PauseSubscriptionPolicy.canSelectForDeletion(it.id, lockedIds) }
                                                    .map { it.id }
                                                    .toSet()
                                                selectedIds = deletableAll - selectedIds
                                            },
                                        )
                                    }
                                }
                            } else {
                                LiquidGlassActionCluster {
                                    if (refreshing) {
                                        Box(
                                            modifier = Modifier.size(40.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            RotatingLoadingIcon(loading = true)
                                        }
                                    } else {
                                        PerfIconButton(
                                            imageVector = PerfIcon.Autorenew,
                                            contentDescription = homeResources.getString(R.string.pause_subs_check_update_now),
                                            onClick = throttle { checkSubsUpdate(true) },
                                        )
                                    }
                                    PerfIconButton(
                                        imageVector = PerfIcon.Add,
                                        contentDescription = homeResources.getString(R.string.pause_add_rule_or_subs_title),
                                        onClickLabel = homeResources.getString(R.string.pause_add_rule_or_subs_title),
                                        onClick = { showAddSheet = true },
                                    )
                                }
                            }
                        }
                    }
                },
            )
        },
    ) { contentPadding ->
        val pauseControls = rememberPauseControls()
        val scope = rememberCoroutineScope()
        val enableMatch by remember {
            storeFlow.mapState(scope) { s -> s.enableMatch }
        }.collectAsState()
        val ruleSummary by ruleSummaryFlow.collectAsState()

        val reorderableLazyColumnState =
            rememberReorderableLazyListState(lazyListState) { from, to ->
                // Only subscription rows carry Long keys. Ignore section headers and feature cards.
                val fromId = from.key as? Long ?: return@rememberReorderableLazyListState
                val toId = to.key as? Long ?: return@rememberReorderableLazyListState
                val fromIdx = orderSubItems.indexOfFirst { it.id == fromId }
                val toIdx = orderSubItems.indexOfFirst { it.id == toId }
                if (fromIdx !in orderSubItems.indices || toIdx !in orderSubItems.indices) {
                    return@rememberReorderableLazyListState
                }
                orderSubItems = orderSubItems.toMutableList().apply {
                    add(toIdx, removeAt(fromIdx))
                    forEachIndexed { index, subsItem ->
                        if (subsItem.order != index) {
                            this[index] = subsItem.copy(order = index)
                        }
                    }
                }
            }

        LiquidGlassPullToRefreshBox(
            modifier = Modifier.padding(top = contentPadding.calculateTopPadding()),
            state = pullToRefreshState,
            isRefreshing = refreshing,
            onRefresh = { checkSubsUpdate(true) },
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier
                        .liquidGlassContentWidth()
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp),
                ) {
                    item(key = "large_title", contentType = "large_title") {
                        LiquidGlassLargeTitle(
                            title = BottomNavItem.SubsManage.label,
                            collapseFraction = { if (isManageMode) 1f else largeTitleCollapse },
                            modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                        )
                    }
                    item(key = "pause_intro") {
                        Text(
                            text = homeResources.getString(R.string.pause_hub_description),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = itemHorizontalPadding, vertical = 8.dp),
                        )
                    }
                    pauseControls.primary(this)

                    // Redesigned Subscriptions Section Header with explicit Manage & Settings actions
                    item(key = "subscriptions_heading") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = itemHorizontalPadding + 4.dp,
                                    end = itemHorizontalPadding,
                                    top = 14.dp,
                                    bottom = 6.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = homeResources.getString(R.string.pause_subs_section_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                if (orderSubItems.size > 1) {
                                    TextButton(
                                        onClick = { isManageMode = !isManageMode },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = if (isManageMode) {
                                                homeResources.getString(R.string.pause_subs_manage_done)
                                            } else {
                                                homeResources.getString(R.string.pause_subs_manage_action)
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                                if (!isManageMode) {
                                    TextButton(
                                        onClick = { showSettingsDlg = true },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = homeResources.getString(R.string.i18n_pages_settings),
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Conditional inline health banners (hidden when everything is healthy)
                    if (!enableMatch) {
                        item(key = "match_paused_banner") {
                            SubscriptionInlineStatusBanner(
                                icon = PerfIcon.WarningAmber,
                                title = homeResources.getString(R.string.pause_subs_matching_paused_title),
                                subtitle = homeResources.getString(R.string.pause_subs_matching_paused_subtitle),
                                actionLabel = homeResources.getString(R.string.pause_subs_matching_resume),
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                iconColor = MaterialTheme.colorScheme.error,
                                onActionClick = throttle { switchStoreEnableMatch() },
                            )
                        }
                    }

                    if (ruleSummary.slowGroupCount > 0) {
                        item(key = "slow_rules_banner") {
                            SubscriptionInlineStatusBanner(
                                icon = PerfIcon.Eco,
                                title = homeResources.getString(
                                    R.string.pause_subs_slow_rules_banner_title,
                                    ruleSummary.slowGroupCount,
                                ),
                                subtitle = homeResources.getString(R.string.pause_subs_slow_rules_banner_subtitle),
                                actionLabel = homeResources.getString(R.string.i18n_home_view_list),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                iconColor = MaterialTheme.colorScheme.secondary,
                                onActionClick = throttle { mainVm.navigatePage(SlowGroupRoute) },
                            )
                        }
                    }

                    if (isManageMode) {
                        item(key = "manage_hint") {
                            Text(
                                text = homeResources.getString(R.string.pause_subs_manage_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(
                                    horizontal = itemHorizontalPadding + 4.dp,
                                    vertical = 4.dp,
                                ),
                            )
                        }
                    }

                    itemsIndexed(orderSubItems, { _, subItem -> subItem.id }) { index, subItem ->
                        val canDrag = isManageMode && !refreshing && orderSubItems.size > 1
                        val isLocked = subItem.id in lockedIds
                        val canDelete = PauseSubscriptionPolicy.canSelectForDeletion(subItem.id, lockedIds)
                        val protectionSummary = remember(subItem.id, allConstraints, allRuleUsageRequests, lockedIds) {
                            PauseSubscriptionPolicy.evaluateProtectionSummary(
                                subsId = subItem.id,
                                constraints = allConstraints,
                                usageRequests = allRuleUsageRequests,
                                now = System.currentTimeMillis(),
                            )
                        }
                        ReorderableItem(
                            state = reorderableLazyColumnState,
                            key = subItem.id,
                            enabled = canDrag,
                        ) {
                            val interactionSource = remember { MutableInteractionSource() }
                            SubsItemCard(
                                interactionSource = interactionSource,
                                subsItem = subItem,
                                subscription = subsIdToRaw[subItem.id],
                                index = index + 1,
                                isSelectedMode = isManageMode,
                                isSelected = selectedIds.contains(subItem.id),
                                isLocked = isLocked,
                                canDelete = canDelete,
                                protectionSummary = protectionSummary,
                                dragHandleModifier = Modifier.draggableHandle(
                                    enabled = canDrag,
                                    interactionSource = interactionSource,
                                    onDragStopped = {
                                        val changeItems = orderSubItems.filter { newItem ->
                                            subItems.find { oldItem -> oldItem.id == newItem.id }?.order != newItem.order
                                        }
                                        if (changeItems.isNotEmpty()) {
                                            vm.viewModelScope.launchTry {
                                                DbSet.subsItemDao.batchUpdateOrder(changeItems)
                                            }
                                        }
                                    },
                                ),
                                onCheckedChange = mainVm.viewModelScope.launchAsFn { checked ->
                                    if (checked && storeFlow.value.subsPowerWarn && !subItem.isLocal && usedSubsEntriesFlow.value.any { !it.subsItem.isLocal }) {
                                        mainVm.dialogFlow.waitResult(
                                            title = homeResources.getString(R.string.i18n_home_battery_warning),
                                            textContent = {
                                                Column {
                                                    Text(text = homeResources.getString(R.string.i18n_home_multiple_remote_subscriptions_may_run_duplicate_rules))
                                                    Text(
                                                        text = homeResources.getString(R.string.i18n_home_read_about_battery_use),
                                                        modifier = Modifier.clickable(onClick = throttle {
                                                            mainVm.dialogFlow.value = null
                                                            mainVm.openUrl(ProjectLinks.PERFORMANCE)
                                                        }),
                                                        textDecoration = TextDecoration.Underline,
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                            },
                                            confirmText = homeResources.getString(R.string.i18n_home_enable_anyway),
                                            error = true,
                                        )
                                    }
                                    if (checked) {
                                        DbSet.subsItemDao.updateEnable(subItem.id, true)
                                    } else {
                                        // Recheck after the gesture. A newly locked child must stay active,
                                        // and a stale or denied request must not consume the daily allowance.
                                        val warning = DbSet.withTransaction {
                                            if (!DbSet.subsItemDao.canTurnOff(subItem.id, System.currentTimeMillis())) {
                                                return@withTransaction homeResources.getString(R.string.pause_cannot_turn_off)
                                            }
                                            val attempt = AutoReenableDisableGuard.tryConsumeForDisable()
                                            if (!attempt.allowed) {
                                                return@withTransaction homeResources.getString(
                                                    R.string.i18n_home_daily_disable_limit_reached_it_resets_at,
                                                    attempt.limit.toString(),
                                                )
                                            }
                                            DbSet.subsItemDao.updateEnable(subItem.id, false)
                                            null
                                        }
                                        if (warning != null) toast(warning)
                                    }
                                },
                                onSelectedChange = {
                                    if (canDelete) {
                                        selectedIds = if (selectedIds.contains(subItem.id)) {
                                            selectedIds - subItem.id
                                        } else {
                                            selectedIds + subItem.id
                                        }
                                    }
                                },
                            )
                        }
                    }

                    if (!isManageMode) {
                        item(key = "add_rule_or_subs_cta") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = itemHorizontalPadding, vertical = 6.dp),
                            ) {
                                LiquidGlassTonalButton(
                                    onClick = { showAddSheet = true },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    PerfIcon(
                                        imageVector = PerfIcon.Add,
                                        modifier = Modifier.size(18.dp),
                                        contentDescription = null,
                                    )
                                    Text(text = homeResources.getString(R.string.pause_add_rule_or_subs_title))
                                }
                            }
                        }
                    }

                    item(key = "protection_heading") {
                        LiquidGlassSectionHeader(title = homeResources.getString(R.string.i18n_home_locks_and_protection))
                    }
                    pauseControls.other(this)
                    item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                        Spacer(modifier = Modifier.height(EmptyHeight))
                    }
                }
            }
        }
    }
}

@Composable
private fun SubscriptionInlineStatusBanner(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    containerColor: Color,
    contentColor: Color,
    iconColor: Color,
    onActionClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = itemHorizontalPadding, vertical = 4.dp)
            .clip(LiquidGlassShapes.Tile)
            .background(containerColor)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PerfIcon(
            imageVector = icon,
            tint = iconColor,
            modifier = Modifier.size(20.dp),
            contentDescription = null,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.85f),
            )
        }
        TextButton(onClick = onActionClick) {
            Text(text = actionLabel, color = iconColor, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddRuleOrSubscriptionSheet(
    installedPresetCount: Int,
    totalPresetCount: Int,
    onDismissRequest: () -> Unit,
    onSelectBuiltInPresets: () -> Unit,
    onSelectRemoteLink: () -> Unit,
    onSelectNewAppRule: () -> Unit,
    onSelectNewGlobalRule: () -> Unit,
) {
    val resources = LocalResources.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = resources.getString(R.string.pause_add_rule_or_subs_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = resources.getString(R.string.pause_add_rule_or_subs_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            LiquidGlassGroupedCard {
                AddActionOptionRow(
                    icon = PerfIcon.Apps,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = resources.getString(R.string.pause_add_builtin_presets_title),
                    subtitle = resources.getString(
                        R.string.pause_add_builtin_presets_subtitle,
                        installedPresetCount,
                        totalPresetCount,
                    ),
                    onClick = onSelectBuiltInPresets,
                )
                LiquidGlassInsetDivider(startIndent = 64.dp)
                AddActionOptionRow(
                    icon = PerfIcon.Subscriptions,
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    title = resources.getString(R.string.pause_add_remote_subs_title),
                    subtitle = resources.getString(R.string.pause_add_remote_subs_subtitle),
                    onClick = onSelectRemoteLink,
                )
                LiquidGlassInsetDivider(startIndent = 64.dp)
                AddActionOptionRow(
                    icon = PerfIcon.Add,
                    iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    title = resources.getString(R.string.i18n_home_add_app_rule),
                    subtitle = resources.getString(R.string.pause_add_app_rule_subtitle),
                    onClick = onSelectNewAppRule,
                )
                LiquidGlassInsetDivider(startIndent = 64.dp)
                AddActionOptionRow(
                    icon = PerfIcon.Layers,
                    iconBg = MaterialTheme.colorScheme.surfaceContainerHighest,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = resources.getString(R.string.i18n_home_add_global_rule),
                    subtitle = resources.getString(R.string.pause_add_global_rule_subtitle),
                    onClick = onSelectNewGlobalRule,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AddActionOptionRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            PerfIcon(
                imageVector = icon,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
                contentDescription = null,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp),
            contentDescription = null,
        )
    }
}
