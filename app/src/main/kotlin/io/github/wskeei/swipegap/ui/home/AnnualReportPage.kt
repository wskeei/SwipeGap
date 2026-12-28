package io.github.wskeei.swipegap.ui.home

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.DigitalLifeVisualizationRepository
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.DigitalGardenRenderer
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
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
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.AnnualReportPolicy
import io.github.wskeei.swipegap.util.saveFileToDownloads
import io.github.wskeei.swipegap.util.shareFile
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import java.time.LocalDate

@Serializable
data class AnnualReportRoute(
    val initialYear: Int? = null,
) : NavKey

sealed interface AnnualReportUiState {
    data object Loading : AnnualReportUiState
    data object Error : AnnualReportUiState
    data class Ready(val report: AnnualReportPolicy.AnnualReportSnapshot) : AnnualReportUiState
}

class AnnualReportVm(initialYear: Int?) : BaseViewModel() {
    private val todayFlow = localDayState(viewModelScope)
    val yearFlow = MutableStateFlow(initialYear ?: LocalDate.now().year)
    private val retryFlow = MutableStateFlow(0)
    private val whileVisible = SharingStarted.WhileSubscribed(replayExpirationMillis = 0)

    val stateFlow = combine(todayFlow, yearFlow, retryFlow) { day, year, _ -> day to year }
        .flatMapLatest { (day, year) ->
            flow<AnnualReportUiState> {
                emit(AnnualReportUiState.Loading)
                DigitalLifeVisualizationRepository.observeAnnualReport(
                    year = year,
                    zoneId = day.zoneId,
                ).collect { emit(AnnualReportUiState.Ready(it)) }
            }.catch { emit(AnnualReportUiState.Error) }
        }.stateIn(viewModelScope, whileVisible, AnnualReportUiState.Loading)

    fun setYear(year: Int) {
        yearFlow.value = year
    }

    fun retry() {
        retryFlow.value++
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnnualReportPage(route: AnnualReportRoute = AnnualReportRoute()) {
    val resources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val activity = LocalActivity.current as? MainActivity
    val scope = rememberCoroutineScope()
    val vm = viewModel<AnnualReportVm>(key = "yearbook_${route.initialYear ?: "cur"}") {
        AnnualReportVm(route.initialYear)
    }
    val year by vm.yearFlow.collectAsState()
    val state by vm.stateFlow.collectAsState()
    val digitalGardenEnabled by remember {
        storeFlow.map { it.enableDigitalGarden }.distinctUntilChanged()
    }.collectAsState(initial = storeFlow.value.enableDigitalGarden)
    val currentYear = remember { LocalDate.now().year }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val scrollState = rememberScrollState()
    val isDark = LocalLiquidGlassPalette.current.isDark
    val indigo = if (isDark) LiquidGlassColors.DarkIndigo else LiquidGlassColors.LightIndigo
    val teal = if (isDark) LiquidGlassColors.DarkTeal else LiquidGlassColors.LightTeal

    var includeAppNamesInExport by rememberSaveable { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }

    fun exportPoster(report: AnnualReportPolicy.AnnualReportSnapshot) {
        val host = activity ?: return
        if (exporting) return
        val includeGarden = storeFlow.value.enableDigitalGarden
        exporting = true
        scope.launch {
            runCatching {
                val file = withContext(Dispatchers.Default) {
                    val stats = buildList {
                        add(resources.getString(R.string.viz2_yearbook_ch1_title) to "${report.completedFocusCount} · ${formatCompactDuration(report.totalFocusMs)}")
                        add(resources.getString(R.string.viz2_yearbook_ch2_title) to "${report.totalEarlyExitCount} · ${formatCompactDuration(report.totalSavedMs)}")
                        report.longestFocusSession?.let { best ->
                            add(
                                resources.getString(R.string.viz2_yearbook_poster_longest_focus) to
                                    formatCompactDuration(best.durationMs),
                            )
                        }
                        report.stableLifePeriod?.let { stable ->
                            add(resources.getString(R.string.viz2_yearbook_ch3_title) to "%02d:00–%02d:00".format(stable.startHour, stable.endHourExclusive))
                        }
                        add(resources.getString(R.string.viz2_yearbook_ch4_title) to "${report.ruleEvolution.totalTransitions}")
                        if (includeGarden) {
                            add(
                                resources.getString(R.string.viz2_yearbook_poster_forest) to
                                    forestTierLabel(resources, report.annualGarden.forestTier),
                            )
                        }
                    }
                    val bmp = DigitalGardenRenderer.renderAnnualYearbookPoster(
                        report = report,
                        title = resources.getString(R.string.viz2_yearbook_title),
                        subtitle = "${report.year} · ${report.totalActiveDays}d",
                        statLines = stats,
                        includeGarden = includeGarden,
                    )
                    try {
                        DigitalGardenRenderer.exportBitmapToCachePng(
                            host,
                            bmp,
                            "swipegap_yearbook_${report.year}.png",
                        )
                    } finally {
                        bmp.recycle()
                    }
                }
                host.saveFileToDownloads(file)
            }.onFailure {
                toast(resources.getString(R.string.digital_garden_export_failed_toast))
            }
            exporting = false
        }
    }

    fun exportMarkdown(report: AnnualReportPolicy.AnnualReportSnapshot) {
        val host = activity ?: return
        if (exporting) return
        exporting = true
        scope.launch {
            runCatching {
                val file = withContext(Dispatchers.IO) {
                    val md = AnnualReportPolicy.toSanitizedMarkdown(
                        snapshot = report,
                        includeAppNames = includeAppNamesInExport,
                        language = resources.configuration.locales[0].language,
                        title = "${resources.getString(R.string.viz2_yearbook_title)} · ${report.year}",
                    )
                    val dir = File(host.cacheDir, "digital_garden_exports").apply { mkdirs() }
                    File(dir, "swipegap_yearbook_${report.year}.md").apply {
                        writeText(md, Charsets.UTF_8)
                    }
                }
                host.shareFile(
                    file,
                    resources.getString(R.string.viz2_yearbook_title),
                    "text/markdown",
                )
            }.onFailure {
                toast(resources.getString(R.string.digital_garden_export_failed_toast))
            }
            exporting = false
        }
    }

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
                title = { Text(resources.getString(R.string.viz2_yearbook_title)) },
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
                    title = resources.getString(R.string.viz2_yearbook_title),
                    collapseFraction = { (scrollState.value / 120f).coerceIn(0f, 1f) },
                )

                // Year stepper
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = year.toString(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(teal.copy(alpha = if (isDark) 0.22f else 0.12f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = resources.getString(R.string.viz2_yearbook_local_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = teal,
                                )
                            }
                        }
                        PerfIconButton(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            contentDescription = resources.getString(R.string.digital_garden_next_period),
                            enabled = year < currentYear,
                            onClick = { vm.setYear(year + 1) },
                        )
                    }
                }

                when (val s = state) {
                    AnnualReportUiState.Loading -> {
                        Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }

                    AnnualReportUiState.Error -> {
                        AnalyticsSectionCard(
                            title = resources.getString(R.string.viz2_yearbook_title),
                            subtitle = resources.getString(R.string.analytics_insights_load_error),
                        ) {
                            LiquidGlassTonalButton(onClick = vm::retry) {
                                Text(resources.getString(R.string.analytics_retry_insights))
                            }
                        }
                    }

                    is AnnualReportUiState.Ready -> {
                        val report = s.report
                        if (report.isEmpty) {
                            AnalyticsSectionCard(
                                title = resources.getString(R.string.viz2_yearbook_kicker, report.year),
                                subtitle = resources.getString(R.string.viz2_yearbook_empty, report.year),
                            ) {}
                        } else {
                            // Editorial Cover Hero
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
                                                colors = listOf(
                                                    indigo.copy(alpha = if (isDark) 0.24f else 0.12f),
                                                    teal.copy(alpha = if (isDark) 0.14f else 0.08f),
                                                    Color.Transparent,
                                                ),
                                            ),
                                        )
                                        .padding(18.dp),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = resources.getString(R.string.viz2_yearbook_kicker, report.year),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = teal,
                                        )
                                        Text(
                                            text = resources.getString(
                                                R.string.viz2_yearbook_ch1_completed,
                                                report.completedFocusCount,
                                                formatCompactDuration(report.totalFocusMs),
                                            ),
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum",
                                            ),
                                        )
                                        report.longestFocusSession?.let { best ->
                                            Text(
                                                text = resources.getString(
                                                    R.string.viz2_yearbook_ch1_longest,
                                                    formatCompactDuration(best.durationMs),
                                                    best.localDate.toString(),
                                                ),
                                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }

                            // Chapter 1: Focus Harvest (Monthly Focus Bars + Plant Species)
                            AnalyticsSectionCard(
                                title = resources.getString(R.string.viz2_yearbook_ch1_title),
                            ) {
                                val maxMonth = report.focusByMonthMinutes.maxOrNull()?.coerceAtLeast(1L) ?: 1L
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(86.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    report.focusByMonthMinutes.forEachIndexed { idx, mins ->
                                        val frac = (mins.toFloat() / maxMonth.toFloat()).coerceIn(0.05f, 1f)
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Bottom,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.7f)
                                                    .height((56f * frac).dp)
                                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                                    .background(
                                                        if (mins > 0L) teal else MaterialTheme.colorScheme.surfaceContainerHighest,
                                                    ),
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = "${idx + 1}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                                if (report.focusSpeciesCounts.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        report.focusSpeciesCounts.entries.sortedByDescending { it.value }.forEach { (sp, cnt) ->
                                            val c = speciesColor(sp)
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(c.copy(alpha = 0.16f))
                                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                            ) {
                                                Text(
                                                    text = "${speciesLabel(sp)} ×$cnt",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                    color = c,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Chapter 2: Top Voluntary Early-Exit Apps
                            AnalyticsSectionCard(
                                title = resources.getString(R.string.viz2_yearbook_ch2_title),
                                subtitle = resources.getString(
                                    R.string.viz2_yearbook_ch2_summary,
                                    report.totalEarlyExitCount,
                                    formatCompactDuration(report.totalSavedMs),
                                ),
                            ) {
                                if (report.topEarlyExitApps.isEmpty()) {
                                    Text(
                                        text = resources.getString(R.string.viz2_yearbook_ch2_empty),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    val maxCount = report.topEarlyExitApps.first().earlyExitCount.coerceAtLeast(1)
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        report.topEarlyExitApps.take(5).forEach { app ->
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        text = app.appLabel,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    Text(
                                                        text = "${app.earlyExitCount} · ${formatCompactDuration(app.totalSavedMs)}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                LinearProgressIndicator(
                                                    progress = { app.earlyExitCount.toFloat() / maxCount.toFloat() },
                                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                                    color = Color(0xFF34D399),
                                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Chapter 3: Most Stable Life Period
                            report.stableLifePeriod?.let { stable ->
                                AnalyticsSectionCard(
                                    title = resources.getString(R.string.viz2_yearbook_ch3_title),
                                ) {
                                    Text(
                                        text = resources.getString(
                                            R.string.viz2_yearbook_ch3_window,
                                            stable.startHour,
                                            stable.endHourExclusive,
                                        ),
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = indigo,
                                    )
                                    Text(
                                        text = resources.getString(
                                            R.string.viz2_yearbook_ch3_meta,
                                            formatCompactDuration(stable.focusMinutesInWindow * 60_000L),
                                            stable.interruptionCountInWindow,
                                            stable.activeDaysInWindow,
                                        ),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    val avgSleepMin = stable.averageSleepMinutes
                                    val sleepScore = stable.sleepConsistencyScore
                                    if (avgSleepMin != null && sleepScore != null) {
                                        Text(
                                            text = resources.getString(
                                                R.string.viz2_yearbook_ch3_sleep,
                                                formatCompactDuration(avgSleepMin * 60_000L),
                                                sleepScore,
                                            ),
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            color = teal,
                                        )
                                    }
                                }
                            }

                            // Chapter 4: Rule Evolution Over the Year
                            AnalyticsSectionCard(
                                title = resources.getString(R.string.viz2_yearbook_ch4_title),
                                subtitle = resources.getString(
                                    R.string.viz2_yearbook_ch4_summary,
                                    report.ruleEvolution.totalTransitions,
                                    report.ruleEvolution.enabledCount,
                                    report.ruleEvolution.tempDisabledCount,
                                    report.ruleEvolution.autoReenabledCount,
                                ),
                            ) {
                                report.ruleEvolution.mostAdjustedRuleLabel?.let { top ->
                                    Text(
                                        text = resources.getString(
                                            R.string.viz2_yearbook_ch4_top_rule,
                                            top,
                                            report.ruleEvolution.mostAdjustedRuleChanges,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    report.ruleEvolution.quarterlyChanges.forEachIndexed { qIdx, count ->
                                        Surface(
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                            ) {
                                                Text(
                                                    text = "Q${qIdx + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    text = count.toString(),
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontFeatureSettings = "tnum",
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Chapter 5: Quarterly Request Rhythm Shift
                            AnalyticsSectionCard(
                                title = resources.getString(R.string.viz2_yearbook_ch5_title),
                            ) {
                                val qs = report.quarterlyShift
                                if (qs.biggestShiftQuarter != null && qs.comparedToQuarter != null) {
                                    val deltaStr = if (qs.requestCountDelta >= 0) "+${qs.requestCountDelta}" else "${qs.requestCountDelta}"
                                    Text(
                                        text = resources.getString(
                                            R.string.viz2_yearbook_ch5_biggest,
                                            qs.biggestShiftQuarter,
                                            qs.comparedToQuarter,
                                            deltaStr,
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                } else {
                                    Text(
                                        text = resources.getString(R.string.viz2_yearbook_ch5_need_more),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    qs.quarters.forEach { q ->
                                        val isBiggest = q.quarter == qs.biggestShiftQuarter
                                        Surface(
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isBiggest) {
                                                indigo.copy(alpha = if (isDark) 0.24f else 0.14f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerLow
                                            },
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Text(
                                                    text = "Q${q.quarter}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isBiggest) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isBiggest) indigo else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    text = "${q.requestCount}",
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontFeatureSettings = "tnum",
                                                    ),
                                                )
                                                Text(
                                                    text = q.medianGapMs?.let { formatCompactDuration(it) } ?: "—",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Chapter 6: Full-Year Digital Garden 2.0
                            if (digitalGardenEnabled) {
                                AnalyticsSectionCard(
                                    title = resources.getString(R.string.viz2_yearbook_ch6_title),
                                    subtitle = "${forestTierLabel(report.annualGarden.forestTier)} · ${resources.getString(R.string.digital_garden_metric_active_days, report.annualGarden.activeDayCount)}",
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        report.annualGarden.months.chunked(3).forEach { rowScenes ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                rowScenes.forEach { mScene ->
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(68.dp)
                                                            .clip(RoundedCornerShape(10.dp)),
                                                    ) {
                                                        GardenArtwork(mScene)
                                                        Text(
                                                            text = "%02d".format(mScene.yearMonth.monthValue),
                                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                            color = Color(0xDDF2F7F5),
                                                            modifier = Modifier
                                                                .align(Alignment.TopStart)
                                                                .padding(5.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    LiquidGlassTonalButton(
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { mainVm.navigatePage(DigitalGardenPlaybackRoute(report.year)) },
                                    ) {
                                        Text(resources.getString(R.string.viz2_yearbook_ch6_playback_cta))
                                    }
                                }
                            }

                            // Local-Only User-Controlled Export Section
                            AnalyticsSectionCard(
                                title = resources.getString(R.string.viz2_yearbook_export_section),
                                subtitle = resources.getString(R.string.viz2_yearbook_export_privacy_note),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = resources.getString(R.string.viz2_yearbook_export_include_apps),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Switch(
                                        checked = includeAppNamesInExport,
                                        onCheckedChange = { includeAppNamesInExport = it },
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    LiquidGlassButton(
                                        modifier = Modifier.weight(1f),
                                        enabled = !exporting,
                                        onClick = { exportPoster(report) },
                                    ) {
                                        Text(resources.getString(R.string.viz2_yearbook_export_poster), maxLines = 1)
                                    }
                                    LiquidGlassTonalButton(
                                        modifier = Modifier.weight(1f),
                                        enabled = !exporting,
                                        onClick = { exportMarkdown(report) },
                                    ) {
                                        Text(resources.getString(R.string.viz2_yearbook_export_markdown), maxLines = 1)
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
