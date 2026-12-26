package io.github.wskeei.swipegap.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.OverlayInsetPanel
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.overlaySemanticPositiveColor
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningColor
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.UsageGuardPolicy

@Composable
internal fun CenteredPageSlot(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = itemHorizontalPadding),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(modifier = Modifier.liquidGlassContentWidth()) {
            content()
        }
    }
}

@Composable
internal fun TopBarLockPill(
    isLocked: Boolean,
    onClick: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val tint = if (isLocked) overlaySemanticWarningColor() else cs.primary
    val label = if (isLocked) {
        pageResources.getString(R.string.i18n_pages_usage_lock_pill_locked)
    } else {
        pageResources.getString(R.string.i18n_pages_usage_lock_pill_unlocked)
    }
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassContainer(
            modifier = Modifier.heightIn(min = 36.dp),
            shape = CircleShape,
            variant = LiquidGlassPolicy.GlassVariant.Regular,
            opticalRole = LiquidGlassPolicy.OpticalSurfaceRole.TopBarChrome,
            elevation = 6.dp,
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Lock,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = tint,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun ProtectionHeroCard(
    enabled: Boolean,
    scopeMode: Int,
    selectedAppCount: Int,
    whitelistCount: Int,
    todayRequests: Int,
    todayMinutes: Int,
    defaultWindowCount: Int,
    timedAppCount: Int,
    isGloballyLocked: Boolean,
    globalLockEndTime: Long,
    nowMs: Long,
    onEnabledChange: (Boolean) -> Unit,
    onLockClick: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val positiveColor = overlaySemanticPositiveColor()

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (enabled) positiveColor else cs.outline),
                        )
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_require_usage_requests),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = if (enabled) {
                            pageResources.getString(R.string.i18n_pages_on_opening_a_controlled_app_requires)
                        } else {
                            pageResources.getString(R.string.i18n_pages_off_controlled_apps_will_not_be)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                PerfSwitch(
                    checked = enabled,
                    onCheckedChange = onEnabledChange,
                )
            }

            // Responsive 3-metric tabular strip (reflows before any count/duration value truncates)
            val targetsLabel = pageResources.getString(R.string.i18n_pages_usage_metric_targets)
            val targetsValue = if (scopeMode == UsageGuardPolicy.SCOPE_SELECTED_ONLY) {
                pageResources.getString(R.string.i18n_pages_usage_metric_apps_count, selectedAppCount)
            } else {
                pageResources.getString(R.string.i18n_pages_usage_metric_global_scope, whitelistCount)
            }
            val todayLabel = pageResources.getString(R.string.i18n_pages_usage_metric_today)
            val todayValue = pageResources.getString(
                R.string.i18n_pages_usage_metric_today_value,
                todayRequests,
                todayMinutes,
            )
            val windowsLabel = pageResources.getString(R.string.i18n_pages_usage_metric_windows)
            val windowsValue = when {
                defaultWindowCount > 0 -> pageResources.getString(
                    R.string.i18n_pages_usage_metric_windows_count,
                    defaultWindowCount,
                )
                timedAppCount > 0 -> pageResources.getString(
                    R.string.i18n_pages_usage_metric_windows_apps,
                    timedAppCount,
                )
                else -> pageResources.getString(R.string.i18n_pages_usage_metric_windows_all_day)
            }
            val textMeasurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val valueStyle = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            )
            OverlayInsetPanel(padding = 12.dp) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val availPx = with(density) { maxWidth.toPx() }
                    val gapPx = with(density) { 8.dp.toPx() }
                    val threeColPx = ((availPx - gapPx * 2f) / 3f).coerceAtLeast(0f)
                    val twoColPx = ((availPx - gapPx) / 2f).coerceAtLeast(0f)
                    val maxValPx = listOf(targetsValue, todayValue, windowsValue).maxOf {
                        textMeasurer.measure(it, style = valueStyle, maxLines = 1).size.width.toFloat()
                    }
                    val firstTwoMaxPx = maxOf(
                        textMeasurer.measure(targetsValue, style = valueStyle, maxLines = 1).size.width.toFloat(),
                        textMeasurer.measure(todayValue, style = valueStyle, maxLines = 1).size.width.toFloat(),
                    )
                    when {
                        density.fontScale <= 1.25f && maxValPx <= threeColPx -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HeroMetricCell(label = targetsLabel, value = targetsValue, modifier = Modifier.weight(1f))
                                HeroMetricCell(label = todayLabel, value = todayValue, modifier = Modifier.weight(1f))
                                HeroMetricCell(label = windowsLabel, value = windowsValue, modifier = Modifier.weight(1f))
                            }
                        }

                        firstTwoMaxPx <= twoColPx -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    HeroMetricCell(label = targetsLabel, value = targetsValue, modifier = Modifier.weight(1f))
                                    HeroMetricCell(label = todayLabel, value = todayValue, modifier = Modifier.weight(1f))
                                }
                                HeroMetricCell(label = windowsLabel, value = windowsValue, modifier = Modifier.fillMaxWidth())
                            }
                        }

                        else -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HeroMetricCell(label = targetsLabel, value = targetsValue, modifier = Modifier.fillMaxWidth())
                                HeroMetricCell(label = todayLabel, value = todayValue, modifier = Modifier.fillMaxWidth())
                                HeroMetricCell(label = windowsLabel, value = windowsValue, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }

            if (isGloballyLocked) {
                OverlayInsetPanel(
                    padding = 12.dp,
                    accentBorderColor = overlaySemanticWarningColor().copy(alpha = 0.55f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Lock,
                            contentDescription = null,
                            tint = overlaySemanticWarningColor(),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = formatLockActiveText(globalLockEndTime, nowMs),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = overlaySemanticWarningColor(),
                            modifier = Modifier.weight(1f),
                        )
                        LiquidGlassTonalButton(
                            onClick = onLockClick,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(pageResources.getString(R.string.i18n_pages_usage_lock_extend_action))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
