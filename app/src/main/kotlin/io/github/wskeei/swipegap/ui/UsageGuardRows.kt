package io.github.wskeei.swipegap.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.AppInfo
import io.github.wskeei.swipegap.data.RuleUsageRequestConfig
import io.github.wskeei.swipegap.data.UsageGuardAppProfile
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.store.SettingsStore
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.overlaySemanticPositiveColor
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningColor
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningContainer
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy

@Composable
internal fun ControlledAppRow(
    appId: String,
    appName: String,
    profile: UsageGuardAppProfile?,
    todayUsage: UsageGuardRecord.TargetDailyUsage?,
    settings: SettingsStore,
    nowMs: Long,
    onClick: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val isLocked = profile?.isCurrentlyLocked(nowMs) == true
    val grantMode = profile?.grantMode ?: settings.usageGuardDefaultGrantMode
    val isStrict = grantMode == UsageGuardPolicy.GRANT_MODE_STRICT

    val windowStatus = remember(
        profile?.requestWindowMode,
        profile?.allowedRequestWindowsJson,
        settings.usageGuardDefaultAllowedRequestWindows,
        nowMs / 30_000L,
    ) {
        UsageGuardRequestWindowPolicy.evaluate(
            appMode = profile?.requestWindowMode ?: UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT,
            appWindows = profile?.allowedRequestWindows.orEmpty(),
            defaultWindows = settings.usageGuardDefaultAllowedRequestWindows,
            nowEpochMs = nowMs,
        )
    }

    val limit = UsageGuardQuotaPolicy.effectiveLimit(
        profile?.dailyMaxRequests,
        profile?.dailyMaxMinutes,
        settings.usageGuardDefaultDailyMaxRequests,
        settings.usageGuardDefaultDailyMaxMinutes,
    )
    val progressFraction = computeQuotaProgressFraction(todayUsage, limit)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            AppIcon(appId = appId, modifier = Modifier.size(40.dp))
            if (isLocked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(17.dp)
                        .clip(CircleShape)
                        .background(overlaySemanticWarningColor()),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Lock,
                        contentDescription = null,
                        tint = cs.surface,
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = appName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                val (modeBg, modeFg) = if (isStrict) {
                    overlaySemanticWarningContainer()
                } else {
                    cs.surfaceContainerHighest to cs.onSurfaceVariant
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(modeBg)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (isStrict) {
                            pageResources.getString(R.string.i18n_pages_usage_mode_strict_short)
                        } else {
                            pageResources.getString(R.string.i18n_pages_usage_mode_standard_short)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = modeFg,
                    )
                }
            }

            // Allowed Request Window live indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val dotColor = when {
                    !windowStatus.isRestricted -> cs.outline.copy(alpha = 0.6f)
                    windowStatus.isAllowed -> overlaySemanticPositiveColor()
                    else -> overlaySemanticWarningColor()
                }
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = formatWindowStatusCaption(windowStatus, nowMs),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = when {
                        windowStatus.isRestricted && !windowStatus.isAllowed -> overlaySemanticWarningColor()
                        windowStatus.isRestricted && windowStatus.isAllowed -> overlaySemanticPositiveColor()
                        else -> cs.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            if (limit.hasAnyLimit || (todayUsage?.requestCount ?: 0) > 0) {
                Text(
                    text = formatTodayProgressText(todayUsage, limit),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                )
                if (progressFraction != null) {
                    QuotaProgressBar(fraction = progressFraction)
                }
            }
        }

        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            contentDescription = null,
            tint = cs.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
internal fun WhitelistAppRow(
    appId: String,
    appName: String,
    onClick: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppIcon(appId = appId, modifier = Modifier.size(38.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = appName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_usage_whitelist_skip),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            contentDescription = null,
            tint = cs.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
internal fun EmptyAppsCard(
    enabled: Boolean,
    onAddClick: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Mindful,
                    contentDescription = null,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = pageResources.getString(R.string.i18n_pages_usage_empty_apps_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_usage_empty_apps_desc),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            LiquidGlassButton(
                enabled = enabled,
                onClick = onAddClick,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(pageResources.getString(R.string.i18n_pages_choose_controlled_apps))
            }
        }
    }
}

@Composable
internal fun PolicyGroupTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(start = 6.dp, top = 4.dp, bottom = 2.dp)
            .semantics { heading() },
    )
}

@Composable
internal fun SettingsDrillDownRow(
    icon: ImageVector,
    title: String,
    trailingValue: String,
    subtitle: String? = null,
    accentSubtitle: Boolean = false,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val trailingStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(cs.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            PerfIcon(
                imageVector = icon,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val availPx = with(density) { maxWidth.toPx() }
            val trailingW = textMeasurer.measure(trailingValue, style = trailingStyle, maxLines = 1).size.width.toFloat()
            val stackTrailing = density.fontScale >= 1.3f || trailingW > availPx * 0.44f
            if (stackTrailing) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = cs.onSurface,
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = if (accentSubtitle) overlaySemanticWarningColor() else cs.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = trailingValue,
                        style = trailingStyle,
                        color = cs.primary,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = cs.onSurface,
                        )
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = if (accentSubtitle) overlaySemanticWarningColor() else cs.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        text = trailingValue,
                        style = trailingStyle,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            contentDescription = null,
            tint = cs.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun RuleUsageConfigRow(
    config: RuleUsageRequestConfig,
    appInfoMap: Map<String, AppInfo>,
    ruleGroupNames: Map<Triple<Long, String, Int>, String>,
    defaultGrantMode: Int,
    todayUsage: UsageGuardRecord.TargetDailyUsage?,
) {
    val pageResources = LocalResources.current
    val resolvedAppName = config.appId.takeIf { it.isNotBlank() }?.let { appInfoMap[it]?.name ?: it }
    val groupName = ruleGroupNames[Triple(config.subsId, config.appId, config.groupKey)]
        ?: "#${config.groupKey}"
    val displayTitle = UsageGuardPolicy.formatRuleDisplayName(resolvedAppName, groupName)
    val effectiveMode = UsageGuardPolicy.resolveGrantMode(config.grantMode, defaultGrantMode)
    val modeLabel = if (effectiveMode == UsageGuardPolicy.GRANT_MODE_STRICT) {
        pageResources.getString(R.string.i18n_pages_strict_mode)
    } else {
        pageResources.getString(R.string.i18n_pages_standard_mode)
    }
    val quotaLimit = UsageGuardQuotaPolicy.effectiveLimit(
        config.dailyMaxRequests,
        config.dailyMaxMinutes,
        null,
        null,
    )
    val progressText = formatTodayProgressText(todayUsage, quotaLimit)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (config.appId.isNotBlank()) {
            AppIcon(appId = config.appId, modifier = Modifier.size(34.dp))
        } else {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Mindful,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$modeLabel · ${pageResources.getString(R.string.i18n_pages_usage_quota_today_progress, progressText)}",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
