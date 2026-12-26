package io.github.wskeei.swipegap.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.SubsItem
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import io.github.wskeei.swipegap.ui.home.PauseSubscriptionPolicy
import io.github.wskeei.swipegap.ui.home.SubscriptionSourceKind
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.util.formatTimeAgo
import io.github.wskeei.swipegap.util.throttle

@Composable
internal fun SubscriptionHeroCard(
    subsItem: SubsItem,
    subscription: RawSubscription?,
    state: SubscriptionDetailUiState,
    refreshing: Boolean,
    onToggleEnable: (Boolean) -> Unit,
    onLockSubsClick: () -> Unit,
    onBatchUsageRequestClick: () -> Unit,
    onRetryUpdate: () -> Unit,
    onViewUrl: (String) -> Unit,
    onOpenCategories: () -> Unit,
) {
    val resources = LocalResources.current
    val summary = state.protectionSummary
    val sourceKind = PauseSubscriptionPolicy.sourceKind(subsItem.id)
    val isLocked = summary.hasAnyActiveLock

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SubscriptionSourceBadge(sourceKind = sourceKind)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = resources.getString(R.string.pause_subs_enable_this_subscription),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val authorOrSource = when (sourceKind) {
                        SubscriptionSourceKind.Local -> META.appName
                        SubscriptionSourceKind.TemporaryHttp -> resources.getString(R.string.pause_subs_source_temp)
                        SubscriptionSourceKind.Remote -> subscription?.author?.takeIf { it.isNotBlank() }
                    }
                    val versionAndTime = buildList {
                        if (sourceKind == SubscriptionSourceKind.Remote) {
                            subscription?.let { add("v${it.version}") }
                        }
                        add(formatTimeAgo(subsItem.mtime))
                    }.joinToString(" · ")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (!authorOrSource.isNullOrBlank()) {
                            Text(
                                text = authorOrSource,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = versionAndTime,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                PerfSwitch(
                    key = subsItem.id,
                    checked = subsItem.enable,
                    enabled = !subsItem.enable || !isLocked,
                    onCheckedChange = if (subsItem.enable && isLocked) null else throttle(fn = onToggleEnable),
                    thumbContent = if (isLocked) ({
                        PerfIcon(
                            imageVector = PerfIcon.Lock,
                            modifier = Modifier.size(8.dp),
                        )
                    }) else null,
                )
            }

            if (subscription != null) {
                val enabledAppRules = state.apps.sumOf { it.enabledRuleCount }
                val totalAppRules = state.apps.sumOf { it.totalRuleCount }
                val enabledGlobalRules = state.globalRules.count { it.enabled }
                val scaleText = if (state.globalRules.isNotEmpty()) {
                    resources.getString(
                        R.string.pause_subs_scale_with_global,
                        state.apps.size,
                        enabledAppRules,
                        totalAppRules,
                        enabledGlobalRules,
                        state.globalRules.size,
                    )
                } else {
                    resources.getString(
                        R.string.pause_subs_scale_apps_only,
                        state.apps.size,
                        enabledAppRules,
                        totalAppRules,
                    )
                }
                Text(
                    text = scaleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (state.refreshError != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(LiquidGlassShapes.Control)
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.WarningAmber,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                        contentDescription = null,
                    )
                    Text(
                        text = resources.getString(R.string.i18n_pages_update_error, state.refreshError.message),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!refreshing) {
                        TextButton(onClick = onRetryUpdate) {
                            Text(resources.getString(R.string.i18n_home_auto_actions_retry))
                        }
                    }
                }
            }

            if (subscription != null) {
                LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val lockLabel = if (summary.isSubscriptionLocked) {
                        resources.getString(
                            R.string.pause_subs_locked_extend_chip,
                            formatRemainingTime(summary.subscriptionLockEndTime - System.currentTimeMillis()),
                        )
                    } else {
                        resources.getString(R.string.pause_subs_lock_subscription)
                    }
                    ActionCapsuleButton(
                        icon = PerfIcon.Lock,
                        label = lockLabel,
                        active = summary.isSubscriptionLocked,
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.primary,
                        onClick = onLockSubsClick,
                        modifier = Modifier.weight(1f),
                    )
                    val reqLabel = if (summary.usageRequestRuleCount > 0) {
                        resources.getString(R.string.pause_subs_usage_request_count_chip, summary.usageRequestRuleCount)
                    } else {
                        resources.getString(R.string.pause_subs_batch_usage_request)
                    }
                    ActionCapsuleButton(
                        icon = PerfIcon.Mindful,
                        label = reqLabel,
                        active = summary.usageRequestRuleCount > 0,
                        activeContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.tertiary,
                        onClick = onBatchUsageRequestClick,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (!subsItem.isLocal && !subsItem.updateUrl.isNullOrBlank()) {
            LiquidGlassInsetDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = throttle { onViewUrl(subsItem.updateUrl) })
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = resources.getString(R.string.i18n_pages_subscription_link),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = subsItem.updateUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis,
                    )
                }
                PerfIcon(
                    imageVector = PerfIcon.OpenInNew,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                    contentDescription = null,
                )
            }
        }

        if (subscription != null && (subscription.categories.isNotEmpty() || subsItem.isLocal)) {
            LiquidGlassInsetDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenCategories)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = resources.getString(R.string.i18n_pages_rule_categories),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = if (subscription.categories.isNotEmpty()) {
                            resources.getString(R.string.i18n_pages_categories, subscription.categories.size.toString())
                        } else {
                            resources.getString(R.string.i18n_pages_none)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DetailAppCard(
    subsId: Long,
    appSection: DetailAppSection,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleAppEnable: (Boolean) -> Unit,
    onLockAppClick: () -> Unit,
    onAppUsageRequestClick: () -> Unit,
    onOpenFullAppRules: () -> Unit,
    onToggleRuleEnable: (DetailRuleItem, Boolean) -> Unit,
    onOpenRuleDetails: (DetailRuleItem) -> Unit,
    onLockRuleClick: (DetailRuleItem) -> Unit,
    onRuleUsageRequestClick: (DetailRuleItem) -> Unit,
) {
    val resources = LocalResources.current
    val requestCount = appSection.rules.count { it.usageRequestConfig?.enabled == true }

    LiquidGlassGroupedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIcon(appId = appSection.appId)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = appSection.appName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = resources.getString(
                        R.string.pause_subs_app_rules_progress,
                        appSection.enabledRuleCount,
                        appSection.totalRuleCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (appSection.isLocked || requestCount > 0) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (appSection.isLocked) {
                            CompactStatusBadge(
                                icon = PerfIcon.Lock,
                                text = resources.getString(
                                    R.string.i18n_pages_locked_remaining,
                                    formatRemainingTime(appSection.lockEndTime - System.currentTimeMillis()),
                                ),
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                contentColor = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (requestCount > 0) {
                            CompactStatusBadge(
                                icon = PerfIcon.Mindful,
                                text = resources.getString(R.string.pause_subs_usage_request_count_chip, requestCount),
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                                contentColor = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
            }
            PerfSwitch(
                key = "${subsId}_${appSection.appId}",
                checked = appSection.appEnabled,
                enabled = !appSection.appEnabled || appSection.disableLockEndTime == 0L,
                onCheckedChange = if (appSection.appEnabled && appSection.disableLockEndTime > 0L) null else throttle(fn = onToggleAppEnable),
                thumbContent = if (appSection.isLocked) ({
                    PerfIcon(
                        imageVector = PerfIcon.Lock,
                        modifier = Modifier.size(8.dp),
                    )
                }) else null,
            )
            PerfIcon(
                imageVector = if (isExpanded) PerfIcon.ArrowDownward else PerfIcon.KeyboardArrowRight,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
                contentDescription = null,
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                LiquidGlassInsetDivider()
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SmallActionChip(
                        icon = PerfIcon.Lock,
                        label = if (appSection.isLocked) {
                            resources.getString(R.string.pause_subs_extend_app_lock)
                        } else {
                            resources.getString(R.string.pause_subs_lock_app)
                        },
                        active = appSection.isLocked,
                        onClick = onLockAppClick,
                    )
                    SmallActionChip(
                        icon = PerfIcon.Mindful,
                        label = resources.getString(R.string.pause_subs_app_usage_request),
                        active = appSection.allUsageRequestEnabled,
                        onClick = onAppUsageRequestClick,
                    )
                    SmallActionChip(
                        icon = PerfIcon.OpenInNew,
                        label = resources.getString(R.string.pause_subs_manage_rules),
                        active = false,
                        onClick = onOpenFullAppRules,
                    )
                }

                appSection.rules.forEach { rule ->
                    LiquidGlassInsetDivider()
                    DetailRuleRow(
                        rule = rule,
                        onToggleEnable = { enable -> onToggleRuleEnable(rule, enable) },
                        onOpenDetails = { onOpenRuleDetails(rule) },
                        onLockClick = { onLockRuleClick(rule) },
                        onUsageRequestClick = { onRuleUsageRequestClick(rule) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DetailRuleRow(
    rule: DetailRuleItem,
    onToggleEnable: (Boolean) -> Unit,
    onOpenDetails: () -> Unit,
    onLockClick: () -> Unit,
    onUsageRequestClick: () -> Unit,
) {
    val resources = LocalResources.current
    val requestConfig = rule.usageRequestConfig
    val requestEnabled = requestConfig?.enabled == true

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetails)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = rule.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!rule.valid) {
                    Text(
                        text = rule.group.errorDesc ?: resources.getString(R.string.i18n_pages_unknown_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (!rule.displayDesc.isNullOrBlank()) {
                    Text(
                        text = rule.displayDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (rule.valid) {
                PerfSwitch(
                    key = "${rule.subsId}_${rule.appId.orEmpty()}_${rule.group.key}",
                    checked = rule.enabled,
                    enabled = !rule.enabled || !rule.isLocked,
                    onCheckedChange = if (rule.enabled && rule.isLocked) null else throttle(fn = onToggleEnable),
                    thumbContent = if (rule.isLocked) ({
                        PerfIcon(
                            imageVector = PerfIcon.Lock,
                            modifier = Modifier.size(8.dp),
                        )
                    }) else null,
                )
            }
        }

        // Explicit labeled actions for Lock & Usage Request — no cryptic icon-only controls.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val lockText = if (rule.isLocked) {
                val source = when (rule.lockedBy) {
                    2 -> resources.getString(R.string.i18n_pages_app)
                    3 -> resources.getString(R.string.i18n_pages_subscription)
                    else -> ""
                }
                val base = resources.getString(R.string.i18n_pages_locked_cc1633, source).trim()
                "$base · ${formatRemainingTime(rule.lockEndTime - System.currentTimeMillis())}"
            } else {
                resources.getString(R.string.pause_subs_rule_lock_action)
            }
            SmallActionChip(
                icon = PerfIcon.Lock,
                label = lockText,
                active = rule.isLocked,
                onClick = onLockClick,
            )

            val requestText = if (requestEnabled) {
                val quotaParts = buildList {
                    requestConfig.dailyMaxRequests?.let {
                        add(resources.getString(R.string.i18n_pages_usage_quota_count_unit, it))
                    }
                    requestConfig.dailyMaxMinutes?.let {
                        add(resources.getString(R.string.i18n_pages_usage_quota_minutes_unit, it))
                    }
                }
                if (quotaParts.isEmpty()) {
                    resources.getString(R.string.i18n_pages_rule_request_status_enabled)
                } else {
                    "${resources.getString(R.string.i18n_pages_rule_request_status_enabled)} (${quotaParts.joinToString(" · ")})"
                }
            } else {
                resources.getString(R.string.pause_subs_rule_request_action)
            }
            SmallActionChip(
                icon = PerfIcon.Mindful,
                label = requestText,
                active = requestEnabled,
                activeContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                activeContentColor = MaterialTheme.colorScheme.tertiary,
                onClick = onUsageRequestClick,
            )
        }
    }
}

@Composable
internal fun DetailEmptyCard(
    title: String,
    subtitle: String,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (primaryActionLabel != null && onPrimaryAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                LiquidGlassButton(onClick = onPrimaryAction) {
                    Text(primaryActionLabel)
                }
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                LiquidGlassTonalButton(onClick = onSecondaryAction) {
                    Text(secondaryActionLabel)
                }
            }
        }
    }
}

@Composable
internal fun SubscriptionSourceBadge(
    sourceKind: SubscriptionSourceKind,
    modifier: Modifier = Modifier,
) {
    val (icon, bg, fg) = when (sourceKind) {
        SubscriptionSourceKind.Local -> Triple(
            PerfIcon.Layers,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.secondary,
        )
        SubscriptionSourceKind.TemporaryHttp -> Triple(
            PerfIcon.Api,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.tertiary,
        )
        SubscriptionSourceKind.Remote -> Triple(
            PerfIcon.Subscriptions,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary,
        )
    }
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        PerfIcon(
            imageVector = icon,
            tint = fg,
            modifier = Modifier.size(20.dp),
            contentDescription = null,
        )
    }
}

@Composable
private fun ActionCapsuleButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeContainerColor: Color,
    activeContentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (active) activeContainerColor else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
    val fg = if (active) activeContentColor else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        PerfIcon(
            imageVector = icon,
            tint = fg,
            modifier = Modifier.size(16.dp),
            contentDescription = null,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun CompactStatusBadge(
    icon: ImageVector,
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PerfIcon(
            imageVector = icon,
            tint = contentColor,
            modifier = Modifier.size(12.dp),
            contentDescription = null,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SmallActionChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    activeContainerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
    activeContentColor: Color = MaterialTheme.colorScheme.primary,
) {
    val bg = if (active) activeContainerColor else MaterialTheme.colorScheme.surfaceContainerHigh
    val fg = if (active) activeContentColor else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (active) {
        activeContentColor.copy(alpha = 0.25f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }
    val chipShape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(chipShape)
            .background(bg)
            .border(0.75.dp, borderColor, chipShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                stateDescription = label
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        PerfIcon(
            imageVector = icon,
            tint = fg,
            modifier = Modifier.size(14.dp),
            contentDescription = null,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = fg,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
