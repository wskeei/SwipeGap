package io.github.wskeei.swipegap.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.data.AppBlockerLock
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.OverlayStatusPill
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import io.github.wskeei.swipegap.ui.home.AppBlockerAnalyticsPresentation

@Composable
internal fun AppRulesCard(
    packageName: String,
    appName: String?,
    rules: List<BlockTimeRule>,
    globalLock: AppBlockerLock?,
    todayUsedMs: Long,
    endedEarlyRuleIds: Set<Long>,
    onToggleEnabled: (BlockTimeRule) -> Unit,
    onEdit: (BlockTimeRule) -> Unit,
    onDelete: (BlockTimeRule) -> Unit,
    onLock: (BlockTimeRule) -> Unit,
    onAddRuleForApp: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val displayName = appName?.takeIf { it.isNotBlank() } ?: resolveAppLabelFallback(packageName)
    val isGloballyLocked = globalLock?.isCurrentlyLocked == true
    val minCapMinutes = rules.filter { it.enabled && it.allowedDurationMinutes > 0 }
        .minOfOrNull { it.allowedDurationMinutes }

    LiquidGlassGroupedCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                AppIcon(appId = packageName, modifier = Modifier.size(40.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_enabled_rules, rules.count { it.enabled }.toString()),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                if (!isGloballyLocked) {
                    TextButton(onClick = onAddRuleForApp) {
                        PerfIcon(PerfIcon.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(pageResources.getString(R.string.i18n_pages_add_rule))
                    }
                }
            }

            if (todayUsedMs > 0L || minCapMinutes != null) {
                Spacer(modifier = Modifier.height(10.dp))
                TargetTodayUsageBar(
                    todayUsedMs = todayUsedMs,
                    capMinutes = minCapMinutes,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
            Spacer(modifier = Modifier.height(4.dp))

            rules.forEachIndexed { idx, rule ->
                RuleItemRow(
                    rule = rule,
                    parentLocked = isGloballyLocked,
                    endedEarly = rule.id in endedEarlyRuleIds,
                    onToggleEnabled = { onToggleEnabled(rule) },
                    onEdit = { onEdit(rule) },
                    onDelete = { onDelete(rule) },
                    onLock = { onLock(rule) },
                )
                if (idx != rules.lastIndex) {
                    LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                }
            }
        }
    }
}

@Composable
internal fun TargetTodayUsageBar(
    todayUsedMs: Long,
    capMinutes: Int?,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(cs.surfaceContainerLow)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = resources.getString(
                    R.string.app_blocker_today_used_badge,
                    AppBlockerAnalyticsPresentation.formatDuration(resources, todayUsedMs),
                ),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurface,
            )
            if (capMinutes != null) {
                Text(
                    text = resources.getString(
                        R.string.app_blocker_rule_cap_badge,
                        AppBlockerAnalyticsPresentation.formatMinutes(resources, capMinutes),
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                )
            }
        }
        if (capMinutes != null && capMinutes > 0) {
            val fraction = (todayUsedMs.toFloat() / (capMinutes * 60_000f)).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = if (fraction >= 0.9f) cs.error else cs.primary,
                trackColor = cs.surfaceContainerHighest,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
@android.annotation.SuppressLint("NonObservableLocale")
internal fun RuleItemRow(
    rule: BlockTimeRule,
    parentLocked: Boolean,
    endedEarly: Boolean,
    onToggleEnabled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val ruleLocked = parentLocked || rule.isCurrentlyLocked

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(vertical = 8.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = rule.formatTimeRange(),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = cs.onSurface,
                )
                Text(
                    text = rule.formatDaysOfWeek(),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OverlayStatusPill(
                    text = if (rule.isAllowMode) {
                        pageResources.getString(R.string.i18n_pages_allowed_time_window)
                    } else {
                        pageResources.getString(R.string.i18n_pages_blocked_time_window)
                    },
                    containerColor = if (rule.isAllowMode) cs.primaryContainer else cs.secondaryContainer,
                    contentColor = if (rule.isAllowMode) cs.onPrimaryContainer else cs.onSecondaryContainer,
                )
                OverlayStatusPill(
                    text = if (rule.allowedDurationMinutes > 0) {
                        pageResources.getString(
                            R.string.app_blocker_rule_cap_badge,
                            AppBlockerAnalyticsPresentation.formatMinutes(pageResources, rule.allowedDurationMinutes),
                        )
                    } else {
                        pageResources.getString(R.string.app_blocker_rule_no_cap_badge)
                    },
                    containerColor = cs.surfaceContainerHigh,
                    contentColor = cs.onSurfaceVariant,
                    leadingIcon = PerfIcon.Schedule,
                )
                if (endedEarly) {
                    OverlayStatusPill(
                        text = pageResources.getString(R.string.app_blocker_rule_ended_early_badge),
                        containerColor = cs.errorContainer,
                        contentColor = cs.onErrorContainer,
                    )
                }
            }

            if (rule.isCurrentlyLocked) {
                val lockEndTime = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                    .format(java.util.Date(rule.lockEndTime))
                Text(
                    text = pageResources.getString(R.string.i18n_pages_locked_until, lockEndTime),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.error,
                )
            }
        }

        IconButton(onClick = onLock) {
            PerfIcon(
                imageVector = PerfIcon.Lock,
                contentDescription = if (rule.isCurrentlyLocked) {
                    pageResources.getString(R.string.i18n_pages_extend_lock)
                } else {
                    pageResources.getString(R.string.i18n_pages_lock)
                },
                tint = if (rule.isCurrentlyLocked) cs.error else cs.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        if (!ruleLocked) {
            IconButton(onClick = { showDeleteConfirm = true }) {
                PerfIcon(
                    imageVector = PerfIcon.Delete,
                    contentDescription = pageResources.getString(R.string.i18n_pages_delete),
                    tint = cs.error,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        PerfSwitch(
            checked = rule.enabled,
            onCheckedChange = { onToggleEnabled() },
            enabled = !ruleLocked || !rule.enabled,
        )
    }

    if (showDeleteConfirm) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_delete_rule)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_this_time_rule)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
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

internal fun resolveAppLabelFallback(packageName: String): String {
    return try {
        val info = app.packageManager.getApplicationInfo(packageName, 0)
        app.packageManager.getApplicationLabel(info).toString()
    } catch (_: Exception) {
        packageName.split(".").lastOrNull()?.takeIf { it.isNotBlank() } ?: packageName
    }
}
