package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.DigitalLifeVisualizationRepository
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
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.AnnualLifeMapPolicy
import io.github.wskeei.swipegap.util.AnnualLifeMapPolicy.LifeMapMetric
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

@Serializable
data class AnnualLifeMapRoute(
    val initialYear: Int? = null,
) : NavKey

sealed interface AnnualLifeMapUiState {
    data object Loading : AnnualLifeMapUiState
    data object Error : AnnualLifeMapUiState
    data class Ready(val snapshot: AnnualLifeMapPolicy.AnnualLifeMapSnapshot) : AnnualLifeMapUiState
}

class AnnualLifeMapVm(initialYear: Int?) : BaseViewModel() {
    private val todayFlow = localDayState(viewModelScope)
    val yearFlow = MutableStateFlow(initialYear ?: LocalDate.now().year)
    val metricFlow = MutableStateFlow(LifeMapMetric.FOCUS_MINUTES)
    private val retryFlow = MutableStateFlow(0)
    private val whileVisible = SharingStarted.WhileSubscribed(replayExpirationMillis = 0)

    val stateFlow = combine(todayFlow, yearFlow, metricFlow, retryFlow) { day, year, metric, _ ->
        Triple(day, year, metric)
    }.flatMapLatest { (day, year, metric) ->
        flow<AnnualLifeMapUiState> {
            emit(AnnualLifeMapUiState.Loading)
            DigitalLifeVisualizationRepository.observeAnnualLifeMap(
                year = year,
                metric = metric,
                today = day.date,
                zoneId = day.zoneId,
            ).collect { emit(AnnualLifeMapUiState.Ready(it)) }
        }.catch { emit(AnnualLifeMapUiState.Error) }
    }.stateIn(viewModelScope, whileVisible, AnnualLifeMapUiState.Loading)

    fun setYear(year: Int) {
        yearFlow.value = year
    }

    fun setMetric(metric: LifeMapMetric) {
        metricFlow.value = metric
    }

    fun retry() {
        retryFlow.value++
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnnualLifeMapPage(route: AnnualLifeMapRoute = AnnualLifeMapRoute()) {
    val resources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val view = LocalView.current
    val vm = viewModel<AnnualLifeMapVm>(key = "lifemap_${route.initialYear ?: "cur"}") {
        AnnualLifeMapVm(route.initialYear)
    }
    val year by vm.yearFlow.collectAsState()
    val metric by vm.metricFlow.collectAsState()
    val state by vm.stateFlow.collectAsState()
    val currentYear = remember { LocalDate.now().year }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val scrollState = rememberScrollState()
    val isDark = LocalLiquidGlassPalette.current.isDark

    var selectedDate by remember(year) { mutableStateOf<LocalDate?>(null) }

    LiquidGlassScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        onClick = mainVm::popPage,
                    )
                },
                title = { Text(resources.getString(R.string.viz2_map_title)) },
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
                    title = resources.getString(R.string.viz2_map_title),
                    collapseFraction = { (scrollState.value / 120f).coerceIn(0f, 1f) },
                )

                // Year navigator
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PerfIconButton(
                            imageVector = PerfIcon.KeyboardArrowLeft,
                            contentDescription = resources.getString(R.string.digital_garden_prev_period),
                            onClick = { vm.setYear(year - 1) },
                        )
                        Text(
                            text = year.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                        PerfIconButton(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            contentDescription = resources.getString(R.string.digital_garden_next_period),
                            enabled = year < currentYear,
                            onClick = { vm.setYear(year + 1) },
                        )
                    }
                }

                // 7 Switchable Metrics
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LifeMapMetric.entries.forEach { m ->
                        LiquidGlassChip(
                            label = lifeMapMetricLabel(m),
                            selected = metric == m,
                            onClick = {
                                LiquidGlassHaptics.segmentTick(view)
                                vm.setMetric(m)
                            },
                        )
                    }
                }

                when (val s = state) {
                    AnnualLifeMapUiState.Loading -> {
                        Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }

                    AnnualLifeMapUiState.Error -> {
                        AnalyticsSectionCard(
                            title = resources.getString(R.string.viz2_map_title),
                            subtitle = resources.getString(R.string.analytics_insights_load_error),
                        ) {
                            LiquidGlassTonalButton(onClick = vm::retry) {
                                Text(resources.getString(R.string.analytics_retry_insights))
                            }
                        }
                    }

                    is AnnualLifeMapUiState.Ready -> {
                        val snap = s.snapshot
                        val metric = snap.metric
                        val ramp = metricColorRamp(metric, isDark)
                        val metricTitle = lifeMapMetricLabel(metric)
                        val mapSemantics = resources.getString(
                            R.string.viz2_map_semantics,
                            snap.year,
                            metricTitle,
                            snap.activeDays,
                        )

                        // 1. Summary KPI Row
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                MapStatCell(
                                    label = resources.getString(R.string.viz2_map_stat_active_days),
                                    value = "${snap.activeDays}",
                                    accent = ramp[3],
                                    modifier = Modifier.weight(1f),
                                )
                                if (metric != LifeMapMetric.SLEEP_REGULARITY) {
                                    MapStatCell(
                                        label = resources.getString(R.string.viz2_map_stat_total),
                                        value = formatMetricValue(metric, snap.totalValue),
                                        accent = ramp[4],
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                MapStatCell(
                                    label = resources.getString(R.string.viz2_map_stat_avg),
                                    value = formatMetricValue(metric, snap.averageActiveValue.roundToInt().toLong()),
                                    accent = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                MapStatCell(
                                    label = resources.getString(R.string.viz2_map_stat_peak),
                                    value = if (snap.peakDate != null) formatMetricValue(metric, snap.peakValue.toLong()) else "—",
                                    accent = ramp[4],
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        // 2. GitHub Contribution Graph Matrix Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = LiquidGlassShapes.Card,
                            colors = surfaceCardColors,
                            border = liquidGlassContentBorder(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AnnualContributionGrid(
                                    snapshot = snap,
                                    ramp = ramp,
                                    selectedDate = selectedDate,
                                    semanticDescription = mapSemantics,
                                    onSelectDate = { d ->
                                        LiquidGlassHaptics.segmentTick(view)
                                        selectedDate = if (selectedDate == d) null else d
                                    },
                                )

                                // Intensity Legend (Less [0][1][2][3][4] More)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = resources.getString(R.string.viz2_map_retention_note),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = resources.getString(R.string.viz2_map_legend_less),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        ramp.forEach { c ->
                                            Box(
                                                Modifier
                                                    .size(11.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(c),
                                            )
                                        }
                                        Text(
                                            text = resources.getString(R.string.viz2_map_legend_more),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        // 3. Selected Day 7-Metric Inspector Card
                        selectedDate?.let { picked ->
                            val dayMetrics = snap.dayLookup[picked] ?: AnnualLifeMapPolicy.DailyLifeMetrics(picked)
                            val primaryVal = AnnualLifeMapPolicy.extractValue(dayMetrics, metric)
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = LiquidGlassShapes.Card,
                                colors = surfaceCardColors,
                                border = liquidGlassContentBorder(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = picked.toString(),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum",
                                            ),
                                        )
                                        Text(
                                            text = if (primaryVal != null && primaryVal > 0) {
                                                "${lifeMapMetricLabel(metric)}: ${formatMetricValue(metric, primaryVal.toLong())}"
                                            } else {
                                                "—"
                                            },
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            color = ramp[4],
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }

                                    if (!dayMetrics.hasAnySignal) {
                                        Text(
                                            text = resources.getString(R.string.viz2_map_day_empty, picked.toString()),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            if (dayMetrics.focusMinutes > 0) {
                                                DayMetricTag("${resources.getString(R.string.viz2_map_metric_focus)} ${formatMetricValue(LifeMapMetric.FOCUS_MINUTES, dayMetrics.focusMinutes.toLong())}")
                                            }
                                            if (dayMetrics.requestCount > 0) {
                                                DayMetricTag("${resources.getString(R.string.viz2_map_metric_requests)} ${dayMetrics.requestCount}")
                                            }
                                            if (dayMetrics.earlyExitCount > 0) {
                                                DayMetricTag("${resources.getString(R.string.viz2_map_metric_early_exits)} ${dayMetrics.earlyExitCount}")
                                            }
                                            if (dayMetrics.consecutiveUsageCount > 0) {
                                                DayMetricTag("${resources.getString(R.string.viz2_map_metric_consecutive)} ${dayMetrics.consecutiveUsageCount}")
                                            }
                                            dayMetrics.sleepRegularityScore?.let { sc ->
                                                DayMetricTag("${resources.getString(R.string.viz2_map_metric_sleep)} $sc%")
                                            }
                                            if (dayMetrics.ruleTempDisableCount > 0) {
                                                DayMetricTag("${resources.getString(R.string.viz2_map_metric_disables)} ${dayMetrics.ruleTempDisableCount}")
                                            }
                                            if (dayMetrics.entertainmentMinutes > 0) {
                                                DayMetricTag("${resources.getString(R.string.viz2_map_metric_budget)} ${formatMetricValue(LifeMapMetric.ENTERTAINMENT_BUDGET, dayMetrics.entertainmentMinutes.toLong())}")
                                            }
                                        }
                                    }

                                    LiquidGlassTonalButton(
                                        onClick = { mainVm.navigatePage(AttentionRiverRoute(initialDateIso = picked.toString())) },
                                    ) {
                                        Text(resources.getString(R.string.viz2_map_day_open_river))
                                    }
                                }
                            }
                        }

                        // 4. Accessible Monthly Breakdown Table
                        AnalyticsSectionCard(
                            title = resources.getString(
                                if (metric == LifeMapMetric.SLEEP_REGULARITY) R.string.analytics_monthly_regularity
                                else R.string.viz2_map_monthly_table_title,
                            ),
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    snap.monthSummaries.forEachIndexed { idx, ms ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "%02d".format(ms.month),
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = "tnum",
                                                ),
                                                modifier = Modifier.width(34.dp),
                                            )
                                            Text(
                                                text = "${ms.activeDays}d",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.width(46.dp),
                                            )
                                            Text(
                                                text = if (ms.activeDays > 0) formatMetricValue(metric, ms.totalValue) else "—",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFeatureSettings = "tnum",
                                                ),
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        if (idx < snap.monthSummaries.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(contentPadding.calculateBottomPadding() + 28.dp))
            }
        }
    }
}

@Composable
internal fun AnnualContributionGrid(
    snapshot: AnnualLifeMapPolicy.AnnualLifeMapSnapshot,
    ramp: List<Color>,
    selectedDate: LocalDate?,
    semanticDescription: String,
    onSelectDate: (LocalDate) -> Unit,
) {
    val cellDp = 12.dp
    val gapDp = 3.dp
    val stepDp = cellDp + gapDp
    val cols = snapshot.weeks.size.coerceAtLeast(1)
    val totalWidthDp = stepDp * cols + 8.dp
    val totalHeightDp = stepDp * 7 + 4.dp
    val density = LocalDensity.current
    val highlightColor = MaterialTheme.colorScheme.onSurface

    val hScroll = rememberScrollState()
    val resources = LocalResources.current
    val latestOnSelectDate by rememberUpdatedState(onSelectDate)
    val selectableDates = remember(snapshot) { snapshot.weeks.flatMap { it.days }.filter { it.inTargetYear && !it.isFuture }.map { it.date } }
    val selectedIndex = selectableDates.indexOfFirst { it == selectedDate }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(hScroll),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Month header markers aligned to week columns
            Box(modifier = Modifier.width(totalWidthDp)) {
                var lastMonth = -1
                snapshot.weeks.forEachIndexed { colIdx, week ->
                    val firstInYear = week.days.firstOrNull { it.inTargetYear }
                    val m = firstInYear?.date?.monthValue ?: -1
                    if (m in 1..12 && m != lastMonth) {
                        lastMonth = m
                        Text(
                            text = "%02d".format(Locale.ROOT, m),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = stepDp * colIdx),
                        )
                    }
                }
            }

            // Scrollable 53×7 Canvas grid
            Canvas(
                modifier = Modifier
                    .width(totalWidthDp)
                    .height(totalHeightDp)
                    .semantics {
                        contentDescription = semanticDescription
                        customActions = buildList {
                            selectableDates.getOrNull(if (selectedIndex < 0) selectableDates.lastIndex else selectedIndex - 1)?.let { date ->
                                add(CustomAccessibilityAction(resources.getString(R.string.viz2_river_prev_day)) { latestOnSelectDate(date); true })
                            }
                            selectableDates.getOrNull(if (selectedIndex < 0) 0 else selectedIndex + 1)?.let { date ->
                                add(CustomAccessibilityAction(resources.getString(R.string.viz2_river_next_day)) { latestOnSelectDate(date); true })
                            }
                        }
                    }
                    .pointerInput(snapshot) {
                        detectTapGestures { offset ->
                            val stepPx = with(density) { stepDp.toPx() }
                            val col = (offset.x / stepPx).toInt().coerceIn(0, snapshot.weeks.lastIndex)
                            val row = (offset.y / stepPx).toInt().coerceIn(0, 6)
                            val cell = snapshot.weeks.getOrNull(col)?.days?.getOrNull(row)
                            if (cell != null && cell.inTargetYear && !cell.isFuture) {
                                latestOnSelectDate(cell.date)
                            }
                        }
                    },
            ) {
                val cellPx = cellDp.toPx()
                val stepPx = stepDp.toPx()
                val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())

                snapshot.weeks.forEachIndexed { colIdx, week ->
                    week.days.forEachIndexed { rowIdx, cell ->
                        if (!cell.inTargetYear) return@forEachIndexed
                        val x = colIdx * stepPx
                        val y = rowIdx * stepPx
                        val color = if (cell.isFuture) {
                            ramp[0].copy(alpha = 0.35f)
                        } else {
                            ramp[cell.level.coerceIn(0, 4)]
                        }
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(x, y),
                            size = Size(cellPx, cellPx),
                            cornerRadius = radius,
                        )
                        if (cell.date == selectedDate) {
                            drawRoundRect(
                                color = highlightColor,
                                topLeft = Offset(x - 1.dp.toPx(), y - 1.dp.toPx()),
                                size = Size(cellPx + 2.dp.toPx(), cellPx + 2.dp.toPx()),
                                cornerRadius = radius,
                                style = Stroke(width = 1.6.dp.toPx()),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapStatCell(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun DayMetricTag(text: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
        )
    }
}

internal fun metricColorRamp(metric: LifeMapMetric, isDark: Boolean): List<Color> {
    val empty = if (isDark) Color(0xFF1A2028) else Color(0xFFE6EBF0)
    return when (metric) {
        LifeMapMetric.FOCUS_MINUTES -> listOf(
            empty, Color(0xFF1A4D3E), Color(0xFF227C62), Color(0xFF34B38E), Color(0xFF50E4BC),
        )
        LifeMapMetric.EARLY_EXITS -> listOf(
            empty, Color(0xFF1E4E4A), Color(0xFF22807A), Color(0xFF2EB8AC), Color(0xFF5EEAD4),
        )
        LifeMapMetric.SLEEP_REGULARITY -> listOf(
            empty, Color(0xFF282D5C), Color(0xFF424B96), Color(0xFF636FD1), Color(0xFF818CF8),
        )
        LifeMapMetric.REQUEST_FREQUENCY -> listOf(
            empty, Color(0xFF4E3B1A), Color(0xFF876121), Color(0xFFC48A25), Color(0xFFFBBF24),
        )
        LifeMapMetric.CONSECUTIVE_USAGE -> listOf(
            empty, Color(0xFF52232B), Color(0xFF8C3240), Color(0xFFC94456), Color(0xFFFB7185),
        )
        LifeMapMetric.RULE_TEMP_DISABLES -> listOf(
            empty, Color(0xFF52301B), Color(0xFF8A4B23), Color(0xFFC76A2B), Color(0xFFFB923C),
        )
        LifeMapMetric.ENTERTAINMENT_BUDGET -> listOf(
            empty, Color(0xFF3E2654), Color(0xFF663891), Color(0xFF9352CF), Color(0xFFC084FC),
        )
    }
}

@Composable
internal fun lifeMapMetricLabel(metric: LifeMapMetric): String {
    val r = LocalResources.current
    return when (metric) {
        LifeMapMetric.FOCUS_MINUTES -> r.getString(R.string.viz2_map_metric_focus)
        LifeMapMetric.REQUEST_FREQUENCY -> r.getString(R.string.viz2_map_metric_requests)
        LifeMapMetric.EARLY_EXITS -> r.getString(R.string.viz2_map_metric_early_exits)
        LifeMapMetric.CONSECUTIVE_USAGE -> r.getString(R.string.viz2_map_metric_consecutive)
        LifeMapMetric.SLEEP_REGULARITY -> r.getString(R.string.viz2_map_metric_sleep)
        LifeMapMetric.RULE_TEMP_DISABLES -> r.getString(R.string.viz2_map_metric_disables)
        LifeMapMetric.ENTERTAINMENT_BUDGET -> r.getString(R.string.viz2_map_metric_budget)
    }
}

internal fun formatMetricValue(metric: LifeMapMetric, value: Long): String = when (metric) {
    LifeMapMetric.FOCUS_MINUTES, LifeMapMetric.ENTERTAINMENT_BUDGET -> {
        val h = value / 60L
        val m = value % 60L
        when {
            h > 0L && m > 0L -> "${h}h${m}m"
            h > 0L -> "${h}h"
            else -> "${m}m"
        }
    }
    LifeMapMetric.SLEEP_REGULARITY -> "${value}%"
    else -> value.toString()
}
