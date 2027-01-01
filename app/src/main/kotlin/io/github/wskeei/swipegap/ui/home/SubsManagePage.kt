package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningColor
import io.github.wskeei.swipegap.ui.component.rememberProtectedSubscriptions
import io.github.wskeei.swipegap.ui.component.usePinnedScrollBehaviorState
import io.github.wskeei.swipegap.ui.rememberPauseProtectionController
import io.github.wskeei.swipegap.ui.rememberPeriodicEpochMillis
import io.github.wskeei.swipegap.ui.share.ListPlaceholder
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.LiquidGlassColors
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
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
        val isDark = LocalDarkTheme.current
        val cs = MaterialTheme.colorScheme

        val activeFocus by vm.activeFocusSummaryFlow.collectAsState()
        val focusRules by FocusModeEngine.allRulesFlow.collectAsState()
        val quickStartRules = remember(focusRules) { focusRules.filter { it.isQuickStart && it.enabled } }
        val quickStartCount = quickStartRules.size
        val primaryQuickDuration = remember(quickStartRules) { quickStartRules.firstOrNull()?.formatDuration() }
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
        val stackedLayout = LocalDensity.current.fontScale >= 1.3f

        val sleepActive = SleepModePolicy.isSessionActiveAt(sleepConfig, nowMs)
        val sleepLocked = SleepModePolicy.isLockedAt(sleepConfig, nowMs)
        val guardedUsageAppCount = remember(usageGuardProfiles) {
            usageGuardProfiles.count { it.selectedTarget }
        }
        val usageGuardLocked = remember(usageGuardLock, usageGuardProfiles, nowMs) {
            usageGuardLock?.isCurrentlyLocked(nowMs) == true ||
                usageGuardProfiles.any { it.isCurrentlyLocked(nowMs) }
        }
        val appBlockerActive = appBlockerRules.isNotEmpty()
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

        val activeDefenseCount = listOf(
            settings.usageGuardEnabled,
            appBlockerActive,
            urlBlockerEnabled,
            enabledSubsCount > 0,
        ).count { it }
        val anyLockActive = activeFocus?.isLocked == true ||
            sleepLocked ||
            usageGuardLocked ||
            appBlockerLocked ||
            urlBlockerLocked ||
            lockedSubsIds.isNotEmpty() ||
            a11ySelfLocked

        val focusAccent = if (isDark) Color(0xFF38D4B2) else Color(0xFF0D9488)
        val sleepAccent = sleepPalette.bedtime
        val defenseBlue = if (isDark) LiquidGlassColors.DarkBlue else LiquidGlassColors.LightBlue
        val defenseCoral = if (isDark) Color(0xFFFF7256) else Color(0xFFD94A2B)
        val defenseAmber = if (isDark) Color(0xFFF0BC62) else Color(0xFFC27A14)
        val defenseGreen = if (isDark) LiquidGlassColors.DarkGreen else LiquidGlassColors.LightGreen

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
                contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 20.dp),
            ) {
                // Editorial header: Large title + live protection posture line
                item(key = "large_title", contentType = "large_title") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = itemHorizontalPadding),
                    ) {
                        LiquidGlassLargeTitle(
                            title = BottomNavItem.SubsManage.label,
                            collapseFraction = { largeTitleCollapse },
                        )
                        PausePostureStrip(
                            matchEnabled = settings.enableMatch,
                            activeFocus = activeFocus != null,
                            sleepActive = sleepActive,
                            activeDefenseCount = activeDefenseCount,
                            enabledRulesCount = enabledRulesCount,
                            anyLockActive = anyLockActive,
                            focusAccent = focusAccent,
                            sleepAccent = sleepAccent,
                            emeraldAccent = defenseGreen,
                        )
                    }
                }

                // Gentle anomaly banners only when needed
                if (!settings.enableMatch) {
                    item(key = "match_paused_banner") {
                        Spacer(modifier = Modifier.height(10.dp))
                        SubscriptionInlineStatusBanner(
                            icon = PerfIcon.WarningAmber,
                            title = homeResources.getString(R.string.pause_subs_matching_paused_title),
                            subtitle = homeResources.getString(R.string.pause_subs_matching_paused_subtitle),
                            actionLabel = homeResources.getString(R.string.pause_subs_matching_resume),
                            containerColor = cs.errorContainer.copy(alpha = 0.72f),
                            contentColor = cs.onErrorContainer,
                            iconColor = cs.error,
                            onActionClick = throttle { switchStoreEnableMatch() },
                        )
                    }
                }

                if (ruleSummary.slowGroupCount > 0) {
                    item(key = "slow_rules_banner") {
                        Spacer(modifier = Modifier.height(8.dp))
                        SubscriptionInlineStatusBanner(
                            icon = PerfIcon.Eco,
                            title = homeResources.getString(
                                R.string.pause_subs_slow_rules_banner_title,
                                ruleSummary.slowGroupCount,
                            ),
                            subtitle = homeResources.getString(R.string.pause_subs_slow_rules_banner_subtitle),
                            actionLabel = homeResources.getString(R.string.i18n_home_view_list),
                            containerColor = cs.secondaryContainer.copy(alpha = 0.72f),
                            contentColor = cs.onSecondaryContainer,
                            iconColor = cs.secondary,
                            onActionClick = throttle { mainVm.navigatePage(SlowGroupRoute) },
                        )
                    }
                }

                // Layer 1: Active Rituals (Balanced Editorial Bento Glass Dual Cards)
                item(key = "rituals_header") {
                    val ritualBadge = when {
                        activeFocus != null -> homeResources.getString(R.string.pause_focus_active_badge)
                        sleepActive -> homeResources.getString(R.string.pause_ritual_status_active)
                        else -> null
                    }
                    PauseEditorialSectionHeader(
                        title = homeResources.getString(R.string.pause_section_rituals),
                        badgeText = ritualBadge,
                        badgeAccent = if (activeFocus != null) focusAccent else sleepAccent,
                    )
                }

                item(key = "rituals_bento") {
                    val focusCard: @Composable (Modifier) -> Unit = { cardModifier ->
                        FocusRitualBentoCard(
                            activeFocus = activeFocus,
                            quickStartCount = quickStartCount,
                            primaryQuickDuration = primaryQuickDuration,
                            nowMs = nowMs,
                            accent = focusAccent,
                            isDark = isDark,
                            modifier = cardModifier,
                            onCardClick = {
                                LiquidGlassHaptics.softTap(view)
                                mainVm.navigatePage(FocusModeRoute)
                            },
                            onQuickStartClick = {
                                if (quickStartCount <= 0) {
                                    LiquidGlassHaptics.softTap(view)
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
                            isDark = isDark,
                            modifier = cardModifier,
                            onCardClick = {
                                LiquidGlassHaptics.softTap(view)
                                mainVm.navigatePage(SleepGuardRoute)
                            },
                        )
                    }

                    if (stackedLayout) {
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

                // Layer 2: Daily Defenses (Sculptural 2x2 Glass Control Console)
                item(key = "defenses_header") {
                    PauseEditorialSectionHeader(
                        title = homeResources.getString(R.string.pause_section_defenses),
                        badgeText = homeResources.getString(
                            R.string.pause_defenses_active_ratio,
                            activeDefenseCount,
                            4,
                        ),
                        badgeAccent = if (activeDefenseCount > 0) cs.primary else cs.onSurfaceVariant,
                    )
                }

                item(key = "defenses_console") {
                    val usageMetric = when {
                        !settings.usageGuardEnabled -> homeResources.getString(R.string.pause_usage_guard_off)
                        settings.usageGuardScopeMode == 0 -> homeResources.getString(
                            R.string.pause_usage_guard_short_selected,
                            guardedUsageAppCount,
                        )

                        else -> homeResources.getString(R.string.pause_usage_guard_short_all)
                    }
                    val appBlockerMetric = if (appBlockerActive) {
                        homeResources.getString(
                            R.string.pause_app_blocker_short,
                            appBlockerGroups.size,
                            appBlockerRules.size,
                        )
                    } else {
                        homeResources.getString(R.string.pause_app_blocker_empty)
                    }
                    val urlMetric = if (urlBlockerEnabled) {
                        homeResources.getString(R.string.pause_url_blocker_active)
                    } else {
                        homeResources.getString(R.string.pause_usage_guard_off)
                    }
                    val subsMetric = homeResources.getString(
                        R.string.pause_subs_short,
                        enabledSubsCount,
                        enabledRulesCount,
                    )

                    val tiles = listOf(
                        DefenseConsoleSpec(
                            icon = PerfIcon.Mindful,
                            accent = defenseBlue,
                            title = homeResources.getString(R.string.i18n_pages_usage_requests),
                            metric = usageMetric,
                            active = settings.usageGuardEnabled,
                            badge = if (usageGuardLocked) DefenseRowBadge.Locked else DefenseRowBadge.None,
                            onClick = {
                                LiquidGlassHaptics.softTap(view)
                                mainVm.navigatePage(UsageGuardRoute)
                            },
                        ),
                        DefenseConsoleSpec(
                            icon = PerfIcon.Block,
                            accent = defenseCoral,
                            title = homeResources.getString(R.string.i18n_pages_app_blocking),
                            metric = appBlockerMetric,
                            active = appBlockerActive,
                            badge = if (appBlockerLocked) DefenseRowBadge.Locked else DefenseRowBadge.None,
                            onClick = {
                                LiquidGlassHaptics.softTap(view)
                                mainVm.navigatePage(AppBlockerRoute)
                            },
                        ),
                        DefenseConsoleSpec(
                            icon = PerfIcon.Layers,
                            accent = defenseAmber,
                            title = homeResources.getString(R.string.i18n_pages_url_blocking),
                            metric = urlMetric,
                            active = urlBlockerEnabled,
                            badge = if (urlBlockerLocked) DefenseRowBadge.Locked else DefenseRowBadge.None,
                            onClick = {
                                LiquidGlassHaptics.softTap(view)
                                mainVm.navigatePage(UrlBlockRoute)
                            },
                        ),
                        DefenseConsoleSpec(
                            icon = PerfIcon.Subscriptions,
                            accent = defenseGreen,
                            title = homeResources.getString(R.string.pause_subs_section_title),
                            metric = subsMetric,
                            active = enabledSubsCount > 0,
                            badge = when {
                                hasSubsIssue -> DefenseRowBadge.Issue
                                lockedSubsIds.isNotEmpty() -> DefenseRowBadge.Locked
                                else -> DefenseRowBadge.None
                            },
                            onClick = {
                                LiquidGlassHaptics.softTap(view)
                                mainVm.navigatePage(SubscriptionsRoute)
                            },
                        ),
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = itemHorizontalPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (stackedLayout) {
                            tiles.forEach { spec ->
                                PauseDefenseConsoleTile(
                                    spec = spec,
                                    isDark = isDark,
                                    compactHorizontal = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        } else {
                            tiles.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    pair.forEach { spec ->
                                        PauseDefenseConsoleTile(
                                            spec = spec,
                                            isDark = isDark,
                                            compactHorizontal = false,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Layer 3: Anti-Bypass & Locks (Compact Security Glass Strip)
                item(key = "protection_header") {
                    PauseEditorialSectionHeader(
                        title = homeResources.getString(R.string.pause_section_protection),
                        badgeText = when {
                            a11ySelfLocked -> homeResources.getString(R.string.pause_badge_locked)
                            settings.accessibilityGuardEnabled -> homeResources.getString(R.string.pause_protection_secured)
                            else -> null
                        },
                        badgeAccent = if (a11ySelfLocked) overlaySemanticWarningColor() else defenseGreen,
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
                        val a11yPillColor = when {
                            settings.accessibilityGuardEnabled && a11ySelfLocked -> overlaySemanticWarningColor()
                            settings.accessibilityGuardEnabled -> defenseGreen
                            settings.accessibilityGuardAutoReenableArmed -> defenseAmber
                            else -> cs.onSurfaceVariant
                        }

                        PauseSecurityRow(
                            icon = PerfIcon.VerifiedUser,
                            iconAccent = if (settings.accessibilityGuardEnabled) defenseGreen else cs.onSurfaceVariant,
                            active = settings.accessibilityGuardEnabled,
                            isDark = isDark,
                            title = homeResources.getString(R.string.i18n_pages_accessibility_guard),
                            subtitle = null,
                            statusPillText = a11yStatusText,
                            statusPillColor = a11yPillColor,
                            trailing = {
                                Switch(
                                    checked = settings.accessibilityGuardEnabled,
                                    onCheckedChange = protectionController.requestAccessibilityGuardToggle,
                                )
                            },
                            onClick = protectionController.onLockClick,
                        )
                        LiquidGlassInsetDivider(startIndent = 58.dp)

                        val quotaAccent = if (autoReenableUiState.dailyDisableRemaining <= 0) {
                            overlaySemanticWarningColor()
                        } else {
                            sleepAccent
                        }
                        PauseSecurityRow(
                            icon = PerfIcon.Autorenew,
                            iconAccent = sleepAccent,
                            active = true,
                            isDark = isDark,
                            title = homeResources.getString(R.string.pause_auto_reenable_title),
                            subtitle = homeResources.getString(
                                R.string.pause_auto_reenable_interval,
                                AutoReenablePolicy.intervalLabel(settings.autoReenableIntervalMinutes),
                            ),
                            rightPillText = homeResources.getString(
                                R.string.pause_auto_reenable_quota_pill,
                                autoReenableUiState.dailyDisableRemaining,
                                autoReenableUiState.dailyDisableLimit,
                            ),
                            rightPillColor = quotaAccent,
                            onClick = protectionController.openAutoReenableDialog,
                        )
                        LiquidGlassInsetDivider(startIndent = 58.dp)

                        PauseSecurityRow(
                            icon = PerfIcon.Download,
                            iconAccent = focusAccent,
                            active = true,
                            isDark = isDark,
                            title = homeResources.getString(R.string.i18n_pages_app_install_monitoring),
                            subtitle = homeResources.getString(R.string.pause_app_install_summary),
                            onClick = {
                                LiquidGlassHaptics.softTap(view)
                                mainVm.navigatePage(AppInstallMonitorRoute)
                            },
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
private fun PausePostureStrip(
    matchEnabled: Boolean,
    activeFocus: Boolean,
    sleepActive: Boolean,
    activeDefenseCount: Int,
    enabledRulesCount: Int,
    anyLockActive: Boolean,
    focusAccent: Color,
    sleepAccent: Color,
    emeraldAccent: Color,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val isDark = LocalDarkTheme.current

    val dotColor = when {
        !matchEnabled -> overlaySemanticWarningColor()
        activeFocus -> focusAccent
        sleepActive -> sleepAccent
        activeDefenseCount > 0 -> emeraldAccent
        else -> cs.outline
    }
    val postureText = when {
        !matchEnabled -> resources.getString(R.string.pause_posture_paused)
        activeFocus -> resources.getString(R.string.pause_posture_ritual_focus, activeDefenseCount)
        sleepActive -> resources.getString(R.string.pause_posture_ritual_sleep, activeDefenseCount)
        activeDefenseCount > 0 && enabledRulesCount > 0 -> resources.getString(
            R.string.pause_posture_active_defenses,
            activeDefenseCount,
            enabledRulesCount,
        )

        activeDefenseCount > 0 -> resources.getString(
            R.string.pause_posture_active_simple,
            activeDefenseCount,
        )

        else -> resources.getString(R.string.pause_posture_idle)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(dotColor.copy(alpha = if (isDark) 0.24f else 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(6.5.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
        Text(
            text = postureText,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.Medium,
            ),
            color = cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (anyLockActive) {
            val warn = overlaySemanticWarningColor()
            Surface(
                shape = CircleShape,
                color = warn.copy(alpha = if (isDark) 0.18f else 0.12f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Lock,
                        tint = warn,
                        modifier = Modifier.size(11.dp),
                        contentDescription = null,
                    )
                    Text(
                        text = resources.getString(R.string.pause_badge_locked),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = warn,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun PauseEditorialSectionHeader(
    title: String,
    badgeText: String? = null,
    badgeAccent: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val isDark = LocalDarkTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = itemHorizontalPadding + 2.dp,
                end = itemHorizontalPadding + 2.dp,
                top = 18.dp,
                bottom = 9.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        if (!badgeText.isNullOrBlank()) {
            Surface(
                shape = CircleShape,
                color = badgeAccent.copy(alpha = if (isDark) 0.16f else 0.10f),
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = badgeAccent,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                )
            }
        }
    }
}

@Composable
private fun FocusRitualBentoCard(
    activeFocus: HomeFocusSummary?,
    quickStartCount: Int,
    primaryQuickDuration: String?,
    nowMs: Long,
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    onCardClick: () -> Unit,
    onQuickStartClick: () -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val isActive = activeFocus != null
    val shape = RoundedCornerShape(22.dp)

    val topTint = accent.copy(
        alpha = when {
            isActive && isDark -> 0.26f
            isActive -> 0.16f
            isDark -> 0.13f
            else -> 0.08f
        },
    )
    val baseCard = surfaceCardColors.containerColor
    val bgBrush = Brush.linearGradient(
        colors = listOf(topTint, baseCard),
        start = Offset(0f, 0f),
        end = Offset(320f, 440f),
    )
    val borderStroke = if (isActive) {
        BorderStroke(1.25.dp, accent.copy(alpha = if (isDark) 0.55f else 0.42f))
    } else {
        BorderStroke(0.75.dp, accent.copy(alpha = if (isDark) 0.22f else 0.16f))
    }

    val statusText = when {
        activeFocus?.isLocked == true -> resources.getString(R.string.pause_badge_locked)
        isActive -> resources.getString(R.string.pause_focus_active_badge)
        else -> resources.getString(R.string.pause_ritual_status_ready)
    }
    val statusColor = when {
        activeFocus?.isLocked == true -> overlaySemanticWarningColor()
        isActive -> accent
        else -> cs.onSurfaceVariant
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(baseCard)
            .background(bgBrush)
            .border(borderStroke, shape)
            .clickable(role = Role.Button, onClick = onCardClick),
    ) {
        if (isActive) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = if (isDark) 0.22f else 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.15f),
                        radius = size.width * 0.72f,
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.85f, size.height * 0.15f),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Tier 1: Icon badge + compact status capsule
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accent.copy(alpha = if (isDark) 0.22f else 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Mindful,
                        tint = accent,
                        modifier = Modifier.size(19.dp),
                        contentDescription = null,
                    )
                }
                RitualStatusCapsule(
                    text = statusText,
                    accent = statusColor,
                    isDark = isDark,
                    showLockIcon = activeFocus?.isLocked == true,
                    showLiveDot = activeFocus != null && !activeFocus.isLocked,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Tier 2: Title + strong tabular hero metric + concise subtitle
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = resources.getString(R.string.i18n_pages_focus_mode),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (activeFocus != null) {
                    val remainingMs = HomeFocusSummaryPolicy.remainingMillis(activeFocus.endEpochMs, nowMs)
                    Text(
                        text = HomeFocusSummaryPolicy.formatCountdown(remainingMs),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 22.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            letterSpacing = (-0.5).sp,
                        ),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = activeFocus.ruleName?.takeIf { it.isNotBlank() }
                            ?: resources.getString(R.string.pause_focus_active_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    val headline = primaryQuickDuration ?: resources.getString(R.string.pause_focus_idle_headline)
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            letterSpacing = (-0.3).sp,
                        ),
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (quickStartCount > 0) {
                            resources.getString(R.string.pause_focus_templates_count, quickStartCount)
                        } else {
                            resources.getString(R.string.pause_focus_start_deep)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tier 3: Tactile bottom action capsule (symmetric with Sleep card)
            if (isActive) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = if (isDark) 0.22f else 0.14f),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = resources.getString(R.string.pause_focus_active_badge),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        PerfIcon(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            tint = accent,
                            modifier = Modifier.size(15.dp),
                            contentDescription = null,
                        )
                    }
                }
            } else {
                Surface(
                    onClick = onQuickStartClick,
                    shape = CircleShape,
                    color = accent.copy(alpha = if (isDark) 0.22f else 0.13f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (quickStartCount > 0) {
                                resources.getString(R.string.pause_focus_quick_start)
                            } else {
                                resources.getString(R.string.pause_focus_manage_templates)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        PerfIcon(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            tint = accent,
                            modifier = Modifier.size(15.dp),
                            contentDescription = null,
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
    isDark: Boolean,
    modifier: Modifier = Modifier,
    onCardClick: () -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val isActive = SleepModePolicy.isSessionActiveAt(config, nowMs)
    val isLocked = SleepModePolicy.isLockedAt(config, nowMs)
    val accent = palette.bedtime
    val actionColor = if (isDark) Color(0xFFB4C0FF) else accent
    val shape = RoundedCornerShape(22.dp)

    val reminderTime = LocalTime.of(config.reminderMinuteOfDay / 60, config.reminderMinuteOfDay % 60)
    val autoExitTime = LocalTime.of(config.autoExitMinuteOfDay / 60, config.autoExitMinuteOfDay % 60)
    val windowMinutes = Math.floorMod(config.autoExitMinuteOfDay - config.reminderMinuteOfDay, 1440)
        .takeIf { it > 0 } ?: 480
    val windowDuration = sleepCompactDurationLabel(windowMinutes.toLong())
    val activeExitLabel = if (isActive) {
        Instant.ofEpochMilli(config.activeEndEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(remember { DateTimeFormatter.ofPattern("HH:mm") })
    } else {
        sleepTimeLabel(autoExitTime)
    }

    val topTint = accent.copy(
        alpha = when {
            isActive && isDark -> 0.30f
            isActive -> 0.18f
            isDark -> 0.15f
            else -> 0.08f
        },
    )
    val baseCard = surfaceCardColors.containerColor
    val bgBrush = Brush.linearGradient(
        colors = listOf(topTint, baseCard),
        start = Offset(0f, 0f),
        end = Offset(320f, 440f),
    )
    val borderStroke = if (isActive) {
        BorderStroke(1.25.dp, accent.copy(alpha = if (isDark) 0.58f else 0.45f))
    } else {
        BorderStroke(0.75.dp, accent.copy(alpha = if (isDark) 0.24f else 0.16f))
    }

    val statusText = when {
        isActive -> resources.getString(R.string.pause_ritual_status_active)
        isLocked -> resources.getString(R.string.pause_sleep_schedule_locked)
        config.reminderEnabled -> resources.getString(R.string.pause_ritual_status_scheduled)
        else -> resources.getString(R.string.pause_ritual_status_ready)
    }
    val statusColor = when {
        isActive -> accent
        isLocked -> overlaySemanticWarningColor()
        config.reminderEnabled -> accent
        else -> cs.onSurfaceVariant
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(baseCard)
            .background(bgBrush)
            .border(borderStroke, shape)
            .clickable(role = Role.Button, onClick = onCardClick),
    ) {
        if (isActive) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = if (isDark) 0.24f else 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.15f),
                        radius = size.width * 0.72f,
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.85f, size.height * 0.15f),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Tier 1: Icon badge + status capsule
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accent.copy(alpha = if (isDark) 0.24f else 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.DarkMode,
                        tint = accent,
                        modifier = Modifier.size(19.dp),
                        contentDescription = null,
                    )
                }
                RitualStatusCapsule(
                    text = statusText,
                    accent = statusColor,
                    isDark = isDark,
                    showLockIcon = isLocked && !isActive,
                    showLiveDot = isActive,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Tier 2: Title + tabular time window + duration/reminder subtitle
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = resources.getString(R.string.sleep_guard_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (isActive) {
                    val remainingMin = ((config.activeEndEpochMs - nowMs).coerceAtLeast(0L) / 60_000L)
                    Text(
                        text = sleepCompactDurationLabel(remainingMin),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 22.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            letterSpacing = (-0.5).sp,
                        ),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = resources.getString(R.string.pause_sleep_active_until, activeExitLabel),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = "${sleepTimeLabel(reminderTime)} → ${sleepTimeLabel(autoExitTime)}",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            letterSpacing = (-0.4).sp,
                        ),
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (config.reminderEnabled) {
                            resources.getString(R.string.pause_sleep_window_with_reminder, windowDuration)
                        } else {
                            resources.getString(R.string.pause_sleep_window_manual, windowDuration)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tier 3: Tactile bottom footer pill (symmetric with Focus card)
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = if (isDark) 0.22f else 0.12f),
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = resources.getString(R.string.pause_sleep_open_guard),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = actionColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    PerfIcon(
                        imageVector = PerfIcon.KeyboardArrowRight,
                        tint = actionColor,
                        modifier = Modifier.size(15.dp),
                        contentDescription = null,
                    )
                }
            }
        }
    }
}

@Composable
private fun RitualStatusCapsule(
    text: String,
    accent: Color,
    isDark: Boolean,
    showLockIcon: Boolean = false,
    showLiveDot: Boolean = false,
) {
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.20f else 0.11f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.5.dp),
        ) {
            if (showLockIcon) {
                PerfIcon(
                    imageVector = PerfIcon.Lock,
                    tint = accent,
                    modifier = Modifier.size(10.dp),
                    contentDescription = null,
                )
            } else if (showLiveDot) {
                Box(
                    modifier = Modifier
                        .size(5.5.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private enum class DefenseRowBadge {
    None,
    Locked,
    Issue,
}

private data class DefenseConsoleSpec(
    val icon: ImageVector,
    val accent: Color,
    val title: String,
    val metric: String,
    val active: Boolean,
    val badge: DefenseRowBadge,
    val onClick: () -> Unit,
)

@Composable
private fun PauseDefenseConsoleTile(
    spec: DefenseConsoleSpec,
    isDark: Boolean,
    compactHorizontal: Boolean,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val baseBg = if (spec.active) surfaceCardColors.containerColor else cs.surfaceContainerLow
    val washBrush = if (spec.active) {
        Brush.linearGradient(
            colors = listOf(spec.accent.copy(alpha = if (isDark) 0.11f else 0.055f), baseBg),
            start = Offset(0f, 0f),
            end = Offset(260f, 260f),
        )
    } else {
        null
    }
    val border = if (spec.active) {
        BorderStroke(0.8.dp, spec.accent.copy(alpha = if (isDark) 0.24f else 0.16f))
    } else {
        liquidGlassContentBorder()
    }
    val iconBg = if (spec.active) {
        spec.accent.copy(alpha = if (isDark) 0.20f else 0.13f)
    } else {
        cs.surfaceContainerHighest.copy(alpha = 0.8f)
    }
    val iconTint = if (spec.active) spec.accent else cs.onSurfaceVariant

    Box(
        modifier = modifier
            .clip(shape)
            .background(baseBg)
            .then(if (washBrush != null) Modifier.background(washBrush) else Modifier)
            .border(border, shape)
            .clickable(role = Role.Button, onClick = spec.onClick),
    ) {
        if (compactHorizontal) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = spec.icon,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                        contentDescription = null,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = spec.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (spec.active) cs.onSurface else cs.onSurface.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = spec.metric,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (spec.active) spec.accent else cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                DefenseTileStatusIndicator(spec = spec, resources = resources)
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    tint = cs.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(18.dp),
                    contentDescription = null,
                )
            }
        } else {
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
                            .clip(RoundedCornerShape(11.dp))
                            .background(iconBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        PerfIcon(
                            imageVector = spec.icon,
                            tint = iconTint,
                            modifier = Modifier.size(19.dp),
                            contentDescription = null,
                        )
                    }
                    DefenseTileStatusIndicator(spec = spec, resources = resources)
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = spec.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = if (spec.active) cs.onSurface else cs.onSurface.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (spec.active) {
                            spec.accent.copy(alpha = if (isDark) 0.16f else 0.10f)
                        } else {
                            cs.surfaceContainerHighest.copy(alpha = 0.65f)
                        },
                    ) {
                        Text(
                            text = spec.metric,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = if (spec.active) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (spec.active) spec.accent else cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DefenseTileStatusIndicator(
    spec: DefenseConsoleSpec,
    resources: android.content.res.Resources,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        when (spec.badge) {
            DefenseRowBadge.Locked -> {
                PerfIcon(
                    imageVector = PerfIcon.Lock,
                    tint = overlaySemanticWarningColor(),
                    modifier = Modifier.size(14.dp),
                    contentDescription = resources.getString(R.string.pause_badge_locked),
                )
            }

            DefenseRowBadge.Issue -> {
                PerfIcon(
                    imageVector = PerfIcon.WarningAmber,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(15.dp),
                    contentDescription = resources.getString(R.string.pause_badge_attention),
                )
            }

            DefenseRowBadge.None -> Unit
        }
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(
                    if (spec.active) spec.accent else MaterialTheme.colorScheme.outlineVariant,
                ),
        )
    }
}

@Composable
private fun PauseSecurityRow(
    icon: ImageVector,
    iconAccent: Color,
    active: Boolean,
    isDark: Boolean,
    title: String,
    subtitle: String?,
    statusPillText: String? = null,
    statusPillColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    rightPillText: String? = null,
    rightPillColor: Color = MaterialTheme.colorScheme.primary,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (active) iconAccent.copy(alpha = if (isDark) 0.20f else 0.12f)
                    else cs.surfaceContainerHighest.copy(alpha = 0.8f),
                ),
            contentAlignment = Alignment.Center,
        ) {
            PerfIcon(
                imageVector = icon,
                tint = if (active) iconAccent else cs.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
                contentDescription = null,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                fontWeight = FontWeight.Medium,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!statusPillText.isNullOrBlank()) {
                Surface(
                    shape = CircleShape,
                    color = statusPillColor.copy(alpha = if (isDark) 0.18f else 0.10f),
                ) {
                    Text(
                        text = statusPillText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = statusPillColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            } else if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!rightPillText.isNullOrBlank()) {
            Surface(
                shape = CircleShape,
                color = rightPillColor.copy(alpha = if (isDark) 0.18f else 0.11f),
            ) {
                Text(
                    text = rightPillText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = rightPillColor,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else {
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = cs.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp),
                contentDescription = null,
            )
        }
    }
}
