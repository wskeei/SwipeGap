package io.github.wskeei.swipegap.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.BrowserConfig
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UrlBlockerLock
import io.github.wskeei.swipegap.data.UrlRuleGroup
import io.github.wskeei.swipegap.data.UrlTimeRule
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.AppPickerDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.OverlayInsetPanel
import io.github.wskeei.swipegap.ui.component.OverlayMessageBanner
import io.github.wskeei.swipegap.ui.component.OverlayStatusPill
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassColors
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.util.LockRemainingFormatter
import io.github.wskeei.swipegap.util.appInfoMapFlow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val urlLockDeadlineFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.ROOT)

private fun formatLockDeadline(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).format(urlLockDeadlineFormatter)

@Immutable
internal data class UrlRulesTonePalette(
    val redInk: Color,
    val redContainer: Color,
    val redOnContainer: Color,
    val amberInk: Color,
    val amberContainer: Color,
    val amberOnContainer: Color,
    val greenInk: Color,
    val greenContainer: Color,
    val greenOnContainer: Color,
    val indigoInk: Color,
    val indigoContainer: Color,
    val indigoOnContainer: Color,
    val neutralContainer: Color,
    val neutralOnContainer: Color,
    val nestedSurface: Color,
)

@Composable
internal fun rememberUrlRulesTonePalette(): UrlRulesTonePalette {
    val dark = LocalDarkTheme.current
    val cs = MaterialTheme.colorScheme
    return remember(dark, cs.surfaceContainerHighest, cs.surfaceContainerLow, cs.onSurfaceVariant) {
        if (dark) {
            UrlRulesTonePalette(
                redInk = Color(0xFFFCA5A5),
                redContainer = LiquidGlassColors.DarkRedContainer,
                redOnContainer = LiquidGlassColors.DarkOnRedContainer,
                amberInk = Color(0xFFFCD34D),
                amberContainer = Color(0xFF3A280B),
                amberOnContainer = Color(0xFFFDE68A),
                greenInk = Color(0xFF8CE8A3),
                greenContainer = LiquidGlassColors.DarkGreenContainer,
                greenOnContainer = LiquidGlassColors.DarkOnGreenContainer,
                indigoInk = Color(0xFFC7D2FE),
                indigoContainer = LiquidGlassColors.DarkIndigoContainer,
                indigoOnContainer = LiquidGlassColors.DarkOnIndigoContainer,
                neutralContainer = cs.surfaceContainerHighest,
                neutralOnContainer = Color(0xFFD1D5DB),
                nestedSurface = Color(0xFF25252A),
            )
        } else {
            UrlRulesTonePalette(
                redInk = Color(0xFFB91C1C),
                redContainer = LiquidGlassColors.LightRedContainer,
                redOnContainer = LiquidGlassColors.LightOnRedContainer,
                amberInk = Color(0xFF9A5B00),
                amberContainer = Color(0xFFFFF4E0),
                amberOnContainer = Color(0xFF8A4F00),
                greenInk = LiquidGlassColors.LightOnGreenContainer,
                greenContainer = LiquidGlassColors.LightGreenContainer,
                greenOnContainer = LiquidGlassColors.LightOnGreenContainer,
                indigoInk = LiquidGlassColors.LightOnIndigoContainer,
                indigoContainer = LiquidGlassColors.LightIndigoContainer,
                indigoOnContainer = LiquidGlassColors.LightOnIndigoContainer,
                neutralContainer = cs.surfaceContainerHighest,
                neutralOnContainer = Color(0xFF4B4B52),
                nestedSurface = cs.surfaceContainerLow,
            )
        }
    }
}

@Composable
internal fun UrlBlockerHeroCard(
    enabledGroupCount: Int,
    totalGroupCount: Int,
    enabledUrlCount: Int,
    totalUrlCount: Int,
    enabledBrowserCount: Int,
    totalBrowserCount: Int,
    globalLock: UrlBlockerLock?,
    nowEpochMs: Long,
    onOpenBrowsers: () -> Unit,
    onOpenGlobalLock: () -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val tones = rememberUrlRulesTonePalette()
    val density = LocalDensity.current
    val activeGlobalLock = globalLock?.takeIf { it.isLocked && it.lockEndTime > nowEpochMs }

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackMetrics = maxWidth < 280.dp || density.fontScale > 1.55f
                if (stackMetrics) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        UrlMetricTile(
                            label = resources.getString(R.string.url_rules_hero_enabled_groups),
                            value = resources.getString(
                                R.string.url_rules_hero_count_of_total,
                                enabledGroupCount,
                                totalGroupCount,
                            ),
                            icon = PerfIcon.Layers,
                            accentContainer = cs.primaryContainer,
                            accentContent = cs.onPrimaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        UrlMetricTile(
                            label = resources.getString(R.string.url_rules_hero_enabled_urls),
                            value = resources.getString(
                                R.string.url_rules_hero_count_of_total,
                                enabledUrlCount,
                                totalUrlCount,
                            ),
                            icon = PerfIcon.Block,
                            accentContainer = tones.indigoContainer,
                            accentContent = tones.indigoOnContainer,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        UrlMetricTile(
                            label = resources.getString(R.string.url_rules_hero_enabled_groups),
                            value = resources.getString(
                                R.string.url_rules_hero_count_of_total,
                                enabledGroupCount,
                                totalGroupCount,
                            ),
                            icon = PerfIcon.Layers,
                            accentContainer = cs.primaryContainer,
                            accentContent = cs.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        UrlMetricTile(
                            label = resources.getString(R.string.url_rules_hero_enabled_urls),
                            value = resources.getString(
                                R.string.url_rules_hero_count_of_total,
                                enabledUrlCount,
                                totalUrlCount,
                            ),
                            icon = PerfIcon.Block,
                            accentContainer = tones.indigoContainer,
                            accentContent = tones.indigoOnContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Text(
                text = resources.getString(R.string.url_rules_hero_schedule_note),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )

            // Global lock status & countdown capsule
            if (activeGlobalLock != null) {
                val remainingStr = LockRemainingFormatter.formatRemaining(
                    (activeGlobalLock.lockEndTime - nowEpochMs).coerceAtLeast(0L),
                )
                val deadlineStr = formatLockDeadline(activeGlobalLock.lockEndTime)
                val lockShape = RoundedCornerShape(14.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(lockShape)
                        .background(tones.redContainer)
                        .border(
                            width = 0.75.dp,
                            color = tones.redInk.copy(alpha = 0.30f),
                            shape = lockShape,
                        )
                        .clickable(
                            role = Role.Button,
                            onClickLabel = resources.getString(R.string.i18n_pages_extend_global_lock),
                            onClick = onOpenGlobalLock,
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(tones.redInk.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Lock,
                            tint = tones.redInk,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = resources.getString(R.string.i18n_pages_global_lock_active),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = tones.redOnContainer,
                        )
                        Text(
                            text = resources.getString(
                                R.string.url_rules_hero_global_lock_deadline,
                                deadlineStr,
                                remainingStr,
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = tones.redOnContainer,
                        )
                    }
                    Text(
                        text = resources.getString(R.string.url_rules_hero_global_lock_tap_extend),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = tones.redInk,
                    )
                    PerfIcon(
                        imageVector = PerfIcon.KeyboardArrowRight,
                        tint = tones.redInk,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Monitored browsers & unlocked Global Lock capsules
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackCapsules = activeGlobalLock != null || maxWidth < 300.dp || density.fontScale > 1.35f
                if (stackCapsules) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HeroEntryCapsule(
                            icon = PerfIcon.Apps,
                            iconContainer = cs.primaryContainer,
                            iconTint = cs.onPrimaryContainer,
                            title = resources.getString(R.string.url_rules_hero_browsers_entry),
                            subtitle = resources.getString(
                                R.string.url_rules_hero_browsers_count,
                                enabledBrowserCount,
                                totalBrowserCount,
                            ),
                            onClickLabel = resources.getString(R.string.i18n_pages_browser_compatibility),
                            onClick = onOpenBrowsers,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (activeGlobalLock == null) {
                            HeroEntryCapsule(
                                icon = PerfIcon.Lock,
                                iconContainer = tones.neutralContainer,
                                iconTint = tones.neutralOnContainer,
                                title = resources.getString(R.string.i18n_pages_global_lock),
                                subtitle = resources.getString(R.string.url_rules_hero_global_lock_unlocked),
                                onClickLabel = resources.getString(R.string.i18n_pages_global_lock),
                                onClick = onOpenGlobalLock,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HeroEntryCapsule(
                            icon = PerfIcon.Apps,
                            iconContainer = cs.primaryContainer,
                            iconTint = cs.onPrimaryContainer,
                            title = resources.getString(R.string.url_rules_hero_browsers_entry),
                            subtitle = resources.getString(
                                R.string.url_rules_hero_browsers_count,
                                enabledBrowserCount,
                                totalBrowserCount,
                            ),
                            onClickLabel = resources.getString(R.string.i18n_pages_browser_compatibility),
                            onClick = onOpenBrowsers,
                            modifier = Modifier.weight(1f),
                        )
                        HeroEntryCapsule(
                            icon = PerfIcon.Lock,
                            iconContainer = tones.neutralContainer,
                            iconTint = tones.neutralOnContainer,
                            title = resources.getString(R.string.i18n_pages_global_lock),
                            subtitle = resources.getString(R.string.url_rules_hero_global_lock_unlocked),
                            onClickLabel = resources.getString(R.string.i18n_pages_global_lock),
                            onClick = onOpenGlobalLock,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Auto re-enable notice strip
            LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Autorenew,
                    tint = cs.primary,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(16.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = resources.getString(R.string.i18n_pages_automatic_re_enabling_is_always_on),
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = resources.getString(R.string.i18n_pages_interval_0_240_minutes_you_can),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroEntryCapsule(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconContainer: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClickLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val tones = rememberUrlRulesTonePalette()
    val glassPalette = LocalLiquidGlassPalette.current
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(tones.nestedSurface)
            .border(0.5.dp, glassPalette.cardHairlineBorder, shape)
            .clickable(
                role = Role.Button,
                onClickLabel = onClickLabel,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconContainer),
            contentAlignment = Alignment.Center,
        ) {
            PerfIcon(
                imageVector = icon,
                tint = iconTint,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            tint = cs.onSurfaceVariant,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun UrlMetricTile(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentContainer: Color,
    accentContent: Color,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val tones = rememberUrlRulesTonePalette()
    val glassPalette = LocalLiquidGlassPalette.current
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(tones.nestedSurface)
            .border(0.5.dp, glassPalette.cardHairlineBorder, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(accentContainer),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = icon,
                    tint = accentContent,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = cs.onSurface,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UrlBlockerEmptyCard(
    onAddUrl: () -> Unit,
    onCreateGroup: () -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Block,
                    tint = cs.onPrimaryContainer,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                )
            }
            Text(
                text = resources.getString(R.string.url_rules_empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = resources.getString(R.string.url_rules_empty_desc),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(2.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiquidGlassButton(
                    onClick = onAddUrl,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(resources.getString(R.string.url_rules_empty_add_url))
                }
                LiquidGlassTonalButton(
                    onClick = onCreateGroup,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.FormatListBulleted,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(resources.getString(R.string.url_rules_empty_bulk_group))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UrlGroupCard(
    group: UrlRuleGroup,
    rules: List<UrlTimeRule>,
    urlRules: List<UrlBlockRule>,
    expanded: Boolean,
    nowEpochMs: Long,
    onToggleExpanded: () -> Unit,
    onAddOwnTime: (UrlBlockRule) -> Unit,
    access: UrlEditPolicy,
    onToggleEnabled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit,
    onAddTimeRule: () -> Unit,
    onTimeRuleEdit: (UrlTimeRule) -> Unit,
    onTimeRuleDelete: (UrlTimeRule) -> Unit,
    onTimeRuleLock: (UrlTimeRule) -> Unit,
    onAddUrlRule: () -> Unit,
    onEditUrlRule: (UrlBlockRule) -> Unit,
    onDeleteUrlRule: (UrlBlockRule) -> Unit,
    onLockUrlRule: (UrlBlockRule) -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val tones = rememberUrlRulesTonePalette()
    val glassPalette = LocalLiquidGlassPalette.current
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val canEditGroup = access.canSaveGroup(group)
    val groupLockedDirect = group.isLocked && group.lockEndTime > nowEpochMs
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = LiquidGlassMotion.snappySpring(reduceMotion),
        label = "url_group_chevron",
    )

    val enabledGroupTimes = remember(rules) { rules.filter { it.enabled } }
    val disabledGroupTimesCount = rules.size - enabledGroupTimes.size
    val enabledChildCount = remember(urlRules) { urlRules.count { it.enabled } }

    var rulesWithEnabledOwn = 0
    var rulesWithOnlyDisabledOwn = 0
    urlRules.forEach { child ->
        val own = access.timesFor(UrlTimeRule.TARGET_TYPE_RULE, child.id)
        if (own.isNotEmpty()) {
            if (own.any { it.enabled }) rulesWithEnabledOwn++ else rulesWithOnlyDisabledOwn++
        }
    }

    val groupScheduleSummary = when {
        rules.isEmpty() -> pageResources.getString(R.string.url_rules_group_schedule_default_all_day)
        enabledGroupTimes.isEmpty() -> pageResources.getString(
            R.string.url_rules_group_schedule_all_disabled,
            disabledGroupTimesCount,
        )
        enabledGroupTimes.size == 1 -> {
            val single = enabledGroupTimes.first()
            val base = pageResources.getString(
                if (single.isAllowMode) R.string.url_rules_group_schedule_single_allow
                else R.string.url_rules_group_schedule_single_block,
                single.formatTimeRange(),
            )
            if (disabledGroupTimesCount > 0) {
                pageResources.getString(
                    R.string.url_rules_group_schedule_extra_disabled,
                    base,
                    disabledGroupTimesCount,
                )
            } else {
                base
            }
        }
        else -> {
            val base = pageResources.getString(
                R.string.url_rules_group_schedule_multi,
                enabledGroupTimes.size,
            )
            if (disabledGroupTimesCount > 0) {
                pageResources.getString(
                    R.string.url_rules_group_schedule_extra_disabled,
                    base,
                    disabledGroupTimesCount,
                )
            } else {
                base
            }
        }
    }

    val groupScheduleColors = when {
        rules.isEmpty() -> cs.primaryContainer to cs.onPrimaryContainer
        enabledGroupTimes.isEmpty() -> tones.amberContainer to tones.amberOnContainer
        enabledGroupTimes.size == 1 && enabledGroupTimes.first().isAllowMode ->
            tones.greenContainer to tones.greenOnContainer
        else -> tones.indigoContainer to tones.indigoOnContainer
    }

    val expandStateDesc = pageResources.getString(
        if (expanded) R.string.url_rules_state_expanded else R.string.url_rules_state_collapsed,
    )
    val expandClickLabel = pageResources.getString(
        if (expanded) R.string.url_rules_collapse_group else R.string.url_rules_expand_group,
    )

    LiquidGlassGroupedCard {
        Column(modifier = Modifier.padding(16.dp)) {
            // Collapsible header row
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .semantics { stateDescription = expandStateDesc }
                        .clickable(
                            role = Role.Button,
                            onClickLabel = expandClickLabel,
                            onClick = onToggleExpanded,
                        )
                        .padding(end = 8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (group.enabled) cs.primaryContainer else tones.neutralContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Layers,
                            tint = if (group.enabled) cs.onPrimaryContainer else tones.neutralOnContainer,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = group.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (group.enabled) cs.onSurface else cs.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                tint = cs.onSurfaceVariant,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer { rotationZ = chevronRotation },
                            )
                        }

                        // Collapsed summary pills
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (groupLockedDirect) {
                                OverlayStatusPill(
                                    text = pageResources.getString(
                                        R.string.i18n_pages_locked_until,
                                        formatLockDeadline(group.lockEndTime),
                                    ),
                                    containerColor = tones.redContainer,
                                    contentColor = tones.redOnContainer,
                                    leadingIcon = PerfIcon.Lock,
                                    maxLines = 2,
                                )
                            } else if (!canEditGroup) {
                                OverlayStatusPill(
                                    text = pageResources.getString(R.string.url_rules_protected_badge),
                                    containerColor = tones.redContainer,
                                    contentColor = tones.redOnContainer,
                                    leadingIcon = PerfIcon.Lock,
                                )
                            }

                            OverlayStatusPill(
                                text = if (urlRules.isNotEmpty() && enabledChildCount < urlRules.size) {
                                    pageResources.getString(
                                        R.string.url_rules_group_url_enabled_count,
                                        enabledChildCount,
                                        urlRules.size,
                                    )
                                } else {
                                    pageResources.getString(
                                        R.string.url_rules_group_url_count,
                                        urlRules.size,
                                    )
                                },
                                containerColor = tones.neutralContainer,
                                contentColor = tones.neutralOnContainer,
                            )

                            OverlayStatusPill(
                                text = groupScheduleSummary,
                                containerColor = groupScheduleColors.first,
                                contentColor = groupScheduleColors.second,
                                leadingIcon = PerfIcon.Schedule,
                                maxLines = 2,
                            )

                            if (urlRules.isNotEmpty()) {
                                val (ownSummary, ownColors) = when {
                                    rulesWithEnabledOwn > 0 && rulesWithOnlyDisabledOwn > 0 ->
                                        pageResources.getString(
                                            R.string.url_rules_group_own_mixed,
                                            rulesWithEnabledOwn,
                                            rulesWithOnlyDisabledOwn,
                                        ) to (tones.amberContainer to tones.amberOnContainer)
                                    rulesWithEnabledOwn > 0 ->
                                        pageResources.getString(
                                            R.string.url_rules_group_own_active_only,
                                            rulesWithEnabledOwn,
                                        ) to (tones.indigoContainer to tones.indigoOnContainer)
                                    rulesWithOnlyDisabledOwn > 0 ->
                                        pageResources.getString(
                                            R.string.url_rules_group_own_disabled_only,
                                            rulesWithOnlyDisabledOwn,
                                        ) to (tones.amberContainer to tones.amberOnContainer)
                                    else ->
                                        pageResources.getString(R.string.url_rules_group_all_follow) to
                                            (tones.neutralContainer to tones.neutralOnContainer)
                                }
                                OverlayStatusPill(
                                    text = ownSummary,
                                    containerColor = ownColors.first,
                                    contentColor = ownColors.second,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }

                PerfSwitch(
                    checked = group.enabled,
                    onCheckedChange = { onToggleEnabled() },
                    enabled = canEditGroup,
                    colors = blockerSwitchColors(),
                )
            }

            if (!group.enabled) {
                Spacer(modifier = Modifier.height(10.dp))
                OverlayMessageBanner(
                    text = pageResources.getString(R.string.url_rules_group_disabled_banner),
                    containerColor = tones.amberContainer,
                    contentColor = tones.amberOnContainer,
                    leadingIcon = PerfIcon.Info,
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = LiquidGlassMotion.gentleSpring(reduceMotion),
                ) + fadeIn(animationSpec = LiquidGlassMotion.pageFadeSpec(reduceMotion)),
                exit = shrinkVertically(
                    animationSpec = LiquidGlassMotion.gentleSpring(reduceMotion),
                ) + fadeOut(animationSpec = LiquidGlassMotion.pageFadeSpec(reduceMotion)),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Group schedules section
                    Spacer(modifier = Modifier.height(12.dp))
                    LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = pageResources.getString(R.string.url_rules_group_list),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurfaceVariant,
                        )
                        if (access.canSaveTime(null, UrlTimeRule.TARGET_TYPE_GROUP, group.id)) {
                            TextButton(
                                onClick = onAddTimeRule,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                PerfIcon(PerfIcon.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(pageResources.getString(R.string.i18n_pages_time))
                            }
                        }
                    }

                    if (rules.isEmpty()) {
                        Text(
                            text = pageResources.getString(R.string.url_rules_group_no_schedule),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
                        )
                    } else {
                        val panelShape = RoundedCornerShape(14.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(panelShape)
                                .background(tones.nestedSurface)
                                .border(0.5.dp, glassPalette.cardHairlineBorder, panelShape)
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            rules.forEachIndexed { idx, rule ->
                                key(rule.id) {
                                    TimeRuleRow(
                                        canLock = access.canLock(rule),
                                        canDelete = access.canSaveTime(rule, rule.targetType, rule.targetId),
                                        rule = rule,
                                        nowEpochMs = nowEpochMs,
                                        onEdit = { onTimeRuleEdit(rule) },
                                        onDelete = { onTimeRuleDelete(rule) },
                                        onLock = { onTimeRuleLock(rule) },
                                    )
                                    if (idx != rules.lastIndex) {
                                        LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                                    }
                                }
                            }
                        }
                    }

                    // URLs inside the group
                    Spacer(modifier = Modifier.height(12.dp))
                    LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_urls, urlRules.size.toString()),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurfaceVariant,
                        )
                        if (access.canSaveRule(null, group.id)) {
                            TextButton(
                                onClick = onAddUrlRule,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                PerfIcon(PerfIcon.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(pageResources.getString(R.string.i18n_pages_url))
                            }
                        }
                    }

                    if (urlRules.isEmpty()) {
                        Text(
                            text = pageResources.getString(R.string.url_rules_group_no_urls),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            urlRules.forEach { urlRule ->
                                key(urlRule.id) {
                                    val own = access.timesFor(UrlTimeRule.TARGET_TYPE_RULE, urlRule.id)
                                    val childShape = RoundedCornerShape(14.dp)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(childShape)
                                            .background(tones.nestedSurface)
                                            .border(0.5.dp, glassPalette.cardHairlineBorder, childShape)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        UrlInGroupRow(
                                            canLock = access.canLock(urlRule),
                                            canDelete = access.canSaveRule(urlRule, urlRule.groupId),
                                            groupEnabled = group.enabled,
                                            nowEpochMs = nowEpochMs,
                                            rule = urlRule,
                                            onEdit = { onEditUrlRule(urlRule) },
                                            onDelete = { onDeleteUrlRule(urlRule) },
                                            onLock = { onLockUrlRule(urlRule) },
                                        )

                                        val ownHintText = when {
                                            own.isEmpty() -> pageResources.getString(R.string.url_rules_follow)
                                            own.none { it.enabled } -> pageResources.getString(R.string.url_rules_own_all_disabled)
                                            else -> pageResources.getString(R.string.url_rules_union)
                                        }
                                        Text(
                                            text = ownHintText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (own.isNotEmpty() && own.none { it.enabled }) {
                                                tones.amberInk
                                            } else {
                                                cs.onSurfaceVariant
                                            },
                                        )

                                        if (own.isNotEmpty()) {
                                            LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                                            own.forEachIndexed { idx, time ->
                                                key(time.id) {
                                                    TimeRuleRow(
                                                        canLock = access.canLock(time),
                                                        canDelete = access.canSaveTime(time, time.targetType, time.targetId),
                                                        rule = time,
                                                        nowEpochMs = nowEpochMs,
                                                        onEdit = { onTimeRuleEdit(time) },
                                                        onDelete = { onTimeRuleDelete(time) },
                                                        onLock = { onTimeRuleLock(time) },
                                                    )
                                                    if (idx != own.lastIndex) {
                                                        LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                                                    }
                                                }
                                            }
                                        }

                                        if (access.canSaveTime(null, UrlTimeRule.TARGET_TYPE_RULE, urlRule.id)) {
                                            FlowRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.Start,
                                            ) {
                                                TextButton(
                                                    onClick = { onAddOwnTime(urlRule) },
                                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                                ) {
                                                    PerfIcon(
                                                        imageVector = PerfIcon.Add,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(pageResources.getString(R.string.url_rules_own))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Group action bar
                    Spacer(modifier = Modifier.height(12.dp))
                    LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                    Spacer(modifier = Modifier.height(6.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TextButton(
                            onClick = onEdit,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            PerfIcon(
                                imageVector = if (canEditGroup) PerfIcon.Edit else PerfIcon.Info,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                pageResources.getString(
                                    if (canEditGroup) R.string.i18n_pages_edit else R.string.url_rules_view_details,
                                ),
                            )
                        }

                        TextButton(
                            onClick = onLock,
                            enabled = access.canLock(group),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.Lock,
                                contentDescription = null,
                                tint = if (groupLockedDirect) tones.redInk else cs.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = pageResources.getString(
                                    if (groupLockedDirect) R.string.i18n_pages_extend_lock
                                    else R.string.i18n_pages_lock,
                                ),
                                color = if (groupLockedDirect) tones.redInk else Color.Unspecified,
                            )
                        }

                        if (canEditGroup) {
                            TextButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                PerfIcon(
                                    imageVector = PerfIcon.Delete,
                                    contentDescription = null,
                                    tint = tones.redInk,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_delete),
                                    color = tones.redInk,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_delete_rule_group)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_the_rule_group_and_all, group.name)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
                    showDeleteConfirm = false
                }) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_delete),
                        color = tones.redInk,
                    )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UrlItemCard(
    rule: UrlBlockRule,
    timeRules: List<UrlTimeRule>,
    nowEpochMs: Long,
    access: UrlEditPolicy,
    onToggleEnabled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit,
    onAddTimeRule: () -> Unit,
    onTimeRuleEdit: (UrlTimeRule) -> Unit,
    onTimeRuleDelete: (UrlTimeRule) -> Unit,
    onTimeRuleLock: (UrlTimeRule) -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val tones = rememberUrlRulesTonePalette()
    val glassPalette = LocalLiquidGlassPalette.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val canEditRule = access.canSaveRule(rule, rule.groupId)
    val ruleLockedDirect = rule.isLocked && rule.lockEndTime > nowEpochMs
    val enabledTimes = remember(timeRules) { timeRules.filter { it.enabled } }
    val showPatternSubtitle = rule.name.isNotBlank() && rule.name.trim() != rule.pattern.trim()

    LiquidGlassGroupedCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = pageResources.getString(
                                if (canEditRule) R.string.i18n_pages_edit_rule else R.string.i18n_pages_view_rule_locked,
                            ),
                            onClick = onEdit,
                        )
                        .padding(end = 8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (rule.enabled) tones.indigoContainer else tones.neutralContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Block,
                            tint = if (rule.enabled) tones.indigoOnContainer else tones.neutralOnContainer,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = rule.name.ifBlank { rule.pattern },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (rule.enabled) cs.onSurface else cs.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (showPatternSubtitle) {
                            Text(
                                text = rule.pattern,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OverlayStatusPill(
                                text = pageResources.getString(
                                    if (rule.matchType == UrlBlockRule.MATCH_TYPE_PREFIX) R.string.i18n_pages_prefix
                                    else R.string.i18n_pages_domain,
                                ),
                                containerColor = tones.neutralContainer,
                                contentColor = tones.neutralOnContainer,
                            )

                            val (scheduleLabel, scheduleColors) = when {
                                timeRules.isEmpty() ->
                                    pageResources.getString(R.string.url_rules_all_day_badge) to
                                        (cs.primaryContainer to cs.onPrimaryContainer)
                                enabledTimes.isEmpty() ->
                                    pageResources.getString(
                                        R.string.url_rules_schedules_disabled_badge,
                                        timeRules.size,
                                    ) to (tones.amberContainer to tones.amberOnContainer)
                                else ->
                                    pageResources.getString(
                                        R.string.url_rules_schedules_enabled_badge,
                                        enabledTimes.size,
                                    ) to (tones.indigoContainer to tones.indigoOnContainer)
                            }
                            OverlayStatusPill(
                                text = scheduleLabel,
                                containerColor = scheduleColors.first,
                                contentColor = scheduleColors.second,
                                leadingIcon = PerfIcon.Schedule,
                                maxLines = 2,
                            )

                            if (ruleLockedDirect) {
                                OverlayStatusPill(
                                    text = pageResources.getString(
                                        R.string.i18n_pages_locked_until,
                                        formatLockDeadline(rule.lockEndTime),
                                    ),
                                    containerColor = tones.redContainer,
                                    contentColor = tones.redOnContainer,
                                    leadingIcon = PerfIcon.Lock,
                                    maxLines = 2,
                                )
                            } else if (!canEditRule) {
                                OverlayStatusPill(
                                    text = pageResources.getString(R.string.url_rules_protected_badge),
                                    containerColor = tones.redContainer,
                                    contentColor = tones.redOnContainer,
                                    leadingIcon = PerfIcon.Lock,
                                )
                            }
                        }
                    }
                }

                PerfSwitch(
                    checked = rule.enabled,
                    onCheckedChange = { onToggleEnabled() },
                    enabled = canEditRule,
                    colors = blockerSwitchColors(),
                )
            }

            if (enabledTimes.isEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = pageResources.getString(
                        if (timeRules.isEmpty()) R.string.url_rules_all_day
                        else R.string.url_rules_all_disabled_fallback,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (timeRules.isNotEmpty()) tones.amberInk else cs.onSurfaceVariant,
                )
            }

            if (timeRules.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = pageResources.getString(R.string.url_rules_own_list),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))

                val panelShape = RoundedCornerShape(14.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(panelShape)
                        .background(tones.nestedSurface)
                        .border(0.5.dp, glassPalette.cardHairlineBorder, panelShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    timeRules.forEachIndexed { idx, tr ->
                        key(tr.id) {
                            TimeRuleRow(
                                canLock = access.canLock(tr),
                                canDelete = access.canSaveTime(tr, tr.targetType, tr.targetId),
                                rule = tr,
                                nowEpochMs = nowEpochMs,
                                onEdit = { onTimeRuleEdit(tr) },
                                onDelete = { onTimeRuleDelete(tr) },
                                onLock = { onTimeRuleLock(tr) },
                            )
                            if (idx != timeRules.lastIndex) {
                                LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
            Spacer(modifier = Modifier.height(6.dp))

            FlowRow(
                horizontalArrangement = Arrangement.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (access.canSaveTime(null, UrlTimeRule.TARGET_TYPE_RULE, rule.id)) {
                    TextButton(
                        onClick = onAddTimeRule,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        PerfIcon(PerfIcon.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_time_rules_8102e4))
                    }
                }

                TextButton(
                    onClick = onLock,
                    enabled = access.canLock(rule),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Lock,
                        contentDescription = null,
                        tint = if (ruleLockedDirect) tones.redInk else cs.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = pageResources.getString(
                            if (ruleLockedDirect) R.string.i18n_pages_extend_lock
                            else R.string.i18n_pages_lock,
                        ),
                        color = if (ruleLockedDirect) tones.redInk else Color.Unspecified,
                    )
                }

                if (canEditRule) {
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Delete,
                            contentDescription = null,
                            tint = tones.redInk,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_delete),
                            color = tones.redInk,
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_delete_rule)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_this_rule)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
                    showDeleteConfirm = false
                }) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_delete),
                        color = tones.redInk,
                    )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UrlInGroupRow(
    canLock: Boolean,
    canDelete: Boolean,
    groupEnabled: Boolean,
    nowEpochMs: Long,
    rule: UrlBlockRule,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val tones = rememberUrlRulesTonePalette()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val ruleLockedDirect = rule.isLocked && rule.lockEndTime > nowEpochMs
    val showPatternSubtitle = rule.name.isNotBlank() && rule.name.trim() != rule.pattern.trim()

    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    role = Role.Button,
                    onClickLabel = pageResources.getString(
                        if (canDelete) R.string.i18n_pages_edit_rule else R.string.i18n_pages_view_rule_locked,
                    ),
                    onClick = onEdit,
                )
                .padding(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = rule.name.ifBlank { rule.pattern },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (rule.enabled && groupEnabled) cs.onSurface else cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (showPatternSubtitle) {
                Text(
                    text = rule.pattern,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OverlayStatusPill(
                    text = pageResources.getString(
                        if (rule.matchType == UrlBlockRule.MATCH_TYPE_PREFIX) R.string.i18n_pages_prefix
                        else R.string.i18n_pages_domain,
                    ),
                    containerColor = tones.neutralContainer,
                    contentColor = tones.neutralOnContainer,
                )

                val (statusLabel, statusColors) = when {
                    !rule.enabled -> pageResources.getString(R.string.url_rules_disabled) to
                        (tones.neutralContainer to tones.neutralOnContainer)
                    !groupEnabled -> pageResources.getString(R.string.url_rules_enabled_group_off) to
                        (tones.amberContainer to tones.amberOnContainer)
                    else -> pageResources.getString(R.string.url_rules_enabled) to
                        (tones.greenContainer to tones.greenOnContainer)
                }
                OverlayStatusPill(
                    text = statusLabel,
                    containerColor = statusColors.first,
                    contentColor = statusColors.second,
                )

                if (ruleLockedDirect) {
                    OverlayStatusPill(
                        text = pageResources.getString(
                            R.string.i18n_pages_locked_until,
                            formatLockDeadline(rule.lockEndTime),
                        ),
                        containerColor = tones.redContainer,
                        contentColor = tones.redOnContainer,
                        leadingIcon = PerfIcon.Lock,
                        maxLines = 2,
                    )
                } else if (!canDelete) {
                    OverlayStatusPill(
                        text = pageResources.getString(R.string.url_rules_read_only),
                        containerColor = tones.redContainer,
                        contentColor = tones.redOnContainer,
                        leadingIcon = PerfIcon.Lock,
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (canLock || ruleLockedDirect) {
                IconButton(
                    onClick = onLock,
                    enabled = canLock,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Lock,
                        contentDescription = pageResources.getString(
                            if (ruleLockedDirect) R.string.i18n_pages_extend_lock else R.string.i18n_pages_lock,
                        ),
                        tint = if (ruleLockedDirect) tones.redInk else cs.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (canDelete) {
                IconButton(onClick = { showDeleteConfirm = true }) {
                    PerfIcon(
                        imageVector = PerfIcon.Delete,
                        contentDescription = pageResources.getString(R.string.i18n_pages_delete_from_group),
                        tint = tones.redInk,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_remove_rule)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_the_rule_862920, rule.pattern)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
                    showDeleteConfirm = false
                }) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_delete),
                        color = tones.redInk,
                    )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeRuleRow(
    canLock: Boolean,
    canDelete: Boolean,
    rule: UrlTimeRule,
    nowEpochMs: Long,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val tones = rememberUrlRulesTonePalette()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val timeLockedDirect = rule.isLocked && rule.lockEndTime > nowEpochMs

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    role = Role.Button,
                    onClickLabel = pageResources.getString(
                        if (canDelete) R.string.i18n_pages_edit_time_rule
                        else R.string.i18n_pages_view_time_rule_locked,
                    ),
                    onClick = onEdit,
                )
                .padding(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = rule.formatTimeRange(),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = if (rule.enabled) cs.onSurface else cs.onSurfaceVariant,
            )
            Text(
                text = rule.formatDaysOfWeek(),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OverlayStatusPill(
                    text = pageResources.getString(
                        if (rule.isAllowMode) R.string.i18n_pages_allowed_time_window_78bb3a
                        else R.string.i18n_pages_blocked_time_window,
                    ),
                    containerColor = if (rule.isAllowMode) tones.greenContainer else tones.indigoContainer,
                    contentColor = if (rule.isAllowMode) tones.greenOnContainer else tones.indigoOnContainer,
                    leadingIcon = if (rule.isAllowMode) PerfIcon.Check else PerfIcon.Block,
                )

                OverlayStatusPill(
                    text = pageResources.getString(
                        if (rule.enabled) R.string.url_rules_enabled else R.string.url_rules_disabled,
                    ),
                    containerColor = if (rule.enabled) tones.greenContainer else tones.neutralContainer,
                    contentColor = if (rule.enabled) tones.greenOnContainer else tones.neutralOnContainer,
                )

                if (timeLockedDirect) {
                    OverlayStatusPill(
                        text = pageResources.getString(
                            R.string.i18n_pages_locked_until,
                            formatLockDeadline(rule.lockEndTime),
                        ),
                        containerColor = tones.redContainer,
                        contentColor = tones.redOnContainer,
                        leadingIcon = PerfIcon.Lock,
                        maxLines = 2,
                    )
                } else if (!canDelete) {
                    OverlayStatusPill(
                        text = pageResources.getString(R.string.url_rules_read_only),
                        containerColor = tones.redContainer,
                        contentColor = tones.redOnContainer,
                        leadingIcon = PerfIcon.Lock,
                    )
                }
            }
        }

        IconButton(onClick = onLock, enabled = canLock) {
            PerfIcon(
                imageVector = PerfIcon.Lock,
                contentDescription = pageResources.getString(
                    if (timeLockedDirect) R.string.i18n_pages_extend_lock else R.string.i18n_pages_lock,
                ),
                tint = if (timeLockedDirect) tones.redInk else cs.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }

        if (canDelete) {
            IconButton(onClick = { showDeleteConfirm = true }) {
                PerfIcon(
                    imageVector = PerfIcon.Delete,
                    contentDescription = pageResources.getString(R.string.i18n_pages_delete),
                    tint = tones.redInk,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }

    if (showDeleteConfirm) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_delete_time_rule)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_this_time_rule)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
                    showDeleteConfirm = false
                }) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_delete),
                        color = tones.redInk,
                    )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UrlGroupEditorSheet(
    vm: UrlBlockVm,
    sourceError: UrlEditError?,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val isLocked = sourceError != null
    val pageResources = LocalResources.current
    val tones = rememberUrlRulesTonePalette()
    val batch = remember(vm.groupQuickUrls) { UrlBatchDraft(vm.groupQuickUrls) }

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (vm.editingGroup != null) {
                        if (sourceError == UrlEditError.LOCKED) {
                            pageResources.getString(R.string.i18n_pages_view_rule_group_locked)
                        } else {
                            pageResources.getString(R.string.i18n_pages_edit_rule_group)
                        }
                    } else {
                        pageResources.getString(R.string.i18n_pages_add_rule_group)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (sourceError == UrlEditError.LOCKED) {
                    OverlayStatusPill(
                        text = pageResources.getString(R.string.url_rules_read_only),
                        containerColor = tones.redContainer,
                        contentColor = tones.redOnContainer,
                        leadingIcon = PerfIcon.Lock,
                    )
                }
            }

            LiquidGlassTextField(
                value = vm.groupName,
                onValueChange = {
                    vm.groupName = it
                    vm.clearSaveError()
                },
                label = { Text(pageResources.getString(R.string.i18n_pages_rule_group_name)) },
                placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_video_sites)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = vm.saveError == UrlEditError.MISSING_GROUP_NAME,
                enabled = !isLocked && !vm.saving,
            )

            LiquidGlassTextField(
                value = vm.groupQuickUrls,
                onValueChange = {
                    vm.groupQuickUrls = it
                    vm.clearSaveError()
                },
                label = { Text(pageResources.getString(R.string.i18n_pages_add_urls_in_bulk_optional)) },
                placeholder = { Text(pageResources.getString(R.string.i18n_pages_one_per_line_for_example_nbilibili)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = false,
                minLines = 3,
                maxLines = 6,
                isError = batch.errors.isNotEmpty(),
                enabled = !isLocked && !vm.saving,
            )

            if (batch.errors.isNotEmpty()) {
                val errShape = RoundedCornerShape(14.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(errShape)
                        .background(tones.redContainer)
                        .border(0.75.dp, tones.redInk.copy(alpha = 0.28f), errShape)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.WarningAmber,
                            tint = tones.redInk,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = pageResources.getString(
                                R.string.url_rules_batch_error_summary,
                                batch.errors.size,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = tones.redOnContainer,
                        )
                    }
                    batch.errors.forEach { (line, reason) ->
                        Text(
                            text = pageResources.getString(
                                R.string.url_rules_line,
                                line,
                                pageResources.getString(reason.messageId()),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = tones.redOnContainer,
                        )
                    }
                }
            }

            EditorFeedback(vm, sourceError)

            Spacer(modifier = Modifier.height(4.dp))

            if (!isLocked) {
                LiquidGlassButton(
                    onClick = onSave,
                    enabled = !vm.saving && batch.errors.isEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(
                        pageResources.getString(
                            if (vm.saving) R.string.url_rules_saving else R.string.i18n_pages_save,
                        ),
                    )
                }
            } else {
                LiquidGlassTonalButton(
                    onClick = onDismiss,
                    enabled = !vm.saving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_ok))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun UrlRuleEditorSheet(
    vm: UrlBlockVm,
    allGroups: List<UrlRuleGroup>,
    access: UrlEditPolicy,
    sourceError: UrlEditError?,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val isLocked = sourceError != null
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val tones = rememberUrlRulesTonePalette()
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion

    val original = vm.editingUrlRule
    val patternError = urlPatternError(vm.urlPattern, vm.urlMatchType)
    val destinationError = access.ruleError(original, vm.urlGroupId)
    val timeError = if (original == null && vm.addOwnSchedule) vm.scheduleDraft().error() else null
    val showDomainPathSwitch = !isLocked && vm.urlPattern.isNotEmpty() && patternError == UrlEditError.DOMAIN_PATH

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (original != null) {
                                if (sourceError == UrlEditError.LOCKED) {
                                    pageResources.getString(R.string.i18n_pages_view_rule_locked)
                                } else {
                                    pageResources.getString(R.string.i18n_pages_edit_rule)
                                }
                            } else {
                                pageResources.getString(R.string.i18n_pages_add_rule)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        if (sourceError == UrlEditError.LOCKED) {
                            OverlayStatusPill(
                                text = pageResources.getString(R.string.url_rules_read_only),
                                containerColor = tones.redContainer,
                                contentColor = tones.redOnContainer,
                                leadingIcon = PerfIcon.Lock,
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LiquidGlassTextField(
                            value = vm.urlPattern,
                            onValueChange = {
                                vm.urlPattern = it
                                vm.clearSaveError()
                            },
                            label = { Text(pageResources.getString(R.string.i18n_pages_url_pattern)) },
                            placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_bilibili_com)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            isError = vm.urlPattern.isNotEmpty() && patternError != null,
                            enabled = !isLocked && !vm.saving,
                        )
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_omit_http_enter_a_domain_or),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }

                    // One-tap switch to Prefix mode when domain input includes path/query/fragment
                    if (showDomainPathSwitch) {
                        val calloutShape = RoundedCornerShape(14.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(calloutShape)
                                .background(tones.amberContainer)
                                .border(0.75.dp, tones.amberInk.copy(alpha = 0.30f), calloutShape)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                PerfIcon(
                                    imageVector = PerfIcon.WarningAmber,
                                    tint = tones.amberInk,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp),
                                )
                                Text(
                                    text = pageResources.getString(R.string.url_rules_domain_path),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tones.amberOnContainer,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            LiquidGlassTonalButton(
                                onClick = {
                                    vm.urlMatchType = UrlBlockRule.MATCH_TYPE_PREFIX
                                    vm.clearSaveError()
                                },
                                enabled = !vm.saving,
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                PerfIcon(
                                    imageVector = PerfIcon.Autorenew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(pageResources.getString(R.string.url_rules_switch_to_prefix))
                            }
                        }
                    }

                    LiquidGlassTextField(
                        value = vm.urlName,
                        onValueChange = {
                            vm.urlName = it
                            vm.clearSaveError()
                        },
                        label = { Text(pageResources.getString(R.string.i18n_pages_rule_name_optional)) },
                        placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_bilibili)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !isLocked && !vm.saving,
                    )

                    // Match method
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_match_method),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiquidGlassChip(
                                label = pageResources.getString(R.string.i18n_pages_domain),
                                selected = vm.urlMatchType == UrlBlockRule.MATCH_TYPE_DOMAIN,
                                onClick = {
                                    vm.urlMatchType = UrlBlockRule.MATCH_TYPE_DOMAIN
                                    vm.clearSaveError()
                                },
                                enabled = !isLocked && !vm.saving,
                            )
                            LiquidGlassChip(
                                label = pageResources.getString(R.string.i18n_pages_prefix),
                                selected = vm.urlMatchType == UrlBlockRule.MATCH_TYPE_PREFIX,
                                onClick = {
                                    vm.urlMatchType = UrlBlockRule.MATCH_TYPE_PREFIX
                                    vm.clearSaveError()
                                },
                                enabled = !isLocked && !vm.saving,
                            )
                        }
                    }

                    // Group selector
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_rule_group_8e9d26),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiquidGlassChip(
                                label = pageResources.getString(R.string.i18n_pages_no_group),
                                selected = vm.urlGroupId == 0L,
                                onClick = {
                                    vm.urlGroupId = 0L
                                    vm.clearSaveError()
                                },
                                enabled = !vm.saving && access.canSaveRule(original, 0L),
                            )
                            allGroups.forEach { group ->
                                val groupOpen = access.canSaveRule(null, group.id)
                                LiquidGlassChip(
                                    label = if (groupOpen) group.name
                                    else pageResources.getString(R.string.url_rules_unavailable, group.name),
                                    selected = vm.urlGroupId == group.id,
                                    onClick = {
                                        vm.urlGroupId = group.id
                                        vm.clearSaveError()
                                    },
                                    enabled = !vm.saving && access.canSaveRule(original, group.id),
                                    leadingIcon = if (!groupOpen) {
                                        {
                                            PerfIcon(
                                                imageVector = PerfIcon.Lock,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                )
                            }
                        }
                    }

                    if (!isLocked && destinationError != null) {
                        OverlayMessageBanner(
                            text = pageResources.getString(
                                if (destinationError == UrlEditError.STALE) R.string.url_rules_missing_group
                                else destinationError.messageId(),
                            ),
                            containerColor = tones.redContainer,
                            contentColor = tones.redOnContainer,
                            leadingIcon = PerfIcon.WarningAmber,
                        )
                    }

                    // Separate schedule toggle (create) or move notice (edit)
                    if (original == null) {
                        OverlayInsetPanel(padding = 14.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = pageResources.getString(R.string.url_rules_own),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cs.onSurface,
                                    )
                                    Text(
                                        text = pageResources.getString(
                                            when {
                                                vm.addOwnSchedule && vm.urlGroupId != 0L -> R.string.url_rules_union
                                                vm.addOwnSchedule -> R.string.url_rules_own_standalone_hint
                                                vm.urlGroupId == 0L -> R.string.url_rules_all_day
                                                else -> R.string.url_rules_follow
                                            },
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                                PerfSwitch(
                                    checked = vm.addOwnSchedule,
                                    onCheckedChange = {
                                        vm.addOwnSchedule = it
                                        vm.clearSaveError()
                                    },
                                    enabled = !vm.saving,
                                    colors = blockerSwitchColors(),
                                )
                            }

                            AnimatedVisibility(
                                visible = vm.addOwnSchedule,
                                enter = expandVertically(LiquidGlassMotion.gentleSpring(reduceMotion)) +
                                    fadeIn(LiquidGlassMotion.pageFadeSpec(reduceMotion)),
                                exit = shrinkVertically(LiquidGlassMotion.gentleSpring(reduceMotion)) +
                                    fadeOut(LiquidGlassMotion.pageFadeSpec(reduceMotion)),
                            ) {
                                Column(modifier = Modifier.padding(top = 14.dp)) {
                                    LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)
                                    Spacer(modifier = Modifier.height(14.dp))
                                    ScheduleFields(vm = vm, isLocked = isLocked, timeError = timeError)
                                }
                            }
                        }
                    } else if (original.groupId != vm.urlGroupId) {
                        OverlayMessageBanner(
                            text = pageResources.getString(R.string.url_rules_move),
                            containerColor = tones.amberContainer,
                            contentColor = tones.amberOnContainer,
                            leadingIcon = PerfIcon.Info,
                        )
                    }

                    val feedbackPatternError = patternError?.takeIf {
                        vm.urlPattern.isNotEmpty() && !showDomainPathSwitch
                    }
                    EditorFeedback(vm, sourceError ?: feedbackPatternError ?: timeError)

                    Spacer(modifier = Modifier.height(4.dp))

                    if (!isLocked) {
                        LiquidGlassButton(
                            onClick = onSave,
                            enabled = !vm.saving && timeError == null && patternError == null && destinationError == null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(
                                pageResources.getString(
                                    if (vm.saving) R.string.url_rules_saving else R.string.i18n_pages_save,
                                ),
                            )
                        }
                    } else {
                        LiquidGlassTonalButton(
                            onClick = onDismiss,
                            enabled = !vm.saving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(pageResources.getString(R.string.i18n_pages_ok))
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeRuleEditorSheet(
    vm: UrlBlockVm,
    sourceError: UrlEditError?,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val isLocked = sourceError != null
    val pageResources = LocalResources.current
    val tones = rememberUrlRulesTonePalette()
    var showTemplateDialog by remember { mutableStateOf(false) }
    val timeError = vm.scheduleDraft().error()

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (vm.editingTimeRule != null) {
                                if (sourceError == UrlEditError.LOCKED) {
                                    pageResources.getString(R.string.i18n_pages_view_time_rule_locked)
                                } else {
                                    pageResources.getString(R.string.i18n_pages_edit_time_rule)
                                }
                            } else {
                                pageResources.getString(R.string.i18n_pages_add_time_rule)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        if (sourceError == UrlEditError.LOCKED) {
                            OverlayStatusPill(
                                text = pageResources.getString(R.string.url_rules_read_only),
                                containerColor = tones.redContainer,
                                contentColor = tones.redOnContainer,
                                leadingIcon = PerfIcon.Lock,
                            )
                        }
                    }

                    // Time template bar
                    OverlayInsetPanel(padding = 12.dp) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.Schedule,
                                tint = MaterialTheme.colorScheme.primary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_time_template),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                            )
                            LiquidGlassTonalButton(
                                onClick = { showTemplateDialog = true },
                                enabled = !isLocked && !vm.saving,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text(pageResources.getString(R.string.i18n_pages_choose_template))
                            }
                        }
                    }

                    ScheduleFields(vm = vm, isLocked = isLocked, timeError = timeError)

                    EditorFeedback(vm, sourceError ?: timeError)

                    Spacer(modifier = Modifier.height(4.dp))

                    if (!isLocked) {
                        LiquidGlassButton(
                            onClick = onSave,
                            enabled = !vm.saving && timeError == null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(
                                pageResources.getString(
                                    if (vm.saving) R.string.url_rules_saving else R.string.i18n_pages_save,
                                ),
                            )
                        }
                    } else {
                        LiquidGlassTonalButton(
                            onClick = onDismiss,
                            enabled = !vm.saving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(pageResources.getString(R.string.i18n_pages_ok))
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }

    if (showTemplateDialog) {
        TemplatePickerDialog(
            onDismiss = { showTemplateDialog = false },
            onSelect = { template ->
                vm.applyTimeTemplate(template)
                vm.clearSaveError()
                showTemplateDialog = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserListSheet(
    locked: Boolean,
    browsers: List<BrowserConfig>,
    onDismiss: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (BrowserConfig) -> Unit,
    onDelete: (BrowserConfig) -> Unit,
    onToggle: (BrowserConfig) -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val tones = rememberUrlRulesTonePalette()
    val enabledCount = remember(browsers) { browsers.count { it.enabled } }

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_browser_compatibility),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = pageResources.getString(
                            R.string.url_rules_hero_browsers_count,
                            enabledCount,
                            browsers.size,
                        ),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                    )
                }
                LiquidGlassTonalButton(
                    onClick = onAdd,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(pageResources.getString(R.string.i18n_pages_add))
                }
            }

            if (locked) {
                OverlayMessageBanner(
                    text = pageResources.getString(R.string.url_rules_browsers_locked_notice),
                    containerColor = tones.redContainer,
                    contentColor = tones.redOnContainer,
                    leadingIcon = PerfIcon.Lock,
                )
            }

            if (browsers.isEmpty()) {
                Text(
                    text = pageResources.getString(R.string.url_rules_browser_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(browsers, key = { it.packageName }) { browser ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .clickable(enabled = !locked) { onEdit(browser) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AppIcon(
                                appId = browser.packageName,
                                modifier = Modifier.size(36.dp),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = browser.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (browser.isBuiltin) {
                                        OverlayStatusPill(
                                            text = pageResources.getString(R.string.i18n_pages_built_in),
                                            containerColor = tones.indigoContainer,
                                            contentColor = tones.indigoOnContainer,
                                        )
                                    }
                                }
                                Text(
                                    text = browser.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            if (!locked && !browser.isBuiltin) {
                                IconButton(onClick = { onDelete(browser) }) {
                                    PerfIcon(
                                        imageVector = PerfIcon.Delete,
                                        contentDescription = pageResources.getString(R.string.i18n_pages_delete),
                                        tint = tones.redInk,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            PerfSwitch(
                                checked = browser.enabled,
                                enabled = !locked,
                                onCheckedChange = { onToggle(browser) },
                                colors = blockerSwitchColors(),
                            )
                        }
                        LiquidGlassInsetDivider(startIndent = 46.dp, endIndent = 0.dp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrowserEditSheet(
    vm: UrlBlockVm,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val isEditing = vm.editingBrowser != null
    val isBuiltin = vm.editingBrowser?.isBuiltin == true
    var showAppPicker by remember { mutableStateOf(false) }

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (isEditing) {
                    pageResources.getString(R.string.i18n_pages_edit_browser)
                } else {
                    pageResources.getString(R.string.i18n_pages_add_browser)
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            LiquidGlassTextField(
                value = vm.browserName,
                onValueChange = {
                    vm.browserName = it
                    vm.clearSaveError()
                },
                label = { Text(pageResources.getString(R.string.i18n_pages_browser_name)) },
                placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_chrome)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !vm.saving,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LiquidGlassTextField(
                    value = vm.browserPackageName,
                    onValueChange = {
                        if (!isBuiltin) {
                            vm.browserPackageName = it
                            vm.clearSaveError()
                        }
                    },
                    label = { Text(pageResources.getString(R.string.i18n_pages_package_name_a49504)) },
                    placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_com_android_chrome)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = vm.saveError == UrlEditError.DUPLICATE_PACKAGE ||
                        (vm.saveError == UrlEditError.MISSING_BROWSER_FIELDS && vm.browserPackageName.isBlank()),
                    enabled = !vm.saving && !isBuiltin,
                )
                if (!isBuiltin) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        LiquidGlassTonalButton(
                            enabled = !vm.saving,
                            onClick = { showAppPicker = true },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.Apps,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(pageResources.getString(R.string.i18n_pages_choose_app))
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LiquidGlassTextField(
                    value = vm.browserUrlBarId,
                    onValueChange = {
                        vm.browserUrlBarId = it
                        vm.clearSaveError()
                    },
                    label = { Text(pageResources.getString(R.string.i18n_pages_address_bar_node_id)) },
                    placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_com_android_chrome_id)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = vm.saveError == UrlEditError.MISSING_BROWSER_FIELDS && vm.browserUrlBarId.isBlank(),
                    enabled = !vm.saving,
                )
                Text(
                    text = pageResources.getString(R.string.i18n_pages_use_the_swipegap_snapshot_tool_to),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            EditorFeedback(vm)

            Spacer(modifier = Modifier.height(4.dp))

            LiquidGlassButton(
                enabled = !vm.saving,
                onClick = onSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text(
                    pageResources.getString(
                        when {
                            vm.saving -> R.string.url_rules_saving
                            isEditing -> R.string.i18n_pages_save_changes
                            else -> R.string.i18n_pages_add_browser
                        },
                    ),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showAppPicker) {
        val appInfoMap by appInfoMapFlow.collectAsState()
        AppPickerDialog(
            currentApps = emptyList(),
            onDismiss = { showAppPicker = false },
            onConfirm = { selected ->
                val pkg = selected.firstOrNull()
                if (pkg != null) {
                    vm.clearSaveError()
                    vm.browserPackageName = pkg
                    if (vm.browserName.isBlank()) {
                        vm.browserName = appInfoMap[pkg]?.name ?: ""
                    }
                }
                showAppPicker = false
            },
            singleSelect = true,
        )
    }
}

internal fun UrlEditError.messageId() = when (this) {
    UrlEditError.LOCKED -> R.string.i18n_pages_this_rule_is_locked_and_cannot
    UrlEditError.DESTINATION_LOCKED -> R.string.url_rules_destination_locked
    UrlEditError.STALE -> R.string.url_rules_stale
    UrlEditError.DUPLICATE_PACKAGE -> R.string.url_rules_duplicate_package
    UrlEditError.INVALID_PATTERN -> R.string.url_rules_invalid_pattern
    UrlEditError.DOMAIN_PATH -> R.string.url_rules_domain_path
    UrlEditError.INVALID_TIME -> R.string.url_rules_invalid_time
    UrlEditError.INVALID_DAYS -> R.string.i18n_pages_choose_at_least_one_active_day
    UrlEditError.MISSING_GROUP_NAME -> R.string.i18n_pages_enter_a_rule_group_name
    UrlEditError.MISSING_BROWSER_FIELDS -> R.string.i18n_pages_complete_the_browser_details
    UrlEditError.SAVE_FAILED -> R.string.url_rules_save_failed
}

@Composable
private fun EditorFeedback(vm: UrlBlockVm, error: UrlEditError? = null) {
    val reason = error ?: vm.saveError ?: return
    val resources = LocalResources.current
    val tones = rememberUrlRulesTonePalette()
    val isStale = reason == UrlEditError.STALE
    val isLocked = reason == UrlEditError.LOCKED
    val container = if (isStale) tones.amberContainer else tones.redContainer
    val onContainer = if (isStale) tones.amberOnContainer else tones.redOnContainer
    val iconTint = if (isStale) tones.amberInk else tones.redInk
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(container)
            .border(0.75.dp, iconTint.copy(alpha = 0.28f), shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            PerfIcon(
                imageVector = if (isLocked) PerfIcon.Lock else PerfIcon.WarningAmber,
                tint = iconTint,
                contentDescription = null,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(16.dp),
            )
            Text(
                text = resources.getString(reason.messageId()),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = onContainer,
                modifier = Modifier.weight(1f),
            )
        }
        if (isStale) {
            val reload = vm.reloadAction()
            if (reload != null) {
                LiquidGlassTonalButton(
                    enabled = !vm.saving,
                    onClick = reload,
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Autorenew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(resources.getString(R.string.url_rules_reload))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleFields(
    vm: UrlBlockVm,
    isLocked: Boolean,
    timeError: UrlEditError?,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Mode selector
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = pageResources.getString(R.string.i18n_pages_rule_mode),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassChip(
                    label = pageResources.getString(R.string.i18n_pages_blocked_time_window),
                    selected = !vm.timeRuleIsAllowMode,
                    onClick = {
                        vm.timeRuleIsAllowMode = false
                        vm.clearSaveError()
                    },
                    enabled = !isLocked && !vm.saving,
                    leadingIcon = {
                        PerfIcon(
                            imageVector = PerfIcon.Block,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                    },
                )
                LiquidGlassChip(
                    label = pageResources.getString(R.string.i18n_pages_allowed_time_window_78bb3a),
                    selected = vm.timeRuleIsAllowMode,
                    onClick = {
                        vm.timeRuleIsAllowMode = true
                        vm.clearSaveError()
                    },
                    enabled = !isLocked && !vm.saving,
                    leadingIcon = {
                        PerfIcon(
                            imageVector = PerfIcon.Check,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                    },
                )
            }
            Text(
                text = pageResources.getString(
                    if (vm.timeRuleIsAllowMode) R.string.url_rules_mode_allow_hint
                    else R.string.url_rules_mode_block_hint,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }

        // Start & End time (stacks cleanly on narrow screens / large font)
        val density = LocalDensity.current
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackTimes = maxWidth < 270.dp || density.fontScale > 1.45f
            if (stackTimes) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LiquidGlassTextField(
                        value = vm.timeRuleStartTime,
                        onValueChange = {
                            vm.timeRuleStartTime = it
                            vm.clearSaveError()
                        },
                        label = { Text(pageResources.getString(R.string.i18n_pages_start_time)) },
                        placeholder = { Text("22:00") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        isError = timeError == UrlEditError.INVALID_TIME,
                        enabled = !isLocked && !vm.saving,
                    )
                    LiquidGlassTextField(
                        value = vm.timeRuleEndTime,
                        onValueChange = {
                            vm.timeRuleEndTime = it
                            vm.clearSaveError()
                        },
                        label = { Text(pageResources.getString(R.string.i18n_pages_end_time)) },
                        placeholder = { Text("08:00") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        isError = timeError == UrlEditError.INVALID_TIME,
                        enabled = !isLocked && !vm.saving,
                    )
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    LiquidGlassTextField(
                        value = vm.timeRuleStartTime,
                        onValueChange = {
                            vm.timeRuleStartTime = it
                            vm.clearSaveError()
                        },
                        label = { Text(pageResources.getString(R.string.i18n_pages_start_time)) },
                        placeholder = { Text("22:00") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        isError = timeError == UrlEditError.INVALID_TIME,
                        enabled = !isLocked && !vm.saving,
                    )
                    LiquidGlassTextField(
                        value = vm.timeRuleEndTime,
                        onValueChange = {
                            vm.timeRuleEndTime = it
                            vm.clearSaveError()
                        },
                        label = { Text(pageResources.getString(R.string.i18n_pages_end_time)) },
                        placeholder = { Text("08:00") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        isError = timeError == UrlEditError.INVALID_TIME,
                        enabled = !isLocked && !vm.saving,
                    )
                }
            }
        }

        // Active days
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = pageResources.getString(R.string.i18n_pages_active_days),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val dayNames = listOf(
                    pageResources.getString(R.string.i18n_pages_mon),
                    pageResources.getString(R.string.i18n_pages_tue),
                    pageResources.getString(R.string.i18n_pages_wed),
                    pageResources.getString(R.string.i18n_pages_thu),
                    pageResources.getString(R.string.i18n_pages_fri),
                    pageResources.getString(R.string.i18n_pages_sat),
                    pageResources.getString(R.string.i18n_pages_sun),
                )
                val currentDays = vm.timeRuleDaysOfWeek
                (1..7).forEach { day ->
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.i18n_pages_label, dayNames[day - 1]),
                        selected = currentDays.contains(day),
                        onClick = {
                            val newDays = if (currentDays.contains(day)) {
                                currentDays - day
                            } else {
                                (currentDays + day).sorted()
                            }
                            vm.timeRuleDaysOfWeek = newDays
                            vm.clearSaveError()
                        },
                        enabled = !isLocked && !vm.saving,
                    )
                }
            }
        }
    }
}
