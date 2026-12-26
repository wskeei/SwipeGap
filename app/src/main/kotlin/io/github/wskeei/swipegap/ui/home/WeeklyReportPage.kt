package io.github.wskeei.swipegap.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.AnalyticsInsightsRepository
import io.github.wskeei.swipegap.data.RuleLifecycleEvent
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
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
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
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
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

@Serializable
data class WeeklyReportRoute(
    val initialWeekOffset: Int = 0,
) : NavKey

sealed interface WeeklyReportUiState {
    data object Loading : WeeklyReportUiState
    data object Error : WeeklyReportUiState
    data class Ready(val report: WeeklyReportPolicy.WeeklyReportSnapshot) : WeeklyReportUiState
}

class WeeklyReportVm(initialOffset: Int) : BaseViewModel() {
    private val todayFlow = localDayState(viewModelScope)
    val weekOffsetFlow = MutableStateFlow(initialOffset.coerceAtLeast(0))
    private val retryFlow = MutableStateFlow(0)
    private val whileVisible = SharingStarted.WhileSubscribed(replayExpirationMillis = 0)

    val stateFlow = combine(todayFlow, weekOffsetFlow, retryFlow) { day, offset, _ -> day to offset }
        .flatMapLatest { (day, offset) ->
            flow<WeeklyReportUiState> {
                emit(WeeklyReportUiState.Loading)
                AnalyticsInsightsRepository.observeWeeklyReport(
                    weekOffset = offset,
                    today = day.date,
                    zoneId = day.zoneId,
                ).collect { emit(WeeklyReportUiState.Ready(it)) }
            }.catch { emit(WeeklyReportUiState.Error) }
        }
        .stateIn(viewModelScope, whileVisible, WeeklyReportUiState.Loading)

    fun previousWeek() {
        weekOffsetFlow.value = (weekOffsetFlow.value + 1).coerceAtMost(12)
    }

    fun nextWeek() {
        weekOffsetFlow.value = (weekOffsetFlow.value - 1).coerceAtLeast(0)
    }

    fun retry() {
        retryFlow.value++
    }
}

private val reportShortDate = DateTimeFormatter.ofPattern("MM/dd", Locale.ROOT)
private val rawEventTimeFmt = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.ROOT)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WeeklyReportPage(route: WeeklyReportRoute = WeeklyReportRoute()) {
    val resources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val view = LocalView.current
    val vm = viewModel<WeeklyReportVm>(key = "weekly_${route.initialWeekOffset}") {
        WeeklyReportVm(route.initialWeekOffset)
    }
    val weekOffset by vm.weekOffsetFlow.collectAsState()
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
                title = { Text(resources.getString(R.string.weekly_report_page_title)) },
            )
        },
    ) { contentPadding ->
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
                    title = resources.getString(R.string.weekly_report_page_title),
                    collapseFraction = { (scrollState.value / 120f).coerceIn(0f, 1f) },
                )

                // Week stepper bar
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
                                vm.previousWeek()
                            },
                            enabled = weekOffset < 12,
                        ) {
                            Text("‹ ${resources.getString(R.string.weekly_report_prev_week)}")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = readyReport?.let {
                                    "${it.startDate.format(reportShortDate)} – ${it.endDate.format(reportShortDate)}"
                                } ?: "—",
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            readyReport?.let {
                                Text(
                                    text = resources.getString(
                                        R.string.weekly_report_compared_with,
                                        "${it.previousStartDate.format(reportShortDate)}–${it.previousEndDate.format(reportShortDate)}",
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                LiquidGlassHaptics.segmentTick(view)
                                vm.nextWeek()
                            },
                            enabled = weekOffset > 0,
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
                            title = resources.getString(R.string.weekly_report_page_title),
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

                                // 2. 7-Day Behavior Rhythm Overview
                                WeeklySevenDayRhythmCard(
                                    bars = report.dailyBars,
                                    indigo = indigo,
                                    blue = palette.request,
                                    coral = coral,
                                    emerald = palette.resist,
                                    gridLine = palette.gridLine,
                                    reduceMotion = reduceMotion,
                                )

                                // 3. Core Week-over-Week Trend Comparison Cards with Sparklines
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
                                                initialRange = DigitalSelfDisciplineReviewPolicy.Range.SevenDays,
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

@Composable
private fun WeeklyNarrativeEditorialCard(
    report: WeeklyReportPolicy.WeeklyReportSnapshot,
    indigo: Color,
    teal: Color,
) {
    val resources = LocalResources.current
    val isDark = LocalLiquidGlassPalette.current.isDark
    val headline = remember(report, resources) { buildWeeklyHeadline(resources, report) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        if (isDark) listOf(indigo.copy(alpha = 0.22f), teal.copy(alpha = 0.10f), Color.Transparent)
                        else listOf(indigo.copy(alpha = 0.09f), teal.copy(alpha = 0.05f), Color.Transparent),
                    ),
                )
                .padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = resources.getString(R.string.weekly_report_narrative_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = indigo,
                )
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (report.isIncompleteCurrentWeek) {
                    Text(
                        text = resources.getString(R.string.weekly_report_incomplete_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = resources.getString(R.string.analytics_weekly_report_no_score_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WeeklySevenDayRhythmCard(
    bars: List<WeeklyReportPolicy.DailyRhythmBar>,
    indigo: Color,
    blue: Color,
    coral: Color,
    emerald: Color,
    gridLine: Color,
    reduceMotion: Boolean,
) {
    val resources = LocalResources.current
    val view = LocalView.current
    var selectedIdx by rememberSaveable(bars.firstOrNull()?.date?.toString() ?: "") {
        mutableIntStateOf(bars.lastIndex.coerceAtLeast(0))
    }
    val anim = remember(bars, reduceMotion) { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(bars, reduceMotion) {
        if (reduceMotion) anim.snapTo(1f) else {
            anim.snapTo(0f)
            anim.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
    }

    val maxEvents = bars.maxOfOrNull { max(it.requestCount + it.interceptCount, it.voluntaryWinCount) }
        ?.coerceAtLeast(1) ?: 1
    val maxFocus = bars.maxOfOrNull { it.focusMinutes }?.coerceAtLeast(1) ?: 1

    AnalyticsSectionCard(
        title = resources.getString(R.string.weekly_report_rhythm_title),
        subtitle = resources.getString(R.string.weekly_report_rhythm_subtitle),
    ) {
        val selectedDay = bars.getOrNull(selectedIdx)
        selectedDay?.let { d ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Text(
                    text = resources.getString(
                        R.string.weekly_report_day_detail,
                        d.date.format(reportShortDate),
                        d.focusMinutes,
                        d.requestCount,
                        d.interceptCount,
                        d.voluntaryWinCount,
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        val highlightTrack = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp),
        ) {
            if (bars.isEmpty()) return@Canvas
            val topY = 8.dp.toPx()
            val bottomY = size.height - 6.dp.toPx()
            val chartH = (bottomY - topY).coerceAtLeast(20f)
            val slotW = size.width / bars.size
            val barW = (slotW * 0.22f).coerceIn(5.dp.toPx(), 12.dp.toPx())
            val gap = 2.5.dp.toPx()
            val corner = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx())
            val progress = anim.value

            drawLine(gridLine, Offset(0f, bottomY), Offset(size.width, bottomY), 1.2f)

            bars.forEachIndexed { idx, day ->
                val cx = slotW * (idx + 0.5f)
                if (idx == selectedIdx) {
                    drawRoundRect(
                        color = highlightTrack,
                        topLeft = Offset(cx - slotW * 0.44f, topY),
                        size = Size(slotW * 0.88f, chartH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    )
                }
                val startX = cx - (barW * 3 + gap * 2) * 0.5f
                val focusH = if (day.focusMinutes > 0) {
                    ((day.focusMinutes.toFloat() / maxFocus) * chartH * progress).coerceAtLeast(5.dp.toPx())
                } else 2.dp.toPx()
                val intH = if (day.requestCount + day.interceptCount > 0) {
                    (((day.requestCount + day.interceptCount).toFloat() / maxEvents) * chartH * progress)
                        .coerceAtLeast(5.dp.toPx())
                } else 2.dp.toPx()
                val winH = if (day.voluntaryWinCount > 0) {
                    ((day.voluntaryWinCount.toFloat() / maxEvents) * chartH * progress).coerceAtLeast(5.dp.toPx())
                } else 2.dp.toPx()

                drawRoundRect(
                    color = if (day.focusMinutes > 0) indigo else gridLine.copy(alpha = 0.4f),
                    topLeft = Offset(startX, bottomY - focusH),
                    size = Size(barW, focusH),
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = if (day.requestCount + day.interceptCount > 0) coral else gridLine.copy(alpha = 0.4f),
                    topLeft = Offset(startX + barW + gap, bottomY - intH),
                    size = Size(barW, intH),
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = if (day.voluntaryWinCount > 0) emerald else gridLine.copy(alpha = 0.4f),
                    topLeft = Offset(startX + (barW + gap) * 2, bottomY - winH),
                    size = Size(barW, winH),
                    cornerRadius = corner,
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            bars.forEachIndexed { idx, day ->
                val isSelected = idx == selectedIdx
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .semantics { selected = isSelected }
                        .clickable(role = Role.RadioButton) {
                            if (!isSelected) {
                                LiquidGlassHaptics.segmentTick(view)
                                selectedIdx = idx
                            }
                        }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = day.date.format(reportShortDate),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyTrendsGridCard(
    cards: List<WeeklyReportPolicy.MetricTrendCard>,
    indigo: Color,
    teal: Color,
    blue: Color,
    coral: Color,
    emerald: Color,
    reduceMotion: Boolean,
) {
    val resources = LocalResources.current

    AnalyticsSectionCard(
        title = resources.getString(R.string.weekly_report_trends_title),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val twoColumns = maxWidth >= 320.dp
            if (twoColumns) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    cards.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { card ->
                                WeeklyMetricCardItem(
                                    card = card,
                                    indigo = indigo,
                                    teal = teal,
                                    blue = blue,
                                    coral = coral,
                                    emerald = emerald,
                                    reduceMotion = reduceMotion,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    cards.forEach { card ->
                        WeeklyMetricCardItem(
                            card = card,
                            indigo = indigo,
                            teal = teal,
                            blue = blue,
                            coral = coral,
                            emerald = emerald,
                            reduceMotion = reduceMotion,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyMetricCardItem(
    card: WeeklyReportPolicy.MetricTrendCard,
    indigo: Color,
    teal: Color,
    blue: Color,
    coral: Color,
    emerald: Color,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val (title, accent) = when (card.kind) {
        WeeklyReportPolicy.MetricKind.FOCUS_DURATION ->
            resources.getString(R.string.weekly_report_metric_focus) to indigo
        WeeklyReportPolicy.MetricKind.VOLUNTARY_WINS ->
            resources.getString(R.string.weekly_report_metric_wins) to emerald
        WeeklyReportPolicy.MetricKind.RAPID_REOPENS ->
            resources.getString(R.string.weekly_report_metric_reopens) to coral
        WeeklyReportPolicy.MetricKind.REQUEST_INTERVAL ->
            resources.getString(R.string.weekly_report_metric_gap) to blue
        WeeklyReportPolicy.MetricKind.INTERCEPT_COUNT ->
            resources.getString(R.string.weekly_report_metric_blocks) to indigo
        WeeklyReportPolicy.MetricKind.SLEEP_AVERAGE ->
            resources.getString(R.string.weekly_report_metric_sleep) to teal
    }

    fun formatValue(raw: Long?): String {
        if (raw == null) return "—"
        return when (card.kind) {
            WeeklyReportPolicy.MetricKind.FOCUS_DURATION,
            WeeklyReportPolicy.MetricKind.SLEEP_AVERAGE -> formatCompactDuration(raw * 60_000L)
            WeeklyReportPolicy.MetricKind.REQUEST_INTERVAL -> formatCompactDuration(raw)
            else -> "$raw"
        }
    }

    fun formatDelta(raw: Long?): String? {
        if (raw == null || raw == 0L) return null
        val sign = if (raw > 0L) "+" else "-"
        val absVal = abs(raw)
        return when (card.kind) {
            WeeklyReportPolicy.MetricKind.FOCUS_DURATION,
            WeeklyReportPolicy.MetricKind.SLEEP_AVERAGE -> "$sign${formatCompactDuration(absVal * 60_000L)}"
            WeeklyReportPolicy.MetricKind.REQUEST_INTERVAL -> "$sign${formatCompactDuration(absVal)}"
            else -> "$sign$absVal"
        }
    }

    val deltaStr = formatDelta(card.delta)
    val deltaColor = when {
        card.delta == null || card.delta == 0L -> MaterialTheme.colorScheme.onSurfaceVariant
        (card.delta > 0L && card.higherIsCalmer) || (card.delta < 0L && !card.higherIsCalmer) -> emerald
        else -> coral
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatValue(card.currentValue),
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
            )

            MiniSparkline(
                values = card.dailySparkline,
                color = accent,
                reduceMotion = reduceMotion,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = resources.getString(
                        R.string.weekly_report_last_week_value,
                        formatValue(card.previousValue),
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (deltaStr != null) {
                    Text(
                        text = deltaStr,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = deltaColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniSparkline(
    values: List<Long>,
    color: Color,
    reduceMotion: Boolean,
) {
    val path = remember { Path() }
    val anim = remember(values, reduceMotion) { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(values, reduceMotion) {
        if (reduceMotion) anim.snapTo(1f) else {
            anim.snapTo(0f)
            anim.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp),
    ) {
        if (values.size < 2) return@Canvas
        val maxV = values.maxOrNull()?.coerceAtLeast(1L)?.toFloat() ?: 1f
        val pad = 3.dp.toPx()
        val w = (size.width - pad * 2).coerceAtLeast(1f)
        val h = (size.height - pad * 2).coerceAtLeast(1f)
        path.reset()
        values.forEachIndexed { idx, v ->
            val x = pad + w * (idx.toFloat() / values.lastIndex)
            val y = size.height - pad - (v.toFloat() / maxV) * h * anim.value
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = color.copy(alpha = 0.85f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun WeeklyHighlightsCard(
    report: WeeklyReportPolicy.WeeklyReportSnapshot,
    indigo: Color,
    coral: Color,
    amber: Color,
    emerald: Color,
    onOpenRule: (String) -> Unit,
) {
    val resources = LocalResources.current
    val items = buildList<Triple<String, String, Pair<Color, (() -> Unit)?>>> {
        report.peakHourWindow?.let { peak ->
            val valStr = if (!peak.topTargetLabel.isNullOrBlank()) {
                "${formatPeakWindowSpan(peak)} · ${peak.topTargetLabel} (${peak.interruptionCount})"
            } else {
                "${formatPeakWindowSpan(peak)} · ${peak.interruptionCount}"
            }
            add(Triple(resources.getString(R.string.weekly_report_highlight_peak_title), valStr, coral to null))
        }
        report.topLoopApp?.let { loop ->
            add(
                Triple(
                    resources.getString(R.string.weekly_report_highlight_loop_title),
                    "${loop.label} · ${resources.getString(R.string.analytics_reopen_app_count_badge, loop.rapidCount)}",
                    amber to null,
                ),
            )
        }
        report.longestCalmGapMs?.let { calm ->
            add(
                Triple(
                    resources.getString(R.string.weekly_report_highlight_calm_title),
                    formatCompactDuration(calm),
                    emerald to null,
                ),
            )
        }
        report.topDisabledRule?.let { rule ->
            add(
                Triple(
                    resources.getString(R.string.weekly_report_highlight_disabled_title),
                    resources.getString(
                        R.string.weekly_report_highlight_disabled_value,
                        rule.title,
                        rule.temporaryDisableCount,
                    ),
                    indigo to { onOpenRule(rule.ruleKey) },
                ),
            )
        }
    }
    if (items.isEmpty()) return

    AnalyticsSectionCard(
        title = resources.getString(R.string.weekly_report_highlights_title),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column {
                items.forEachIndexed { idx, (label, value, meta) ->
                    val (accent, action) = meta
                    if (idx > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (action != null) Modifier.clickable(role = Role.Button, onClick = action) else Modifier)
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(accent))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (action != null) {
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                contentDescription = null,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeeklyRawDataExplorerCard(
    rawEvents: List<WeeklyReportPolicy.RawReportEvent>,
    zoneId: ZoneId,
    indigo: Color,
    palette: AnalyticsPalette,
    coral: Color,
    amber: Color,
) {
    val resources = LocalResources.current
    var category by rememberSaveable { mutableStateOf(WeeklyReportPolicy.RawEventCategory.ALL) }
    var showAll by rememberSaveable { mutableStateOf(false) }

    val filtered = remember(rawEvents, category) {
        if (category == WeeklyReportPolicy.RawEventCategory.ALL) rawEvents
        else rawEvents.filter { it.category == category }
    }

    AnalyticsSectionCard(
        title = resources.getString(R.string.weekly_report_raw_title),
        subtitle = resources.getString(R.string.weekly_report_raw_subtitle),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                WeeklyReportPolicy.RawEventCategory.ALL to resources.getString(R.string.weekly_report_raw_filter_all),
                WeeklyReportPolicy.RawEventCategory.FOCUS to resources.getString(R.string.weekly_report_raw_filter_focus),
                WeeklyReportPolicy.RawEventCategory.USAGE_REQUEST to resources.getString(R.string.weekly_report_raw_filter_request),
                WeeklyReportPolicy.RawEventCategory.INTERCEPTION to resources.getString(R.string.weekly_report_raw_filter_block),
                WeeklyReportPolicy.RawEventCategory.VOLUNTARY_WIN to resources.getString(R.string.weekly_report_raw_filter_win),
                WeeklyReportPolicy.RawEventCategory.RULE_TOGGLE to resources.getString(R.string.weekly_report_raw_filter_rule),
            ).forEach { (cat, label) ->
                LiquidGlassChip(
                    selected = category == cat,
                    onClick = {
                        category = cat
                        showAll = false
                    },
                    label = label,
                )
            }
        }

        if (filtered.isEmpty()) {
            Text(
                text = resources.getString(R.string.weekly_report_raw_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val visible = if (showAll) filtered else filtered.take(12)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column {
                    visible.forEachIndexed { idx, ev ->
                        if (idx > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            )
                        }
                        val (catTag, color) = when (ev.category) {
                            WeeklyReportPolicy.RawEventCategory.FOCUS ->
                                resources.getString(R.string.weekly_report_raw_filter_focus) to indigo
                            WeeklyReportPolicy.RawEventCategory.USAGE_REQUEST ->
                                resources.getString(R.string.weekly_report_raw_filter_request) to palette.request
                            WeeklyReportPolicy.RawEventCategory.INTERCEPTION ->
                                resources.getString(R.string.weekly_report_raw_filter_block) to coral
                            WeeklyReportPolicy.RawEventCategory.VOLUNTARY_WIN ->
                                resources.getString(R.string.weekly_report_raw_filter_win) to palette.resist
                            WeeklyReportPolicy.RawEventCategory.RULE_TOGGLE -> {
                                val toggleLabel = when (ev.actionCode) {
                                    RuleLifecycleEvent.ACTION_DISABLED -> resources.getString(R.string.rule_review_event_disabled)
                                    RuleLifecycleEvent.ACTION_AUTO_REENABLED -> resources.getString(R.string.rule_review_event_auto_reenabled)
                                    else -> resources.getString(R.string.rule_review_event_enabled)
                                }
                                toggleLabel to amber
                            }
                            WeeklyReportPolicy.RawEventCategory.ALL -> "" to palette.request
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = ev.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val sub = buildString {
                                    append(catTag)
                                    ev.durationMs?.takeIf { it > 0L }?.let {
                                        append(" · ")
                                        append(formatCompactDuration(it))
                                    }
                                    ev.gapMs?.takeIf { it >= 0L }?.let {
                                        append(" · Δ ")
                                        append(formatCompactDuration(it))
                                    }
                                }
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = Instant.ofEpochMilli(ev.occurredAt).atZone(zoneId).format(rawEventTimeFmt),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (!showAll && filtered.size > 12) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    TextButton(onClick = { showAll = true }) {
                        Text(resources.getString(R.string.weekly_report_raw_show_more, filtered.size))
                    }
                }
            }
        }
    }
}
