package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> AdaptiveSegmentedSelector(
    items: List<T>,
    selectedIndex: Int,
    labelProvider: (T) -> String,
    onSelect: (Int, T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val homeResources = LocalResources.current
    if (items.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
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
                                    homeResources.getString(R.string.i18n_pages_selected, label)
                                } else {
                                    homeResources.getString(R.string.i18n_pages_not_selected, label)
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
internal fun AverageComparisonRow(
    title: String,
    currentValue: String,
    previousValue: String,
    deltaText: String,
    deltaPositive: Boolean?,
    longestValue: String,
    validSamples: Int,
    totalRecords: Int,
    accent: Color,
    palette: AnalyticsPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val homeResources = LocalResources.current
    val fontScale = LocalDensity.current.fontScale
    val hasComparison = deltaText != "—"
    val sampleCaption = when {
        longestValue != "—" && (validSamples > 0 || totalRecords > 0) ->
            homeResources.getString(
                R.string.i18n_home_comparison_longest_and_samples,
                longestValue,
                validSamples.toString(),
                totalRecords.toString(),
            )
        validSamples > 0 || totalRecords > 0 ->
            homeResources.getString(
                R.string.i18n_home_comparison_samples_short,
                validSamples.toString(),
                totalRecords.toString(),
            )
        else ->
            homeResources.getString(R.string.i18n_home_comparison_no_samples)
    }
    val prevSummary = if (hasComparison) {
        homeResources.getString(
            R.string.i18n_home_previous_and_change,
            previousValue,
            deltaText,
        )
    } else {
        homeResources.getString(R.string.i18n_home_no_comparable_previous_sample)
    }
    val rowSemantics = homeResources.getString(
        R.string.i18n_home_comparison_row_semantics,
        title,
        currentValue,
        prevSummary,
        sampleCaption,
    )
    val deltaTint = when (deltaPositive) {
        true -> palette.resist
        false -> palette.warning
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val deltaContainer = when (deltaPositive) {
        true -> palette.resist.copy(alpha = 0.14f)
        false -> palette.warning.copy(alpha = 0.14f)
        null -> MaterialTheme.colorScheme.surfaceContainerHighest
    }

    val valueBlock: @Composable (Alignment.Horizontal) -> Unit = { horizontalAlign ->
        Column(
            horizontalAlignment = horizontalAlign,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = currentValue,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (hasComparison) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = deltaContainer,
                    ) {
                        Text(
                            text = deltaText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = deltaTint,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = homeResources.getString(
                            R.string.i18n_home_comparison_prev_short,
                            previousValue,
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    text = homeResources.getString(R.string.i18n_home_no_comparable_previous_sample),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = rowSemantics
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val stackValues = maxWidth < 310.dp || fontScale >= 1.25f
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (stackValues) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    valueBlock(Alignment.Start)
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                            )
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        valueBlock(Alignment.End)
                    }
                }
                Text(
                    text = sampleCaption,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            contentDescription = null,
        )
    }
}

@Composable
internal fun AnalyticsSectionCard(
    title: String,
    subtitle: String? = null,
    trailingBadge: String? = null,
    content: @Composable () -> Unit,
) {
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    if (!trailingBadge.isNullOrBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Text(
                                text = trailingBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            content()
        }
    }
}

@Composable
internal fun DashboardStatus(state: DashboardState, retry: () -> Unit) {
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state is DashboardState.Error) {
                Text(
                    text = homeResources.getString(R.string.i18n_home_stats_unavailable_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = homeResources.getString(R.string.i18n_home_stats_unavailable_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LiquidGlassTonalButton(onClick = retry) {
                    Text(HomePhrase.RETRY.text())
                }
            } else {
                Text(
                    text = HomePhrase.LOADING.text(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    text = homeResources.getString(R.string.i18n_home_loading_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
