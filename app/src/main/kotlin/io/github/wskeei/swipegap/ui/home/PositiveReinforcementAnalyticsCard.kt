package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation
import io.github.wskeei.swipegap.ui.component.rememberPositiveDurationLabels
import io.github.wskeei.swipegap.ui.style.LiquidGlassColors
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.Summary

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PositiveReinforcementAnalyticsCard(
    summary: Summary,
) {
    val homeResources = LocalResources.current
    val isDark = LocalLiquidGlassPalette.current.isDark
    val durationLabels = rememberPositiveDurationLabels()
    val emerald = if (isDark) LiquidGlassColors.DarkGreen else LiquidGlassColors.LightGreen
    val amber = if (isDark) LiquidGlassColors.DarkOrange else LiquidGlassColors.LightOrange
    val indigo = if (isDark) Color(0xFF818CF8) else LiquidGlassColors.LightIndigo

    AnalyticsSectionCard(
        title = homeResources.getString(R.string.positive_analytics_title),
        subtitle = homeResources.getString(R.string.positive_analytics_subtitle),
        trailingBadge = homeResources.getString(R.string.analytics_all_time),
    ) {
        if (summary.totalSuccessCount <= 0) {
            Text(
                text = homeResources.getString(R.string.positive_analytics_empty_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@AnalyticsSectionCard
        }

        // Primary 3-column achievement metrics (Wins, Streak, Saved Time)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PositiveHeroMetric(
                    label = homeResources.getString(R.string.positive_analytics_total_wins),
                    value = homeResources.getString(R.string.positive_analytics_wins_value, summary.totalSuccessCount),
                    accent = emerald,
                    badge = if (summary.todaySuccessCount > 0) {
                        homeResources.getString(R.string.positive_analytics_today_chip, summary.todaySuccessCount)
                    } else null,
                    modifier = Modifier.weight(1f),
                )
                PositiveHeroMetric(
                    label = homeResources.getString(R.string.positive_analytics_streak_label),
                    value = homeResources.getString(R.string.positive_analytics_streak_days_value, summary.streakDays),
                    accent = amber,
                    badge = null,
                    modifier = Modifier.weight(1f),
                )
                PositiveHeroMetric(
                    label = homeResources.getString(R.string.positive_analytics_saved_label),
                    value = PositiveReinforcementPresentation.formatDuration(
                        summary.totalSavedDurationMs,
                        durationLabels,
                    ),
                    accent = indigo,
                    badge = null,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Compact breakdown chips for each positive behavior category with count > 0
        val focusTotal = summary.focusEnteredCount + summary.focusCompletedCount
        val chips = buildList {
            if (summary.appBlockerEarlyEndCount > 0) {
                add(
                    homeResources.getString(
                        R.string.positive_analytics_breakdown_blocker_early,
                        summary.appBlockerEarlyEndCount,
                    ) to emerald,
                )
            }
            if (summary.usageGuardAppEarlyExitCount > 0) {
                add(
                    homeResources.getString(
                        R.string.positive_analytics_breakdown_usage_early,
                        summary.usageGuardAppEarlyExitCount,
                    ) to emerald,
                )
            }
            if (summary.usageGuardRuleEarlyExitCount > 0) {
                add(
                    homeResources.getString(
                        R.string.positive_analytics_breakdown_rule_early,
                        summary.usageGuardRuleEarlyExitCount,
                    ) to emerald,
                )
            }
            if (summary.requestResistedCount > 0) {
                add(
                    homeResources.getString(
                        R.string.positive_analytics_breakdown_resisted,
                        summary.requestResistedCount,
                    ) to amber,
                )
            }
            if (focusTotal > 0) {
                add(
                    homeResources.getString(
                        R.string.positive_analytics_breakdown_focus,
                        focusTotal,
                    ) to MaterialTheme.colorScheme.primary,
                )
            }
            if (summary.sleepModeEnteredCount > 0) {
                add(
                    homeResources.getString(
                        R.string.positive_analytics_breakdown_sleep,
                        summary.sleepModeEnteredCount,
                    ) to indigo,
                )
            }
        }
        if (chips.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                chips.forEach { (text, tint) ->
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(tint.copy(alpha = if (isDark) 0.18f else 0.12f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                            color = tint,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PositiveHeroMetric(
    label: String,
    value: String,
    accent: Color,
    badge: String?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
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
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (badge != null) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = accent,
                maxLines = 1,
            )
        }
    }
}
