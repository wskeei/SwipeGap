package io.github.wskeei.swipegap.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UsageReviewRow
import io.github.wskeei.swipegap.ui.component.DigitalSelfDisciplineTrendChart
import io.github.wskeei.swipegap.ui.component.LiquidGlassActionCluster
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.ReviewPulseCanvas
import io.github.wskeei.swipegap.ui.home.AnalyticsPalette
import io.github.wskeei.swipegap.ui.home.HomePhrase
import io.github.wskeei.swipegap.ui.home.RuleReviewRoute
import io.github.wskeei.swipegap.ui.home.rememberAnalyticsPalette
import io.github.wskeei.swipegap.ui.home.rememberHomeTitleCollapse
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineWorkbenchPolicy
import io.github.wskeei.swipegap.util.IncompatibleFilterHint
import io.github.wskeei.swipegap.util.ReviewBreakdownDimension
import io.github.wskeei.swipegap.util.ReviewBreakdownItem
import io.github.wskeei.swipegap.util.ReviewEarlyExitFact
import io.github.wskeei.swipegap.util.ReviewEvidenceKind
import io.github.wskeei.swipegap.util.ReviewEvidenceRow
import io.github.wskeei.swipegap.util.ReviewMetricTile
import io.github.wskeei.swipegap.util.ReviewSemanticTone
import io.github.wskeei.swipegap.util.ReviewWorkbenchModel
import io.github.wskeei.swipegap.util.ReviewWorkbenchSource
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val DEFAULT_VISIBLE_EVIDENCE = 20
private val dayHeaderFmt = DateTimeFormatter.ofPattern("MM-dd", Locale.ROOT)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UsageGuardReviewPage(route: UsageGuardReviewRoute = UsageGuardReviewRoute()) {
    val pageResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<UsageGuardReviewVm> { UsageGuardReviewVm(route) }
    val tags = LocalConfiguration.current.locales.toLanguageTags()
    LaunchedEffect(tags) { vm.onLanguageChanged(tags) }

    val selected by vm.selectionFlow.collectAsState()
    val selectedRange = selected.range
    val selectedLens = selected.effectiveLens
    val selectedFilter = selected.kind
    val selectedMetric = selected.metric
    val reviewState by vm.reviewUiStateFlow.collectAsState()

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val lazyListState = rememberLazyListState()
    val largeTitleCollapse by rememberHomeTitleCollapse { rangePx ->
        if (lazyListState.firstVisibleItemIndex > 0) rangePx else lazyListState.firstVisibleItemScrollOffset.toFloat()
    }
    val palette = rememberAnalyticsPalette()
    val isDark = LocalDarkTheme.current
    val a11y = LocalLiquidGlassAccessibility.current
    val view = LocalView.current

    var showMethodologySheet by rememberSaveable { mutableStateOf(false) }
    var selectedEvidenceKey by rememberSaveable { mutableStateOf<String?>(null) }
    var evidenceExpanded by rememberSaveable(
        selected.range,
        selected.effectiveLens,
        selected.kind,
        selected.target,
        selected.periodIndex,
        selected.anchorDateIso,
    ) { mutableStateOf(false) }
    var selectedDimension by rememberSaveable(selected.effectiveLens) {
        mutableStateOf<ReviewBreakdownDimension?>(null)
    }

    val readyModel = (reviewState as? DigitalSelfDisciplineReviewUiState.Ready)
        ?.takeIf { it.selection == selected }
        ?.model

    val liveEvidenceRow = remember(readyModel, selectedEvidenceKey) {
        val key = selectedEvidenceKey ?: return@remember null
        val model = readyModel ?: return@remember null
        findEvidenceByKey(model, key)
    }

    if (showMethodologySheet) {
        ReviewMethodologyBottomSheet(
            endedActiveText = readyModel?.endedActiveText,
            onDismiss = { showMethodologySheet = false },
        )
    }

    if (liveEvidenceRow != null) {
        val isTargetAlreadyFiltered = liveEvidenceRow.filterTarget != null &&
            liveEvidenceRow.filterTarget == selected.target &&
            liveEvidenceRow.filterTargetKind == selected.resolvedTargetKind
        ReviewEvidenceDetailSheet(
            row = liveEvidenceRow,
            range = selectedRange,
            isTargetFiltered = isTargetAlreadyFiltered,
            palette = palette,
            isDark = isDark,
            onDismiss = { selectedEvidenceKey = null },
            onFilterTarget = {
                vm.filterEvidence(liveEvidenceRow)
                selectedEvidenceKey = null
            },
            onOpenRuleReview = { ruleKey ->
                selectedEvidenceKey = null
                mainVm.navigatePage(RuleReviewRoute(ruleKey = ruleKey, initialRange = selectedRange))
            },
            onNavigateRoute = { dest ->
                selectedEvidenceKey = null
                if (dest != null) mainVm.navigatePage(dest) else mainVm.openPauseTab()
            },
        )
    }

    LiquidGlassScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                inlineTitleAlpha = { largeTitleCollapse },
                isScrolled = {
                    lazyListState.firstVisibleItemIndex > 0 || lazyListState.firstVisibleItemScrollOffset > 0
                },
                navigationIcon = {
                    PerfIconButton(PerfIcon.ArrowBack, onClick = { mainVm.popPage() })
                },
                title = { Text(pageResources.getString(R.string.i18n_pages_self_discipline_review)) },
                actions = {
                    LiquidGlassActionCluster {
                        PerfIconButton(
                            imageVector = PerfIcon.AutoMode,
                            contentDescription = pageResources.getString(R.string.i18n_pages_quick_auto_actions),
                            onClick = {
                                mainVm.navigatePage(ActionLogRoute(executedScope = vm.automaticActionScope(selected)))
                            },
                        )
                        PerfIconButton(
                            imageVector = PerfIcon.Info,
                            contentDescription = pageResources.getString(R.string.i18n_pages_definitions_title),
                            onClick = { showMethodologySheet = true },
                        )
                    }
                },
            )
        },
    ) { padding ->
        val contentModifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .padding(horizontal = itemHorizontalPadding)

        LazyColumn(
            state = lazyListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 28.dp,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Layer 0: Large Title + 1-row Range selector
            item(key = "large_title", contentType = "large_title") {
                Box(modifier = contentModifier.padding(bottom = 8.dp)) {
                    LiquidGlassLargeTitle(
                        title = pageResources.getString(R.string.i18n_pages_self_discipline_review),
                        collapseFraction = { largeTitleCollapse },
                    )
                }
            }

            item(key = "range_selector", contentType = "selector") {
                val ranges = DigitalSelfDisciplineReviewPolicy.Range.entries
                Box(modifier = contentModifier.padding(bottom = 10.dp)) {
                    ReviewAdaptiveSelector(
                        items = ranges,
                        selectedIndex = ranges.indexOf(selectedRange).coerceAtLeast(0),
                        labelProvider = { it.label },
                        onSelect = { _, range ->
                            if (range != selectedRange || selected.anchorDateIso != null || selected.periodIndex != null) {
                                vm.updateRange(range)
                            }
                        },
                    )
                }
            }

            // Layer 1: Context Preservation Capsule (shown only when filtered or anchored)
            if (selected.hasActiveContext) {
                item(key = "context_capsule", contentType = "context_capsule") {
                    val contextLabel = readyModel?.activeContextLabel ?: HomePhrase.FILTER.text()
                    val ruleAttr = readyModel?.activeContextRuleAttribution
                    Box(modifier = contentModifier.padding(bottom = 10.dp)) {
                        ReviewContextCapsule(
                            label = contextLabel,
                            toneColor = lensAccentColor(selectedLens, palette),
                            ruleAttribution = ruleAttr,
                            isDark = isDark,
                            onOpenRuleReview = { ruleKey ->
                                LiquidGlassHaptics.softTap(view)
                                mainVm.navigatePage(RuleReviewRoute(ruleKey = ruleKey, initialRange = selectedRange))
                            },
                            onClear = {
                                LiquidGlassHaptics.selectionChip(view)
                                vm.clearContextFilter()
                            },
                        )
                    }
                }
            }

            // Layer 2: Unified 4-Lens Selector + Blocks sub-kind chips
            item(key = "lens_selector", contentType = "lens_selector") {
                Column(
                    modifier = contentModifier.padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val lenses = ReviewLens.entries
                    ReviewAdaptiveSelector(
                        items = lenses,
                        selectedIndex = lenses.indexOf(selectedLens).coerceAtLeast(0),
                        labelProvider = { lensLabel(pageResources, it) },
                        onSelect = { _, lens ->
                            if (lens != selectedLens) vm.updateLens(lens)
                        },
                    )
                    AnimatedVisibility(
                        visible = selectedLens == ReviewLens.Blocks,
                        enter = fadeIn(LiquidGlassMotion.colorTween(a11y.reduceMotion, 160)) +
                            expandVertically(LiquidGlassMotion.gentleSpring(a11y.reduceMotion)),
                        exit = fadeOut(LiquidGlassMotion.colorTween(a11y.reduceMotion, 120)) +
                            shrinkVertically(LiquidGlassMotion.gentleSpring(a11y.reduceMotion)),
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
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
                }
            }

            // Main State Machine
            when (val state = reviewState) {
                DigitalSelfDisciplineReviewUiState.Loading -> {
                    item(key = "loading_skeleton", contentType = "loading") {
                        Box(modifier = contentModifier.padding(bottom = 12.dp)) {
                            ReviewLoadingSkeleton()
                        }
                    }
                }

                is DigitalSelfDisciplineReviewUiState.Error -> {
                    item(key = "error_card", contentType = "error") {
                        Box(modifier = contentModifier.padding(bottom = 12.dp)) {
                            ReviewErrorCard(
                                message = state.message,
                                palette = palette,
                                isDark = isDark,
                                onRetry = vm::retry,
                            )
                        }
                    }
                }

                is DigitalSelfDisciplineReviewUiState.Ready -> if (state.selection == selected) {
                    val model = state.model
                    val lensAccent = lensAccentColor(selectedLens, palette)
                    val activeDim = selectedDimension?.takeIf { it in model.availableDimensions }
                        ?: model.availableDimensions.firstOrNull()

                    // Layer 3: Editorial Hero Verdict & 4-Color Honest Metrics Card
                    item(key = "hero_verdict", contentType = "hero") {
                        Box(modifier = contentModifier.padding(bottom = 12.dp)) {
                            ReviewHeroVerdictCard(
                                model = model,
                                lensAccent = lensAccent,
                                palette = palette,
                                isDark = isDark,
                                reduceTransparency = a11y.reduceTransparency,
                                onOpenMethodology = {
                                    LiquidGlassHaptics.softTap(view)
                                    showMethodologySheet = true
                                },
                                onRetryPartial = vm::retry,
                            )
                        }
                    }

                    // Incompatible filter state (explicit guidance + 1-tap fix, never silently wiping user context)
                    val incompatible = model.incompatibleFilterHint
                    if (incompatible != null) {
                        item(key = "incompatible_hint", contentType = "empty") {
                            Box(modifier = contentModifier.padding(bottom = 12.dp)) {
                                ReviewIncompatibleFilterCard(
                                    hint = incompatible,
                                    onSwitchToRequests = { vm.updateLens(ReviewLens.Requests) },
                                    onSwitchToAll = { vm.updateLens(ReviewLens.All) },
                                    onResetBlockSource = { vm.updateInterceptFilter(ReviewKind.All) },
                                    onClearFilter = vm::clearContextFilter,
                                )
                            }
                        }
                    } else if (model.totalEvidenceCount == 0 && !selected.hasActiveContext && !model.partialSourceFailed) {
                        item(key = "empty_global", contentType = "empty") {
                            Box(modifier = contentModifier.padding(bottom = 12.dp)) {
                                ReviewGlobalEmptyCard(
                                    showSevenDaysShortcut = selectedRange == ReviewRange.Today,
                                    palette = palette,
                                    isDark = isDark,
                                    onOpenSevenDays = { vm.updateRange(ReviewRange.SevenDays) },
                                )
                            }
                        }
                    } else {
                        // Layer 4: Interactive Liquid Glass Rhythm / Trend Canvas
                        item(key = "rhythm_canvas", contentType = "canvas") {
                            Box(modifier = contentModifier.padding(bottom = 12.dp)) {
                                if (selectedLens == ReviewLens.All || selectedLens == ReviewLens.Restraint) {
                                    val restraintOnly = selectedLens == ReviewLens.Restraint
                                    LiquidGlassGroupedCard {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = pageResources.getString(
                                                        if (restraintOnly) R.string.review_work_rhythm_restraint_title
                                                        else R.string.review_work_rhythm_title,
                                                    ),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.semantics { heading() },
                                                )
                                                Text(
                                                    text = pageResources.getString(R.string.review_work_rhythm_subtitle),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            ReviewPulseCanvas(
                                                buckets = model.pulseBuckets,
                                                restraintOnly = restraintOnly,
                                                activePeriodIndex = selected.periodIndex,
                                                previousEvidenceCount = model.previousEvidenceCount,
                                                settledEvidenceDelta = model.settledEvidenceDelta,
                                                isInProgressPeriod = model.isInProgressPeriod,
                                                onTogglePeriodIndex = vm::togglePeriodIndex,
                                            )
                                        }
                                    }
                                } else {
                                    val trend = model.trend
                                    if (trend != null) {
                                        LiquidGlassGroupedCard {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = pageResources.getString(
                                                            R.string.i18n_pages_trend,
                                                            trend.metricLabel,
                                                        ),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.semantics { heading() },
                                                    )
                                                    Text(
                                                        text = pageResources.getString(
                                                            R.string.i18n_pages_uses_the_same_measure_for_both,
                                                        ),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                if (selectedLens == ReviewLens.Requests) {
                                                    val metrics = listOf(
                                                        ReviewMetric.USAGE_GAP to pageResources.getString(
                                                            R.string.i18n_pages_time_between_uses,
                                                        ),
                                                        ReviewMetric.USAGE_RATIO to pageResources.getString(
                                                            R.string.i18n_pages_break_to_use_ratio,
                                                        ),
                                                    )
                                                    ReviewAdaptiveSelector(
                                                        items = metrics,
                                                        selectedIndex = if (selectedMetric == ReviewMetric.USAGE_RATIO) 1 else 0,
                                                        labelProvider = { it.second },
                                                        onSelect = { _, (metric, _) -> vm.updateMetric(metric) },
                                                    )
                                                }
                                                DigitalSelfDisciplineTrendChart(
                                                    presentation = trend,
                                                    accentColor = when (selectedMetric) {
                                                        ReviewMetric.USAGE_RATIO -> palette.ratio
                                                        ReviewMetric.USAGE_GAP -> palette.request
                                                        ReviewMetric.INTERCEPT_INTERVAL -> palette.intercept
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Layer 5: Interactive Click-to-Filter Breakdown Card
                        if (activeDim != null) {
                            item(key = "breakdown_card", contentType = "breakdown") {
                                val items = model.breakdowns[activeDim].orEmpty()
                                Box(modifier = contentModifier.padding(bottom = 12.dp)) {
                                    ReviewBreakdownCard(
                                        dimensions = model.availableDimensions,
                                        selectedDimension = activeDim,
                                        items = items,
                                        palette = palette,
                                        isDark = isDark,
                                        onSelectDimension = { selectedDimension = it },
                                        onClickItem = { item ->
                                            if (item.isInteractive()) {
                                                LiquidGlassHaptics.selectionChip(view)
                                                vm.toggleBreakdownItem(item)
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        // Layer 6: Top-Level Truly Lazy Evidence Feed
                        item(key = "evidence_header", contentType = "evidence_header") {
                            Column(
                                modifier = contentModifier.padding(top = 4.dp, bottom = 8.dp, start = 4.dp, end = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = pageResources.getString(R.string.review_work_evidence_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.semantics { heading() },
                                )
                                Text(
                                    text = pageResources.getString(
                                        R.string.review_work_evidence_subtitle,
                                        model.totalEvidenceCount,
                                    ),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (model.totalEvidenceCount == 0) {
                            item(key = "evidence_empty_filtered", contentType = "empty") {
                                Box(modifier = contentModifier.padding(bottom = 12.dp)) {
                                    ReviewFilteredEmptyCard(onClearFilter = vm::clearContextFilter)
                                }
                            }
                        } else {
                            val today = LocalDate.now(model.bounds.zoneId)
                            var remaining = if (evidenceExpanded) Int.MAX_VALUE else DEFAULT_VISIBLE_EVIDENCE
                            for (group in model.evidenceGroups) {
                                if (remaining <= 0) break
                                if (group.rows.isEmpty()) continue
                                val takeCount = minOf(group.rows.size, remaining)
                                val visibleRows = if (takeCount == group.rows.size) {
                                    group.rows
                                } else {
                                    group.rows.subList(0, takeCount)
                                }
                                remaining -= takeCount

                                item(key = "day_${group.dateIso}", contentType = "evidence_day_header") {
                                    val dateText = formatDayGroupTitle(pageResources, group.date, today)
                                    Text(
                                        text = dateText,
                                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = contentModifier
                                            .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 6.dp)
                                            .semantics { heading() },
                                    )
                                }

                                itemsIndexed(
                                    items = visibleRows,
                                    key = { _, row -> row.stableKey },
                                    contentType = { _, row -> row.contentType },
                                ) { idx, row ->
                                    val isLast = idx == visibleRows.lastIndex
                                    Box(modifier = contentModifier.padding(bottom = if (isLast) 12.dp else 0.dp)) {
                                        ReviewEvidenceLazyRow(
                                            row = row,
                                            isFirst = idx == 0,
                                            isLast = isLast,
                                            palette = palette,
                                            isDark = isDark,
                                            onClick = {
                                                LiquidGlassHaptics.softTap(view)
                                                selectedEvidenceKey = row.stableKey
                                            },
                                        )
                                    }
                                }
                            }

                            if (model.totalEvidenceCount > DEFAULT_VISIBLE_EVIDENCE) {
                                item(key = "evidence_toggle", contentType = "evidence_toggle") {
                                    Box(
                                        modifier = contentModifier.padding(top = 4.dp, bottom = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        LiquidGlassTonalButton(
                                            onClick = { evidenceExpanded = !evidenceExpanded },
                                        ) {
                                            Text(
                                                text = if (evidenceExpanded) {
                                                    pageResources.getString(R.string.review_work_evidence_show_less)
                                                } else {
                                                    pageResources.getString(
                                                        R.string.review_work_evidence_show_all,
                                                        model.totalEvidenceCount,
                                                    )
                                                },
                                            )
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

private fun findEvidenceByKey(model: ReviewWorkbenchModel, stableKey: String): ReviewEvidenceRow? {
    for (group in model.evidenceGroups) {
        for (i in 0 until group.rows.size) {
            val row = group.rows[i]
            if (row.stableKey == stableKey) return row
        }
    }
    return null
}

private fun ReviewBreakdownItem.isInteractive(): Boolean =
    filterTarget != null || filterExclude.isNotEmpty() || filterInterceptKind != null

private fun lensLabel(resources: android.content.res.Resources, lens: ReviewLens): String = when (lens) {
    ReviewLens.All -> resources.getString(R.string.review_work_lens_all)
    ReviewLens.Requests -> resources.getString(R.string.review_work_lens_requests)
    ReviewLens.Restraint -> resources.getString(R.string.review_work_lens_restraint)
    ReviewLens.Blocks -> resources.getString(R.string.review_work_lens_blocks)
}

private fun dimensionLabel(resources: android.content.res.Resources, dim: ReviewBreakdownDimension): String = when (dim) {
    ReviewBreakdownDimension.TOP_TARGETS -> resources.getString(R.string.review_work_dim_top_targets)
    ReviewBreakdownDimension.BEHAVIOR_TYPE -> resources.getString(R.string.review_work_dim_behavior_type)
    ReviewBreakdownDimension.USAGE_APPS -> resources.getString(R.string.review_work_dim_usage_apps)
    ReviewBreakdownDimension.USAGE_RULES -> resources.getString(R.string.review_work_dim_usage_rules)
    ReviewBreakdownDimension.USAGE_TAGS -> resources.getString(R.string.review_work_dim_usage_tags)
    ReviewBreakdownDimension.USAGE_END_REASON -> resources.getString(R.string.review_work_dim_usage_end_reason)
    ReviewBreakdownDimension.RESTRAINT_TARGETS -> resources.getString(R.string.review_work_dim_restraint_targets)
    ReviewBreakdownDimension.RESTRAINT_WAYS -> resources.getString(R.string.review_work_dim_restraint_ways)
    ReviewBreakdownDimension.BLOCK_TARGETS -> resources.getString(R.string.review_work_dim_block_targets)
    ReviewBreakdownDimension.BLOCK_SOURCES -> resources.getString(R.string.review_work_dim_block_sources)
}

private fun evidenceKindLabel(resources: android.content.res.Resources, kind: ReviewEvidenceKind): String = when (kind) {
    ReviewEvidenceKind.USAGE_REQUEST -> resources.getString(R.string.review_work_kind_request)
    ReviewEvidenceKind.CANCELLED_REQUEST -> resources.getString(R.string.review_work_kind_cancel)
    ReviewEvidenceKind.USAGE_EARLY_EXIT -> resources.getString(R.string.review_work_kind_early_usage)
    ReviewEvidenceKind.BLOCKER_EARLY_EXIT -> resources.getString(R.string.review_work_kind_early_window)
    ReviewEvidenceKind.INTERCEPT_APP -> resources.getString(R.string.review_work_kind_block_app)
    ReviewEvidenceKind.INTERCEPT_SELECTOR -> resources.getString(R.string.review_work_kind_block_selector)
    ReviewEvidenceKind.INTERCEPT_URL -> resources.getString(R.string.review_work_kind_block_url)
    ReviewEvidenceKind.INTERCEPT_FOCUS -> resources.getString(R.string.review_work_kind_block_focus)
}

private fun evidenceIcon(kind: ReviewEvidenceKind): ImageVector = when (kind) {
    ReviewEvidenceKind.USAGE_REQUEST -> PerfIcon.Schedule
    ReviewEvidenceKind.CANCELLED_REQUEST -> PerfIcon.VerifiedUser
    ReviewEvidenceKind.USAGE_EARLY_EXIT,
    ReviewEvidenceKind.BLOCKER_EARLY_EXIT,
    -> PerfIcon.Eco
    ReviewEvidenceKind.INTERCEPT_FOCUS -> PerfIcon.CenterFocusWeak
    ReviewEvidenceKind.INTERCEPT_SELECTOR -> PerfIcon.Layers
    ReviewEvidenceKind.INTERCEPT_APP,
    ReviewEvidenceKind.INTERCEPT_URL,
    -> PerfIcon.Block
}

private fun lensAccentColor(lens: ReviewLens, palette: AnalyticsPalette): Color = when (lens) {
    ReviewLens.All -> palette.sleep
    ReviewLens.Requests -> palette.request
    ReviewLens.Restraint -> palette.resist
    ReviewLens.Blocks -> palette.intercept
}

@Composable
private fun toneColor(tone: ReviewSemanticTone, palette: AnalyticsPalette): Color = when (tone) {
    ReviewSemanticTone.REQUEST -> palette.request
    ReviewSemanticTone.RESTRAINT -> palette.resist
    ReviewSemanticTone.INTERCEPT -> palette.intercept
    ReviewSemanticTone.NEUTRAL -> MaterialTheme.colorScheme.onSurface
}

private fun formatDayGroupTitle(
    resources: android.content.res.Resources,
    date: LocalDate,
    today: LocalDate,
): String {
    val short = date.format(dayHeaderFmt)
    return when (date) {
        today -> resources.getString(R.string.review_work_day_today, short)
        today.minusDays(1) -> resources.getString(R.string.review_work_day_yesterday, short)
        else -> date.toString()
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewContextCapsule(
    label: String,
    toneColor: Color,
    ruleAttribution: RuleAttribution.Unique?,
    isDark: Boolean,
    onOpenRuleReview: (String) -> Unit,
    onClear: () -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        border = liquidGlassContentBorder(),
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(toneColor),
                )
                Text(
                    text = resources.getString(R.string.i18n_pages_active_filter_label, label),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Medium,
                    color = cs.onSurface,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (ruleAttribution != null) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .clip(CircleShape)
                            .background(toneColor.copy(alpha = if (isDark) 0.18f else 0.10f))
                            .clickable(role = Role.Button) { onOpenRuleReview(ruleAttribution.ruleKey) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = resources.getString(R.string.review_work_rule_checkup),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = toneColor,
                        )
                        PerfIcon(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            modifier = Modifier.size(14.dp),
                            tint = toneColor,
                            contentDescription = null,
                        )
                    }
                }
                TextButton(
                    onClick = onClear,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(resources.getString(R.string.review_work_clear_context))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewHeroVerdictCard(
    model: ReviewWorkbenchModel,
    lensAccent: Color,
    palette: AnalyticsPalette,
    isDark: Boolean,
    reduceTransparency: Boolean,
    onOpenMethodology: () -> Unit,
    onRetryPartial: () -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale

    LiquidGlassGroupedCard {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (reduceTransparency) Modifier
                    else Modifier.background(
                        Brush.linearGradient(
                            if (isDark) listOf(lensAccent.copy(alpha = 0.18f), Color.Transparent)
                            else listOf(lensAccent.copy(alpha = 0.08f), Color.Transparent),
                        ),
                    ),
                )
                .padding(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Date span + In-progress badge
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    val caption = if (model.isSingleAnchorDay) {
                        resources.getString(R.string.review_work_single_day_prefix, model.dateRangeCaption)
                    } else {
                        model.dateRangeCaption
                    }
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = lensAccent,
                    )
                    if (model.isInProgressPeriod) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.sleep.copy(alpha = if (isDark) 0.22f else 0.12f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = resources.getString(R.string.review_work_in_progress_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = palette.sleep,
                            )
                        }
                    }
                }

                // Editorial verdict headline + neutral subnote (avoid duplicating partialSourceFailed banner)
                val partialText = resources.getString(R.string.review_work_partial)
                val displaySubnote = model.verdictSubnote
                    ?.takeIf { it.isNotBlank() && (!model.partialSourceFailed || it != partialText) }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = model.verdictHeadline,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFeatureSettings = "tnum",
                            lineBreak = LineBreak.Heading,
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                    )
                    displaySubnote?.let { note ->
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }

                // Adaptive 4-color semantic metrics grid
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val singleColumn = maxWidth < 320.dp || fontScale >= 1.75f
                    val twoColumns = maxWidth < 560.dp || fontScale >= 1.25f
                    when {
                        singleColumn -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                model.heroMetrics.forEach { tile ->
                                    HeroMetricTile(tile, palette, Modifier.fillMaxWidth())
                                }
                            }
                        }

                        twoColumns -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                model.heroMetrics.chunked(2).forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        row.forEach { tile ->
                                            HeroMetricTile(tile, palette, Modifier.weight(1f))
                                        }
                                        if (row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        else -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                model.heroMetrics.forEach { tile ->
                                    HeroMetricTile(tile, palette, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // Requests lens restraint cross-summary strip
                model.restraintSummaryStrip?.takeIf { it.isNotBlank() }?.let { strip ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = palette.resist.copy(alpha = if (isDark) 0.14f else 0.08f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.Eco,
                                modifier = Modifier.size(16.dp),
                                tint = palette.resist,
                                contentDescription = null,
                            )
                            Text(
                                text = strip,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = palette.resist,
                            )
                        }
                    }
                }

                // Partial degradation notice with explicit retry
                if (model.partialSourceFailed) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = palette.warning.copy(alpha = if (isDark) 0.16f else 0.10f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.WarningAmber,
                                modifier = Modifier.size(16.dp),
                                tint = palette.warning,
                                contentDescription = null,
                            )
                            Text(
                                text = resources.getString(R.string.review_work_partial),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onRetryPartial) {
                                Text(HomePhrase.RETRY.text())
                            }
                        }
                    }
                }

                // Honest coverage footer strip (tappable to open methodology sheet)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button, onClick = onOpenMethodology)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = model.coverageSummaryText.lineSequence().firstOrNull().orEmpty(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = resources.getString(R.string.review_work_coverage_action_hint),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = cs.primary,
                    )
                    PerfIcon(
                        imageVector = PerfIcon.KeyboardArrowRight,
                        modifier = Modifier.size(15.dp),
                        tint = cs.primary,
                        contentDescription = null,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetricTile(
    tile: ReviewMetricTile,
    palette: AnalyticsPalette,
    modifier: Modifier = Modifier,
) {
    val accent = toneColor(tile.tone, palette)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = tile.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = tile.value,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            tile.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewBreakdownCard(
    dimensions: List<ReviewBreakdownDimension>,
    selectedDimension: ReviewBreakdownDimension,
    items: List<ReviewBreakdownItem>,
    palette: AnalyticsPalette,
    isDark: Boolean,
    onSelectDimension: (ReviewBreakdownDimension) -> Unit,
    onClickItem: (ReviewBreakdownItem) -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = resources.getString(R.string.review_work_breakdown_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = resources.getString(R.string.review_work_breakdown_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }

            if (dimensions.size > 1) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    dimensions.forEach { dim ->
                        val label = dimensionLabel(resources, dim)
                        val isSel = dim == selectedDimension
                        LiquidGlassChip(
                            label = label,
                            selected = isSel,
                            onClick = { onSelectDimension(dim) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .semantics {
                                    stateDescription = if (isSel) {
                                        resources.getString(R.string.i18n_pages_selected, label)
                                    } else {
                                        resources.getString(R.string.i18n_pages_not_selected, label)
                                    }
                                },
                        )
                    }
                }
            }

            if (items.isEmpty()) {
                Text(
                    text = resources.getString(R.string.i18n_pages_no_distribution_data_in_this_range),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items.forEach { item ->
                        val barAccent = if (item.tone == ReviewSemanticTone.NEUTRAL) {
                            cs.outline
                        } else {
                            toneColor(item.tone, palette)
                        }
                        val interactive = item.isInteractive()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(LiquidGlassShapes.SmallControl)
                                .background(
                                    if (item.isSelected) barAccent.copy(alpha = if (isDark) 0.16f else 0.09f)
                                    else Color.Transparent,
                                )
                                .then(
                                    if (item.isSelected) {
                                        Modifier.border(
                                            width = 0.8.dp,
                                            color = barAccent.copy(alpha = 0.42f),
                                            shape = LiquidGlassShapes.SmallControl,
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .then(
                                    if (interactive) {
                                        Modifier
                                            .clickable(role = Role.Button) { onClickItem(item) }
                                            .semantics { selected = item.isSelected }
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(barAccent),
                                    )
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (item.isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (item.isRuleTarget) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(palette.sleep.copy(alpha = if (isDark) 0.22f else 0.12f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = resources.getString(R.string.review_work_rule),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.sleep,
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${item.countText} · ${item.shareText}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = if (item.isSelected) barAccent else cs.onSurfaceVariant,
                                )
                                if (interactive) {
                                    PerfIcon(
                                        imageVector = if (item.isSelected) PerfIcon.Check else PerfIcon.KeyboardArrowRight,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (item.isSelected) barAccent else cs.onSurfaceVariant.copy(alpha = 0.65f),
                                        contentDescription = null,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(cs.surfaceContainerHighest),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(item.share.coerceIn(0.03f, 1f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(barAccent),
                                )
                            }
                        }
                    }
                }
            }

            if (selectedDimension == ReviewBreakdownDimension.USAGE_TAGS) {
                Text(
                    text = HomePhrase.TAG_BASE.text(),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ReviewEvidenceLazyRow(
    row: ReviewEvidenceRow,
    isFirst: Boolean,
    isLast: Boolean,
    palette: AnalyticsPalette,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val accent = toneColor(row.tone, palette)
    val fontScale = LocalDensity.current.fontScale
    val topR = if (isFirst) 18.dp else 0.dp
    val botR = if (isLast) 18.dp else 0.dp
    val rowShape = RoundedCornerShape(topStart = topR, topEnd = topR, bottomStart = botR, bottomEnd = botR)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .clickable(role = Role.Button, onClick = onClick),
        shape = rowShape,
        color = cs.surfaceContainer,
        border = if (isFirst && isLast) liquidGlassContentBorder() else null,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accent.copy(alpha = if (isDark) 0.18f else 0.11f)),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = evidenceIcon(row.kind),
                        modifier = Modifier.size(18.dp),
                        tint = accent,
                        contentDescription = null,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = row.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = cs.onSurface,
                            maxLines = if (fontScale >= 1.6f) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        row.badgeText?.takeIf { it.isNotBlank() }?.let { badge ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = if (isDark) 0.18f else 0.11f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = accent,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    Text(
                        text = if (fontScale >= 1.6f) "${row.clockText} · ${row.subtitleText}" else row.subtitleText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                        maxLines = if (fontScale >= 1.6f) 3 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (fontScale < 1.6f) {
                    Text(
                        text = row.clockText,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                    )
                }
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    modifier = Modifier.size(16.dp),
                    tint = cs.onSurfaceVariant.copy(alpha = 0.65f),
                    contentDescription = null,
                )
            }
            if (!isLast) {
                LiquidGlassInsetDivider(startIndent = 62.dp, endIndent = 14.dp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewEvidenceDetailSheet(
    row: ReviewEvidenceRow,
    range: ReviewRange,
    isTargetFiltered: Boolean,
    palette: AnalyticsPalette,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onFilterTarget: () -> Unit,
    onOpenRuleReview: (String) -> Unit,
    onNavigateRoute: (androidx.navigation3.runtime.NavKey?) -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val accent = toneColor(row.tone, palette)
    val kindLabel = evidenceKindLabel(resources, row.kind)

    LiquidGlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(accent.copy(alpha = if (isDark) 0.18f else 0.11f)),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = evidenceIcon(row.kind),
                        modifier = Modifier.size(22.dp),
                        tint = accent,
                        contentDescription = null,
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = row.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = "${row.fullTimeText} · $kindLabel",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            // Structured privacy-safe facts
            if (row.detailFacts.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = cs.surfaceContainerLow,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        row.detailFacts.forEachIndexed { idx, (factLabel, factValue) ->
                            if (idx > 0) {
                                LiquidGlassInsetDivider(startIndent = 14.dp, endIndent = 14.dp)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = factLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                                Text(
                                    text = factValue,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Medium,
                                    color = cs.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            if (row.kind == ReviewEvidenceKind.CANCELLED_REQUEST) {
                Text(
                    text = resources.getString(R.string.review_work_detail_cancel_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }

            // Filter-by-target chip
            if (row.filterTarget != null) {
                LiquidGlassChip(
                    label = resources.getString(
                        if (isTargetFiltered) R.string.review_work_detail_filtered_target
                        else R.string.review_work_detail_filter_target,
                    ),
                    selected = isTargetFiltered,
                    enabled = !isTargetFiltered,
                    onClick = onFilterTarget,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                )
            }

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))

            // Rule Attribution Actions (3 states)
            when (val attr = row.ruleAttribution) {
                is RuleAttribution.Unique -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${attr.ruleTitle} · ${range.label}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                        )
                        if (attr.managementRoute == null) {
                            Text(
                                text = resources.getString(R.string.review_work_detail_rule_deleted_fallback),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiquidGlassTonalButton(onClick = { onOpenRuleReview(attr.ruleKey) }) {
                                Text(resources.getString(R.string.review_work_detail_open_rule_review))
                                PerfIcon(
                                    imageVector = PerfIcon.KeyboardArrowRight,
                                    modifier = Modifier.size(18.dp),
                                    contentDescription = null,
                                )
                            }
                            TextButton(
                                onClick = { onNavigateRoute(attr.managementRoute) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Text(resources.getString(R.string.review_work_detail_open_rule_settings))
                            }
                        }
                    }
                }

                is RuleAttribution.Ambiguous -> {
                    val moduleLabel = resources.getString(attr.moduleLabelRes)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = resources.getString(R.string.review_work_detail_ambiguous_note, moduleLabel),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                        LiquidGlassTonalButton(onClick = { onNavigateRoute(attr.fallbackRoute) }) {
                            Text(resources.getString(R.string.review_work_detail_open_module, moduleLabel))
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                modifier = Modifier.size(18.dp),
                                contentDescription = null,
                            )
                        }
                    }
                }

                is RuleAttribution.HistoricalOrUnmatched -> {
                    val moduleLabel = resources.getString(attr.moduleLabelRes)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = resources.getString(R.string.review_work_detail_historical_note, moduleLabel),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                        LiquidGlassTonalButton(onClick = { onNavigateRoute(attr.fallbackRoute) }) {
                            Text(resources.getString(R.string.review_work_detail_open_module, moduleLabel))
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                modifier = Modifier.size(18.dp),
                                contentDescription = null,
                            )
                        }
                    }
                }
            }

            Text(
                text = resources.getString(R.string.review_work_detail_privacy_note),
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReviewMethodologyBottomSheet(
    endedActiveText: String?,
    onDismiss: () -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme

    LiquidGlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = resources.getString(R.string.i18n_pages_definitions_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() },
            )

            MethodologySection(
                title = resources.getString(R.string.review_work_method_sec_rhythm),
                body = "${HomePhrase.FORMULA.text()}\n${HomePhrase.TAG_BASE.text()}",
            )
            LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
            MethodologySection(
                title = resources.getString(R.string.review_work_method_sec_restraint),
                body = resources.getString(R.string.review_work_method_restraint_body),
            )
            LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
            MethodologySection(
                title = resources.getString(R.string.review_work_method_sec_period),
                body = buildString {
                    append(resources.getString(R.string.review_work_method_period_body))
                    if (!endedActiveText.isNullOrBlank()) {
                        append("\n")
                        append(endedActiveText)
                    }
                },
            )
            LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
            MethodologySection(
                title = resources.getString(R.string.review_work_method_sec_privacy),
                body = resources.getString(R.string.review_work_method_privacy_body),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(resources.getString(R.string.i18n_home_methodology_close))
                }
            }
        }
    }
}

@Composable
private fun MethodologySection(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReviewLoadingSkeleton() {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LiquidGlassGroupedCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = resources.getString(R.string.i18n_pages_loading_review_data),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = resources.getString(R.string.i18n_pages_statistics_are_generated_on_this_device),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(2) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(cs.surfaceContainerLow),
                        )
                    }
                }
            }
        }
        LiquidGlassGroupedCard {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .padding(16.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(cs.surfaceContainerLow),
            )
        }
    }
}

@Composable
private fun ReviewErrorCard(
    message: String,
    palette: AnalyticsPalette,
    isDark: Boolean,
    onRetry: () -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.intercept.copy(alpha = if (isDark) 0.18f else 0.11f)),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.WarningAmber,
                        modifier = Modifier.size(20.dp),
                        tint = palette.intercept,
                        contentDescription = null,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = resources.getString(R.string.i18n_pages_could_not_load_review),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = resources.getString(R.string.i18n_pages_usage_requests_still_work_normally),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
            LiquidGlassTonalButton(onClick = onRetry) {
                Text(HomePhrase.RETRY.text())
            }
        }
    }
}

@Composable
private fun ReviewGlobalEmptyCard(
    showSevenDaysShortcut: Boolean,
    palette: AnalyticsPalette,
    isDark: Boolean,
    onOpenSevenDays: () -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.sleep.copy(alpha = if (isDark) 0.20f else 0.11f)),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Analytics,
                    modifier = Modifier.size(20.dp),
                    tint = palette.sleep,
                    contentDescription = null,
                )
            }
            Text(
                text = resources.getString(R.string.review_work_empty_global_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = resources.getString(R.string.review_work_empty_global_body),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
            if (showSevenDaysShortcut) {
                LiquidGlassTonalButton(onClick = onOpenSevenDays) {
                    Text(resources.getString(R.string.review_work_try_seven_days))
                    PerfIcon(
                        imageVector = PerfIcon.KeyboardArrowRight,
                        modifier = Modifier.size(18.dp),
                        contentDescription = null,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewFilteredEmptyCard(onClearFilter: () -> Unit) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = resources.getString(R.string.review_work_empty_filtered_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = resources.getString(R.string.review_work_empty_filtered_body),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
            LiquidGlassTonalButton(onClick = onClearFilter) {
                Text(resources.getString(R.string.review_work_clear_context))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewIncompatibleFilterCard(
    hint: IncompatibleFilterHint,
    onSwitchToRequests: () -> Unit,
    onSwitchToAll: () -> Unit,
    onResetBlockSource: () -> Unit,
    onClearFilter: () -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val messageRes = when (hint) {
        IncompatibleFilterHint.TagRequiresRequests -> R.string.review_work_hint_tag_requires_requests
        IncompatibleFilterHint.TargetRequiresDifferentLens -> R.string.review_work_hint_target_different_lens
        IncompatibleFilterHint.ConflictingBlockKind -> R.string.review_work_hint_conflicting_block_kind
    }
    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = resources.getString(messageRes),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                when (hint) {
                    IncompatibleFilterHint.TagRequiresRequests -> {
                        LiquidGlassTonalButton(onClick = onSwitchToRequests) {
                            Text(resources.getString(R.string.review_work_switch_to_requests))
                        }
                    }

                    IncompatibleFilterHint.TargetRequiresDifferentLens -> {
                        LiquidGlassTonalButton(onClick = onSwitchToAll) {
                            Text(resources.getString(R.string.review_work_switch_to_all))
                        }
                    }

                    IncompatibleFilterHint.ConflictingBlockKind -> {
                        LiquidGlassTonalButton(onClick = onResetBlockSource) {
                            Text(resources.getString(R.string.review_work_reset_block_source))
                        }
                    }
                }
                TextButton(
                    onClick = onClearFilter,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(resources.getString(R.string.review_work_clear_context))
                }
            }
        }
    }
}

// ---- Compose Previews (data, empty, wide intercept, dark 2x font scale) ----

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun UsageGuardReviewPagePreviewUsageData() {
    AppTheme { ReviewWorkbenchPreview(previewWorkbenchModel(ReviewLens.Requests, hasData = true)) }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun UsageGuardReviewPagePreviewUsageEmpty() {
    AppTheme { ReviewWorkbenchPreview(previewWorkbenchModel(ReviewLens.All, hasData = false)) }
}

@Preview(showBackground = true, widthDp = 600)
@Composable
private fun UsageGuardReviewPagePreviewInterceptData() {
    AppTheme { ReviewWorkbenchPreview(previewWorkbenchModel(ReviewLens.Blocks, hasData = true)) }
}

@Preview(showBackground = true, widthDp = 600, fontScale = 2f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun UsageGuardReviewPagePreviewWideDarkLargeText() {
    AppTheme(invertedTheme = true) {
        ReviewWorkbenchPreview(previewWorkbenchModel(ReviewLens.All, hasData = true))
    }
}

@Composable
private fun ReviewWorkbenchPreview(pair: Pair<UsageGuardReviewRoute, ReviewWorkbenchModel>) {
    val (route, model) = pair
    val palette = rememberAnalyticsPalette()
    val isDark = LocalDarkTheme.current
    val lens = route.effectiveLens
    val contentModifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 680.dp)
        .padding(horizontal = itemHorizontalPadding)

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
    ) {
        item {
            Box(modifier = contentModifier) {
                ReviewHeroVerdictCard(
                    model = model,
                    lensAccent = lensAccentColor(lens, palette),
                    palette = palette,
                    isDark = isDark,
                    reduceTransparency = false,
                    onOpenMethodology = {},
                    onRetryPartial = {},
                )
            }
        }
        if (model.totalEvidenceCount == 0) {
            item {
                Box(modifier = contentModifier) {
                    ReviewGlobalEmptyCard(
                        showSevenDaysShortcut = true,
                        palette = palette,
                        isDark = isDark,
                        onOpenSevenDays = {},
                    )
                }
            }
        } else {
            item {
                Box(modifier = contentModifier) {
                    if (lens == ReviewLens.All || lens == ReviewLens.Restraint) {
                        LiquidGlassGroupedCard {
                            Box(modifier = Modifier.padding(16.dp)) {
                                ReviewPulseCanvas(
                                    buckets = model.pulseBuckets,
                                    restraintOnly = lens == ReviewLens.Restraint,
                                    activePeriodIndex = null,
                                    previousEvidenceCount = model.previousEvidenceCount,
                                    settledEvidenceDelta = model.settledEvidenceDelta,
                                    isInProgressPeriod = model.isInProgressPeriod,
                                    onTogglePeriodIndex = {},
                                )
                            }
                        }
                    } else {
                        model.trend?.let { trend ->
                            LiquidGlassGroupedCard {
                                Box(modifier = Modifier.padding(16.dp)) {
                                    DigitalSelfDisciplineTrendChart(presentation = trend)
                                }
                            }
                        }
                    }
                }
            }
            val firstDim = model.availableDimensions.firstOrNull()
            if (firstDim != null) {
                item {
                    Box(modifier = contentModifier) {
                        ReviewBreakdownCard(
                            dimensions = model.availableDimensions,
                            selectedDimension = firstDim,
                            items = model.breakdowns[firstDim].orEmpty(),
                            palette = palette,
                            isDark = isDark,
                            onSelectDimension = {},
                            onClickItem = {},
                        )
                    }
                }
            }
            model.evidenceGroups.forEach { group ->
                itemsIndexed(group.rows, key = { _, row -> row.stableKey }) { idx, row ->
                    Box(modifier = contentModifier) {
                        ReviewEvidenceLazyRow(
                            row = row,
                            isFirst = idx == 0,
                            isLast = idx == group.rows.lastIndex,
                            palette = palette,
                            isDark = isDark,
                            onClick = {},
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun previewWorkbenchModel(
    lens: ReviewLens,
    hasData: Boolean,
): Pair<UsageGuardReviewRoute, ReviewWorkbenchModel> {
    val pageResources = LocalResources.current
    val zone = ZoneId.of("Asia/Shanghai")
    val today = LocalDate.of(2026, 8, 4)
    val route = UsageGuardReviewRoute(
        range = ReviewRange.Today,
        metric = if (lens == ReviewLens.Blocks) ReviewMetric.INTERCEPT_INTERVAL else ReviewMetric.USAGE_RATIO,
        lens = lens,
    )
    val bounds = route.bounds(today, zone)
    val usageRows = if (hasData) {
        listOf(
            UsageReviewRow(
                id = 1L,
                appId = "demo.reader",
                appName = pageResources.getString(R.string.i18n_pages_reading_app),
                tagNames = listOf(pageResources.getString(R.string.i18n_pages_study)),
                requestedDurationMinutes = 30,
                requestedAt = bounds.startAt + 9L * 3_600_000L,
                endReason = 5,
                requestGapMs = 90L * 60_000L,
            ),
            UsageReviewRow(
                id = 2L,
                appId = "demo.reader",
                appName = pageResources.getString(R.string.i18n_pages_reading_app),
                tagNames = listOf(
                    pageResources.getString(R.string.i18n_pages_study),
                    pageResources.getString(R.string.i18n_pages_other),
                ),
                requestedDurationMinutes = 45,
                requestedAt = bounds.startAt + 14L * 3_600_000L,
                endReason = 1,
                requestGapMs = 150L * 60_000L,
            ),
        )
    } else {
        emptyList()
    }
    val events = if (hasData) {
        listOf(
            SelfControlAttemptEvent(
                id = 1L,
                eventKey = "demo.rule",
                eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
                subjectId = "demo.reader",
                subjectLabel = pageResources.getString(R.string.i18n_pages_sample_rule),
                occurredAt = bounds.startAt + 11L * 3_600_000L,
                intervalMs = 30L * 60_000L,
            ),
            SelfControlAttemptEvent(
                id = 2L,
                eventKey = "cancel:demo.reader",
                eventKind = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
                subjectId = "demo.reader",
                subjectLabel = pageResources.getString(R.string.i18n_pages_reading_app),
                occurredAt = bounds.startAt + 16L * 3_600_000L,
                intervalMs = null,
            ),
        )
    } else {
        emptyList()
    }
    val earlyExits = if (hasData) {
        listOf(
            ReviewEarlyExitFact(
                id = "usage_early_1",
                occurredAt = bounds.startAt + 9L * 3_600_000L + 15L * 60_000L,
                targetKey = "demo.reader",
                label = pageResources.getString(R.string.i18n_pages_reading_app),
                savedDurationMs = 15L * 60_000L,
                isAppBlockerWindow = false,
            ),
        )
    } else {
        emptyList()
    }
    val model = DigitalSelfDisciplineWorkbenchPolicy.build(
        route = route,
        source = ReviewWorkbenchSource(usageRows, events, earlyExits),
        today = today,
        zone = zone,
    )
    return route to model
}
