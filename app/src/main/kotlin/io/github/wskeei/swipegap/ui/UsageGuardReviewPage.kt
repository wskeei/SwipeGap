package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.home.HomePhrase
import io.github.wskeei.swipegap.ui.home.HomeDashboardPolicy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import io.github.wskeei.swipegap.data.ExecutedActionScope
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UsageReviewRow
import io.github.wskeei.swipegap.data.SelfControlIntervalRepository
import io.github.wskeei.swipegap.ui.component.DigitalSelfDisciplineReviewPresentation
import io.github.wskeei.swipegap.ui.component.DigitalSelfDisciplineTrendChart
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.itemPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow
import java.time.LocalDate
import java.time.ZoneId

sealed interface DigitalSelfDisciplineReviewUiState {
    data object Loading : DigitalSelfDisciplineReviewUiState
    data class Ready(
        val selection: UsageGuardReviewRoute,
        val summary: DigitalSelfDisciplineReviewPolicy.ReviewSummary,
    ) : DigitalSelfDisciplineReviewUiState
    data class Cancelled(
        val selection: UsageGuardReviewRoute,
        val total: Int,
        val recent: List<DigitalSelfDisciplineReviewPresentation.RecentRow>,
    ) : DigitalSelfDisciplineReviewUiState
    data class Error(val message: String) : DigitalSelfDisciplineReviewUiState
}

class UsageGuardReviewVm(initial: UsageGuardReviewRoute) : BaseViewModel() {
    private val repository by lazy { SelfControlIntervalRepository.fromDb() }
    val selectionFlow = MutableStateFlow(initial)
    private val retryFlow = MutableStateFlow(0)
    private val todayFlow = localDayState(viewModelScope)

    val reviewUiStateFlow = combine(selectionFlow, todayFlow, retryFlow) { route, today, _ ->
        route to today
    }.flatMapLatest { (route, today) ->
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(route.range, today.date, today.zoneId)
        val previousBounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            route.range, today.date.minusDays(route.range.days), today.zoneId,
        )
        val current = repository.observeReviewSource(bounds.startAt, bounds.endAt)
        val results: kotlinx.coroutines.flow.Flow<DigitalSelfDisciplineReviewUiState> = if (route.cancellations) {
            current.map { source ->
                val events = route.filter(source, bounds).interceptEvents.filter {
                    it.eventKind == SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED
                }
                val formatter = java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(today.zoneId)
                DigitalSelfDisciplineReviewUiState.Cancelled(route, events.size, events.asReversed().map {
                    DigitalSelfDisciplineReviewPresentation.RecentRow(
                        formatter.format(java.time.Instant.ofEpochMilli(it.occurredAt)),
                        it.subjectLabel.ifBlank { it.subjectId },
                    )
                })
            }
        } else {
            combine(current, repository.observeReviewSource(previousBounds.startAt, previousBounds.endAt)) { now, previous ->
                val before = route.filter(previous, previousBounds)
                val filtered = route.filter(now, bounds)
                val previousSummary = DigitalSelfDisciplineReviewPolicy.summarize(
                    before.usageRows, before.interceptEvents, previousBounds, route.type, route.kind,
                )
                DigitalSelfDisciplineReviewUiState.Ready(route, DigitalSelfDisciplineReviewPolicy.summarize(
                    filtered.usageRows, filtered.interceptEvents, bounds, route.type, route.kind,
                    previousSummary = previousSummary,
                ))
            }
        }
        results.onStart { emit(DigitalSelfDisciplineReviewUiState.Loading) }.catch {
            emit(DigitalSelfDisciplineReviewUiState.Error(pagesText(R.string.i18n_pages_review_data_temporarily_unavailable)))
        }.flowOn(Dispatchers.Default)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DigitalSelfDisciplineReviewUiState.Loading)

    fun automaticActionScope(route: UsageGuardReviewRoute): ExecutedActionScope {
        val today = todayFlow.value
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(route.range, today.date, today.zoneId)
        val period = route.periodIndex?.let { HomeDashboardPolicy.periods(bounds).getOrNull(it) }
        return ExecutedActionScope(period?.startAt ?: bounds.startAt, period?.endAt ?: bounds.endAt)
    }

    fun retry() = retryFlow.update { it + 1 }

    fun updateRange(range: ReviewRange) = selectionFlow.update {
        it.copy(range = range, periodIndex = null)
    }

    fun updateReviewType(type: ReviewType) = selectionFlow.update {
        UsageGuardReviewRoute(it.range, DigitalSelfDisciplineReviewPresentation.defaultMetric(type))
    }

    fun updateMetric(metric: ReviewMetric) = selectionFlow.update { it.copy(metric = metric) }

    fun updateInterceptFilter(filter: ReviewKind) = selectionFlow.update {
        UsageGuardReviewRoute(it.range, it.metric, filter)
    }

    fun openCancellations() = selectionFlow.update {
        UsageGuardReviewRoute(it.range, ReviewMetric.USAGE_GAP, cancellations = true)
    }

    fun clearFilter() = selectionFlow.update { UsageGuardReviewRoute(it.range, it.metric) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UsageGuardReviewPage(route: UsageGuardReviewRoute = UsageGuardReviewRoute()) {
    val pageResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<UsageGuardReviewVm> { UsageGuardReviewVm(route) }
    val selected by vm.selectionFlow.collectAsState()
    val selectedRange = selected.range
    val selectedType = selected.type
    val selectedFilter = selected.kind
    val selectedMetric = selected.metric
    val reviewState by vm.reviewUiStateFlow.collectAsState()
    var showDefinitionsDialog by remember { mutableStateOf(false) }

    if (showDefinitionsDialog) {
        val readyUsage = (reviewState as? DigitalSelfDisciplineReviewUiState.Ready)
            ?.summary
            ?.let { it to it.usageDetails }
        AlertDialog(
            onDismissRequest = { showDefinitionsDialog = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_definitions_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(HomePhrase.FORMULA.text(), style = MaterialTheme.typography.bodySmall)
                    Text(HomePhrase.TAG_BASE.text(), style = MaterialTheme.typography.bodySmall)
                    readyUsage?.let { (summary, details) ->
                        if (details != null) {
                            Text(
                                text = "${HomePhrase.ENDED.text()} · " + pageResources.getString(
                                    R.string.i18n_pages_ended_active_count,
                                    (summary.eventCount - details.activeCount).coerceAtLeast(0).toString(),
                                    details.activeCount.toString(),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_cancelled_requests_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showDefinitionsDialog = false }) {
                    Text(pageResources.getString(R.string.i18n_home_methodology_close))
                }
            },
        )
    }

    LiquidGlassScaffold(
        topBar = {
            PerfTopAppBar(
                navigationIcon = {
                    PerfIconButton(PerfIcon.ArrowBack, onClick = { mainVm.popPage() })
                },
                title = { Text(pageResources.getString(R.string.i18n_pages_self_discipline_review)) },
                actions = {
                    PerfIconButton(
                        imageVector = PerfIcon.Info,
                        contentDescription = pageResources.getString(R.string.i18n_pages_definitions_title),
                        onClick = { showDefinitionsDialog = true },
                    )
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.scaffoldPadding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "filters") {
                Card(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp).itemPadding(),
                    shape = LiquidGlassShapes.Card,
                    colors = surfaceCardColors,
                    border = liquidGlassContentBorder(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (selected.filtered) {
                            val readyState = (reviewState as? DigitalSelfDisciplineReviewUiState.Ready)?.takeIf { it.selection == selected }
                            val readyPeriodLabel = readyState?.let { st ->
                                selected.periodIndex?.let { idx ->
                                    HomeDashboardPolicy.periods(st.summary.bounds).getOrNull(idx)?.fullLabel
                                }
                            }
                            val readyTargetLabel = readyState?.let { st ->
                                if (selected.target == null) null
                                else if (selected.tags) {
                                    st.summary.usageDetails?.tagBreakdown?.find { reviewId(it.key) == selected.target }?.label
                                } else {
                                    st.summary.rankedTargets.firstOrNull()?.label
                                }
                            }
                            val appInfoMap by appInfoMapFlow.collectAsState()
                            val fallbackTargetLabel = selected.target?.let { targetKey ->
                                if (selected.tags) null
                                else appInfoMap[targetKey]?.name?.takeIf { it.isNotBlank() }
                                    ?: targetKey.substringAfter(':', "").takeIf { it.isNotBlank() }?.let { appInfoMap[it]?.name }
                            }
                            val activeFilterName = when {
                                selected.cancellations -> HomePhrase.CANCEL.text()
                                selected.exclude.isNotEmpty() -> HomePhrase.OTHER.text()
                                !readyPeriodLabel.isNullOrBlank() && !readyTargetLabel.isNullOrBlank() -> "$readyTargetLabel · $readyPeriodLabel"
                                !readyTargetLabel.isNullOrBlank() -> readyTargetLabel
                                !readyPeriodLabel.isNullOrBlank() -> readyPeriodLabel
                                !fallbackTargetLabel.isNullOrBlank() -> fallbackTargetLabel
                                else -> HomePhrase.FILTER.text()
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    itemVerticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = pageResources.getString(
                                            R.string.i18n_pages_active_filter_label,
                                            activeFilterName,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    TextButton(onClick = vm::clearFilter) {
                                        Text(HomePhrase.CLEAR.text())
                                    }
                                }
                            }
                        }
                        val ranges = DigitalSelfDisciplineReviewPolicy.Range.entries
                        ReviewAdaptiveSelector(
                            items = ranges,
                            selectedIndex = ranges.indexOf(selectedRange).coerceAtLeast(0),
                            labelProvider = { it.label },
                            onSelect = { _, range -> vm.updateRange(range) },
                        )
                        val reviewTypes = DigitalSelfDisciplineReviewPolicy.ReviewType.entries
                        ReviewAdaptiveSelector(
                            items = reviewTypes,
                            selectedIndex = selectedType.ordinal,
                            labelProvider = { it.label },
                            onSelect = { _, type -> vm.updateReviewType(type) },
                        )
                        if (DigitalSelfDisciplineReviewPresentation.showInterceptFilters(selectedType)) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.entries.forEach { filter ->
                                    LiquidGlassChip(
                                        label = filter.label,
                                        selected = selectedFilter == filter,
                                        onClick = { vm.updateInterceptFilter(filter) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .semantics {
                                                stateDescription = if (selectedFilter == filter) {
                                                    pageResources.getString(R.string.i18n_pages_selected, filter.label)
                                                } else {
                                                    pageResources.getString(R.string.i18n_pages_not_selected, filter.label)
                                                }
                                            },
                                    )
                                }
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiquidGlassChip(
                                label = pageResources.getString(R.string.i18n_pages_quick_cancellations),
                                selected = selected.cancellations,
                                onClick = {
                                    if (selected.cancellations) vm.clearFilter() else vm.openCancellations()
                                },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                            LiquidGlassChip(
                                label = pageResources.getString(R.string.i18n_pages_quick_auto_actions),
                                selected = false,
                                onClick = {
                                    mainVm.navigatePage(ActionLogRoute(executedScope = vm.automaticActionScope(selected)))
                                },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }
                }
            }
            when (val state = reviewState) {
                DigitalSelfDisciplineReviewUiState.Loading -> item(key = "loading") {
                    ReviewSectionCard(
                        pageResources.getString(R.string.i18n_pages_loading_review_data),
                        pageResources.getString(R.string.i18n_pages_statistics_are_generated_on_this_device),
                    ) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(pageResources.getString(R.string.i18n_pages_please_wait), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                is DigitalSelfDisciplineReviewUiState.Error -> item(key = "error") {
                    ReviewSectionCard(
                        pageResources.getString(R.string.i18n_pages_could_not_load_review),
                        pageResources.getString(R.string.i18n_pages_usage_requests_still_work_normally),
                    ) {
                        Text(state.message, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LiquidGlassTonalButton(onClick = vm::retry) {
                            Text(HomePhrase.RETRY.text())
                        }
                    }
                }
                is DigitalSelfDisciplineReviewUiState.Cancelled -> if (state.selection == selected) {
                    item(key = "cancelled_recent") {
                        RecentRowsCard(
                            rows = state.recent,
                            title = "${HomePhrase.CANCEL.text()} · ${selectedRange.label}",
                            subtitle = HomePhrase.RECENT.text(state.total),
                            footer = {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    itemVerticalAlignment = Alignment.CenterVertically,
                                ) {
                                    LiquidGlassTonalButton(onClick = { mainVm.navigatePage(UsageGuardRoute) }) {
                                        Text(
                                            pageResources.getString(
                                                R.string.i18n_pages_rules_destination,
                                                pageResources.getString(R.string.i18n_pages_usage_requests),
                                            ),
                                        )
                                        PerfIcon(
                                            imageVector = PerfIcon.KeyboardArrowRight,
                                            modifier = Modifier.size(18.dp),
                                            contentDescription = null,
                                        )
                                    }
                                    TextButton(onClick = vm::clearFilter) {
                                        Text(HomePhrase.CLEAR.text())
                                    }
                                }
                            },
                        )
                    }
                }
                is DigitalSelfDisciplineReviewUiState.Ready -> if (state.selection == selected) {
                    val page = DigitalSelfDisciplineReviewPresentation.page(state.summary, selectedMetric)
                    val summary = state.summary
                    val period = selected.periodIndex?.let {
                        HomeDashboardPolicy.periods(summary.bounds).getOrNull(it)?.fullLabel
                    }
                    val label = if (selected.target == null) null else if (selected.tags) {
                        summary.usageDetails?.tagBreakdown?.find { reviewId(it.key) == selected.target }?.label
                    } else {
                        summary.rankedTargets.firstOrNull()?.label
                    }
                    val detailTitle = period ?: label ?: if (selected.exclude.isNotEmpty()) HomePhrase.OTHER.text() else pageResources.getString(R.string.i18n_pages_recent_details)
                    val ruleDestination = resolveRuleSettingsDestination(
                        selected = selected,
                        summary = summary,
                        resources = pageResources,
                        openUsageGuard = { mainVm.navigatePage(UsageGuardRoute) },
                        openUrlBlock = { mainVm.navigatePage(UrlBlockRoute) },
                        openFocusMode = { mainVm.navigatePage(FocusModeRoute) },
                        openAppBlocker = { mainVm.navigatePage(AppBlockerRoute) },
                        openPauseHub = { mainVm.openPauseTab() },
                    )
                    // 1. Compact Overview Summary
                    item(key = "overview") { OverviewCard(page) }
                    // 2. Recent Records + Direct Rule Settings Action (merged, high priority)
                    item(key = "recent") {
                        RecentRowsCard(
                            rows = page.recentRows,
                            title = detailTitle,
                            subtitle = HomePhrase.RECENT.text(summary.eventCount),
                            footer = {
                                if (ruleDestination.isMixed) {
                                    Text(
                                        text = pageResources.getString(R.string.i18n_pages_mixed_rules_note),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                LiquidGlassTonalButton(onClick = ruleDestination.onNavigate) {
                                    Text(
                                        pageResources.getString(
                                            R.string.i18n_pages_rules_destination,
                                            ruleDestination.destinationLabel,
                                        ),
                                    )
                                    PerfIcon(
                                        imageVector = PerfIcon.KeyboardArrowRight,
                                        modifier = Modifier.size(18.dp),
                                        contentDescription = null,
                                    )
                                }
                            },
                        )
                    }
                    // 3. Distributions (who / what contributed most)
                    val tagDistributionTitle = pageResources.getString(R.string.i18n_pages_by_tag)
                    page.distributions.forEach { (title, bars) ->
                        item(key = "distribution_$title") {
                            ReviewRankedBarList(
                                title = title,
                                bars = bars,
                                extraNote = if (title == tagDistributionTitle) HomePhrase.TAG_BASE.text() else null,
                            )
                        }
                    }
                    // 4. Deep Trend Chart (includes interval-to-use ratio & gaps)
                    item(key = "trend") {
                        ReviewSectionCard(
                            pageResources.getString(R.string.i18n_pages_trend, page.trend.metricLabel),
                            pageResources.getString(R.string.i18n_pages_uses_the_same_measure_for_both),
                        ) {
                            if (selectedType == DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest) {
                                val metrics = listOf(
                                    DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_GAP to pageResources.getString(R.string.i18n_pages_time_between_uses),
                                    DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO to pageResources.getString(R.string.i18n_pages_break_to_use_ratio),
                                )
                                ReviewAdaptiveSelector(
                                    items = metrics,
                                    selectedIndex = if (selectedMetric == DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO) 1 else 0,
                                    labelProvider = { it.second },
                                    onSelect = { _, (metric, _) -> vm.updateMetric(metric) },
                                )
                            }
                            DigitalSelfDisciplineTrendChart(page.trend)
                        }
                    }
                }
            }
        }
    }
}

private data class RuleSettingsDestination(
    val destinationLabel: String,
    val isMixed: Boolean,
    val onNavigate: () -> Unit,
)

private fun resolveRuleSettingsDestination(
    selected: UsageGuardReviewRoute,
    summary: DigitalSelfDisciplineReviewPolicy.ReviewSummary,
    resources: android.content.res.Resources,
    openUsageGuard: () -> Unit,
    openUrlBlock: () -> Unit,
    openFocusMode: () -> Unit,
    openAppBlocker: () -> Unit,
    openPauseHub: () -> Unit,
): RuleSettingsDestination {
    if (selected.type == ReviewType.UsageRequest) {
        return RuleSettingsDestination(
            destinationLabel = resources.getString(R.string.i18n_pages_usage_requests),
            isMixed = false,
            onNavigate = openUsageGuard,
        )
    }
    val distinctKinds = summary.trendIntervals.mapNotNull { it.eventKind }.distinct()
    val explicitKind = selected.kind.eventKind
    val targetPrefixKind = if (distinctKinds.isEmpty()) {
        selected.target?.substringBefore(':')?.toIntOrNull()?.takeIf {
            SelfControlAttempt.isInterceptKind(it)
        }
    } else {
        null
    }
    val resolvedKind = explicitKind ?: distinctKinds.singleOrNull() ?: targetPrefixKind
    val isMixed = explicitKind == null && distinctKinds.size > 1
    return when (resolvedKind) {
        SelfControlAttempt.KIND_URL_INTERCEPT -> RuleSettingsDestination(
            destinationLabel = resources.getString(R.string.i18n_pages_url_blocking),
            isMixed = false,
            onNavigate = openUrlBlock,
        )
        SelfControlAttempt.KIND_FOCUS_INTERCEPT -> RuleSettingsDestination(
            destinationLabel = resources.getString(R.string.i18n_pages_focus_mode),
            isMixed = false,
            onNavigate = openFocusMode,
        )
        SelfControlAttempt.KIND_APP_BLOCKER -> RuleSettingsDestination(
            destinationLabel = resources.getString(R.string.i18n_pages_app_blocking),
            isMixed = false,
            onNavigate = openAppBlocker,
        )
        else -> RuleSettingsDestination(
            destinationLabel = resources.getString(R.string.pause_hub_title),
            isMixed = isMixed,
            onNavigate = openPauseHub,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ReviewAdaptiveSelector(
    items: List<T>,
    selectedIndex: Int,
    labelProvider: (T) -> String,
    onSelect: (Int, T) -> Unit,
) {
    val pageResources = LocalResources.current
    if (items.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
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
                                    pageResources.getString(R.string.i18n_pages_selected, label)
                                } else {
                                    pageResources.getString(R.string.i18n_pages_not_selected, label)
                                }
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun OverviewCard(page: DigitalSelfDisciplineReviewPresentation.PagePresentation) {
    val pageResources = LocalResources.current
    val fontScale = LocalDensity.current.fontScale
    ReviewSectionCard(pageResources.getString(R.string.i18n_pages_overview), page.coverage.text) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val singleColumn = maxWidth < 320.dp || fontScale >= 1.75f
            val compact = maxWidth < 600.dp || fontScale >= 1.25f
            when {
                singleColumn -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        page.overview.forEach { card ->
                            MetricBlock(card.label, card.value, Modifier.fillMaxWidth())
                        }
                    }
                }
                compact -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        page.overview.chunked(2).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                row.forEach { card -> MetricBlock(card.label, card.value, Modifier.weight(1f)) }
                                if (row.size == 1) MetricBlock("", "", Modifier.weight(1f))
                            }
                        }
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        page.overview.forEach { card -> MetricBlock(card.label, card.value, Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewRankedBarList(
    title: String,
    bars: List<DigitalSelfDisciplineReviewPresentation.RankedBar>,
    extraNote: String? = null,
) {
    val pageResources = LocalResources.current
    val subtitle = if (extraNote.isNullOrBlank()) {
        pageResources.getString(R.string.i18n_pages_sorted_by_count_with_both_text)
    } else {
        "$extraNote · ${pageResources.getString(R.string.i18n_pages_sorted_by_count_with_both_text)}"
    }
    ReviewSectionCard(title, subtitle) {
        if (bars.isEmpty()) {
            Text(pageResources.getString(R.string.i18n_pages_no_distribution_data_in_this_range), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            bars.forEach { bar ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(bar.label, modifier = Modifier.weight(1f))
                        Text(
                            text = "${bar.countText} · ${bar.shareText}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { bar.share },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentRowsCard(
    rows: List<DigitalSelfDisciplineReviewPresentation.RecentRow>,
    title: String? = null,
    subtitle: String? = null,
    footer: (@Composable () -> Unit)? = null,
) {
    val pageResources = LocalResources.current
    var expanded by remember(rows) { mutableStateOf(false) }
    val visibleRows = if (expanded || rows.size <= 10) rows else rows.take(10)
    ReviewSectionCard(
        title ?: pageResources.getString(R.string.i18n_pages_recent_details),
        subtitle ?: HomePhrase.RECENT.text(rows.size),
    ) {
        if (rows.isEmpty()) {
            Text(pageResources.getString(R.string.i18n_pages_no_records_in_this_range), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            visibleRows.forEachIndexed { index, row ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(row.primaryText, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = row.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (rows.size > 10) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(
                        text = if (expanded) {
                            pageResources.getString(R.string.analytics_review_show_less)
                        } else {
                            pageResources.getString(R.string.analytics_review_show_all, rows.size)
                        },
                    )
                }
            }
        }
        footer?.invoke()
    }
}

@Composable
private fun ReviewSectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp).itemPadding(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
private fun MetricBlock(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun UsageGuardReviewPagePreviewUsageData() {
    AppTheme { ReviewPreviewContent(previewSummary(DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest, hasData = true)) }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun UsageGuardReviewPagePreviewUsageEmpty() {
    AppTheme { ReviewPreviewContent(previewSummary(DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest, hasData = false)) }
}

@Preview(showBackground = true, widthDp = 600)
@Composable
private fun UsageGuardReviewPagePreviewInterceptData() {
    AppTheme { ReviewPreviewContent(previewSummary(DigitalSelfDisciplineReviewPolicy.ReviewType.InterceptAttempt, hasData = true)) }
}

@Preview(showBackground = true, widthDp = 600, fontScale = 2f, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun UsageGuardReviewPagePreviewWideDarkLargeText() {
    AppTheme(invertedTheme = true) {
        ReviewPreviewContent(previewSummary(DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest, hasData = true))
    }
}

@Composable
private fun ReviewPreviewContent(summary: DigitalSelfDisciplineReviewPolicy.ReviewSummary) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val page = DigitalSelfDisciplineReviewPresentation.page(summary)
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { OverviewCard(page) }
        item {
            ReviewSectionCard(pageResources.getString(R.string.i18n_pages_trend, page.trend.metricLabel), pageResources.getString(R.string.i18n_pages_preview_with_sample_data)) {
                DigitalSelfDisciplineTrendChart(page.trend)
            }
        }
        page.distributions.forEach { (title, bars) ->
            item { ReviewRankedBarList(title, bars) }
        }
        item { RecentRowsCard(page.recentRows) }
    }
}

@Composable
private fun previewSummary(
    type: DigitalSelfDisciplineReviewPolicy.ReviewType,
    hasData: Boolean,
): DigitalSelfDisciplineReviewPolicy.ReviewSummary {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val zone = ZoneId.of("Asia/Shanghai")
    val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
        DigitalSelfDisciplineReviewPolicy.Range.Today,
        LocalDate.of(2026, 8, 4),
        zone,
    )
    val rows = if (type == DigitalSelfDisciplineReviewPolicy.ReviewType.UsageRequest && hasData) {
        listOf(
            UsageReviewRow(1L, "demo.reader", pageResources.getString(R.string.i18n_pages_reading_app), listOf(pageResources.getString(R.string.i18n_pages_study)), 30, bounds.startAt + 1_000L, 5, 90L * 60_000L),
            UsageReviewRow(2L, "demo.reader", pageResources.getString(R.string.i18n_pages_reading_app), listOf(pageResources.getString(R.string.i18n_pages_study), pageResources.getString(R.string.i18n_pages_other)), 45, bounds.startAt + 2_000L, 1, 150L * 60_000L),
        )
    } else {
        emptyList()
    }
    val events = if (type == DigitalSelfDisciplineReviewPolicy.ReviewType.InterceptAttempt && hasData) {
        listOf(
            SelfControlAttemptEvent(1L, "demo.rule", SelfControlAttempt.KIND_SELECTOR_INTERCEPT, "demo.rule", pageResources.getString(R.string.i18n_pages_sample_rule), bounds.startAt + 1_000L, 30L * 60_000L),
            SelfControlAttemptEvent(2L, "demo.rule", SelfControlAttempt.KIND_SELECTOR_INTERCEPT, "demo.rule", pageResources.getString(R.string.i18n_pages_sample_rule), bounds.startAt + 2_000L, 45L * 60_000L),
        )
    } else {
        emptyList()
    }
    return DigitalSelfDisciplineReviewPolicy.summarize(
        usageRows = rows,
        events = events,
        bounds = bounds,
        reviewType = type,
        interceptFilter = DigitalSelfDisciplineReviewPolicy.InterceptKindFilter.All,
        zoneId = zone,
    )
}
