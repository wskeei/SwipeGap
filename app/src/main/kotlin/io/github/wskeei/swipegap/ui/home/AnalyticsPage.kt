package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.store.storeFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import io.github.wskeei.swipegap.ui.ActionLogRoute
import io.github.wskeei.swipegap.ui.AppBlockerRoute
import io.github.wskeei.swipegap.ui.ReviewMetric
import io.github.wskeei.swipegap.ui.UsageGuardReviewRoute
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.useScrollBehaviorState
import io.github.wskeei.swipegap.ui.rankingRoute
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.throttle
import java.time.LocalDate

@Composable
fun useAnalyticsPage(): ScaffoldExt {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<HomeVm>()
    val languageTags = homeResources.configuration.locales.toLanguageTags()
    LaunchedEffect(languageTags, vm) { vm.onLanguageChanged(languageTags) }
    val scrollKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, scrollState) = useScrollBehaviorState(scrollKey)
    var showMethodologyDialog by remember { mutableStateOf(false) }

    val pendingAnalyticsToday by mainVm.pendingAnalyticsTodayFlow.collectAsState()
    LaunchedEffect(pendingAnalyticsToday) {
        if (pendingAnalyticsToday) {
            mainVm.pendingAnalyticsTodayFlow.value = false
            vm.updateDashboardRange(DigitalSelfDisciplineReviewPolicy.Range.Today)
            vm.selectTimelineDate(LocalDate.now())
        }
    }

    LaunchedEffect(null) {
        mainVm.resetPageScrollEvent.collect {
            if (it == BottomNavItem.Analytics) {
                scrollKey.intValue++
            }
        }
    }

    val largeTitleCollapse by rememberHomeTitleCollapse { scrollState.value.toFloat() }
    val selectedRange by vm.dashboardRangeFlow.collectAsState()
    val userTrendMetric by vm.userSelectedTrendMetricFlow.collectAsState()
    val userBreakdownTab by vm.userSelectedBreakdownTabFlow.collectAsState()
    val state by vm.dashboardSnapshotFlow.collectAsState()
    val appBlockerAnalyticsState by vm.appBlockerAnalyticsFlow.collectAsState()
    val positiveSummary by vm.positiveReinforcementSummaryFlow.collectAsState()
    val digitalGardenEnabled by remember {
        storeFlow.map { it.enableDigitalGarden }.distinctUntilChanged()
    }.collectAsState(initial = storeFlow.value.enableDigitalGarden)
    val insightsState by vm.analyticsInsightsFlow.collectAsState()
    val readySnapshot = (state.forRange(selectedRange) as? DashboardState.Ready)?.snapshot

    if (showMethodologyDialog) {
        AnalyticsMethodologyDialog(onDismiss = { showMethodologyDialog = false })
    }

    return ScaffoldExt(
        navItem = BottomNavItem.Analytics,
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                inlineTitleAlpha = { largeTitleCollapse },
                title = { Text(text = BottomNavItem.Analytics.label) },
                actions = {
                    PerfIconButton(
                        imageVector = PerfIcon.Info,
                        contentDescription = homeResources.getString(R.string.i18n_home_methodology_title),
                        onClick = { showMethodologyDialog = true },
                    )
                    LiquidGlassContainer(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .heightIn(min = 36.dp)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = homeResources.getString(R.string.i18n_home_open_full_review),
                                onClick = throttle {
                                    val reviewMetric = userTrendMetric
                                        ?: readySnapshot?.preferredTrendMetric
                                        ?: ReviewMetric.USAGE_GAP
                                    mainVm.navigatePage(
                                        UsageGuardReviewRoute(
                                            selectedRange,
                                            reviewMetric,
                                        ),
                                    )
                                },
                            ),
                        shape = CircleShape,
                        variant = LiquidGlassPolicy.GlassVariant.Regular,
                        elevation = 6.dp,
                    ) {
                        Text(
                            text = homeResources.getString(R.string.i18n_home_full_review),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                },
            )
        },
    ) { contentPadding ->
        val palette = rememberAnalyticsPalette()
        val fontScale = LocalDensity.current.fontScale

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(
                    top = contentPadding.calculateTopPadding() + 4.dp,
                    start = itemHorizontalPadding,
                    end = itemHorizontalPadding,
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier.liquidGlassContentWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                LiquidGlassLargeTitle(
                    title = BottomNavItem.Analytics.label,
                    collapseFraction = { largeTitleCollapse },
                )

                // Global Time Range Selector
                val ranges = DigitalSelfDisciplineReviewPolicy.Range.entries
                AdaptiveSegmentedSelector(
                    items = ranges,
                    selectedIndex = ranges.indexOf(selectedRange).coerceAtLeast(0),
                    labelProvider = { it.label },
                    onSelect = { _, range -> vm.updateDashboardRange(range) },
                )

                // Compact single-row Sleep Estimates entry (always accessible)
                CompactEntryCard(
                    icon = PerfIcon.DarkMode,
                    title = homeResources.getString(R.string.i18n_home_sleep_estimates),
                    subtitle = homeResources.getString(R.string.i18n_home_review_your_last_phone_use_and_first),
                    onClick = { mainVm.navigatePage(SleepEstimateRoute) },
                )

                // Reinvented Question-Driven Insights (Report, Attention Timeline, Reopen Habits, Rule Review)
                when (val insights = insightsState.takeUnless {
                    it is AnalyticsInsightsState.Ready && it.bundle.range != selectedRange
                } ?: AnalyticsInsightsState.Loading) {
                    AnalyticsInsightsState.Loading -> Unit
                    AnalyticsInsightsState.Error -> {
                        AnalyticsSectionCard(
                            title = homeResources.getString(reportTitle(selectedRange)),
                            subtitle = homeResources.getString(R.string.analytics_insights_load_error),
                        ) {
                            TextButton(onClick = { vm.retryDashboard(selectedRange) }) {
                                Text(homeResources.getString(R.string.analytics_retry_insights))
                            }
                        }
                    }

                    is AnalyticsInsightsState.Ready -> {
                        val bundle = insights.bundle
                        val todayDate = bundle.dayStrip.lastOrNull()?.date ?: LocalDate.now()

                        // 0. Personal Report Banner (Apple Health / Oura style, no composite score)
                        WeeklyReportHeroCard(
                            report = bundle.reportPreview,
                            palette = palette,
                            onOpenReport = { mainVm.navigatePage(WeeklyReportRoute(range = selectedRange)) },
                        )

                        // 1. When is my attention most easily interrupted? (Daily Behavior Timeline)
                        AttentionTimelineCard(
                            dayStrip = bundle.dayStrip,
                            timeline = bundle.dailyTimeline,
                            today = todayDate,
                            palette = palette,
                            onSelectDate = { date -> vm.selectTimelineDate(date) },
                            onOpenFullReview = {
                                mainVm.navigatePage(
                                    UsageGuardReviewRoute(
                                        selectedRange,
                                        ReviewMetric.USAGE_GAP,
                                    ),
                                )
                            },
                        )

                        // 2. What repeated app-reopening habits do I have?
                        ReopenHabitCard(
                            snapshot = bundle.reopenHabit,
                            palette = palette,
                            onOpenAppReview = { targetKey ->
                                val matchingRule = bundle.ruleCatalog.rules.firstOrNull {
                                    it.targetId == targetKey || it.ruleKey == targetKey ||
                                        it.ruleKey == "usage_guard_app:$targetKey"
                                }
                                if (matchingRule != null) {
                                    mainVm.navigatePage(RuleReviewRoute(matchingRule.ruleKey, selectedRange))
                                } else {
                                    mainVm.navigatePage(
                                        UsageGuardReviewRoute(
                                            selectedRange,
                                            ReviewMetric.USAGE_GAP,
                                        ),
                                    )
                                }
                            },
                        )

                        // 3. Which rules are helping me? (Per-rule drill-down review)
                        RuleEffectivenessSectionCard(
                            catalog = bundle.ruleCatalog,
                            palette = palette,
                            onOpenRuleReview = { ruleKey ->
                                mainVm.navigatePage(
                                    RuleReviewRoute(
                                        ruleKey = ruleKey,
                                        initialRange = selectedRange,
                                    ),
                                )
                            },
                        )
                    }
                }

                // Deeper Period & Historical Exploration Header
                Column(
                    modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = homeResources.getString(R.string.analytics_deeper_exploration_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = homeResources.getString(R.string.analytics_deeper_exploration_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                val current = state.forRange(selectedRange)
                if (current !is DashboardState.Ready) {
                    DashboardStatus(current) { vm.retryDashboard(selectedRange) }
                } else {
                    val snapshot = current.snapshot
                    val m = snapshot.heroMetrics
                    val activeBreakdownTab = userBreakdownTab ?: snapshot.preferredBreakdownTab
                    val activeTrendMetric = when (val chosen = userTrendMetric ?: snapshot.preferredTrendMetric) {
                        ReviewMetric.INTERCEPT_INTERVAL -> ReviewMetric.INTERCEPT_INTERVAL
                        else -> ReviewMetric.USAGE_GAP
                    }

                    fun openReview(metric: ReviewMetric, period: Int? = null, cancelled: Boolean = false) {
                        mainVm.navigatePage(
                            UsageGuardReviewRoute(
                                selectedRange,
                                metric,
                                periodIndex = period,
                                cancellations = cancelled,
                            ),
                        )
                    }

                    val autoActionsAvailable = m.autoActionCount != null
                    if (!autoActionsAvailable) {
                        AnalyticsSectionCard(
                            title = homeResources.getString(R.string.i18n_home_auto_actions_unavailable_title),
                            subtitle = homeResources.getString(R.string.i18n_home_auto_actions_unavailable_body),
                        ) {
                            TextButton(onClick = { vm.retryDashboard(selectedRange) }) {
                                Text(homeResources.getString(R.string.i18n_home_auto_actions_retry))
                            }
                        }
                    }
                    if (snapshot.isEmpty) {
                        AnalyticsEmptyStateCard(
                            onConfigureRules = { mainVm.openPauseTab() },
                        )
                    } else {
                        // 1. Glanceable Hero Overview (Guarded Total vs Usage Requests)
                        HeroOverviewCard(
                            metrics = m,
                            palette = palette,
                            fontScale = fontScale,
                            onOpenRequests = { openReview(ReviewMetric.USAGE_GAP) },
                            onOpenBlocks = { openReview(ReviewMetric.INTERCEPT_INTERVAL) },
                            onOpenCancellations = { openReview(ReviewMetric.USAGE_GAP, cancelled = true) },
                            onOpenAutoActions = if (autoActionsAvailable) {
                                { mainVm.navigatePage(ActionLogRoute(executedScope = snapshot.autoActionScope)) }
                            } else null,
                        )

                        // 2. Top Activity Ranking (Apple Screen Time style horizontal bars; smart non-empty default tab)
                        AnalyticsSectionCard(
                            title = homeResources.getString(R.string.i18n_home_top_ranking_title),
                        ) {
                            val tabs = HomeDashboardPolicy.BreakdownTab.entries
                            AdaptiveSegmentedSelector(
                                items = tabs,
                                selectedIndex = tabs.indexOf(activeBreakdownTab).coerceAtLeast(0),
                                labelProvider = { it.label },
                                onSelect = { _, tab -> vm.updateDashboardBreakdownTab(tab) },
                            )
                            val slices = snapshot.slicesFor(activeBreakdownTab)
                            RankedHorizontalList(
                                slices = slices,
                                openSlice = { slice ->
                                    if (activeBreakdownTab == HomeDashboardPolicy.BreakdownTab.AutoActions) {
                                        snapshot.automaticActionsFor(slice)?.let { scope ->
                                            mainVm.navigatePage(ActionLogRoute(executedScope = scope))
                                        }
                                    } else {
                                        mainVm.navigatePage(
                                            rankingRoute(
                                                selectedRange,
                                                activeBreakdownTab,
                                                slices,
                                                slice,
                                            ),
                                        )
                                    }
                                },
                                canOpenSlice = {
                                    activeBreakdownTab != HomeDashboardPolicy.BreakdownTab.AutoActions ||
                                        it.actionLogGroup != null
                                },
                                semanticSummary = snapshot.breakdownSemanticSummary(activeBreakdownTab),
                                emptyText = when (activeBreakdownTab) {
                                    HomeDashboardPolicy.BreakdownTab.InterceptTargets,
                                    HomeDashboardPolicy.BreakdownTab.InterceptSources -> homeResources.getString(
                                        R.string.i18n_home_no_blocks_recorded,
                                        selectedRange.label,
                                    )
                                    HomeDashboardPolicy.BreakdownTab.AutoActions -> if (autoActionsAvailable) {
                                        homeResources.getString(R.string.i18n_home_no_auto_actions_recorded, selectedRange.label)
                                    } else {
                                        homeResources.getString(R.string.i18n_home_auto_actions_unavailable_title)
                                    }
                                    HomeDashboardPolicy.BreakdownTab.TopApps -> homeResources.getString(
                                        R.string.i18n_home_no_frequent_apps_recorded,
                                        selectedRange.label,
                                    )
                                    HomeDashboardPolicy.BreakdownTab.RequestTags -> homeResources.getString(
                                        R.string.i18n_home_no_request_tags_recorded,
                                        selectedRange.label,
                                    )
                                },
                                palette = palette,
                            )
                        }

                        // 3. Activity by Period (Clean bar chart with single peak badge in header)
                        AnalyticsSectionCard(
                            title = homeResources.getString(R.string.i18n_home_activity_by_period),
                            trailingBadge = m.peakOverviewLabel.takeUnless { it == "—" }?.let { peak ->
                                homeResources.getString(R.string.i18n_home_peak_badge, peak)
                            },
                        ) {
                            RhythmGroupedBarChart(
                                columns = snapshot.barColumns,
                                openPeriod = { index, blocks ->
                                    openReview(
                                        if (blocks) ReviewMetric.INTERCEPT_INTERVAL else ReviewMetric.USAGE_GAP,
                                        index,
                                    )
                                },
                                semanticSummary = snapshot.barSemanticSummary,
                                textRows = snapshot.barTextRows,
                                palette = palette,
                                scopeKey = selectedRange.name,
                                autoActionsAvailable = autoActionsAvailable,
                                openAutoActions = { period ->
                                    mainVm.navigatePage(ActionLogRoute(executedScope = snapshot.automaticActionsFor(period)))
                                },
                            )
                        }

                        // 4. Unified Rhythm & Period Comparison (merges comparison + longest gaps + trend chart)
                        val periodSubtitle = if (
                            m.currentPeriodRangeText.isNotBlank() &&
                            m.previousPeriodRangeText.isNotBlank()
                        ) {
                            homeResources.getString(
                                R.string.i18n_home_period_comparison_range,
                                m.currentPeriodRangeText,
                                m.previousPeriodRangeText,
                            )
                        } else {
                            null
                        }
                        AnalyticsSectionCard(
                            title = homeResources.getString(R.string.i18n_home_rhythm_section_title),
                            subtitle = periodSubtitle,
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    AverageComparisonRow(
                                        title = homeResources.getString(R.string.i18n_home_average_time_without_use),
                                        currentValue = m.averageGapText,
                                        previousValue = snapshot.usageGapTrend.previousAverageText,
                                        deltaText = m.gapDeltaText,
                                        deltaPositive = m.gapDeltaPositive,
                                        longestValue = m.longestGapText,
                                        validSamples = m.usageGapValidSamples,
                                        totalRecords = m.usageGapTotalRecords,
                                        accent = palette.resist,
                                        palette = palette,
                                        onClick = { openReview(ReviewMetric.USAGE_GAP) },
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                    )
                                    AverageComparisonRow(
                                        title = homeResources.getString(R.string.i18n_home_average_interval_between_blocks),
                                        currentValue = m.averageInterceptIntervalText,
                                        previousValue = snapshot.interceptIntervalTrend.previousAverageText,
                                        deltaText = m.interceptDeltaText,
                                        deltaPositive = m.interceptDeltaPositive,
                                        longestValue = m.longestBlockText,
                                        validSamples = m.interceptValidSamples,
                                        totalRecords = m.interceptTotalRecords,
                                        accent = palette.intercept,
                                        palette = palette,
                                        onClick = { openReview(ReviewMetric.INTERCEPT_INTERVAL) },
                                    )
                                }
                            }

                            val trendMetrics = listOf(
                                ReviewMetric.USAGE_GAP to homeResources.getString(R.string.i18n_home_time_without_use),
                                ReviewMetric.INTERCEPT_INTERVAL to homeResources.getString(R.string.i18n_home_time_between_blocks),
                            )
                            AdaptiveSegmentedSelector(
                                items = trendMetrics,
                                selectedIndex = trendMetrics.indexOfFirst { it.first == activeTrendMetric }.coerceAtLeast(0),
                                labelProvider = { it.second },
                                onSelect = { _, (metric, _) -> vm.updateDashboardTrendMetric(metric) },
                            )
                            val accent = if (activeTrendMetric == ReviewMetric.INTERCEPT_INTERVAL) {
                                palette.intercept
                            } else {
                                palette.resist
                            }
                            RhythmLineTrendChart(
                                presentation = snapshot.trendFor(activeTrendMetric),
                                accentColor = accent,
                                palette = palette,
                                scopeKey = "${selectedRange.name}_${activeTrendMetric.name}",
                            )
                            LiquidGlassTonalButton(onClick = { openReview(activeTrendMetric) }) {
                                Text(homeResources.getString(R.string.i18n_home_open_full_review_trends))
                                PerfIcon(
                                    imageVector = PerfIcon.KeyboardArrowRight,
                                    modifier = Modifier.size(18.dp),
                                    contentDescription = null,
                                )
                            }
                        }
                    }
                }

                // App Blocker allowed-window usage & comparison card (always synced with global range)
                AppBlockerUsageAnalyticsCard(
                    state = appBlockerAnalyticsState,
                    range = selectedRange,
                    palette = palette,
                    onRetry = { vm.retryDashboard(selectedRange) },
                    onConfigureAppBlocker = { mainVm.navigatePage(AppBlockerRoute) },
                    onOpenDetails = { filter, targetType, targetId ->
                        mainVm.navigatePage(
                            AppBlockerAnalyticsRoute(
                                initialRange = selectedRange,
                                initialFilter = filter,
                                initialTargetType = targetType,
                                initialTargetId = targetId,
                            ),
                        )
                    },
                )

                // Positive reinforcement streak, wins, and saved-time card
                PositiveReinforcementAnalyticsCard(
                    summary = positiveSummary,
                )

                // Unified Digital Life Visualization 2.0 Hub (7.1–7.5)
                AnalyticsSectionCard(
                    title = homeResources.getString(R.string.viz2_hub_title),
                    subtitle = homeResources.getString(R.string.viz2_hub_subtitle),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CompactEntryCard(
                            icon = PerfIcon.Schedule,
                            title = homeResources.getString(R.string.viz2_river_title),
                            subtitle = homeResources.getString(R.string.viz2_river_subtitle),
                            onClick = { mainVm.navigatePage(AttentionRiverRoute()) },
                        )
                        CompactEntryCard(
                            icon = PerfIcon.Autorenew,
                            title = homeResources.getString(R.string.viz2_flow_title),
                            subtitle = homeResources.getString(R.string.viz2_flow_subtitle),
                            onClick = { mainVm.navigatePage(BehaviorFlowRoute) },
                        )
                        CompactEntryCard(
                            icon = PerfIcon.GridApps,
                            title = homeResources.getString(R.string.viz2_map_title),
                            subtitle = homeResources.getString(R.string.viz2_map_subtitle),
                            onClick = { mainVm.navigatePage(AnnualLifeMapRoute()) },
                        )
                        if (digitalGardenEnabled) {
                            CompactEntryCard(
                                icon = PerfIcon.Eco,
                                title = homeResources.getString(R.string.digital_garden_title),
                                subtitle = homeResources.getString(R.string.digital_garden_entry_subtitle),
                                onClick = { mainVm.navigatePage(DigitalGardenRoute) },
                            )
                        }
                        CompactEntryCard(
                            icon = PerfIcon.Subscriptions,
                            title = homeResources.getString(R.string.viz2_yearbook_title),
                            subtitle = homeResources.getString(R.string.viz2_yearbook_subtitle),
                            onClick = { mainVm.navigatePage(AnnualReportRoute()) },
                        )
                    }
                }

                // Quiet methodology & privacy footer button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    TextButton(onClick = { showMethodologyDialog = true }) {
                        PerfIcon(
                            imageVector = PerfIcon.Info,
                            modifier = Modifier.size(16.dp),
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = homeResources.getString(R.string.i18n_home_methodology_button),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(contentPadding.calculateBottomPadding() + 24.dp))
            }
        }
    }
}
