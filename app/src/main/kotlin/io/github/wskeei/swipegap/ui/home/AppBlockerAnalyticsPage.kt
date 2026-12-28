package io.github.wskeei.swipegap.ui.home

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.AppBlockerAnalyticsRepository
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.ui.AppBlockerRoute
import io.github.wskeei.swipegap.ui.component.AppIcon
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
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.localDayState
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy.TargetFilter
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
data class AppBlockerAnalyticsRoute(
    val initialRange: DigitalSelfDisciplineReviewPolicy.Range = DigitalSelfDisciplineReviewPolicy.Range.SevenDays,
    val initialFilter: TargetFilter = TargetFilter.All,
    val initialTargetType: Int? = null,
    val initialTargetId: String? = null,
) : NavKey

class AppBlockerAnalyticsVm : BaseViewModel() {
    private val todayFlow = localDayState(viewModelScope)
    val rangeFlow = MutableStateFlow(DigitalSelfDisciplineReviewPolicy.Range.SevenDays)
    private val retryFlow = MutableStateFlow(0)
    private val whileVisible = SharingStarted.WhileSubscribed(replayExpirationMillis = 0)

    val stateFlow = combine(todayFlow, rangeFlow, retryFlow) { day, range, _ -> day to range }
        .flatMapLatest { (day, range) ->
            flow<AppBlockerAnalyticsState> {
                emit(AppBlockerAnalyticsState.Loading)
                AppBlockerAnalyticsRepository.observeSnapshot(range, day.date) {
                    appInfoMapFlow.value[it]?.name
                }.collect { emit(AppBlockerAnalyticsState.Ready(it)) }
            }.catch { emit(AppBlockerAnalyticsState.Error) }
        }
        .stateIn(viewModelScope, whileVisible, AppBlockerAnalyticsState.Loading)

    fun setRange(range: DigitalSelfDisciplineReviewPolicy.Range) {
        rangeFlow.value = range
    }

    fun retry() {
        retryFlow.value++
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppBlockerAnalyticsPage(route: AppBlockerAnalyticsRoute) {
    val resources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<AppBlockerAnalyticsVm>()

    var initialized by rememberSaveable { mutableStateOf(false) }
    if (!initialized) {
        vm.setRange(route.initialRange)
        initialized = true
    }

    val range by vm.rangeFlow.collectAsState()
    val state by vm.stateFlow.collectAsState()
    var filter by rememberSaveable { mutableStateOf(route.initialFilter) }
    var selectedTargetType by rememberSaveable { mutableStateOf(route.initialTargetType) }
    var selectedTargetId by rememberSaveable { mutableStateOf(route.initialTargetId) }

    val palette = rememberAnalyticsPalette()
    val fontScale = LocalDensity.current.fontScale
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
                title = { Text(resources.getString(R.string.app_blocker_analytics_detail_title)) },
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "large_title") {
                AnalyticsCenteredSlot {
                    LiquidGlassLargeTitle(
                        title = resources.getString(R.string.app_blocker_analytics_detail_title),
                        collapseFraction = { largeTitleCollapse },
                    )
                }
            }

            item(key = "range_selector") {
                AnalyticsCenteredSlot {
                    val ranges = DigitalSelfDisciplineReviewPolicy.Range.entries
                    LiquidGlassSegmentedControl(
                        items = ranges,
                        selectedIndex = ranges.indexOf(range).coerceAtLeast(0),
                        labelProvider = { it.label },
                        onSelect = { _, next -> vm.setRange(next) },
                    )
                }
            }

            item(key = "filter_selector") {
                AnalyticsCenteredSlot {
                    val filters = listOf(
                        TargetFilter.All to resources.getString(R.string.app_blocker_analytics_filter_all),
                        TargetFilter.Groups to resources.getString(R.string.app_blocker_analytics_filter_groups),
                        TargetFilter.Apps to resources.getString(R.string.app_blocker_analytics_filter_apps),
                    )
                    LiquidGlassSegmentedControl(
                        items = filters,
                        selectedIndex = filters.indexOfFirst { it.first == filter }.coerceAtLeast(0),
                        labelProvider = { it.second },
                        onSelect = { _, (next, _) ->
                            filter = next
                            selectedTargetType = null
                            selectedTargetId = null
                        },
                    )
                }
            }

            when (val current = state) {
                AppBlockerAnalyticsState.Loading -> {
                    item(key = "loading") {
                        AnalyticsCenteredSlot {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }

                AppBlockerAnalyticsState.Error -> {
                    item(key = "error") {
                        AnalyticsCenteredSlot {
                            LiquidGlassGroupedCard {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = resources.getString(R.string.app_blocker_analytics_load_error),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                    TextButton(onClick = vm::retry) {
                                        Text(resources.getString(R.string.app_blocker_analytics_retry))
                                    }
                                }
                            }
                        }
                    }
                }

                is AppBlockerAnalyticsState.Ready -> {
                    val snapshot = current.snapshot
                    val visibleItems = snapshot.items(filter)
                    val focusedTarget = if (selectedTargetType != null && selectedTargetId != null) {
                        visibleItems.firstOrNull {
                            it.targetType == selectedTargetType && it.targetId == selectedTargetId
                        } ?: snapshot.allItems.firstOrNull {
                            it.targetType == selectedTargetType && it.targetId == selectedTargetId
                        }
                    } else null

                    if (!snapshot.hasData) {
                        item(key = "empty") {
                            AnalyticsCenteredSlot {
                                LiquidGlassGroupedCard {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Text(
                                            text = resources.getString(R.string.app_blocker_analytics_empty),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        LiquidGlassTonalButton(
                                            onClick = { mainVm.navigatePage(AppBlockerRoute) },
                                        ) {
                                            Text(resources.getString(R.string.app_blocker_analytics_empty_cta))
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Target quick chips (All + each group/app)
                        if (visibleItems.isNotEmpty()) {
                            item(key = "target_chips") {
                                AnalyticsCenteredSlot {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        LiquidGlassChip(
                                            label = resources.getString(R.string.app_blocker_analytics_target_detail_all),
                                            selected = focusedTarget == null,
                                            onClick = {
                                                selectedTargetType = null
                                                selectedTargetId = null
                                            },
                                        )
                                        visibleItems.forEach { item ->
                                            val isSelected = focusedTarget != null &&
                                                focusedTarget.targetType == item.targetType &&
                                                focusedTarget.targetId == item.targetId
                                            LiquidGlassChip(
                                                label = item.label,
                                                selected = isSelected,
                                                onClick = {
                                                    selectedTargetType = item.targetType
                                                    selectedTargetId = item.targetId
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Summary & Daily Comparison Card
                        item(key = "summary_and_chart") {
                            AnalyticsCenteredSlot {
                                val days = range.days.coerceAtLeast(1L)
                                val currentTotal = focusedTarget?.currentMs ?: when (filter) {
                                    TargetFilter.All -> snapshot.totalUsageMs
                                    TargetFilter.Groups -> snapshot.groupTotalMs
                                    TargetFilter.Apps -> snapshot.appTotalMs
                                }
                                val prevTotal = focusedTarget?.previousMs ?: when (filter) {
                                    TargetFilter.All -> snapshot.previousTotalUsageMs
                                    TargetFilter.Groups -> snapshot.previousGroupTotalMs
                                    TargetFilter.Apps -> snapshot.previousAppTotalMs
                                }
                                val currentAvg = currentTotal / days
                                val prevAvg = prevTotal / days
                                val direction = AppBlockerAnalyticsPolicy.trend(currentTotal, prevTotal)
                                val deltaPct = if (prevTotal == 0L) null else (currentTotal - prevTotal) * 100.0 / prevTotal
                                val columns = remember(snapshot, filter, focusedTarget) {
                                    if (focusedTarget != null) {
                                        AppBlockerAnalyticsPresentation.columnsForTarget(focusedTarget)
                                    } else {
                                        AppBlockerAnalyticsPresentation.columnsForFilter(snapshot, filter)
                                    }
                                }

                                LiquidGlassGroupedCard {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        Text(
                                            text = focusedTarget?.label
                                                ?: resources.getString(R.string.app_blocker_analytics_daily_chart_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        AppBlockerMetricHeader(
                                            isToday = range == DigitalSelfDisciplineReviewPolicy.Range.Today,
                                            totalMs = currentTotal,
                                            previousTotalMs = prevTotal,
                                            dailyAvgMs = currentAvg,
                                            previousDailyAvgMs = prevAvg,
                                            isInProgress = snapshot.isInProgress,
                                            direction = direction,
                                            deltaPercent = deltaPct,
                                            palette = palette,
                                            fontScale = fontScale,
                                        )
                                        if (columns.isNotEmpty()) {
                                            AppBlockerDailyComparisonBarChart(
                                                columns = columns,
                                                dailyAverageMs = currentAvg,
                                                totalMs = currentTotal,
                                                deltaSummaryText = if (snapshot.isInProgress) {
                                                    resources.getString(R.string.analytics_weekly_report_current_badge)
                                                } else AppBlockerAnalyticsPresentation.formatDeltaSummary(
                                                    resources,
                                                    direction,
                                                    deltaPct,
                                                ),
                                                palette = palette,
                                                scopeKey = "${range.name}_${filter.name}_${focusedTarget?.targetType}_${focusedTarget?.targetId}",
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Group member breakdown when an App Group is focused
                        if (focusedTarget != null &&
                            focusedTarget.targetType == BlockTimeRule.TARGET_TYPE_GROUP &&
                            focusedTarget.memberBreakdown.isNotEmpty()
                        ) {
                            item(key = "member_breakdown") {
                                AnalyticsCenteredSlot {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        LiquidGlassSectionHeader(
                                            title = resources.getString(R.string.app_blocker_analytics_member_breakdown_title),
                                            modifier = Modifier.padding(horizontal = 0.dp),
                                        )
                                        LiquidGlassGroupedCard {
                                            focusedTarget.memberBreakdown.forEachIndexed { index, member ->
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    ) {
                                                        AppIcon(
                                                            appId = member.packageName,
                                                            modifier = Modifier.size(30.dp),
                                                        )
                                                        Text(
                                                            text = member.appLabel,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        Text(
                                                            text = "${
                                                                AppBlockerAnalyticsPresentation.formatDuration(
                                                                    resources,
                                                                    member.totalMs,
                                                                )
                                                            } · ${(member.share * 100f).roundToInt()}%",
                                                            style = MaterialTheme.typography.labelMedium.copy(
                                                                fontFeatureSettings = "tnum",
                                                            ),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                    LinearProgressIndicator(
                                                        progress = { member.share.coerceIn(0f, 1f) },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(5.dp)
                                                            .clip(CircleShape),
                                                        color = palette.intercept,
                                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                    )
                                                }
                                                if (index != focusedTarget.memberBreakdown.lastIndex) {
                                                    LiquidGlassInsetDivider(startIndent = 56.dp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Ranked list of all visible groups & apps
                        if (visibleItems.isNotEmpty()) {
                            item(key = "ranking_list") {
                                AnalyticsCenteredSlot {
                                    val maxItemMs = visibleItems.maxOf { it.currentMs }.coerceAtLeast(1L)
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        LiquidGlassSectionHeader(
                                            title = when (filter) {
                                                TargetFilter.All -> resources.getString(R.string.app_blocker_analytics_filter_all)
                                                TargetFilter.Groups -> resources.getString(R.string.app_blocker_analytics_filter_groups)
                                                TargetFilter.Apps -> resources.getString(R.string.app_blocker_analytics_filter_apps)
                                            },
                                            modifier = Modifier.padding(horizontal = 0.dp),
                                        )
                                        LiquidGlassGroupedCard {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                visibleItems.forEachIndexed { idx, item ->
                                                    AppBlockerTargetUsageRow(
                                                        item = item,
                                                        maxItemMs = maxItemMs,
                                                        showDailyAvg = range != DigitalSelfDisciplineReviewPolicy.Range.Today,
                                                        palette = palette,
                                                        onClick = {
                                                            selectedTargetType = item.targetType
                                                            selectedTargetId = item.targetId
                                                        },
                                                    )
                                                    if (idx != visibleItems.lastIndex) {
                                                        LiquidGlassInsetDivider(startIndent = 44.dp, endIndent = 4.dp)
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
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun AnalyticsCenteredSlot(content: @Composable () -> Unit) {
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
