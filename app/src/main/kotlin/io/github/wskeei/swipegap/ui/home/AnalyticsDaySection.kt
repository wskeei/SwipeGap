package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.SleepEstimateRepository
import io.github.wskeei.swipegap.ui.ReviewMetric
import io.github.wskeei.swipegap.ui.UsageGuardReviewRoute
import io.github.wskeei.swipegap.ui.attentionRiverReview
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy.TargetFilter
import io.github.wskeei.swipegap.util.AttentionRiverPolicy
import io.github.wskeei.swipegap.util.AttentionRiverPolicy.RiverKind
import io.github.wskeei.swipegap.util.AttentionRiverPolicy.RiverSegment
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.RuleEffectivenessPolicy
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val MAX_DAY_HISTORY_OFFSET = 13

internal data class DayOverviewSummary(
    val focusDurationMs: Long,
    val restraintCount: Int,
    val savedDurationMs: Long,
    val managedInteractionCount: Int,
)

internal data class DayDistractionSource(
    val key: String,
    val label: String,
    val interactionCount: Int,
    val durationMs: Long,
    val isAppBlocker: Boolean,
    val isInterceptionOnly: Boolean,
    val blockerTargetRaw: String? = null,
    val usageTargetKey: String? = null,
)

internal object AnalyticsDaySummaryPolicy {
    fun summarizeOverview(snapshot: AttentionRiverPolicy.AttentionRiverSnapshot): DayOverviewSummary {
        var restraintCount = 0
        var savedDurationMs = 0L
        var managedCount = 0
        snapshot.segments.forEach { seg ->
            when (seg.kind) {
                RiverKind.VOLUNTARY_WIN -> {
                    restraintCount++
                    savedDurationMs += seg.savedDurationMs.coerceAtLeast(0L)
                }

                RiverKind.USAGE_REQUEST, RiverKind.INTERCEPTION -> {
                    managedCount++
                }

                RiverKind.ENTERTAINMENT, RiverKind.SOCIAL, RiverKind.MANAGED_USAGE -> {
                    if (seg.id.startsWith("blocker_")) {
                        managedCount++
                    }
                }

                else -> Unit
            }
        }
        return DayOverviewSummary(
            focusDurationMs = snapshot.totalFocusMs,
            restraintCount = restraintCount,
            savedDurationMs = savedDurationMs,
            managedInteractionCount = managedCount,
        )
    }

    fun topDistractions(
        snapshot: AttentionRiverPolicy.AttentionRiverSnapshot,
        limit: Int = 3,
    ): List<DayDistractionSource> {
        data class Acc(
            val key: String,
            var label: String,
            var count: Int = 0,
            var durationMs: Long = 0L,
            var isAppBlocker: Boolean = false,
            var hasUsageOrRequest: Boolean = false,
            var blockerTargetRaw: String? = null,
            var usageTargetKey: String? = null,
        )

        val buckets = LinkedHashMap<String, Acc>()
        snapshot.segments.forEach { seg ->
            val relevant = when (seg.kind) {
                RiverKind.USAGE_REQUEST,
                RiverKind.INTERCEPTION,
                RiverKind.ENTERTAINMENT,
                RiverKind.SOCIAL,
                RiverKind.MANAGED_USAGE,
                -> true

                else -> false
            }
            if (!relevant) return@forEach

            val primaryBlockerTarget = seg.windowTargets.firstOrNull()
                ?: seg.targetKey?.takeIf { seg.id.startsWith("blocker_") }?.substringBefore('|')
            val key = when {
                !primaryBlockerTarget.isNullOrBlank() -> primaryBlockerTarget
                !seg.targetKey.isNullOrBlank() -> seg.targetKey!!
                !seg.memberAppId.isNullOrBlank() -> seg.memberAppId!!
                else -> seg.label.ifBlank { seg.id }
            }
            val displayLabel = seg.label.substringBefore(" · ").ifBlank { seg.label.ifBlank { key } }
            val acc = buckets.getOrPut(key) { Acc(key = key, label = displayLabel) }
            if (acc.label.isBlank() && displayLabel.isNotBlank()) acc.label = displayLabel

            when (seg.kind) {
                RiverKind.USAGE_REQUEST -> {
                    acc.count++
                    acc.hasUsageOrRequest = true
                    if (acc.usageTargetKey == null) acc.usageTargetKey = seg.targetKey
                }

                RiverKind.INTERCEPTION -> {
                    acc.count++
                    if (acc.usageTargetKey == null) acc.usageTargetKey = seg.targetKey
                }

                RiverKind.ENTERTAINMENT, RiverKind.SOCIAL, RiverKind.MANAGED_USAGE -> {
                    acc.durationMs += seg.durationMs.coerceAtLeast(0L)
                    acc.hasUsageOrRequest = true
                    if (seg.id.startsWith("blocker_")) {
                        acc.count++
                        acc.isAppBlocker = true
                        if (acc.blockerTargetRaw == null) acc.blockerTargetRaw = primaryBlockerTarget
                    } else if (acc.usageTargetKey == null) {
                        acc.usageTargetKey = seg.targetKey ?: seg.memberAppId
                    }
                }

                else -> Unit
            }
        }

        return buckets.values
            .filter { it.count > 0 || it.durationMs > 0L }
            .sortedWith(
                compareByDescending<Acc> { it.count }
                    .thenByDescending { it.durationMs }
                    .thenBy { it.label },
            )
            .take(limit)
            .map { acc ->
                DayDistractionSource(
                    key = acc.key,
                    label = acc.label,
                    interactionCount = acc.count.coerceAtLeast(1),
                    durationMs = acc.durationMs,
                    isAppBlocker = acc.isAppBlocker,
                    isInterceptionOnly = !acc.hasUsageOrRequest,
                    blockerTargetRaw = acc.blockerTargetRaw,
                    usageTargetKey = acc.usageTargetKey,
                )
            }
    }
}

@Composable
internal fun AnalyticsDaySection(
    riverState: AttentionRiverUiState,
    ruleCatalog: RuleEffectivenessPolicy.RuleReviewCatalog?,
    selectedDate: LocalDate,
    today: LocalDate,
    palette: AnalyticsPalette,
    onSelectDate: (LocalDate) -> Unit,
    onRetry: () -> Unit,
) {
    val resources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val view = LocalView.current
    val isDark = LocalDarkTheme.current
    val cs = MaterialTheme.colorScheme
    val appContext = LocalContext.current.applicationContext
    val sleepVm = viewModel(key = "analytics_day_sleep") { SleepEstimateVm(SleepEstimateRepository(appContext)) }
    val sleepState by sleepVm.state.collectAsState()
    val sleepPalette = rememberSleepPalette()

    LaunchedEffect(Unit) {
        if (sleepState.data == null && !sleepState.loading) {
            sleepVm.refresh()
        }
    }

    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    var showDayPicker by remember { mutableStateOf(false) }
    var inspectedSegment by remember(selectedDate) { mutableStateOf<RiverSegment?>(null) }

    val dayOffset = (today.toEpochDay() - selectedDate.toEpochDay()).toInt().coerceIn(0, MAX_DAY_HISTORY_OFFSET)
    val formattedDate = dateFormat.format(selectedDate)

    // Sleep correction bottom sheet directly triggered by tapping a sleep segment on the 24h ribbon
    sleepState.draft?.let { draft ->
        SleepCorrectionBottomSheet(
            draft = draft,
            saving = sleepState.saving,
            editError = sleepState.editError,
            palette = sleepPalette,
            onChange = sleepVm::changeDraft,
            onDismiss = sleepVm::closeEditor,
            onSave = sleepVm::save,
            onRestoreAutomatic = { sleepVm.reset(draft.wakeDate) },
            onDelete = { sleepVm.delete(draft.wakeDate) },
        )
    }

    // Centered HomeFilm-style date switcher (recent 14 days)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        IconButton(
            onClick = {
                LiquidGlassHaptics.selectionChip(view)
                onSelectDate(selectedDate.minusDays(1L))
            },
            enabled = dayOffset < MAX_DAY_HISTORY_OFFSET,
        ) {
            PerfIcon(
                PerfIcon.KeyboardArrowRight,
                Modifier.rotate(180f),
                contentDescription = stringResource(R.string.film_previous),
            )
        }
        Surface(
            shape = CircleShape,
            color = cs.surfaceContainerLow,
            border = liquidGlassContentBorder(),
            modifier = Modifier
                .weight(1f, fill = false)
                .heightIn(min = 44.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button) {
                    LiquidGlassHaptics.softTap(view)
                    showDayPicker = true
                },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (dayOffset == 0) {
                        stringResource(R.string.film_today, formattedDate)
                    } else {
                        formattedDate
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                PerfIcon(
                    PerfIcon.UnfoldMore,
                    modifier = Modifier.size(15.dp),
                    tint = cs.onSurfaceVariant,
                    contentDescription = null,
                )
            }
        }
        IconButton(
            onClick = {
                LiquidGlassHaptics.selectionChip(view)
                onSelectDate(selectedDate.plusDays(1L))
            },
            enabled = dayOffset > 0,
        ) {
            PerfIcon(
                PerfIcon.KeyboardArrowRight,
                contentDescription = stringResource(R.string.film_next),
            )
        }
    }

    when (riverState) {
        AttentionRiverUiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        AttentionRiverUiState.Error -> {
            LiquidGlassGroupedCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = resources.getString(R.string.analytics_insights_load_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                    TextButton(onClick = onRetry) {
                        Text(resources.getString(R.string.analytics_retry_insights))
                    }
                }
            }
        }

        is AttentionRiverUiState.Ready -> {
            val river = riverState.bundle.river
            val activeDate = riverState.bundle.date
            val overview = remember(river) { AnalyticsDaySummaryPolicy.summarizeOverview(river) }
            val topDistractions = remember(river) { AnalyticsDaySummaryPolicy.topDistractions(river, limit = 3) }

            // Sole Visual Hero: 24-Hour Circadian Rhythm Ribbon
            LiquidGlassGroupedCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = resources.getString(R.string.analytics_day_rhythm_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )

                    CircadianRhythmRibbon(
                        snapshot = river,
                        selectedSegmentId = inspectedSegment?.id,
                        isDark = isDark,
                        semanticDescription = resources.getString(
                            R.string.analytics_day_rhythm_semantics,
                            formattedDate,
                            river.segments.size,
                        ),
                        onTapSegment = { seg ->
                            if (seg != null) {
                                LiquidGlassHaptics.softTap(view)
                                if (seg.kind == RiverKind.SLEEP ||
                                    seg.kind == RiverKind.PRE_SLEEP ||
                                    seg.kind == RiverKind.WAKE_ESTIMATE
                                ) {
                                    sleepVm.editDate(activeDate)
                                } else {
                                    inspectedSegment = seg
                                }
                            }
                        },
                    )

                    if (river.segments.isEmpty()) {
                        Text(
                            text = resources.getString(R.string.analytics_day_rhythm_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    } else {
                        DayRhythmLegendRow(palette = palette)
                    }
                }
            }

            // De-carded Section 1: Day Overview (3 columns, whitespace + hairline divider + large tnum)
            Spacer(modifier = Modifier.height(4.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = resources.getString(R.string.analytics_day_overview_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() },
                )
                DayOverviewMetricsStrip(overview = overview, palette = palette)
            }

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))

            // De-carded Section 2: Top 3 Distraction Sources
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = resources.getString(R.string.analytics_day_distractions_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() },
                )

                if (topDistractions.isEmpty()) {
                    Text(
                        text = resources.getString(R.string.analytics_day_distractions_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                } else {
                    topDistractions.forEachIndexed { idx, source ->
                        val destination = remember(source, activeDate, today, ruleCatalog) {
                            resolveDistractionDestination(
                                source = source,
                                activeDate = activeDate,
                                today = today,
                                ruleCatalog = ruleCatalog,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(LiquidGlassShapes.SmallControl)
                                .clickable(role = Role.Button) {
                                    LiquidGlassHaptics.softTap(view)
                                    mainVm.navigatePage(destination)
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (source.isInterceptionOnly) palette.intercept else palette.request,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = source.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (source.durationMs >= 60_000L) {
                                        resources.getString(
                                            R.string.analytics_day_count_and_dur,
                                            source.interactionCount,
                                            formatCompactDuration(source.durationMs),
                                        )
                                    } else {
                                        resources.getString(
                                            R.string.analytics_day_count_times,
                                            source.interactionCount,
                                        )
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                tint = cs.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(18.dp),
                                contentDescription = null,
                            )
                        }
                        if (idx < topDistractions.lastIndex) {
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                        }
                    }
                }
            }

            // Behavior Segment Detail Bottom Sheet
            inspectedSegment?.let { seg ->
                val reviewRoute = remember(activeDate, today, seg, ruleCatalog) {
                    resolveSegmentDestination(
                        segment = seg,
                        activeDate = activeDate,
                        today = today,
                        ruleCatalog = ruleCatalog,
                    )
                }
                BehaviorSegmentDetailSheet(
                    segment = seg,
                    zoneId = river.zoneId,
                    isDark = isDark,
                    onDismiss = { inspectedSegment = null },
                    onOpenReview = reviewRoute?.let { route ->
                        {
                            inspectedSegment = null
                            mainVm.navigatePage(route)
                        }
                    },
                )
            }
        }
    }

    if (showDayPicker) {
        LiquidGlassModalBottomSheet(onDismissRequest = { showDayPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = itemHorizontalPadding)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = resources.getString(R.string.analytics_day_picker_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .semantics { heading() },
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(MAX_DAY_HISTORY_OFFSET + 1) { offset ->
                        val date = today.minusDays(offset.toLong())
                        val isCurrent = date == selectedDate
                        val label = dateFormat.format(date)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(LiquidGlassShapes.SmallControl)
                                .background(
                                    if (isCurrent) cs.primaryContainer.copy(alpha = 0.55f) else Color.Transparent,
                                )
                                .clickable(role = Role.Button) {
                                    LiquidGlassHaptics.selectionChip(view)
                                    showDayPicker = false
                                    onSelectDate(date)
                                }
                                .semantics { selected = isCurrent }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (offset == 0) stringResource(R.string.film_today, label) else label,
                                style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isCurrent) cs.primary else cs.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (isCurrent) {
                                PerfIcon(
                                    PerfIcon.Check,
                                    modifier = Modifier.size(18.dp),
                                    tint = cs.primary,
                                    contentDescription = null,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CircadianRhythmRibbon(
    snapshot: AttentionRiverPolicy.AttentionRiverSnapshot,
    selectedSegmentId: String?,
    isDark: Boolean,
    semanticDescription: String,
    onTapSegment: (RiverSegment?) -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val trackBg = cs.surfaceContainerHighest.copy(alpha = if (isDark) 0.5f else 0.7f)
    val guideColor = cs.outlineVariant.copy(alpha = 0.4f)
    val latestOnTap by rememberUpdatedState(onTapSegment)
    val currentIndex = snapshot.segments.indexOfFirst { it.id == selectedSegmentId }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(trackBg)
                .semantics {
                    contentDescription = semanticDescription
                    customActions = buildList {
                        snapshot.segments.getOrNull(if (currentIndex < 0) snapshot.segments.lastIndex else currentIndex - 1)?.let { seg ->
                            add(CustomAccessibilityAction(resources.getString(R.string.film_detail_prev)) { latestOnTap(seg); true })
                        }
                        snapshot.segments.getOrNull(if (currentIndex < 0) 0 else currentIndex + 1)?.let { seg ->
                            add(CustomAccessibilityAction(resources.getString(R.string.film_detail_next)) { latestOnTap(seg); true })
                        }
                    }
                }
                .pointerInput(snapshot) {
                    detectTapGestures { offset ->
                        val w = size.width.coerceAtLeast(1).toFloat()
                        val frac = (offset.x / w).coerceIn(0f, 1f)
                        val hit = AttentionRiverPolicy.hitTestSegment(
                            snapshot = snapshot,
                            worldFraction = frac,
                            toleranceFraction = 0.045f,
                        )
                        latestOnTap(hit)
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            val padY = 8.dp.toPx()
            val bandH = (h - padY * 2f).coerceAtLeast(12f)

            // 6-hour subtle vertical tick guides (06:00, 12:00, 18:00)
            for (quarter in 1..3) {
                val gx = w * (quarter / 4f)
                drawLine(
                    color = guideColor,
                    start = Offset(gx, 4.dp.toPx()),
                    end = Offset(gx, h - 4.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            // First pass: duration ribbons (sleep, focus, managed usage)
            snapshot.segments.filter { it.durationMs > 0L }.forEach { seg ->
                val x1 = (seg.startFraction.coerceIn(0f, 1f)) * w
                val x2 = (seg.endFraction.coerceIn(0f, 1f)) * w
                val segW = (x2 - x1).coerceAtLeast(4.dp.toPx())
                val color = riverKindColor(seg.kind, isDark)
                val heightScale = when (seg.kind) {
                    RiverKind.SLEEP -> 0.72f
                    RiverKind.DEEP_FOCUS, RiverKind.FOCUS -> 0.94f
                    else -> 0.84f
                }
                val rectH = bandH * heightScale
                val topY = (h - rectH) / 2f
                drawRoundRect(
                    color = color.copy(alpha = 0.88f),
                    topLeft = Offset(x1, topY),
                    size = Size(segW.coerceAtMost(w - x1), rectH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )
                if (seg.id == selectedSegmentId) {
                    drawRoundRect(
                        color = cs.onSurface,
                        topLeft = Offset(x1, topY),
                        size = Size(segW.coerceAtMost(w - x1), rectH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
                    )
                }
            }

            // Second pass: instant markers (voluntary wins, requests, interceptions, wake/pre-sleep)
            snapshot.segments.filter { it.durationMs <= 0L }.forEach { seg ->
                val cx = (seg.startFraction.coerceIn(0f, 1f)) * w
                val color = riverKindColor(seg.kind, isDark)
                val cy = when (seg.kind) {
                    RiverKind.VOLUNTARY_WIN -> h * 0.28f
                    RiverKind.INTERCEPTION -> h * 0.72f
                    else -> h * 0.50f
                }
                val r = if (seg.id == selectedSegmentId) 5.5.dp.toPx() else 3.8.dp.toPx()
                drawCircle(color = color.copy(alpha = 0.28f), radius = r * 1.8f, center = Offset(cx, cy))
                drawCircle(color = color, radius = r, center = Offset(cx, cy))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("00:00", "06:00", "12:00", "18:00", "24:00").forEach { tick ->
                Text(
                    text = tick,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayRhythmLegendRow(palette: AnalyticsPalette) {
    val resources = LocalResources.current
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        DayLegendDot(palette.sleep, resources.getString(R.string.analytics_day_legend_sleep))
        DayLegendDot(palette.resist, resources.getString(R.string.analytics_day_legend_focus_win))
        DayLegendDot(palette.request, resources.getString(R.string.analytics_day_legend_managed))
        DayLegendDot(palette.intercept, resources.getString(R.string.analytics_day_legend_intercept))
    }
}

@Composable
private fun DayLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DayOverviewMetricsStrip(
    overview: DayOverviewSummary,
    palette: AnalyticsPalette,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale

    val focusValue = if (overview.focusDurationMs > 0L) formatCompactDuration(overview.focusDurationMs) else "0m"
    val restraintValue = resources.getString(R.string.analytics_day_count_times, overview.restraintCount)
    val restraintSub = if (overview.savedDurationMs >= 60_000L) {
        resources.getString(R.string.analytics_day_saved_sub, formatCompactDuration(overview.savedDurationMs))
    } else null
    val managedValue = resources.getString(R.string.analytics_day_count_times, overview.managedInteractionCount)

    val focusCol: @Composable (Modifier) -> Unit = { mod ->
        DayMetricColumn(
            label = resources.getString(R.string.analytics_day_metric_focus),
            value = focusValue,
            sub = null,
            accent = palette.focus,
            modifier = mod,
        )
    }
    val restraintCol: @Composable (Modifier) -> Unit = { mod ->
        DayMetricColumn(
            label = resources.getString(R.string.analytics_day_metric_restraint),
            value = restraintValue,
            sub = restraintSub,
            accent = palette.resist,
            modifier = mod,
        )
    }
    val managedCol: @Composable (Modifier) -> Unit = { mod ->
        DayMetricColumn(
            label = resources.getString(R.string.analytics_day_metric_managed),
            value = managedValue,
            sub = null,
            accent = cs.onSurface,
            modifier = mod,
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth < 300.dp || fontScale >= 1.45f) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                focusCol(Modifier.fillMaxWidth())
                restraintCol(Modifier.fillMaxWidth())
                managedCol(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                focusCol(Modifier.weight(1f))
                restraintCol(Modifier.weight(1f))
                managedCol(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DayMetricColumn(
    label: String,
    value: String,
    sub: String?,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp),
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
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!sub.isNullOrBlank()) {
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

@Composable
private fun BehaviorSegmentDetailSheet(
    segment: RiverSegment,
    zoneId: ZoneId,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onOpenReview: (() -> Unit)?,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val accent = riverKindColor(segment.kind, isDark)
    val startClock = AttentionRiverPolicy.formatClockLabel(segment.startAt, zoneId)
    val endClock = AttentionRiverPolicy.formatClockLabel(segment.endAt, zoneId)
    val kindText = riverKindLabel(segment.kind)
    val detailTitle = if (segment.label.isBlank() || segment.label == kindText) {
        kindText
    } else {
        "$kindText · ${segment.label}"
    }

    LiquidGlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = detailTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                )
            }
            Text(
                text = if (segment.durationMs > 0L) {
                    resources.getString(
                        R.string.viz2_river_drill_span,
                        startClock,
                        endClock,
                        formatCompactDuration(segment.durationMs),
                    )
                } else {
                    startClock
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurfaceVariant,
            )
            if (segment.endedEarly && segment.savedDurationMs > 0L) {
                Text(
                    text = resources.getString(
                        R.string.viz2_river_drill_saved,
                        formatCompactDuration(segment.savedDurationMs),
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (onOpenReview != null) {
                LiquidGlassTonalButton(
                    onClick = onOpenReview,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(resources.getString(R.string.analytics_day_sheet_open_review))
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

private fun resolveSegmentDestination(
    segment: RiverSegment,
    activeDate: LocalDate,
    today: LocalDate,
    ruleCatalog: RuleEffectivenessPolicy.RuleReviewCatalog?,
): NavKey? {
    if (segment.id.startsWith("blocker_")) {
        return attentionRiverReview(activeDate, today, segment)
    }
    val targetKey = segment.targetKey
    if (!targetKey.isNullOrBlank() && ruleCatalog != null) {
        val matchingRule = ruleCatalog.usageRule(targetKey)
            ?: ruleCatalog.rules.firstOrNull { it.targetId == targetKey }
        if (matchingRule != null) {
            val range = if (activeDate == today) {
                DigitalSelfDisciplineReviewPolicy.Range.Today
            } else {
                DigitalSelfDisciplineReviewPolicy.Range.SevenDays
            }
            return RuleReviewRoute(matchingRule.ruleKey, range)
        }
    }
    return attentionRiverReview(activeDate, today, segment)
}

private fun resolveDistractionDestination(
    source: DayDistractionSource,
    activeDate: LocalDate,
    today: LocalDate,
    ruleCatalog: RuleEffectivenessPolicy.RuleReviewCatalog?,
): NavKey {
    val range = when {
        activeDate == today -> DigitalSelfDisciplineReviewPolicy.Range.Today
        today.toEpochDay() - activeDate.toEpochDay() < 7L -> DigitalSelfDisciplineReviewPolicy.Range.SevenDays
        else -> DigitalSelfDisciplineReviewPolicy.Range.ThirtyDays
    }
    if (source.isAppBlocker) {
        val raw = source.blockerTargetRaw
        val isGroup = raw?.startsWith("group:") == true
        val id = raw?.substringAfter(':')?.takeIf { it.isNotBlank() }
        return if (id == null) {
            AppBlockerAnalyticsRoute(initialRange = range)
        } else {
            AppBlockerAnalyticsRoute(
                initialRange = range,
                initialFilter = if (isGroup) TargetFilter.Groups else TargetFilter.Apps,
                initialTargetType = if (isGroup) BlockTimeRule.TARGET_TYPE_GROUP else BlockTimeRule.TARGET_TYPE_APP,
                initialTargetId = id,
            )
        }
    }
    val targetKey = source.usageTargetKey ?: source.key
    val matchingRule = ruleCatalog?.usageRule(targetKey)
        ?: ruleCatalog?.rules?.firstOrNull { it.targetId == targetKey || it.ruleKey == targetKey }
    if (matchingRule != null) {
        return RuleReviewRoute(matchingRule.ruleKey, range)
    }
    return UsageGuardReviewRoute(
        range = range,
        metric = if (source.isInterceptionOnly) ReviewMetric.INTERCEPT_INTERVAL else ReviewMetric.USAGE_GAP,
        target = targetKey.takeIf { it.isNotBlank() && !it.startsWith("group:") },
    )
}
