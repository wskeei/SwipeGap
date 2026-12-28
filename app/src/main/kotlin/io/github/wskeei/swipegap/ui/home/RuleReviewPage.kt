package io.github.wskeei.swipegap.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.AnalyticsInsightsRepository
import io.github.wskeei.swipegap.ui.AppBlockerRoute
import io.github.wskeei.swipegap.ui.FocusLockRoute
import io.github.wskeei.swipegap.ui.FocusModeRoute
import io.github.wskeei.swipegap.ui.UrlBlockRoute
import io.github.wskeei.swipegap.ui.UsageGuardRoute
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
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.RuleEffectivenessPolicy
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
data class RuleReviewRoute(
    val ruleKey: String,
    val initialRange: DigitalSelfDisciplineReviewPolicy.Range = DigitalSelfDisciplineReviewPolicy.Range.SevenDays,
) : NavKey

sealed interface RuleReviewUiState {
    data object Loading : RuleReviewUiState
    data object Error : RuleReviewUiState
    data class Ready(val summary: RuleEffectivenessPolicy.RuleReviewSummary?) : RuleReviewUiState
}

class RuleReviewVm(private val route: RuleReviewRoute) : BaseViewModel() {
    private val todayFlow = localDayState(viewModelScope)
    val rangeFlow = MutableStateFlow(route.initialRange)
    private val retryFlow = MutableStateFlow(0)
    private val whileVisible = SharingStarted.WhileSubscribed(replayExpirationMillis = 0)

    val stateFlow = combine(todayFlow, rangeFlow, retryFlow) { day, range, _ -> day to range }
        .flatMapLatest { (day, range) ->
            flow<RuleReviewUiState> {
                emit(RuleReviewUiState.Loading)
                AnalyticsInsightsRepository.observeRuleReview(
                    ruleKey = route.ruleKey,
                    range = range,
                    today = day.date,
                    zoneId = day.zoneId,
                ).collect { emit(RuleReviewUiState.Ready(it)) }
            }.catch { emit(RuleReviewUiState.Error) }
        }
        .stateIn(viewModelScope, whileVisible, RuleReviewUiState.Loading)

    fun setRange(range: DigitalSelfDisciplineReviewPolicy.Range) {
        rangeFlow.value = range
    }

    fun retry() {
        retryFlow.value++
    }
}

private val dateTimeFmt = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.ROOT)
private val dateOnlyFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RuleReviewPage(route: RuleReviewRoute) {
    val resources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<RuleReviewVm>(key = route.ruleKey) { RuleReviewVm(route) }
    val selectedRange by vm.rangeFlow.collectAsState()
    val state by vm.stateFlow.collectAsState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val scrollState = rememberScrollState()
    val palette = rememberAnalyticsPalette()
    val isDark = LocalLiquidGlassPalette.current.isDark
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val coral = if (isDark) LiquidGlassColors.DarkRed else LiquidGlassColors.LightRed
    val amber = if (isDark) LiquidGlassColors.DarkOrange else LiquidGlassColors.LightOrange
    val zoneId = remember { ZoneId.systemDefault() }

    val readySummary = (state as? RuleReviewUiState.Ready)?.summary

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
                title = {
                    Text(
                        text = readySummary?.title ?: resources.getString(R.string.rule_review_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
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
                    title = readySummary?.title ?: resources.getString(R.string.rule_review_title),
                    collapseFraction = { (scrollState.value / 120f).coerceIn(0f, 1f) },
                )

                val ranges = DigitalSelfDisciplineReviewPolicy.Range.entries
                AdaptiveSegmentedSelector(
                    items = ranges,
                    selectedIndex = ranges.indexOf(selectedRange).coerceAtLeast(0),
                    labelProvider = { it.label },
                    onSelect = { _, r -> vm.setRange(r) },
                )

                when (val s = state) {
                    RuleReviewUiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    RuleReviewUiState.Error -> {
                        AnalyticsSectionCard(
                            title = resources.getString(R.string.rule_review_title),
                            subtitle = resources.getString(R.string.analytics_insights_load_error),
                        ) {
                            LiquidGlassTonalButton(onClick = { vm.retry() }) {
                                Text(resources.getString(R.string.analytics_retry_insights))
                            }
                        }
                    }

                    is RuleReviewUiState.Ready -> {
                        val rule = s.summary
                        if (rule == null) {
                            AnalyticsSectionCard(
                                title = resources.getString(R.string.rule_review_title),
                                subtitle = resources.getString(R.string.rule_review_not_found),
                            ) {}
                        } else {
                            // Rule type + status chips + jump to settings
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                SummaryMicroTag(
                                    text = formatRuleKindLabel(resources, rule.ruleKind),
                                    color = palette.request,
                                )
                                val statusText = when (rule.currentlyEnabled) {
                                    true -> resources.getString(R.string.analytics_rules_status_enabled)
                                    false -> resources.getString(R.string.analytics_rules_status_disabled)
                                    null -> resources.getString(R.string.analytics_rules_status_historical)
                                }
                                SummaryMicroTag(
                                    text = statusText,
                                    color = when (rule.currentlyEnabled) {
                                        true -> palette.resist
                                        false -> amber
                                        null -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }

                            if (rule.ruleKind == RuleEffectivenessPolicy.RuleKind.FOCUS_RULE) {
                                Text(
                                    text = resources.getString(R.string.rule_review_focus_attribution_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            // 2x2 Key Observed Metrics Grid
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    RuleStatTile(
                                        label = resources.getString(R.string.rule_review_stat_triggers),
                                        value = "${rule.triggerCount}",
                                        subtext = null,
                                        accent = palette.intercept,
                                        modifier = Modifier.weight(1f),
                                    )
                                    RuleStatTile(
                                        label = resources.getString(R.string.rule_review_stat_abandoned),
                                        value = "${rule.abandonedRequestCount}",
                                        subtext = rule.abandonRate?.let { rate ->
                                            resources.getString(
                                                R.string.rule_review_abandon_rate_sub,
                                                "${"%.0f".format(Locale.ROOT, rate * 100.0)}%",
                                            )
                                        },
                                        accent = palette.resist,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    RuleStatTile(
                                        label = resources.getString(R.string.rule_review_stat_early_exit),
                                        value = "${rule.earlyExitCount}",
                                        subtext = if (rule.savedDurationMs > 0L) {
                                            resources.getString(
                                                R.string.rule_review_saved_time_sub,
                                                formatCompactDuration(rule.savedDurationMs),
                                            )
                                        } else null,
                                        accent = palette.resist,
                                        modifier = Modifier.weight(1f),
                                    )
                                    RuleStatTile(
                                        label = resources.getString(R.string.rule_review_stat_temp_disabled),
                                        value = "${rule.temporaryDisableCount}",
                                        subtext = if (rule.autoReenableCount > 0) {
                                            resources.getString(
                                                R.string.rule_review_auto_reenabled_sub,
                                                rule.autoReenableCount,
                                            )
                                        } else null,
                                        accent = if (rule.frequentlyDisabled) coral else amber,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            // Before vs After Enable Interval Comparison Card
                            if (rule.ruleKind != RuleEffectivenessPolicy.RuleKind.SELECTOR_INTERCEPT) BeforeAfterComparisonCard(
                                comparison = rule.beforeAfterComparison,
                                zoneId = zoneId,
                                palette = palette,
                                coral = coral,
                                reduceMotion = reduceMotion,
                            )

                            // Raw Event Log
                            AnalyticsSectionCard(
                                title = resources.getString(R.string.rule_review_recent_events_title),
                            ) {
                                if (rule.recentEvents.isEmpty()) {
                                    Text(
                                        text = resources.getString(R.string.rule_review_recent_events_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    ) {
                                        Column {
                                            rule.recentEvents.forEachIndexed { idx, ev ->
                                                if (idx > 0) {
                                                    HorizontalDivider(
                                                        modifier = Modifier.padding(horizontal = 12.dp),
                                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                                    )
                                                }
                                                RuleEventRow(
                                                    event = ev,
                                                    zoneId = zoneId,
                                                    palette = palette,
                                                    coral = coral,
                                                    amber = amber,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Direct shortcut to manage this rule type
                            LiquidGlassTonalButton(
                                onClick = {
                                    val dest = when (rule.ruleKind) {
                                        RuleEffectivenessPolicy.RuleKind.USAGE_GUARD_APP -> UsageGuardRoute
                                        RuleEffectivenessPolicy.RuleKind.USAGE_GUARD_RULE,
                                        RuleEffectivenessPolicy.RuleKind.SELECTOR_INTERCEPT -> FocusLockRoute
                                        RuleEffectivenessPolicy.RuleKind.APP_BLOCKER -> AppBlockerRoute
                                        RuleEffectivenessPolicy.RuleKind.URL_BLOCKER -> UrlBlockRoute
                                        RuleEffectivenessPolicy.RuleKind.FOCUS_RULE -> FocusModeRoute
                                    }
                                    mainVm.navigatePage(dest)
                                },
                            ) {
                                Text(resources.getString(R.string.rule_review_manage_rule))
                                PerfIcon(
                                    imageVector = PerfIcon.KeyboardArrowRight,
                                    modifier = Modifier.size(18.dp),
                                    contentDescription = null,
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
private fun RuleStatTile(
    label: String,
    value: String,
    subtext: String?,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            if (!subtext.isNullOrBlank()) {
                Text(
                    text = subtext,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun BeforeAfterComparisonCard(
    comparison: RuleEffectivenessPolicy.BeforeAfterIntervalComparison,
    zoneId: ZoneId,
    palette: AnalyticsPalette,
    coral: Color,
    reduceMotion: Boolean,
) {
    val resources = LocalResources.current
    val anchorSubtitle = comparison.anchorEpochMs?.let { anchor ->
        resources.getString(
            R.string.rule_review_before_after_anchor,
            Instant.ofEpochMilli(anchor).atZone(zoneId).format(dateOnlyFmt),
        )
    }

    AnalyticsSectionCard(
        title = resources.getString(
            if (comparison.measuresIntercepts) R.string.rule_review_intercept_title
            else R.string.rule_review_before_after_title,
        ),
        subtitle = anchorSubtitle,
    ) {
        when (comparison.status) {
            RuleEffectivenessPolicy.ComparisonStatus.OBSERVED -> {
                val beforeMs = comparison.beforeMedianMs ?: 0L
                val afterMs = comparison.afterMedianMs ?: 0L
                val maxVal = max(beforeMs, afterMs).coerceAtLeast(1L).toFloat()
                val anim = remember(comparison, reduceMotion) { Animatable(if (reduceMotion) 1f else 0f) }
                LaunchedEffect(comparison, reduceMotion) {
                    if (reduceMotion) anim.snapTo(1f) else {
                        anim.snapTo(0f)
                        anim.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
                    }
                }
                val afterColor = when {
                    afterMs > beforeMs -> palette.resist
                    afterMs < beforeMs -> coral
                    else -> palette.request
                }

                ComparisonBarRow(
                    label = resources.getString(R.string.rule_review_before_label),
                    valueText = formatCompactDuration(beforeMs),
                    samplesText = resources.getString(R.string.rule_review_samples_count, comparison.beforeSampleCount),
                    fraction = (beforeMs / maxVal) * anim.value,
                    barColor = MaterialTheme.colorScheme.outline,
                )
                ComparisonBarRow(
                    label = resources.getString(R.string.rule_review_after_label),
                    valueText = formatCompactDuration(afterMs),
                    samplesText = resources.getString(R.string.rule_review_samples_count, comparison.afterSampleCount),
                    fraction = (afterMs / maxVal) * anim.value,
                    barColor = afterColor,
                )

                val delta = comparison.deltaMedianMs ?: 0L
                val summaryText = when {
                    delta > 0L -> resources.getString(R.string.rule_review_delta_longer, formatCompactDuration(delta))
                    delta < 0L -> resources.getString(
                        R.string.rule_review_delta_shorter,
                        formatCompactDuration(abs(delta)),
                    )
                    else -> resources.getString(R.string.rule_review_delta_unchanged)
                }
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = afterColor,
                )
            }

            RuleEffectivenessPolicy.ComparisonStatus.INSUFFICIENT_BEFORE -> {
                Text(
                    text = resources.getString(R.string.rule_review_insufficient_before, comparison.beforeSampleCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            RuleEffectivenessPolicy.ComparisonStatus.INSUFFICIENT_AFTER -> {
                Text(
                    text = resources.getString(R.string.rule_review_insufficient_after, comparison.afterSampleCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            RuleEffectivenessPolicy.ComparisonStatus.NO_ANCHOR -> {
                Text(
                    text = resources.getString(R.string.rule_review_no_anchor),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Always show transparent non-causality note
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Text(
                text = resources.getString(R.string.rule_review_causality_disclaimer),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(10.dp),
            )
        }
    }
}

@Composable
private fun ComparisonBarRow(
    label: String,
    valueText: String,
    samplesText: String,
    fraction: Float,
    barColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$label · $samplesText",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = barColor,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.05f, 1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(barColor),
            )
        }
    }
}

@Composable
private fun RuleEventRow(
    event: RuleEffectivenessPolicy.RuleTimelineEvent,
    zoneId: ZoneId,
    palette: AnalyticsPalette,
    coral: Color,
    amber: Color,
) {
    val resources = LocalResources.current
    val (label, dotColor) = when (event.type) {
        RuleEffectivenessPolicy.RuleEventType.INTERCEPTED ->
            resources.getString(R.string.rule_review_event_intercepted) to palette.intercept
        RuleEffectivenessPolicy.RuleEventType.REQUESTED ->
            resources.getString(R.string.rule_review_event_requested) to palette.request
        RuleEffectivenessPolicy.RuleEventType.ABANDONED_REQUEST ->
            resources.getString(R.string.rule_review_event_abandoned) to palette.resist
        RuleEffectivenessPolicy.RuleEventType.EARLY_EXIT ->
            resources.getString(R.string.rule_review_event_early_exit) to palette.resist
        RuleEffectivenessPolicy.RuleEventType.DISABLED_TEMPORARILY ->
            resources.getString(R.string.rule_review_event_disabled) to coral
        RuleEffectivenessPolicy.RuleEventType.ENABLED ->
            resources.getString(R.string.rule_review_event_enabled) to palette.request
        RuleEffectivenessPolicy.RuleEventType.AUTO_REENABLED ->
            resources.getString(R.string.rule_review_event_auto_reenabled) to amber
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        event.detailMs?.takeIf { it > 0L }?.let { ms ->
            Text(
                text = formatCompactDuration(ms),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = dotColor,
            )
        }
        Text(
            text = Instant.ofEpochMilli(event.occurredAt).atZone(zoneId).format(dateTimeFmt),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
