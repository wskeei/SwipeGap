package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation
import io.github.wskeei.swipegap.ui.component.rememberPositiveDurationLabels
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.util.AnnualLifeMapPolicy
import io.github.wskeei.swipegap.util.AnnualLifeMapPolicy.LifeMapMetric
import io.github.wskeei.swipegap.util.DigitalGardenEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

private val YEAR_CORE_METRICS = listOf(
    LifeMapMetric.FOCUS_MINUTES,
    LifeMapMetric.EARLY_EXITS,
    LifeMapMetric.SLEEP_REGULARITY,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AnalyticsYearSection(
    year: Int,
    currentYear: Int,
    today: LocalDate,
    digitalGardenEnabled: Boolean,
    matrixMetric: LifeMapMetric,
    lifeMapState: AnnualLifeMapUiState,
    gardenEvents: List<PositiveReinforcementEvent>,
    onSelectYear: (Int) -> Unit,
    onSelectMatrixMetric: (LifeMapMetric) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onRetry: () -> Unit,
) {
    val resources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val view = LocalView.current
    val cs = MaterialTheme.colorScheme
    val isDark = LocalDarkTheme.current
    val durationLabels = rememberPositiveDurationLabels()

    // 0 = Garden, 1 = Matrix (default to Matrix when Digital Garden is disabled)
    var yearViewMode by rememberSaveable(digitalGardenEnabled) {
        mutableIntStateOf(if (digitalGardenEnabled) 0 else 1)
    }
    LaunchedEffect(matrixMetric) {
        if (matrixMetric !in YEAR_CORE_METRICS) {
            onSelectMatrixMetric(LifeMapMetric.FOCUS_MINUTES)
        }
    }

    var selectedMatrixDate by remember(year) { mutableStateOf<LocalDate?>(null) }

    // Top row: Left < 2026 >, Right Garden / Matrix toggle
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            PerfIconButton(
                imageVector = PerfIcon.KeyboardArrowLeft,
                contentDescription = resources.getString(R.string.digital_garden_prev_period),
                onClick = {
                    LiquidGlassHaptics.selectionChip(view)
                    onSelectYear(year - 1)
                },
            )
            Text(
                text = year.toString(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = cs.onSurface,
            )
            PerfIconButton(
                imageVector = PerfIcon.KeyboardArrowRight,
                contentDescription = resources.getString(R.string.digital_garden_next_period),
                enabled = year < currentYear,
                onClick = {
                    LiquidGlassHaptics.selectionChip(view)
                    onSelectYear(year + 1)
                },
            )
        }

        val modes = listOf(
            resources.getString(R.string.analytics_year_mode_garden),
            resources.getString(R.string.analytics_year_mode_matrix),
        )
        Box(modifier = Modifier.width(148.dp)) {
            LiquidGlassSegmentedControl(
                items = modes,
                selectedIndex = yearViewMode,
                labelProvider = { it },
                onSelect = { idx, _ ->
                    LiquidGlassHaptics.selectionChip(view)
                    yearViewMode = idx
                },
            )
        }
    }

    if (yearViewMode == 0) {
        // Garden Mode
        if (!digitalGardenEnabled) {
            LiquidGlassGroupedCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = resources.getString(R.string.analytics_year_garden_disabled_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                    LiquidGlassTonalButton(onClick = { yearViewMode = 1 }) {
                        Text(resources.getString(R.string.analytics_year_mode_matrix))
                    }
                }
            }
        } else {
            val zoneId = remember { ZoneId.systemDefault() }
            val annualGarden by produceState<DigitalGardenEngine.AnnualGardenScroll?>(
                initialValue = null,
                gardenEvents,
                year,
                zoneId,
            ) {
                value = withContext(Dispatchers.Default) {
                    DigitalGardenEngine.buildAnnualScroll(gardenEvents, year, zoneId)
                }
            }

            LiquidGlassGroupedCard(
                modifier = Modifier.clickable(role = Role.Button) {
                    LiquidGlassHaptics.softTap(view)
                    mainVm.navigatePage(DigitalGardenRoute)
                },
            ) {
                val scroll = annualGarden
                if (scroll == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    val currentYm = YearMonth.now(zoneId)
                    val featuredScene = remember(scroll, currentYm, year) {
                        scroll.months.lastOrNull { !it.isEmpty }
                            ?: scroll.months.firstOrNull { it.yearMonth == currentYm }
                            ?: scroll.months.first()
                    }
                    val tierLabel = forestTierLabel(scroll.forestTier)
                    val savedText = PositiveReinforcementPresentation.formatDuration(
                        scroll.totalSavedMs,
                        durationLabels,
                    )
                    val gardenSemantic = "$year · $tierLabel · " +
                        resources.getString(R.string.digital_garden_metric_active_days, scroll.activeDayCount)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.12f)
                            .clip(LiquidGlassShapes.Card)
                            .semantics { contentDescription = gardenSemantic },
                    ) {
                        GardenArtwork(scene = featuredScene, showDayAxisMarkers = false)
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp),
                            shape = CircleShape,
                            color = Color(0xAA0B1016),
                        ) {
                            Text(
                                text = "$tierLabel · ${resources.getString(R.string.digital_garden_metric_active_days, scroll.activeDayCount)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = Color(0xFFEFF8F4),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = resources.getString(R.string.analytics_year_garden_enter),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = cs.onSurface,
                            )
                            Text(
                                text = "${resources.getString(R.string.digital_garden_metric_saved)} $savedText",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = cs.onSurfaceVariant,
                            )
                        }
                        PerfIcon(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            tint = cs.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp),
                            contentDescription = null,
                        )
                    }
                }
            }
        }
    } else {
        // Matrix Mode: 3 core dimensions only (Focus / Voluntary Restraint / Sleep Regularity)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            YEAR_CORE_METRICS.forEach { metric ->
                val label = when (metric) {
                    LifeMapMetric.FOCUS_MINUTES -> resources.getString(R.string.analytics_year_matrix_focus)
                    LifeMapMetric.EARLY_EXITS -> resources.getString(R.string.analytics_year_matrix_restraint)
                    LifeMapMetric.SLEEP_REGULARITY -> resources.getString(R.string.analytics_year_matrix_sleep)
                    else -> lifeMapMetricLabel(metric)
                }
                LiquidGlassChip(
                    label = label,
                    selected = matrixMetric == metric,
                    onClick = {
                        LiquidGlassHaptics.selectionChip(view)
                        onSelectMatrixMetric(metric)
                    },
                )
            }
        }

        when (lifeMapState) {
            AnnualLifeMapUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 44.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            AnnualLifeMapUiState.Error -> {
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

            is AnnualLifeMapUiState.Ready -> {
                val snap = lifeMapState.snapshot
                val activeMetric = snap.metric
                val ramp = metricColorRamp(activeMetric, isDark)
                val metricTitle = when (activeMetric) {
                    LifeMapMetric.FOCUS_MINUTES -> resources.getString(R.string.analytics_year_matrix_focus)
                    LifeMapMetric.EARLY_EXITS -> resources.getString(R.string.analytics_year_matrix_restraint)
                    LifeMapMetric.SLEEP_REGULARITY -> resources.getString(R.string.analytics_year_matrix_sleep)
                    else -> lifeMapMetricLabel(activeMetric)
                }

                LiquidGlassGroupedCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Compact KPI Row (Sleep Regularity displays average % and NEVER sums!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            YearStatCell(
                                label = resources.getString(R.string.viz2_map_stat_active_days),
                                value = "${snap.activeDays}",
                                accent = ramp[3],
                                modifier = Modifier.weight(1f),
                            )
                            if (activeMetric != LifeMapMetric.SLEEP_REGULARITY) {
                                YearStatCell(
                                    label = resources.getString(R.string.viz2_map_stat_total),
                                    value = formatMetricValue(activeMetric, snap.totalValue),
                                    accent = ramp[4],
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            YearStatCell(
                                label = resources.getString(R.string.viz2_map_stat_avg),
                                value = if (snap.activeDays > 0) {
                                    formatMetricValue(activeMetric, snap.averageActiveValue.roundToInt().toLong())
                                } else {
                                    "—"
                                },
                                accent = cs.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            YearStatCell(
                                label = resources.getString(R.string.viz2_map_stat_peak),
                                value = if (snap.peakDate != null) {
                                    formatMetricValue(activeMetric, snap.peakValue.toLong())
                                } else {
                                    "—"
                                },
                                accent = ramp[4],
                                modifier = Modifier.weight(1f),
                            )
                        }

                        AnnualContributionGrid(
                            snapshot = snap,
                            ramp = ramp,
                            selectedDate = selectedMatrixDate,
                            semanticDescription = resources.getString(
                                R.string.viz2_map_semantics,
                                snap.year,
                                metricTitle,
                                snap.activeDays,
                            ),
                            onSelectDate = { picked ->
                                LiquidGlassHaptics.selectionChip(view)
                                selectedMatrixDate = if (selectedMatrixDate == picked) null else picked
                            },
                        )

                        // Intensity legend
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = resources.getString(R.string.viz2_map_legend_less),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                )
                                ramp.forEach { c ->
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(c),
                                    )
                                }
                                Text(
                                    text = resources.getString(R.string.viz2_map_legend_more),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }

                        // Compact selected-day inspector bar
                        selectedMatrixDate?.let { picked ->
                            val dayMetrics = snap.dayLookup[picked] ?: AnnualLifeMapPolicy.DailyLifeMetrics(picked)
                            val primaryVal = AnnualLifeMapPolicy.extractValue(dayMetrics, activeMetric)
                            val canJumpToDayTab = !picked.isBefore(today.minusDays(13L)) && !picked.isAfter(today)
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = picked.toString(),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = cs.onSurface,
                                    )
                                    Text(
                                        text = if (primaryVal != null && primaryVal > 0) {
                                            "$metricTitle · ${formatMetricValue(activeMetric, primaryVal.toLong())}"
                                        } else {
                                            resources.getString(R.string.viz2_map_day_empty, picked.toString())
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        LiquidGlassHaptics.softTap(view)
                                        if (canJumpToDayTab) {
                                            onOpenDay(picked)
                                        } else {
                                            mainVm.navigatePage(AttentionRiverRoute(initialDateIso = picked.toString()))
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(resources.getString(R.string.analytics_year_open_day))
                                    PerfIcon(
                                        imageVector = PerfIcon.KeyboardArrowRight,
                                        modifier = Modifier.size(16.dp),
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

    // Bottom ceremonial entry: Annual Digital Life Yearbook
    Spacer(modifier = Modifier.height(2.dp))
    LiquidGlassGroupedCard(
        modifier = Modifier.clickable(role = Role.Button) {
            LiquidGlassHaptics.softTap(view)
            mainVm.navigatePage(AnnualReportRoute(initialYear = year))
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Subscriptions,
                    tint = cs.primary,
                    modifier = Modifier.size(20.dp),
                    contentDescription = null,
                )
            }
            Text(
                text = resources.getString(R.string.analytics_year_yearbook_cta, year),
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = cs.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp),
                contentDescription = null,
            )
        }
    }
}

@Composable
private fun YearStatCell(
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
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
