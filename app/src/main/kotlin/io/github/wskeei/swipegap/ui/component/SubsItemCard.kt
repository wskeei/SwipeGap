package io.github.wskeei.swipegap.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.SubsItem
import io.github.wskeei.swipegap.ui.CompactStatusBadge
import io.github.wskeei.swipegap.ui.SubscriptionDetailRoute
import io.github.wskeei.swipegap.ui.SubscriptionSourceBadge
import io.github.wskeei.swipegap.ui.formatRemainingTime
import io.github.wskeei.swipegap.ui.home.HomeVm
import io.github.wskeei.swipegap.ui.home.PauseSubscriptionPolicy
import io.github.wskeei.swipegap.ui.home.SubscriptionProtectionSummary
import io.github.wskeei.swipegap.ui.home.SubscriptionSourceKind
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.util.formatTimeAgo
import io.github.wskeei.swipegap.util.mapState
import io.github.wskeei.swipegap.util.subsLoadErrorsFlow
import io.github.wskeei.swipegap.util.subsRefreshErrorsFlow
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.updateSubsMutex

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubsItemCard(
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource,
    subsItem: SubsItem,
    subscription: RawSubscription?,
    index: Int,
    isSelectedMode: Boolean,
    isSelected: Boolean,
    isLocked: Boolean = false,
    canDelete: Boolean = true,
    protectionSummary: SubscriptionProtectionSummary = SubscriptionProtectionSummary(),
    dragHandleModifier: Modifier = Modifier,
    onCheckedChange: ((Boolean) -> Unit),
    onSelectedChange: (() -> Unit)? = null,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<HomeVm>()
    val subsLoadError by remember(subsItem.id) {
        subsLoadErrorsFlow.mapState(vm.viewModelScope) { it[subsItem.id] }
    }.collectAsState()
    val subsRefreshError by remember(subsItem.id) {
        subsRefreshErrorsFlow.mapState(vm.viewModelScope) { it[subsItem.id] }
    }.collectAsState()
    val subsRefreshing by updateSubsMutex.state.collectAsState()
    val dragged by interactionSource.collectIsDraggedAsState()
    val sourceKind = PauseSubscriptionPolicy.sourceKind(subsItem.id)

    val onClick = {
        if (!dragged) {
            if (isSelectedMode) {
                if (canDelete) {
                    onSelectedChange?.invoke()
                }
            } else if (!updateSubsMutex.mutex.isLocked) {
                mainVm.navigatePage(SubscriptionDetailRoute(subsItem.id))
            }
        }
    }

    val containerColor = animateColorAsState(
        targetValue = when {
            dragged -> MaterialTheme.colorScheme.surfaceContainerHigh
            isSelected -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = tween(),
        label = "subs_card_bg",
    )

    val displayName = subscription?.displayName
        ?: pageResources.getString(R.string.i18n_pages_id_value, subsItem.id.toString())

    Card(
        onClick = onClick,
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .semantics {
                stateDescription = if (isSelectedMode) {
                    when {
                        !canDelete -> pageResources.getString(R.string.pause_subs_protected_from_delete)
                        isSelected -> pageResources.getString(R.string.i18n_pages_selected_0a3020)
                        else -> pageResources.getString(R.string.i18n_pages_not_selected_989d92)
                    }
                } else {
                    if (subsItem.enable) {
                        pageResources.getString(R.string.i18n_pages_enabled)
                    } else {
                        pageResources.getString(R.string.i18n_pages_disabled)
                    }
                }
                this.onClick(
                    label = if (isSelectedMode) {
                        pageResources.getString(R.string.i18n_home_select_subscriptions)
                    } else {
                        pageResources.getString(R.string.i18n_pages_view_subscription_details)
                    },
                    action = null,
                )
            },
        shape = LiquidGlassShapes.Tile,
        border = liquidGlassContentBorder(),
        interactionSource = interactionSource,
        colors = CardDefaults.cardColors(
            containerColor = containerColor.value,
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isSelectedMode) {
                Box(
                    modifier = Modifier.size(38.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (canDelete) {
                        PerfIcon(
                            imageVector = if (isSelected) PerfIcon.CheckBox else PerfIcon.CheckBoxOutlineBlank,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            contentDescription = null,
                        )
                    } else {
                        PerfIcon(
                            imageVector = PerfIcon.Lock,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp),
                            contentDescription = pageResources.getString(R.string.pause_subs_protected_from_delete),
                        )
                    }
                }
            } else {
                SubscriptionSourceBadge(sourceKind = sourceKind)
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    modifier = Modifier.semantics {
                        contentDescription = pageResources.getString(
                            R.string.i18n_pages_subscription_order_name,
                            index.toString(),
                            displayName,
                        )
                    },
                    text = if (isSelectedMode) "$index. $displayName" else displayName,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )

                if (subscription != null) {
                    val timeStr = formatTimeAgo(subsItem.mtime)
                    val metaParts = buildList {
                        add(subscription.numText)
                        when (sourceKind) {
                            SubscriptionSourceKind.Local -> add(META.appName)
                            SubscriptionSourceKind.TemporaryHttp -> add(pageResources.getString(R.string.pause_subs_source_temp))
                            SubscriptionSourceKind.Remote -> {
                                add("v${subscription.version}")
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = metaParts.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = timeStr,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                } else {
                    val color = if (subsLoadError != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        Color.Unspecified
                    }
                    Text(
                        text = subsLoadError?.message
                            ?: if (subsRefreshing) {
                                pageResources.getString(R.string.i18n_pages_loading)
                            } else {
                                pageResources.getString(R.string.i18n_pages_file_not_found)
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = color,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!isSelectedMode) {
                    val hasLockBadge = protectionSummary.hasAnyActiveLock
                    val hasRequestBadge = protectionSummary.usageRequestRuleCount > 0
                    val hasErrorBadge = subsRefreshError != null
                    if (hasLockBadge || hasRequestBadge || hasErrorBadge) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 2.dp),
                        ) {
                            if (hasLockBadge) {
                                val lockBadgeText = if (protectionSummary.isSubscriptionLocked) {
                                    pageResources.getString(
                                        R.string.pause_subs_badge_locked_remaining,
                                        formatRemainingTime(
                                            protectionSummary.subscriptionLockEndTime - System.currentTimeMillis(),
                                        ),
                                    )
                                } else {
                                    val count = (protectionSummary.lockedAppCount + protectionSummary.lockedRuleCount)
                                        .coerceAtLeast(1)
                                    pageResources.getString(R.string.pause_subs_badge_child_locked, count)
                                }
                                CompactStatusBadge(
                                    icon = PerfIcon.Lock,
                                    text = lockBadgeText,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                    contentColor = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (hasRequestBadge) {
                                CompactStatusBadge(
                                    icon = PerfIcon.Mindful,
                                    text = pageResources.getString(
                                        R.string.pause_subs_usage_request_count_chip,
                                        protectionSummary.usageRequestRuleCount,
                                    ),
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                                    contentColor = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                            if (hasErrorBadge) {
                                CompactStatusBadge(
                                    icon = PerfIcon.WarningAmber,
                                    text = pageResources.getString(R.string.pause_subs_badge_update_failed),
                                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                                    contentColor = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }

            if (isSelectedMode) {
                Box(
                    modifier = dragHandleModifier
                        .minimumInteractiveComponentSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.UnfoldMore,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        contentDescription = pageResources.getString(R.string.pause_subs_drag_to_reorder),
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    PerfSwitch(
                        key = subsItem.id,
                        checked = subsItem.enable,
                        enabled = !subsItem.enable || !isLocked,
                        onCheckedChange = if (subsItem.enable && isLocked) null else throttle(fn = onCheckedChange),
                        thumbContent = if (isLocked) ({
                            PerfIcon(
                                imageVector = PerfIcon.Lock,
                                modifier = Modifier.size(8.dp),
                            )
                        }) else null,
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    PerfIcon(
                        imageVector = PerfIcon.KeyboardArrowRight,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(18.dp),
                        contentDescription = null,
                    )
                }
            }
        }
    }
}
