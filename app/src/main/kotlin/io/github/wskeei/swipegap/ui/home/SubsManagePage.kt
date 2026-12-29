package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.AppBlockerEngine
import io.github.wskeei.swipegap.a11y.FocusModeEngine
import io.github.wskeei.swipegap.a11y.SleepModeEngine
import io.github.wskeei.swipegap.a11y.UrlBlockerEngine
import io.github.wskeei.swipegap.data.SleepModeConfig
import io.github.wskeei.swipegap.data.SleepModePolicy
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.store.switchStoreEnableMatch
import io.github.wskeei.swipegap.ui.AppBlockerRoute
import io.github.wskeei.swipegap.ui.AppInstallMonitorRoute
import io.github.wskeei.swipegap.ui.FocusLockVm
import io.github.wskeei.swipegap.ui.FocusModeRoute
import io.github.wskeei.swipegap.ui.SlowGroupRoute
import io.github.wskeei.swipegap.ui.SubscriptionInlineStatusBanner
import io.github.wskeei.swipegap.ui.SubscriptionsRoute
import io.github.wskeei.swipegap.ui.UrlBlockRoute
import io.github.wskeei.swipegap.ui.UsageGuardRoute
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassSectionHeader
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningColor
import io.github.wskeei.swipegap.ui.component.rememberProtectedSubscriptions
import io.github.wskeei.swipegap.ui.component.usePinnedScrollBehaviorState
import io.github.wskeei.swipegap.ui.rememberPauseProtectionController
import io.github.wskeei.swipegap.ui.rememberPeriodicEpochMillis
import io.github.wskeei.swipegap.ui.share.ListPlaceholder
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.AccessibilityGuardControlPolicy
import io.github.wskeei.swipegap.util.AutoReenablePolicy
import io.github.wskeei.swipegap.util.format
import io.github.wskeei.swipegap.util.ruleSummaryFlow
import io.github.wskeei.swipegap.util.subsItemsFlow
import io.github.wskeei.swipegap.util.subsLoadErrorsFlow
import io.github.wskeei.swipegap.util.subsRefreshErrorsFlow
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.widget.FocusActionResult
import io.github.wskeei.swipegap.widget.WidgetActionCoordinator
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun useSubsManagePage(): ScaffoldExt {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<HomeVm>()

    val scrollKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, lazyListState) = usePinnedScrollBehaviorState(scrollKey)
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

    return ScaffoldExt(
        navItem = BottomNavItem.SubsManage,
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                inlineTitleAlpha = { largeTitleCollapse },
                title = {
                    Text(text = BottomNavItem.SubsManage.label)
                },
            )
        },
    ) { contentPadding ->
        val settings by storeFlow.collectAsState()
        val protectionController = rememberPauseProtectionController()
        val scope = rememberCoroutineScope()
        val view = LocalView.current

        val activeFocus by vm.activeFocusSummaryFlow.collectAsState()
        val focusRules by FocusModeEngine.allRulesFlow.collectAsState()
        val quickStartCount = remember(focusRules) { focusRules.count { it.isQuickStart && it.enabled } }
        val sleepConfig by SleepModeEngine.configFlow.collectAsState()
        val sleepPalette = rememberSleepPalette()

        val appBlockerRules by AppBlockerEngine.enabledRulesFlow.collectAsState()
        val appBlockerGroups by AppBlockerEngine.enabledGroupsFlow.collectAsState()
        val urlBlockerEnabled by UrlBlockerEngine.enabledFlow.collectAsState()
        val urlRuleGroups by remember { DbSet.urlRuleGroupDao.queryAll() }.collectAsState(initial = emptyList())
        val usageGuardProfiles by remember { DbSet.usageGuardAppProfileDao.queryAll() }.collectAsState(initial = emptyList())
        val usageGuardLock by remember { DbSet.usageGuardLockDao.getLock() }.collectAsState(initial = null)
        val subItems by subsItemsFlow.collectAsState()
        val ruleSummary by ruleSummaryFlow.collectAsState()
        val subsLoadErrors by subsLoadErrorsFlow.collectAsState()
        val subsRefreshErrors by subsRefreshErrorsFlow.collectAsState()
        val lockedSubsIds by rememberProtectedSubscriptions()

        val nowMs = rememberPeriodicEpochMillis(intervalMs = if (activeFocus != null) 1_000L else 30_000L)
        val stackedRituals = LocalDensity.current.fontScale >= 1.3f

        val guardedUsageAppCount = remember(usageGuardProfiles) {
            usageGuardProfiles.count { it.selectedTarget }
        }
        val usageGuardLocked = remember(usageGuardLock, usageGuardProfiles, nowMs) {
            usageGuardLock?.isCurrentlyLocked(nowMs) == true ||
                usageGuardProfiles.any { it.isCurrentlyLocked(nowMs) }
        }
        val appBlockerLocked = remember(appBlockerGroups, appBlockerRules, nowMs) {
            appBlockerGroups.any { it.isLocked && it.lockEndTime > nowMs } ||
                appBlockerRules.any { it.isLocked && it.lockEndTime > nowMs }
        }
        val urlBlockerLocked = remember(urlRuleGroups, nowMs) {
            urlRuleGroups.any { it.isLocked && it.lockEndTime > nowMs }
        }
        val enabledSubsCount = remember(subItems) { subItems.count { it.enable } }
        val enabledRulesCount = ruleSummary.globalGroups.size + ruleSummary.appGroupSize
        val hasSubsIssue = !settings.enableMatch ||
            ruleSummary.slowGroupCount > 0 ||
            subsLoadErrors.isNotEmpty() ||
            subsRefreshErrors.isNotEmpty()

        val autoReenableUiState = remember(
            settings.autoReenableIntervalMinutes,
            settings.autoReenableIntervalChangedAt,
            settings.autoReenableNextEnforceAt,
            settings.autoReenableDailyDisableLimit,
            settings.autoReenableDailyDisableUsed,
            settings.autoReenableDailyDisableDayStartAt,
            nowMs,
        ) {
            FocusLockVm.evaluateAutoReenableUiState(
                intervalMinutes = settings.autoReenableIntervalMinutes,
                lastChangedAt = settings.autoReenableIntervalChangedAt,
                scheduledNextEnforceAt = settings.autoReenableNextEnforceAt,
                dailyDisableLimit = settings.autoReenableDailyDisableLimit,
                dailyDisableUsed = settings.autoReenableDailyDisableUsed,
                dailyDisableDayStartAt = settings.autoReenableDailyDisableDayStartAt,
                now = nowMs,
            )
        }
        val a11ySelfLocked = AccessibilityGuardControlPolicy.isSelfLocked(
            settings.accessibilityGuardLockEndTime,
            protectionController.guardLockNowMs,
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = contentPadding.calculateTopPadding()),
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
                        collapseFraction = { largeTitleCollapse },
                        modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                    )
                }

                // Layer 1: Active Rituals (Focus x Sleep Bento dual cards)
                item(key = "rituals_header") {
                    LiquidGlassSectionHeader(
                        title = homeResources.getString(R.string.pause_section_rituals),
                    )
                }
                item(key = "rituals_bento") {
                    val focusCard: @Composable (Modifier) -> Unit = { cardModifier ->
                        FocusRitualBentoCard(
                            activeFocus = activeFocus,
                            quickStartCount = quickStartCount,
                            nowMs = nowMs,
                            modifier = cardModifier,
                            onCardClick = { mainVm.navigatePage(FocusModeRoute) },
                            onQuickStartClick = {
                                if (quickStartCount <= 0) {
                                    mainVm.navigatePage(FocusModeRoute)
                                } else {
                                    LiquidGlassHaptics.softTap(view)
                                    scope.launch {
                                        when (val result = WidgetActionCoordinator.startQuickFocusFromTile()) {
                                            is FocusActionResult.Started -> toast(
                                                homeResources.getString(
                                                    R.string.pause_focus_quick_started_toast,
                                                    result.ruleName.ifBlank {
                                                        homeResources.getString(R.string.i18n_pages_focus_mode)
                                                    },
                                                    result.durationMinutes,
                                                ),
                                            )

                                            FocusActionResult.BlockedByLock ->
                                                toast(homeResources.getString(R.string.widget_focus_toast_locked))

                                            FocusActionResult.AlreadyActive ->
                                                toast(homeResources.getString(R.string.pause_focus_already_active_toast))

                                            else -> mainVm.navigatePage(FocusModeRoute)
                                        }
                                    }
                                }
                            },
                        )
                    }
                    val sleepCard: @Composable (Modifier) -> Unit = { cardModifier ->
                        SleepRitualBentoCard(
                            config = sleepConfig,
                            nowMs = nowMs,
                            palette = sleepPalette,
                            modifier = cardModifier,
                            onCardClick = { mainVm.navigatePage(SleepGuardRoute) },
                        )
                    }

                    if (stackedRituals) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = itemHorizontalPadding),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            focusCard(Modifier.fillMaxWidth())
                            sleepCard(Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = itemHorizontalPadding)
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            focusCard(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                            sleepCard(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    }
                }

                // Layer 2: Daily Defenses (4 rows in a single grouped card)
                item(key = "defenses_header") {
                    LiquidGlassSectionHeader(
                        title = homeResources.getString(R.string.pause_section_defenses),
                    )
                }

                if (!settings.enableMatch) {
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
                        Spacer(modifier = Modifier.height(6.dp))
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
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }

                item(key = "defenses_card") {
                    LiquidGlassGroupedCard(
                        modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                    ) {
                        val usageSummary = when {
                            !settings.usageGuardEnabled -> homeResources.getString(R.string.pause_usage_guard_off)
                            settings.usageGuardScopeMode == 0 -> homeResources.getString(
                                R.string.pause_usage_guard_on_selected,
                                guardedUsageAppCount,
                            )

                            else -> homeResources.getString(R.string.pause_usage_guard_on_all)
                        }
                        PauseDefenseRow(
                            icon = PerfIcon.Mindful,
                            iconContainerColor = if (settings.usageGuardEnabled) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            iconTint = if (settings.usageGuardEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            title = homeResources.getString(R.string.i18n_pages_usage_requests),
                            summary = usageSummary,
                            summaryColor = if (settings.usageGuardEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            badge = if (usageGuardLocked) DefenseRowBadge.Locked else DefenseRowBadge.None,
                            onClick = { mainVm.navigatePage(UsageGuardRoute) },
                        )
                        LiquidGlassInsetDivider(startIndent = 56.dp)

                        val appBlockerActive = appBlockerRules.isNotEmpty()
                        PauseDefenseRow(
                            icon = PerfIcon.Block,
                            iconContainerColor = if (appBlockerActive) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            iconTint = if (appBlockerActive) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            title = homeResources.getString(R.string.i18n_pages_app_blocking),
                            summary = if (appBlockerActive) {
                                homeResources.getString(
                                    R.string.pause_app_blocker_summary,
                                    appBlockerGroups.size,
                                    appBlockerRules.size,
                                )
                            } else {
                                homeResources.getString(R.string.pause_app_blocker_empty)
                            },
                            badge = if (appBlockerLocked) DefenseRowBadge.Locked else DefenseRowBadge.None,
                            onClick = { mainVm.navigatePage(AppBlockerRoute) },
                        )
                        LiquidGlassInsetDivider(startIndent = 56.dp)

                        PauseDefenseRow(
                            icon = PerfIcon.Layers,
                            iconContainerColor = if (urlBlockerEnabled) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            iconTint = if (urlBlockerEnabled) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            title = homeResources.getString(R.string.i18n_pages_url_blocking),
                            summary = if (urlBlockerEnabled) {
                                homeResources.getString(R.string.pause_a11y_guard_on)
                            } else {
                                homeResources.getString(R.string.pause_usage_guard_off)
                            },
                            summaryColor = if (urlBlockerEnabled) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            badge = if (urlBlockerLocked) DefenseRowBadge.Locked else DefenseRowBadge.None,
                            onClick = { mainVm.navigatePage(UrlBlockRoute) },
                        )
                        LiquidGlassInsetDivider(startIndent = 56.dp)

                        PauseDefenseRow(
                            icon = PerfIcon.Subscriptions,
                            iconContainerColor = if (enabledSubsCount > 0) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            iconTint = if (enabledSubsCount > 0) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            title = homeResources.getString(R.string.pause_subs_section_title),
                            summary = homeResources.getString(
                                R.string.pause_subs_summary,
                                enabledSubsCount,
                                enabledRulesCount,
                            ),
                            badge = when {
                                hasSubsIssue -> DefenseRowBadge.Issue
                                lockedSubsIds.isNotEmpty() -> DefenseRowBadge.Locked
                                else -> DefenseRowBadge.None
                            },
                            onClick = { mainVm.navigatePage(SubscriptionsRoute) },
                        )
                    }
                }

                // Layer 3: Anti-Bypass & Locks (3 concise items in a single grouped card)
                item(key = "protection_header") {
                    LiquidGlassSectionHeader(
                        title = homeResources.getString(R.string.pause_section_protection),
                    )
                }

                item(key = "protection_card") {
                    LiquidGlassGroupedCard(
                        modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                    ) {
                        val a11yStatusText = when {
                            settings.accessibilityGuardEnabled && a11ySelfLocked -> homeResources.getString(
                                R.string.pause_a11y_guard_on_locked,
                                settings.accessibilityGuardLockEndTime.format("MM-dd HH:mm"),
                            )

                            settings.accessibilityGuardEnabled -> homeResources.getString(R.string.pause_a11y_guard_on)
                            settings.accessibilityGuardAutoReenableArmed -> homeResources.getString(R.string.pause_a11y_guard_armed)
                            else -> homeResources.getString(R.string.pause_a11y_guard_off)
                        }
                        val a11yStatusColor = when {
                            settings.accessibilityGuardEnabled && a11ySelfLocked -> overlaySemanticWarningColor()
                            settings.accessibilityGuardEnabled -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        PauseDefenseRow(
                            icon = PerfIcon.VerifiedUser,
                            iconContainerColor = if (settings.accessibilityGuardEnabled) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            iconTint = if (settings.accessibilityGuardEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            title = homeResources.getString(R.string.i18n_pages_accessibility_guard),
                            summary = a11yStatusText,
                            summaryColor = a11yStatusColor,
                            tabularSummary = a11ySelfLocked,
                            trailing = {
                                Switch(
                                    checked = settings.accessibilityGuardEnabled,
                                    onCheckedChange = protectionController.requestAccessibilityGuardToggle,
                                )
                            },
                            onClick = protectionController.onLockClick,
                        )
                        LiquidGlassInsetDivider(startIndent = 56.dp)

                        PauseDefenseRow(
                            icon = PerfIcon.Autorenew,
                            iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            title = homeResources.getString(R.string.pause_auto_reenable_title),
                            summary = homeResources.getString(
                                R.string.pause_auto_reenable_summary,
                                AutoReenablePolicy.intervalLabel(settings.autoReenableIntervalMinutes),
                                autoReenableUiState.dailyDisableRemaining,
                                autoReenableUiState.dailyDisableLimit,
                            ),
                            tabularSummary = true,
                            onClick = protectionController.openAutoReenableDialog,
                        )
                        LiquidGlassInsetDivider(startIndent = 56.dp)

                        PauseDefenseRow(
                            icon = PerfIcon.Download,
                            iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            iconTint = MaterialTheme.colorScheme.tertiary,
                            title = homeResources.getString(R.string.i18n_pages_app_install_monitoring),
                            summary = homeResources.getString(R.string.pause_app_install_summary),
                            onClick = { mainVm.navigatePage(AppInstallMonitorRoute) },
                        )
                    }
                }

                item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                    Spacer(modifier = Modifier.height(EmptyHeight))
                }
            }
        }
    }
}

@Composable
private fun FocusRitualBentoCard(
    activeFocus: HomeFocusSummary?,
    quickStartCount: Int,
    nowMs: Long,
    modifier: Modifier = Modifier,
    onCardClick: () -> Unit,
    onQuickStartClick: () -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val isActive = activeFocus != null
    val containerColor = if (isActive) cs.primaryContainer.copy(alpha = 0.65f) else surfaceCardColors.containerColor
    val border = if (isActive) {
        BorderStroke(1.dp, cs.primary.copy(alpha = 0.35f))
    } else {
        liquidGlassContentBorder()
    }

    Card(
        modifier = modifier
            .clip(LiquidGlassShapes.Card)
            .clickable(role = Role.Button, onClick = onCardClick),
        shape = LiquidGlassShapes.Card,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = border,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isActive) cs.primary.copy(alpha = 0.16f) else cs.primaryContainer,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Mindful,
                        tint = cs.primary,
                        modifier = Modifier.size(20.dp),
                        contentDescription = null,
                    )
                }
                if (activeFocus?.isLocked == true) {
                    PerfIcon(
                        imageVector = PerfIcon.Lock,
                        tint = overlaySemanticWarningColor(),
                        modifier = Modifier.size(16.dp),
                        contentDescription = resources.getString(R.string.pause_badge_locked),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = resources.getString(R.string.i18n_pages_focus_mode),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isActive) cs.onPrimaryContainer else cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (activeFocus != null) {
                    val remainingMs = HomeFocusSummaryPolicy.remainingMillis(activeFocus.endEpochMs, nowMs)
                    Text(
                        text = HomeFocusSummaryPolicy.formatCountdown(remainingMs),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = cs.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = activeFocus.ruleName?.takeIf { it.isNotBlank() }
                            ?: resources.getString(R.string.pause_focus_active_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onPrimaryContainer.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = if (quickStartCount > 0) {
                            resources.getString(R.string.pause_focus_templates_count, quickStartCount)
                        } else {
                            resources.getString(R.string.pause_focus_start_deep)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        onClick = onQuickStartClick,
                        shape = CircleShape,
                        color = cs.primaryContainer.copy(alpha = 0.85f),
                        contentColor = cs.onPrimaryContainer,
                    ) {
                        Text(
                            text = resources.getString(R.string.pause_focus_quick_start),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepRitualBentoCard(
    config: SleepModeConfig,
    nowMs: Long,
    palette: SleepVisualPalette,
    modifier: Modifier = Modifier,
    onCardClick: () -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val isActive = SleepModePolicy.isSessionActiveAt(config, nowMs)
    val isLocked = SleepModePolicy.isLockedAt(config, nowMs)

    val reminderTime = LocalTime.of(config.reminderMinuteOfDay / 60, config.reminderMinuteOfDay % 60)
    val autoExitTime = LocalTime.of(config.autoExitMinuteOfDay / 60, config.autoExitMinuteOfDay % 60)
    val activeExitLabel = if (isActive) {
        Instant.ofEpochMilli(config.activeEndEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm"))
    } else {
        sleepTimeLabel(autoExitTime)
    }

    val containerColor = if (isActive) {
        palette.bedtimeContainer.copy(alpha = 0.72f)
    } else {
        surfaceCardColors.containerColor
    }
    val border = if (isActive) {
        BorderStroke(1.dp, palette.bedtime.copy(alpha = 0.4f))
    } else {
        liquidGlassContentBorder()
    }

    Card(
        modifier = modifier
            .clip(LiquidGlassShapes.Card)
            .clickable(role = Role.Button, onClick = onCardClick),
        shape = LiquidGlassShapes.Card,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = border,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.bedtimeContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.DarkMode,
                        tint = palette.bedtime,
                        modifier = Modifier.size(20.dp),
                        contentDescription = null,
                    )
                }
                if (isLocked) {
                    PerfIcon(
                        imageVector = PerfIcon.Lock,
                        tint = overlaySemanticWarningColor(),
                        modifier = Modifier.size(16.dp),
                        contentDescription = resources.getString(R.string.pause_sleep_schedule_locked),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = resources.getString(R.string.sleep_guard_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (isActive) {
                    Text(
                        text = resources.getString(R.string.pause_sleep_active_until, activeExitLabel),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = palette.bedtime,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = if (config.reminderEnabled) {
                            resources.getString(
                                R.string.pause_sleep_schedule_summary,
                                sleepTimeLabel(reminderTime),
                                sleepTimeLabel(autoExitTime),
                            )
                        } else {
                            resources.getString(R.string.pause_sleep_reminder_off)
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isLocked) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = resources.getString(R.string.pause_sleep_schedule_locked),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = overlaySemanticWarningColor(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private enum class DefenseRowBadge {
    None,
    Locked,
    Issue,
}

@Composable
private fun PauseDefenseRow(
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    title: String,
    summary: String,
    summaryColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    tabularSummary: Boolean = false,
    badge: DefenseRowBadge = DefenseRowBadge.None,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val resources = LocalResources.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconContainerColor),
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
                text = summary,
                style = if (tabularSummary) {
                    MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                } else {
                    MaterialTheme.typography.bodySmall
                },
                color = summaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when (badge) {
            DefenseRowBadge.Locked -> {
                PerfIcon(
                    imageVector = PerfIcon.Lock,
                    tint = overlaySemanticWarningColor(),
                    modifier = Modifier.size(16.dp),
                    contentDescription = resources.getString(R.string.pause_badge_locked),
                )
            }

            DefenseRowBadge.Issue -> {
                PerfIcon(
                    imageVector = PerfIcon.WarningAmber,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                    contentDescription = resources.getString(R.string.pause_badge_attention),
                )
            }

            DefenseRowBadge.None -> Unit
        }
        if (trailing != null) {
            trailing()
        } else {
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp),
                contentDescription = null,
            )
        }
    }
}
