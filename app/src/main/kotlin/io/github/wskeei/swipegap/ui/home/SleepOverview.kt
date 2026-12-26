package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import kotlin.math.max

@Composable
internal fun SleepGroupTitle(
    title: String,
    trailing: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SleepHeroOverviewCard(
    summary: SleepSummaryPresentation,
    palette: SleepVisualPalette,
    onOpenGoal: () -> Unit,
    onQuickAdd: () -> Unit,
) {
    val homeResources = LocalResources.current
    val fontScale = LocalDensity.current.fontScale
    val raw = summary.summary

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (summary.avgDurationText == null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(palette.bedtimeContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.DarkMode,
                                modifier = Modifier.size(18.dp),
                                tint = palette.bedtime,
                                contentDescription = null,
                            )
                        }
                        Text(
                            text = homeResources.getString(R.string.i18n_home_no_complete_records),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = homeResources.getString(R.string.sleep_chart_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LiquidGlassTonalButton(onClick = onQuickAdd) {
                        PerfIcon(
                            imageVector = PerfIcon.Add,
                            modifier = Modifier.size(18.dp),
                            contentDescription = null,
                        )
                        Text(homeResources.getString(R.string.sleep_empty_cta_add_last_night))
                    }
                }
            } else {
                // Top headline: Average duration + period delta pill
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = homeResources.getString(R.string.sleep_hero_avg_inactive),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        summary.deltaText?.let { deltaText ->
                            val pillColor = when (summary.deltaPositive) {
                                true -> palette.goalContainer
                                false -> palette.manualContainer
                                null -> MaterialTheme.colorScheme.surfaceContainerHighest
                            }
                            val textColor = when (summary.deltaPositive) {
                                true -> palette.goal
                                false -> palette.manual
                                null -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Surface(shape = CircleShape, color = pillColor) {
                                Text(
                                    text = deltaText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = textColor,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = summary.avgDurationText,
                        style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = homeResources.getString(
                                R.string.sleep_hero_recorded_coverage,
                                raw.completeCount,
                                raw.totalDays,
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (summary.minDurationText != null && summary.maxDurationText != null && raw.completeCount >= 2) {
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = homeResources.getString(
                                    R.string.sleep_hero_range_span,
                                    summary.minDurationText,
                                    summary.maxDurationText,
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        summary.nightWakeAvgText?.let { wakeAvg ->
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = wakeAvg,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // 3-tile Apple Health metrics row: Avg Bedtime, Avg Wake, Goal/Streak
                val bedtimeTile: @Composable (Modifier) -> Unit = { m ->
                    SleepHeroMetricTile(
                        icon = PerfIcon.DarkMode,
                        accent = palette.bedtime,
                        label = homeResources.getString(R.string.sleep_metric_avg_bedtime),
                        value = summary.avgBedtimeText ?: "—",
                        subtitle = summary.bedtimeSpreadText
                            ?: if (raw.completeCount >= 2) homeResources.getString(R.string.sleep_metric_consistent) else null,
                        onClick = null,
                        modifier = m,
                    )
                }
                val wakeTile: @Composable (Modifier) -> Unit = { m ->
                    SleepHeroMetricTile(
                        icon = PerfIcon.LightMode,
                        accent = palette.wake,
                        label = homeResources.getString(R.string.sleep_metric_avg_wake),
                        value = summary.avgWakeText ?: "—",
                        subtitle = summary.wakeSpreadText
                            ?: if (raw.completeCount >= 2) homeResources.getString(R.string.sleep_metric_consistent) else null,
                        onClick = null,
                        modifier = m,
                    )
                }
                val goalTile: @Composable (Modifier) -> Unit = { m ->
                    val goalEnabled = summary.goal.enabled && summary.goal.isValid()
                    SleepHeroMetricTile(
                        icon = PerfIcon.Schedule,
                        accent = if (goalEnabled) palette.goal else MaterialTheme.colorScheme.primary,
                        label = homeResources.getString(R.string.sleep_metric_goal),
                        value = summary.goalMetText ?: homeResources.getString(R.string.sleep_metric_goal_setup),
                        subtitle = if (goalEnabled) {
                            summary.goalStreakText ?: sleepCompactDurationLabel(summary.goal.targetDurationMinutes.toLong())
                        } else {
                            homeResources.getString(R.string.sleep_metric_goal_setup_hint)
                        },
                        onClick = onOpenGoal,
                        modifier = m,
                    )
                }

                val sleepTextMeasurer = rememberTextMeasurer()
                val sleepDensity = LocalDensity.current
                val sleepMetricValStyle = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                )
                val bedtimeVal = summary.avgBedtimeText ?: "—"
                val wakeVal = summary.avgWakeText ?: "—"
                val goalVal = summary.goalMetText ?: homeResources.getString(R.string.sleep_metric_goal_setup)
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val availPx = with(sleepDensity) { maxWidth.toPx() }
                    val gapPx = with(sleepDensity) { 8.dp.toPx() }
                    val padPx = with(sleepDensity) { 22.dp.toPx() }
                    val threeColInnerPx = ((availPx - gapPx * 2f) / 3f - padPx).coerceAtLeast(0f)
                    val maxValPx = listOf(bedtimeVal, wakeVal, goalVal).maxOf {
                        sleepTextMeasurer.measure(it, style = sleepMetricValStyle, maxLines = 1).size.width.toFloat()
                    }
                    if (fontScale >= 1.3f || maxValPx > threeColInnerPx) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                bedtimeTile(Modifier.weight(1f).fillMaxHeight())
                                wakeTile(Modifier.weight(1f).fillMaxHeight())
                            }
                            goalTile(Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            bedtimeTile(Modifier.weight(1f).fillMaxHeight())
                            wakeTile(Modifier.weight(1f).fillMaxHeight())
                            goalTile(Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }

                // Weekday vs Weekend comparison bar (when both exist)
                if (summary.weekdayAvgText != null && summary.weekendAvgText != null) {
                    WeekdayWeekendStrip(
                        weekdayMinutes = raw.weekdayAvgDurationMinutes ?: 0L,
                        weekendMinutes = raw.weekendAvgDurationMinutes ?: 0L,
                        weekdayText = summary.weekdayAvgText,
                        weekendText = summary.weekendAvgText,
                        diffText = summary.weekendDiffText,
                        palette = palette,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SleepHeroMetricTile(
    icon: ImageVector,
    accent: Color,
    label: String,
    value: String,
    subtitle: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                PerfIcon(
                    imageVector = icon,
                    modifier = Modifier.size(13.dp),
                    tint = accent,
                    contentDescription = null,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun WeekdayWeekendStrip(
    weekdayMinutes: Long,
    weekendMinutes: Long,
    weekdayText: String,
    weekendText: String,
    diffText: String?,
    palette: SleepVisualPalette,
) {
    val homeResources = LocalResources.current
    val maxBar = max(max(weekdayMinutes, weekendMinutes), 60L).toFloat()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = homeResources.getString(R.string.sleep_weekday_vs_weekend),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!diffText.isNullOrBlank()) {
                    Text(
                        text = diffText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.wake,
                    )
                }
            }
            ComparisonBarRow(
                label = homeResources.getString(R.string.sleep_weekday_label),
                valueText = weekdayText,
                fraction = (weekdayMinutes / maxBar).coerceIn(0.08f, 1f),
                barColor = palette.weekday,
            )
            ComparisonBarRow(
                label = homeResources.getString(R.string.sleep_weekend_label),
                valueText = weekendText,
                fraction = (weekendMinutes / maxBar).coerceIn(0.08f, 1f),
                barColor = palette.weekend,
            )
        }
    }
}

@Composable
private fun ComparisonBarRow(
    label: String,
    valueText: String,
    fraction: Float,
    barColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 48.dp),
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(7.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(barColor),
            )
        }
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 56.dp),
            maxLines = 1,
        )
    }
}
