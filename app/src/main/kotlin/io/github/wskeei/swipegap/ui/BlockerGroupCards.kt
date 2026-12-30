package io.github.wskeei.swipegap.ui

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.AppBlockerLock
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.OverlayStatusPill
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.home.AppBlockerAnalyticsPresentation
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy
import io.github.wskeei.swipegap.util.LockRemainingFormatter

@Composable
internal fun blockerSwitchColors(): SwitchColors {
    val dark = LocalDarkTheme.current
    val thumb = if (dark) Color(0xFFD4D4D4) else Color(0xFFF5F5F5)
    return SwitchDefaults.colors(
        disabledCheckedTrackColor = if (dark) Color(0xFF666666) else Color(0xFF858585),
        disabledUncheckedTrackColor = if (dark) Color(0xFF444444) else Color(0xFFBDBDBD),
        disabledCheckedThumbColor = thumb,
        disabledUncheckedThumbColor = thumb,
    )
}

@Composable
internal fun BlockerCenteredSlot(content: @Composable () -> Unit) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppBlockerHeroCard(
    activeGroupCount: Int,
    activeRuleCount: Int,
    todayTotalMs: Long,
    globalLock: AppBlockerLock?,
    onOpenAnalytics: () -> Unit,
    onLockClick: () -> Unit,
    nowEpochMs: Long = rememberPeriodicEpochMillis(30_000L),
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val activeGlobalLock = globalLock?.takeIf { it.isLocked && it.lockEndTime > nowEpochMs }

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = resources.getString(R.string.app_blocker_hero_today_used),
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                    )
                    Text(
                        text = AppBlockerAnalyticsPresentation.formatDuration(resources, todayTotalMs),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = cs.onSurface,
                    )
                }
                LiquidGlassTonalButton(
                    onClick = onOpenAnalytics,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Analytics,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(resources.getString(R.string.app_blocker_hero_view_analytics))
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OverlayStatusPill(
                    text = resources.getString(R.string.app_blocker_hero_active_groups, activeGroupCount),
                    containerColor = cs.primaryContainer,
                    contentColor = cs.onPrimaryContainer,
                    leadingIcon = PerfIcon.Layers,
                )
                OverlayStatusPill(
                    text = resources.getString(R.string.app_blocker_hero_active_rules, activeRuleCount),
                    containerColor = cs.secondaryContainer,
                    contentColor = cs.onSecondaryContainer,
                    leadingIcon = PerfIcon.Schedule,
                )
            }

            if (activeGlobalLock != null) {
                val remainingStr = LockRemainingFormatter.formatRemaining(
                    (activeGlobalLock.lockEndTime - nowEpochMs).coerceAtLeast(0L),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cs.errorContainer.copy(alpha = 0.65f))
                        .clickable(onClick = onLockClick)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Lock,
                        tint = cs.error,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "${resources.getString(R.string.i18n_pages_global_lock_active)} · ${
                            resources.getString(R.string.i18n_pages_remaining, remainingStr)
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Text(
                text = resources.getString(R.string.app_blocker_hero_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun BlockerEmptyCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    actionLabel: String,
    enabled: Boolean,
    onAction: () -> Unit,
) {
    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = icon,
                    tint = MaterialTheme.colorScheme.primary,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(2.dp))
            LiquidGlassButton(
                enabled = enabled,
                onClick = onAction,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(actionLabel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
@android.annotation.SuppressLint("NonObservableLocale")
internal fun AppGroupCard(
    group: AppGroup,
    rules: List<BlockTimeRule>,
    globalLock: AppBlockerLock?,
    todayUsedMs: Long,
    endedEarlyRuleIds: Set<Long>,
    appNameResolver: (String) -> String?,
    onToggleEnabled: () -> Unit,
    onEditGroup: () -> Unit,
    onDeleteGroup: () -> Unit,
    onLockGroup: () -> Unit,
    onAddRule: () -> Unit,
    onAddApps: () -> Unit,
    onToggleRuleEnabled: (BlockTimeRule) -> Unit,
    onEditRule: (BlockTimeRule) -> Unit,
    onDeleteRule: (BlockTimeRule) -> Unit,
    onLockRule: (BlockTimeRule) -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val isLocked = group.isCurrentlyLocked || globalLock?.isCurrentlyLocked == true
    val groupProtected = isLocked || rules.any { it.isCurrentlyLocked }
    val minCapMinutes = rules.filter { it.enabled && it.allowedDurationMinutes > 0 }
        .minOfOrNull { it.allowedDurationMinutes }

    LiquidGlassGroupedCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(cs.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Layers,
                        tint = cs.primary,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f).clickable(onClick = onEditGroup),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (groupProtected) {
                            PerfIcon(
                                imageVector = PerfIcon.Lock,
                                contentDescription = pageResources.getString(R.string.i18n_pages_locked),
                                tint = cs.error,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Text(
                        text = "${
                            pageResources.getString(R.string.i18n_pages_apps, group.getAppList().size.toString())
                        } · ${pageResources.getString(R.string.app_blocker_group_shared_label)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    if (group.isCurrentlyLocked) {
                        val lockEndTime = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                            .format(java.util.Date(group.lockEndTime))
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_locked_until, lockEndTime),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (LocalDarkTheme.current) Color(0xFFFCA5A5) else cs.error,
                        )
                    }
                }
                PerfSwitch(
                    checked = group.enabled,
                    onCheckedChange = { onToggleEnabled() },
                    enabled = !groupProtected,
                    colors = blockerSwitchColors(),
                )
            }

            if (todayUsedMs > 0L || minCapMinutes != null) {
                Spacer(modifier = Modifier.height(10.dp))
                TargetTodayUsageBar(
                    todayUsedMs = todayUsedMs,
                    capMinutes = minCapMinutes,
                )
            }

            // Group status warnings
            val warningText = when {
                !group.enabled -> pageResources.getString(R.string.i18n_pages_app_group_off)
                rules.isEmpty() || rules.none { it.enabled } ->
                    pageResources.getString(R.string.i18n_pages_not_active_yet_add_a_time)
                rules.any {
                    it.enabled &&
                        (!AppBlockerDecisionPolicy.isValidTime(it.startTime) ||
                            !AppBlockerDecisionPolicy.isValidTime(it.endTime) ||
                            !AppBlockerDecisionPolicy.isValidDays(it.daysOfWeek))
                } -> pageResources.getString(R.string.i18n_pages_a_time_rule_has_an_invalid)
                else -> null
            }
            if (warningText != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = warningText,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.error,
                )
            }

            // Apps chips
            val appList = group.getAppList()
            if (appList.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    appList.forEach { packageName ->
                        val label = appNameResolver(packageName)?.takeIf { it.isNotBlank() }
                            ?: resolveAppLabelFallback(packageName)
                        LiquidGlassChip(
                            label = label,
                            selected = true,
                            onClick = onEditGroup,
                            enabled = true,
                        )
                    }
                }
            }

            // Interactive time rules list inside the group card
            if (rules.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_time_rules, rules.size.toString()),
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                    )
                    if (!groupProtected) {
                        Text(
                            text = pageResources.getString(R.string.app_blocker_edit_rule_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant.copy(alpha = 0.8f),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                rules.forEachIndexed { idx, rule ->
                    RuleItemRow(
                        rule = rule,
                        parentLocked = isLocked,
                        endedEarly = rule.id in endedEarlyRuleIds,
                        onToggleEnabled = { onToggleRuleEnabled(rule) },
                        onEdit = { onEditRule(rule) },
                        onDelete = { onDeleteRule(rule) },
                        onLock = { onLockRule(rule) },
                    )
                    if (idx != rules.lastIndex) {
                        LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
            Spacer(modifier = Modifier.height(6.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(onClick = onAddApps) {
                    PerfIcon(PerfIcon.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(pageResources.getString(R.string.i18n_pages_add_app))
                }
                if (!group.isCurrentlyLocked) {
                    TextButton(onClick = onAddRule) {
                        PerfIcon(PerfIcon.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_add_rule))
                    }
                }
                TextButton(onClick = onLockGroup, enabled = globalLock?.isCurrentlyLocked != true) {
                    PerfIcon(
                        PerfIcon.Lock,
                        contentDescription = null,
                        tint = if (group.isCurrentlyLocked) cs.error else cs.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        pageResources.getString(
                            if (group.isCurrentlyLocked) R.string.i18n_pages_extend_lock
                            else R.string.i18n_pages_lock,
                        ),
                    )
                }
                if (!groupProtected) {
                    TextButton(onClick = { showDeleteConfirm = true }) {
                        PerfIcon(
                            PerfIcon.Delete,
                            contentDescription = null,
                            tint = cs.error,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            pageResources.getString(R.string.i18n_pages_delete),
                            color = cs.error,
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_delete_app_group)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_the_app_group_and_its, group.name)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteGroup()
                    showDeleteConfirm = false
                }) {
                    Text(pageResources.getString(R.string.i18n_pages_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            },
        )
    }
}
