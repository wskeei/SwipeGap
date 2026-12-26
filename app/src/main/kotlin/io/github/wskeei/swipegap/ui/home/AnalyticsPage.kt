package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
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
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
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
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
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
                .fillMaxWidth()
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

                // Reinvented Question-Driven Insights (Weekly Report, Attention Timeline, Reopen Habits, Rule Review)
                when (val insights = insightsState) {
                    AnalyticsInsightsState.Loading -> Unit
                    AnalyticsInsightsState.Error -> {
                        AnalyticsSectionCard(
                            title = homeResources.getString(R.string.analytics_weekly_report_title),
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

                        // 0. Personal Weekly Report Banner (Apple Health / Oura style, no composite score)
                        WeeklyReportHeroCard(
                            report = bundle.weeklyReportPreview,
                            palette = palette,
                            onOpenReport = { mainVm.navigatePage(WeeklyReportRoute(initialWeekOffset = 0)) },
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

                if (digitalGardenEnabled) {
                    CompactEntryCard(
                        icon = PerfIcon.Eco,
                        title = homeResources.getString(R.string.digital_garden_title),
                        subtitle = homeResources.getString(R.string.digital_garden_entry_subtitle),
                        onClick = { mainVm.navigatePage(DigitalGardenRoute) },
                    )
                }

                // Compact single-row Sleep Estimates entry (always accessible)
                CompactEntryCard(
                    icon = PerfIcon.DarkMode,
                    title = homeResources.getString(R.string.i18n_home_sleep_estimates),
                    subtitle = homeResources.getString(R.string.i18n_home_review_your_last_phone_use_and_first),
                    onClick = { mainVm.navigatePage(SleepEstimateRoute) },
                )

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

@Composable
private fun HeroOverviewCard(
    metrics: HomeDashboardPolicy.HeroMetrics,
    palette: AnalyticsPalette,
    fontScale: Float,
    onOpenRequests: () -> Unit,
    onOpenBlocks: () -> Unit,
    onOpenCancellations: () -> Unit,
    onOpenAutoActions: (() -> Unit)?,
) {
    val homeResources = LocalResources.current
    val autoCount = metrics.autoActionCount
    val guardedSum = metrics.totalGuardedCount

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top headline pair: Guarded Total vs Usage Requests
            val guardedHeadline: @Composable (Modifier) -> Unit = { m ->
                Column(
                    modifier = m,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = homeResources.getString(R.string.i18n_home_guarded_total_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = guardedSum?.toString() ?: "—",
                            style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (guardedSum != null) Text(
                            text = homeResources.getString(R.string.i18n_home_occurrences),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }
                }
            }

            val requestsHeadline: @Composable (Modifier) -> Unit = { m ->
                Column(
                    modifier = m
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onOpenRequests)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(palette.request),
                        )
                        Text(
                            text = homeResources.getString(R.string.i18n_home_usage_grants_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "${metrics.requestCount}",
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = homeResources.getString(R.string.i18n_home_occurrences),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    }
                    Text(
                        text = homeResources.getString(
                            R.string.i18n_home_authorized_short,
                            metrics.totalUsedDurationText,
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth < 310.dp || fontScale >= 1.35f) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        guardedHeadline(Modifier.fillMaxWidth())
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        requestsHeadline(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        guardedHeadline(Modifier.weight(1.1f))
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(vertical = 4.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                .size(width = 1.dp, height = 44.dp),
                        )
                        requestsHeadline(Modifier.weight(1f))
                    }
                }
            }

            // Proportional segmented composition bar for Guarded interventions
            if (guardedSum != null && guardedSum > 0) {
                val segments = listOf(
                    metrics.interceptCount to palette.intercept,
                    metrics.resistedCount to palette.resist,
                    (autoCount ?: 0) to palette.warning,
                ).filter { it.first > 0 }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    segments.forEach { (count, color) ->
                        Box(
                            modifier = Modifier
                                .weight(count.toFloat())
                                .fillMaxHeight()
                                .background(color),
                        )
                    }
                }
            }

            // 3 clickable breakdown pills (width-aware reflow so counts & percentages never ellipsize)
            val blocksValue = "${metrics.interceptCount}"
            val cancelValue = if (metrics.resistRateText != "—") {
                "${metrics.resistedCount} · ${metrics.resistRateText}"
            } else {
                "${metrics.resistedCount}"
            }
            val autoValue = autoCount?.toString() ?: "—"
            val blocksCell: @Composable (Modifier) -> Unit = { m ->
                HeroSubMetricTile(
                    accent = palette.intercept,
                    label = homeResources.getString(R.string.i18n_home_blocks_alt),
                    value = blocksValue,
                    onClick = onOpenBlocks,
                    modifier = m,
                )
            }
            val cancelCell: @Composable (Modifier) -> Unit = { m ->
                HeroSubMetricTile(
                    accent = palette.resist,
                    label = homeResources.getString(R.string.i18n_home_times_you_stepped_away),
                    value = cancelValue,
                    onClick = onOpenCancellations,
                    modifier = m,
                )
            }
            val autoCell: @Composable (Modifier) -> Unit = { m ->
                HeroSubMetricTile(
                    accent = palette.warning,
                    label = HomePhrase.AUTO.text(),
                    value = autoValue,
                    onClick = onOpenAutoActions,
                    modifier = m,
                )
            }

            val density = LocalDensity.current
            val textMeasurer = rememberTextMeasurer()
            val tileValStyle = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val availPx = with(density) { maxWidth.toPx() }
                val gapPx = with(density) { 8.dp.toPx() }
                val padPx = with(density) { 20.dp.toPx() }
                val threeColInnerPx = ((availPx - gapPx * 2f) / 3f - padPx).coerceAtLeast(0f)
                val twoColInnerPx = ((availPx - gapPx) / 2f - padPx).coerceAtLeast(0f)
                val maxValPx = listOf(blocksValue, cancelValue, autoValue).maxOf {
                    textMeasurer.measure(it, style = tileValStyle, maxLines = 1).size.width.toFloat()
                }
                when {
                    fontScale <= 1.25f && maxValPx <= threeColInnerPx -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            blocksCell(Modifier.weight(1f).fillMaxHeight())
                            cancelCell(Modifier.weight(1f).fillMaxHeight())
                            autoCell(Modifier.weight(1f).fillMaxHeight())
                        }
                    }

                    fontScale < 1.5f && maxValPx <= twoColInnerPx -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                blocksCell(Modifier.weight(1f).fillMaxHeight())
                                cancelCell(Modifier.weight(1f).fillMaxHeight())
                            }
                            autoCell(Modifier.fillMaxWidth())
                        }
                    }

                    else -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            blocksCell(Modifier.fillMaxWidth())
                            cancelCell(Modifier.fillMaxWidth())
                            autoCell(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroSubMetricTile(
    accent: Color,
    label: String,
    value: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun AnalyticsEmptyStateCard(
    onConfigureRules: () -> Unit,
) {
    val homeResources = LocalResources.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PerfIcon(
                imageVector = PerfIcon.VerifiedUser,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary,
                contentDescription = null,
            )
            Text(
                text = HomePhrase.EMPTY.text(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = HomePhrase.SCOPE.text(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LiquidGlassTonalButton(onClick = onConfigureRules) {
                Text(homeResources.getString(R.string.i18n_home_empty_action_go_pause))
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    modifier = Modifier.size(18.dp),
                    contentDescription = null,
                )
            }
        }
    }
}

@Composable
private fun CompactEntryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PerfIcon(
                imageVector = icon,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.primary,
                contentDescription = null,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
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
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                contentDescription = null,
            )
        }
    }
}

@Composable
private fun AnalyticsMethodologyDialog(onDismiss: () -> Unit) {
    val homeResources = LocalResources.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(homeResources.getString(R.string.i18n_home_methodology_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(HomePhrase.SCOPE.text(), style = MaterialTheme.typography.bodySmall)
                Text(
                    homeResources.getString(R.string.i18n_home_auto_actions_retention),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(HomePhrase.CANCEL_BASE.text(), style = MaterialTheme.typography.bodySmall)
                Text(HomePhrase.GRANT_NOTE.text(), style = MaterialTheme.typography.bodySmall)
                Text(
                    homeResources.getString(R.string.i18n_home_totals_not_compared_note),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(HomePhrase.TAG_BASE.text(), style = MaterialTheme.typography.bodySmall)
                Text(
                    homeResources.getString(R.string.i18n_home_statistics_stay_on_this_device_this_review),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(homeResources.getString(R.string.i18n_home_methodology_close))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> AdaptiveSegmentedSelector(
    items: List<T>,
    selectedIndex: Int,
    labelProvider: (T) -> String,
    onSelect: (Int, T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val homeResources = LocalResources.current
    if (items.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val maxNeededSegmentDp = items.maxOf { item ->
            val label = labelProvider(item)
            val charUnits = label.sumOf { ch -> if (ch.code >= 0x2E80) 15 else 9 }
            charUnits * fontScale + 18f
        }
        val availableSegmentDp = ((maxWidth.value - 6f) / items.size.coerceAtLeast(1)).coerceAtLeast(0f)
        val fitsSegmented = fontScale <= 1.3f && maxNeededSegmentDp <= availableSegmentDp

        if (fitsSegmented) {
            LiquidGlassSegmentedControl(
                items = items,
                selectedIndex = safeIndex,
                labelProvider = labelProvider,
                onSelect = onSelect,
                modifier = Modifier.minimumInteractiveComponentSize(),
            )
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEachIndexed { index, item ->
                    val label = labelProvider(item)
                    val isSelected = index == safeIndex
                    LiquidGlassChip(
                        label = label,
                        selected = isSelected,
                        onClick = { onSelect(index, item) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics {
                                stateDescription = if (isSelected) {
                                    homeResources.getString(R.string.i18n_pages_selected, label)
                                } else {
                                    homeResources.getString(R.string.i18n_pages_not_selected, label)
                                }
                            },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AverageComparisonRow(
    title: String,
    currentValue: String,
    previousValue: String,
    deltaText: String,
    deltaPositive: Boolean?,
    longestValue: String,
    validSamples: Int,
    totalRecords: Int,
    accent: Color,
    palette: AnalyticsPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val homeResources = LocalResources.current
    val fontScale = LocalDensity.current.fontScale
    val hasComparison = deltaText != "—"
    val sampleCaption = when {
        longestValue != "—" && (validSamples > 0 || totalRecords > 0) ->
            homeResources.getString(
                R.string.i18n_home_comparison_longest_and_samples,
                longestValue,
                validSamples.toString(),
                totalRecords.toString(),
            )
        validSamples > 0 || totalRecords > 0 ->
            homeResources.getString(
                R.string.i18n_home_comparison_samples_short,
                validSamples.toString(),
                totalRecords.toString(),
            )
        else ->
            homeResources.getString(R.string.i18n_home_comparison_no_samples)
    }
    val prevSummary = if (hasComparison) {
        homeResources.getString(
            R.string.i18n_home_previous_and_change,
            previousValue,
            deltaText,
        )
    } else {
        homeResources.getString(R.string.i18n_home_no_comparable_previous_sample)
    }
    val rowSemantics = homeResources.getString(
        R.string.i18n_home_comparison_row_semantics,
        title,
        currentValue,
        prevSummary,
        sampleCaption,
    )
    val deltaTint = when (deltaPositive) {
        true -> palette.resist
        false -> palette.warning
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val deltaContainer = when (deltaPositive) {
        true -> palette.resist.copy(alpha = 0.14f)
        false -> palette.warning.copy(alpha = 0.14f)
        null -> MaterialTheme.colorScheme.surfaceContainerHighest
    }

    val valueBlock: @Composable (Alignment.Horizontal) -> Unit = { horizontalAlign ->
        Column(
            horizontalAlignment = horizontalAlign,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = currentValue,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (hasComparison) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = deltaContainer,
                    ) {
                        Text(
                            text = deltaText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = deltaTint,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = homeResources.getString(
                            R.string.i18n_home_comparison_prev_short,
                            previousValue,
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    text = homeResources.getString(R.string.i18n_home_no_comparable_previous_sample),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = rowSemantics
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val stackValues = maxWidth < 310.dp || fontScale >= 1.25f
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (stackValues) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    valueBlock(Alignment.Start)
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                            )
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        valueBlock(Alignment.End)
                    }
                }
                Text(
                    text = sampleCaption,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            contentDescription = null,
        )
    }
}

@Composable
internal fun AnalyticsSectionCard(
    title: String,
    subtitle: String? = null,
    trailingBadge: String? = null,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    if (!trailingBadge.isNullOrBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Text(
                                text = trailingBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            content()
        }
    }
}

@Composable
internal fun DashboardStatus(state: DashboardState, retry: () -> Unit) {
    val homeResources = LocalResources.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state is DashboardState.Error) {
                Text(
                    text = homeResources.getString(R.string.i18n_home_stats_unavailable_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = homeResources.getString(R.string.i18n_home_stats_unavailable_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LiquidGlassTonalButton(onClick = retry) {
                    Text(HomePhrase.RETRY.text())
                }
            } else {
                Text(
                    text = HomePhrase.LOADING.text(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    text = homeResources.getString(R.string.i18n_home_loading_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
