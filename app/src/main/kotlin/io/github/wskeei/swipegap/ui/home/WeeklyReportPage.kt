package io.github.wskeei.swipegap.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.AnalyticsInsightsRepository
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.localDayState
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassColors
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.WeeklyReportPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Serializable
data class WeeklyReportRoute(
    val range: DigitalSelfDisciplineReviewPolicy.Range = DigitalSelfDisciplineReviewPolicy.Range.SevenDays,
    val initialWeekOffset: Int = 0,
) : NavKey

sealed interface WeeklyReportUiState {
    data object Loading : WeeklyReportUiState
    data object Error : WeeklyReportUiState
    data class Ready(val report: WeeklyReportPolicy.WeeklyReportSnapshot) : WeeklyReportUiState
}

class WeeklyReportVm(range: DigitalSelfDisciplineReviewPolicy.Range, initialOffset: Int) : BaseViewModel() {
    private val todayFlow = localDayState(viewModelScope)
    val periodOffsetFlow = MutableStateFlow(initialOffset.coerceAtLeast(0))
    private val retryFlow = MutableStateFlow(0)
    private val whileVisible = SharingStarted.WhileSubscribed(replayExpirationMillis = 0)

    val stateFlow = combine(todayFlow, periodOffsetFlow, retryFlow) { day, offset, _ -> day to offset }
        .flatMapLatest { (day, offset) ->
            flow<WeeklyReportUiState> {
                emit(WeeklyReportUiState.Loading)
                AnalyticsInsightsRepository.observeReport(
                    range = range,
                    periodOffset = offset,
                    today = day.date,
                    zoneId = day.zoneId,
                ).collect { emit(WeeklyReportUiState.Ready(it)) }
            }.catch { emit(WeeklyReportUiState.Error) }
        }
        .stateIn(viewModelScope, whileVisible, WeeklyReportUiState.Loading)

    fun previousPeriod() {
        periodOffsetFlow.value = (periodOffsetFlow.value + 1).coerceAtMost(12)
    }

    fun nextPeriod() {
        periodOffsetFlow.value = (periodOffsetFlow.value - 1).coerceAtLeast(0)
    }

    fun retry() {
        retryFlow.value++
    }
}

internal val reportShortDate = DateTimeFormatter.ofPattern("MM/dd", Locale.ROOT)
private fun reportDates(start: LocalDate, end: LocalDate): String =
    if (start == end) start.format(reportShortDate)
    else "${start.format(reportShortDate)}–${end.format(reportShortDate)}"

internal val rawEventTimeFmt = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.ROOT)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WeeklyReportPage(route: WeeklyReportRoute = WeeklyReportRoute()) {
    val resources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val view = LocalView.current
    val vm = viewModel<WeeklyReportVm>(key = "report_${route.range}_${route.initialWeekOffset}") {
        WeeklyReportVm(route.range, route.initialWeekOffset)
    }
    val periodOffset by vm.periodOffsetFlow.collectAsState()
    val title = resources.getString(reportTitle(route.range, historical = periodOffset > 0))
    val state by vm.stateFlow.collectAsState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val scrollState = rememberScrollState()
    val palette = rememberAnalyticsPalette()
    val isDark = LocalLiquidGlassPalette.current.isDark
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val indigo = if (isDark) LiquidGlassColors.DarkIndigo else LiquidGlassColors.LightIndigo
    val teal = if (isDark) LiquidGlassColors.DarkTeal else LiquidGlassColors.LightTeal
    val coral = if (isDark) LiquidGlassColors.DarkRed else LiquidGlassColors.LightRed
    val amber = if (isDark) LiquidGlassColors.DarkOrange else LiquidGlassColors.LightOrange
    val zoneId = remember { ZoneId.systemDefault() }

    LiquidGlassScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        onClick = { mainVm.popPage() },
                    )
                },
                title = { Text(title) },
            )
        },
    ) { contentPadding ->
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
                    title = title,
                    collapseFraction = { (scrollState.value / 120f).coerceIn(0f, 1f) },
                )

                // Period stepper bar
                val readyReport = (state as? WeeklyReportUiState.Ready)?.report
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = {
                                LiquidGlassHaptics.segmentTick(view)
                                vm.previousPeriod()
                            },
                            enabled = periodOffset < 12,
                        ) {
                            Text("‹ ${resources.getString(R.string.weekly_report_prev_week)}")
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = readyReport?.let {
                                    reportDates(it.startDate, it.endDate)
                                } ?: "—",
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            readyReport?.let {
                                Text(
                                    text = resources.getString(
                                        R.string.weekly_report_compared_with,
                                        reportDates(it.previousStartDate, it.previousEndDate),
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                LiquidGlassHaptics.segmentTick(view)
                                vm.nextPeriod()
                            },
                            enabled = periodOffset > 0,
                        ) {
                            Text("${resources.getString(R.string.weekly_report_next_week)} ›")
                        }
                    }
                }

                when (val s = state) {
                    WeeklyReportUiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    WeeklyReportUiState.Error -> {
                        AnalyticsSectionCard(
                            title = title,
                            subtitle = resources.getString(R.string.analytics_insights_load_error),
                        ) {
                            LiquidGlassTonalButton(onClick = { vm.retry() }) {
                                Text(resources.getString(R.string.analytics_retry_insights))
                            }
                        }
                    }

                    is WeeklyReportUiState.Ready -> {
                        AnimatedContent(
                            targetState = s.report,
                            transitionSpec = {
                                if (reduceMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                else fadeIn(tween(240)) togetherWith fadeOut(tween(150))
                            },
                            label = "weekly_report_content",
                        ) { report ->
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                // 1. Editorial Narrative Header Card (Zero Composite Score!)
                                WeeklyNarrativeEditorialCard(
                                    report = report,
                                    indigo = indigo,
                                    teal = teal,
                                )

                                // 2. Daily Behavior Rhythm Overview
                                DailyRhythmCard(
                                    bars = report.dailyBars,
                                    indigo = indigo,
                                    blue = palette.request,
                                    coral = coral,
                                    emerald = palette.resist,
                                    gridLine = palette.gridLine,
                                    reduceMotion = reduceMotion,
                                )

                                // 3. Core Period Trend Comparison Cards with Sparklines
                                WeeklyTrendsGridCard(
                                    cards = report.metricCards,
                                    indigo = indigo,
                                    teal = teal,
                                    blue = palette.request,
                                    coral = coral,
                                    emerald = palette.resist,
                                    reduceMotion = reduceMotion,
                                )

                                // 4. Context Clues & Highlights
                                WeeklyHighlightsCard(
                                    report = report,
                                    indigo = indigo,
                                    coral = coral,
                                    amber = amber,
                                    emerald = palette.resist,
                                    onOpenRule = { ruleKey ->
                                        mainVm.navigatePage(
                                            RuleReviewRoute(
                                                ruleKey = ruleKey,
                                                initialRange = report.range,
                                            ),
                                        )
                                    },
                                )

                                // 5. Raw Data Explorer
                                WeeklyRawDataExplorerCard(
                                    rawEvents = report.rawEvents,
                                    zoneId = zoneId,
                                    indigo = indigo,
                                    palette = palette,
                                    coral = coral,
                                    amber = amber,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(contentPadding.calculateBottomPadding() + 28.dp))
            }
        }
    }
}
