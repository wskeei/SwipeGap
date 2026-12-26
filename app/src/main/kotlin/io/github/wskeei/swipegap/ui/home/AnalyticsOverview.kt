package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors

@Composable
internal fun HeroOverviewCard(
    metrics: HomeDashboardPolicy.HeroMetrics,
    palette: AnalyticsPalette,
    fontScale: Float,
    onOpenRequests: () -> Unit,
    onOpenBlocks: () -> Unit,
    onOpenCancellations: () -> Unit,
    onOpenAutoActions: (() -> Unit)?,
) {
    val homeResources = LocalResources.current
    val autoCount = metrics.autoActionCount
    val guardedSum = metrics.totalGuardedCount

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top headline pair: Guarded Total vs Usage Requests
            val guardedHeadline: @Composable (Modifier) -> Unit = { m ->
                Column(
                    modifier = m,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = homeResources.getString(R.string.i18n_home_guarded_total_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = guardedSum?.toString() ?: "—",
                            style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (guardedSum != null) Text(
                            text = homeResources.getString(R.string.i18n_home_occurrences),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }
                }
            }

            val requestsHeadline: @Composable (Modifier) -> Unit = { m ->
                Column(
                    modifier = m
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onOpenRequests)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(palette.request),
                        )
                        Text(
                            text = homeResources.getString(R.string.i18n_home_usage_grants_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "${metrics.requestCount}",
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = homeResources.getString(R.string.i18n_home_occurrences),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    }
                    Text(
                        text = homeResources.getString(
                            R.string.i18n_home_authorized_short,
                            metrics.totalUsedDurationText,
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth < 310.dp || fontScale >= 1.35f) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        guardedHeadline(Modifier.fillMaxWidth())
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        requestsHeadline(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        guardedHeadline(Modifier.weight(1.1f))
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(vertical = 4.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                .size(width = 1.dp, height = 44.dp),
                        )
                        requestsHeadline(Modifier.weight(1f))
                    }
                }
            }

            // Proportional segmented composition bar for Guarded interventions
            if (guardedSum != null && guardedSum > 0) {
                val segments = listOf(
                    metrics.interceptCount to palette.intercept,
                    metrics.resistedCount to palette.resist,
                    (autoCount ?: 0) to palette.warning,
                ).filter { it.first > 0 }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    segments.forEach { (count, color) ->
                        Box(
                            modifier = Modifier
                                .weight(count.toFloat())
                                .fillMaxHeight()
                                .background(color),
                        )
                    }
                }
            }

            // 3 clickable breakdown pills (width-aware reflow so counts & percentages never ellipsize)
            val blocksValue = "${metrics.interceptCount}"
            val cancelValue = if (metrics.resistRateText != "—") {
                "${metrics.resistedCount} · ${metrics.resistRateText}"
            } else {
                "${metrics.resistedCount}"
            }
            val autoValue = autoCount?.toString() ?: "—"
            val blocksCell: @Composable (Modifier) -> Unit = { m ->
                HeroSubMetricTile(
                    accent = palette.intercept,
                    label = homeResources.getString(R.string.i18n_home_blocks_alt),
                    value = blocksValue,
                    onClick = onOpenBlocks,
                    modifier = m,
                )
            }
            val cancelCell: @Composable (Modifier) -> Unit = { m ->
                HeroSubMetricTile(
                    accent = palette.resist,
                    label = homeResources.getString(R.string.i18n_home_times_you_stepped_away),
                    value = cancelValue,
                    onClick = onOpenCancellations,
                    modifier = m,
                )
            }
            val autoCell: @Composable (Modifier) -> Unit = { m ->
                HeroSubMetricTile(
                    accent = palette.warning,
                    label = HomePhrase.AUTO.text(),
                    value = autoValue,
                    onClick = onOpenAutoActions,
                    modifier = m,
                )
            }

            val density = LocalDensity.current
            val textMeasurer = rememberTextMeasurer()
            val tileValStyle = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val availPx = with(density) { maxWidth.toPx() }
                val gapPx = with(density) { 8.dp.toPx() }
                val padPx = with(density) { 20.dp.toPx() }
                val threeColInnerPx = ((availPx - gapPx * 2f) / 3f - padPx).coerceAtLeast(0f)
                val twoColInnerPx = ((availPx - gapPx) / 2f - padPx).coerceAtLeast(0f)
                val maxValPx = listOf(blocksValue, cancelValue, autoValue).maxOf {
                    textMeasurer.measure(it, style = tileValStyle, maxLines = 1).size.width.toFloat()
                }
                when {
                    fontScale <= 1.25f && maxValPx <= threeColInnerPx -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            blocksCell(Modifier.weight(1f).fillMaxHeight())
                            cancelCell(Modifier.weight(1f).fillMaxHeight())
                            autoCell(Modifier.weight(1f).fillMaxHeight())
                        }
                    }

                    fontScale < 1.5f && maxValPx <= twoColInnerPx -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                blocksCell(Modifier.weight(1f).fillMaxHeight())
                                cancelCell(Modifier.weight(1f).fillMaxHeight())
                            }
                            autoCell(Modifier.fillMaxWidth())
                        }
                    }

                    else -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            blocksCell(Modifier.fillMaxWidth())
                            cancelCell(Modifier.fillMaxWidth())
                            autoCell(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroSubMetricTile(
    accent: Color,
    label: String,
    value: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
internal fun AnalyticsEmptyStateCard(
    onConfigureRules: () -> Unit,
) {
    val homeResources = LocalResources.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PerfIcon(
                imageVector = PerfIcon.VerifiedUser,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary,
                contentDescription = null,
            )
            Text(
                text = HomePhrase.EMPTY.text(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = HomePhrase.SCOPE.text(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LiquidGlassTonalButton(onClick = onConfigureRules) {
                Text(homeResources.getString(R.string.i18n_home_empty_action_go_pause))
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    modifier = Modifier.size(18.dp),
                    contentDescription = null,
                )
            }
        }
    }
}

@Composable
internal fun CompactEntryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PerfIcon(
                imageVector = icon,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.primary,
                contentDescription = null,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                contentDescription = null,
            )
        }
    }
}

@Composable
internal fun AnalyticsMethodologyDialog(onDismiss: () -> Unit) {
    val homeResources = LocalResources.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(homeResources.getString(R.string.i18n_home_methodology_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(HomePhrase.SCOPE.text(), style = MaterialTheme.typography.bodySmall)
                Text(
                    homeResources.getString(R.string.i18n_home_auto_actions_retention),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(HomePhrase.CANCEL_BASE.text(), style = MaterialTheme.typography.bodySmall)
                Text(HomePhrase.GRANT_NOTE.text(), style = MaterialTheme.typography.bodySmall)
                Text(
                    homeResources.getString(R.string.i18n_home_totals_not_compared_note),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(HomePhrase.TAG_BASE.text(), style = MaterialTheme.typography.bodySmall)
                Text(
                    homeResources.getString(R.string.i18n_home_statistics_stay_on_this_device_this_review),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(homeResources.getString(R.string.i18n_home_methodology_close))
            }
        },
    )
}
