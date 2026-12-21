package io.github.wskeei.swipegap.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassGeometry
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import kotlinx.coroutines.delay

@Immutable
enum class HomeOverviewStatusTone {
    Checking,
    Switching,
    ActionRequired,
    Attention,
    Ready,
}

@Immutable
enum class HomeOverviewLayoutMode {
    BriefingHero,
    FocusHero,
    SetupHero,
    RecoveryHero,
}

@Immutable
data class HomeOverviewPrimaryAction(
    val label: String,
    val enabled: Boolean = true,
    val onClickLabel: String? = null,
    val disabledStateDescription: String? = null,
)

@Immutable
data class HomeOverviewSecondaryAction(
    val id: String,
    val label: String,
    val supportingText: String? = null,
    val icon: ImageVector,
    val onClickLabel: String? = null,
)

@Immutable
data class HomeFocusHeroUiState(
    val headerLabel: String,
    val isLocked: Boolean,
    val endEpochMs: Long?,
    val metaText: String?,
    val fallbackRemainingText: String,
    val staticCountdownPreview: String? = null,
)

@Immutable
sealed interface HomeTodayBriefingUiState {
    data object Hidden : HomeTodayBriefingUiState

    data object Loading : HomeTodayBriefingUiState

    @Immutable
    data class Ready(
        val requestCount: Int,
        val cancelledCount: Int,
        val shownBlockCount: Int,
        val showEmptyHint: Boolean =
            requestCount == 0 && cancelledCount == 0 && shownBlockCount == 0,
    ) : HomeTodayBriefingUiState

    data object Error : HomeTodayBriefingUiState
}

@Immutable
data class HomeOverviewUiState(
    val layoutMode: HomeOverviewLayoutMode = HomeOverviewLayoutMode.RecoveryHero,
    val statusTone: HomeOverviewStatusTone,
    val statusBadge: String,
    val statusTitle: String,
    val statusDescription: String,
    val compactStatusText: String = statusTitle,
    val compactStatusClickLabel: String? = null,
    val primaryAction: HomeOverviewPrimaryAction,
    val focusHero: HomeFocusHeroUiState? = null,
    val statusNotice: String? = null,
    val secondaryActions: List<HomeOverviewSecondaryAction> = emptyList(),
    val todayBriefing: HomeTodayBriefingUiState = HomeTodayBriefingUiState.Hidden,
)

@Immutable
data class HomeOverviewActions(
    val onOpenRuntimeDetails: () -> Unit = {},
    val onCompactStatusClick: () -> Unit = onOpenRuntimeDetails,
    val onPrimaryActionClick: () -> Unit = {},
    val onSecondaryActionClick: (String) -> Unit = {},
    val onOpenTodayAnalytics: () -> Unit = {},
    val onRetryTodayBriefing: () -> Unit = {},
)

private val AttentionLightContainer = Color(0xFFFFF4E0)
private val AttentionLightContent = Color(0xFF7A4100)
private val AttentionDarkContainer = Color(0xFF3A280A)
private val AttentionDarkContent = Color(0xFFFFD08A)

/**
 * Top-bar floating Liquid Glass capsule button for opening Runtime Details.
 * Keeps a compact visual capsule while guaranteeing a >= 48 dp touch target.
 */
@Composable
fun HomeRuntimeDetailsActionPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.home_overview_runtime_details)
    val clickLabel = stringResource(R.string.home_overview_open_runtime_details)
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClickLabel = clickLabel,
                onClick = onClick,
            ),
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
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

/**
 * Pure presentation content for the Plan B ("Today's Briefing First") Home screen.
 * Morphs visual structure by state instead of wrapping every state in the same card:
 * - BriefingHero (Normal): 1-line status strip -> Today's Briefing Hero -> Single primary CTA
 * - FocusHero (Focusing): 1-line status strip -> Focus Countdown Hero & CTA -> Compact Today's Briefing
 * - SetupHero (Unconfigured): 1-line status strip -> First Rule Setup Hero & CTA -> Compact Today's Briefing
 * - RecoveryHero (Abnormal/Transition): Elevated Recovery Hero & 1-tap fix CTA -> Contextual rows -> Compact Briefing
 *
 * Liquid Glass remains strictly on navigation/top-bar chrome; scrolling content uses zero live blur.
 */
@Composable
fun HomeOverviewContent(
    state: HomeOverviewUiState,
    actions: HomeOverviewActions,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    contentPadding: PaddingValues = PaddingValues(),
    largeTitleCollapse: () -> Float = { 0f },
) {
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion

    Box(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(
                top = contentPadding.calculateTopPadding() + 4.dp,
                start = itemHorizontalPadding,
                end = itemHorizontalPadding,
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier.liquidGlassContentWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LiquidGlassLargeTitle(
                title = stringResource(R.string.i18n_home_home),
                collapseFraction = largeTitleCollapse,
            )

            AnimatedContent(
                targetState = state.layoutMode,
                transitionSpec = {
                    // Cross-fade the mode, not the height of the entire scrolling page.
                    // The default size spring would still animate when both fades snap.
                    (fadeIn(LiquidGlassMotion.colorTween(reduceMotion, durationMillis = 180)) togetherWith
                        fadeOut(LiquidGlassMotion.colorTween(reduceMotion, durationMillis = 120))).using(null)
                },
                label = "home_layout_mode",
            ) { mode ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    when (mode) {
                        HomeOverviewLayoutMode.BriefingHero -> {
                            HomeCompactStatusStrip(
                                tone = state.statusTone,
                                text = state.compactStatusText,
                                clickLabel = state.compactStatusClickLabel,
                                onClick = actions.onCompactStatusClick,
                            )

                            if (state.todayBriefing !is HomeTodayBriefingUiState.Hidden) {
                                HomeTodayBriefingHero(
                                    briefing = state.todayBriefing,
                                    onOpenTodayAnalytics = actions.onOpenTodayAnalytics,
                                    onRetry = actions.onRetryTodayBriefing,
                                )
                            }

                            HomePrimaryActionButton(
                                primaryAction = state.primaryAction,
                                onClick = actions.onPrimaryActionClick,
                            )

                            if (state.secondaryActions.isNotEmpty()) {
                                HomeInlineSecondaryActions(
                                    items = state.secondaryActions,
                                    onItemClick = actions.onSecondaryActionClick,
                                )
                            }
                        }

                        HomeOverviewLayoutMode.FocusHero -> {
                            HomeCompactStatusStrip(
                                tone = state.statusTone,
                                text = state.compactStatusText,
                                clickLabel = state.compactStatusClickLabel,
                                onClick = actions.onCompactStatusClick,
                            )

                            HomeFocusHeroCard(
                                focusHero = state.focusHero ?: HomeFocusHeroUiState(
                                    headerLabel = state.statusBadge,
                                    isLocked = false,
                                    endEpochMs = null,
                                    metaText = state.statusDescription,
                                    fallbackRemainingText = state.statusTitle,
                                ),
                                primaryAction = state.primaryAction,
                                statusNotice = state.statusNotice,
                                onPrimaryActionClick = actions.onPrimaryActionClick,
                            )

                            if (state.secondaryActions.isNotEmpty()) {
                                HomeInlineSecondaryActions(
                                    items = state.secondaryActions,
                                    onItemClick = actions.onSecondaryActionClick,
                                )
                            }

                            if (state.todayBriefing !is HomeTodayBriefingUiState.Hidden) {
                                HomeTodayBriefingSection(
                                    briefing = state.todayBriefing,
                                    onOpenTodayAnalytics = actions.onOpenTodayAnalytics,
                                    onRetry = actions.onRetryTodayBriefing,
                                )
                            }
                        }

                        HomeOverviewLayoutMode.SetupHero -> {
                            HomeCompactStatusStrip(
                                tone = state.statusTone,
                                text = state.compactStatusText,
                                clickLabel = state.compactStatusClickLabel,
                                onClick = actions.onCompactStatusClick,
                            )

                            HomeStatusHeroCard(
                                tone = state.statusTone,
                                badge = null,
                                title = state.statusTitle,
                                description = state.statusDescription,
                                primaryAction = state.primaryAction,
                                statusNotice = state.statusNotice,
                                onPrimaryActionClick = actions.onPrimaryActionClick,
                            )

                            if (state.secondaryActions.isNotEmpty()) {
                                HomeInlineSecondaryActions(
                                    items = state.secondaryActions,
                                    onItemClick = actions.onSecondaryActionClick,
                                )
                            }

                            if (state.todayBriefing !is HomeTodayBriefingUiState.Hidden) {
                                HomeTodayBriefingSection(
                                    briefing = state.todayBriefing,
                                    onOpenTodayAnalytics = actions.onOpenTodayAnalytics,
                                    onRetry = actions.onRetryTodayBriefing,
                                )
                            }
                        }

                        HomeOverviewLayoutMode.RecoveryHero -> {
                            HomeStatusHeroCard(
                                tone = state.statusTone,
                                badge = state.statusBadge,
                                title = state.statusTitle,
                                description = state.statusDescription,
                                primaryAction = state.primaryAction,
                                statusNotice = state.statusNotice,
                                onPrimaryActionClick = actions.onPrimaryActionClick,
                            )

                            if (state.secondaryActions.isNotEmpty()) {
                                HomeInlineSecondaryActions(
                                    items = state.secondaryActions,
                                    onItemClick = actions.onSecondaryActionClick,
                                )
                            }

                            if (state.todayBriefing !is HomeTodayBriefingUiState.Hidden) {
                                HomeTodayBriefingSection(
                                    briefing = state.todayBriefing,
                                    onOpenTodayAnalytics = actions.onOpenTodayAnalytics,
                                    onRetry = actions.onRetryTodayBriefing,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(contentPadding.calculateBottomPadding() + 24.dp))
        }
    }
}

/**
 * Calm single-line protection confirmation strip used when core protection is active
 * (Normal / Focus / First-time setup). Uses typography and a hairline divider instead of
 * wrapping status in a heavy card.
 */
@Composable
fun HomeCompactStatusStrip(
    tone: HomeOverviewStatusTone,
    text: String,
    clickLabel: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalDarkTheme.current
    val largeFont = LocalDensity.current.fontScale >= 1.3f
    val (tint, icon) = when (tone) {
        HomeOverviewStatusTone.ActionRequired -> cs.error to PerfIcon.WarningAmber
        HomeOverviewStatusTone.Attention -> (
            if (isDark) AttentionDarkContent else AttentionLightContent
        ) to PerfIcon.WarningAmber

        HomeOverviewStatusTone.Checking,
        HomeOverviewStatusTone.Switching,
        -> cs.onSurfaceVariant to PerfIcon.Autorenew

        HomeOverviewStatusTone.Ready -> cs.primary to PerfIcon.VerifiedUser
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(LiquidGlassShapes.SmallControl)
                .semantics(mergeDescendants = true) {}
                .clickable(
                    role = Role.Button,
                    onClickLabel = clickLabel,
                    onClick = onClick,
                )
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PerfIcon(
                imageVector = icon,
                tint = tint,
                modifier = Modifier.size(18.dp),
                contentDescription = null,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (tone == HomeOverviewStatusTone.Attention) tint else cs.onSurface,
                maxLines = if (largeFont) 4 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = cs.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
                contentDescription = null,
            )
        }
        HorizontalDivider(
            color = cs.outlineVariant.copy(alpha = 0.45f),
        )
    }
}

// Both layouts expose the same actionable local-day summary to assistive technologies.
@Composable
private fun HomeTodayBriefingUiState.Ready.accessibilitySummary(emptyHint: String): String {
    val counts = stringResource(
        R.string.home_overview_briefing_a11y_summary,
        requestCount, cancelledCount, shownBlockCount,
    )
    return if (showEmptyHint) "$counts $emptyHint" else counts
}

/**
 * Plan B visual focal unit for normal protection: leads with today's real local counts and
 * drills straight into Today's Analytics. Clearly distinguishes empty records (0/0/0) from
 * read failures (Error + Retry), and reserves stable height during loading.
 */
@Composable
fun HomeTodayBriefingHero(
    briefing: HomeTodayBriefingUiState,
    onOpenTodayAnalytics: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val largeFont = LocalDensity.current.fontScale >= 1.3f

    when (briefing) {
        HomeTodayBriefingUiState.Hidden -> Unit

        HomeTodayBriefingUiState.Loading -> {
            val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
            Card(
                modifier = modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
                shape = LiquidGlassShapes.Card,
                colors = surfaceCardColors,
                border = liquidGlassContentBorder(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 144.dp)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.home_overview_briefing_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.semantics { heading() },
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (reduceMotion) {
                            PerfIcon(
                                imageVector = PerfIcon.Schedule,
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                                contentDescription = null,
                            )
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = stringResource(R.string.home_overview_briefing_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        is HomeTodayBriefingUiState.Ready -> {
            val openLabel = stringResource(R.string.home_overview_briefing_open_today_analytics)
            val emptyTitle = stringResource(R.string.home_overview_briefing_empty_title)
            val emptyHint = stringResource(R.string.home_overview_briefing_empty_hint)
            val a11ySummary = briefing.accessibilitySummary(emptyHint)

            Card(
                modifier = modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        onClick(label = openLabel, action = null)
                    },
                shape = LiquidGlassShapes.Card,
                colors = surfaceCardColors,
                border = liquidGlassContentBorder(),
                onClick = onOpenTodayAnalytics,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clearAndSetSemantics {
                            contentDescription = a11ySummary
                        }
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.home_overview_briefing_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.home_overview_briefing_view_details),
                                style = MaterialTheme.typography.labelLarge,
                                color = cs.primary,
                            )
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                tint = cs.primary,
                                modifier = Modifier.size(18.dp),
                                contentDescription = null,
                            )
                        }
                    }

                    if (briefing.showEmptyHint) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = emptyTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                            )
                            Text(
                                text = emptyHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = briefing.shownBlockCount.toString(),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.home_overview_briefing_metric_blocks),
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                            )
                        }

                        HorizontalDivider(
                            color = cs.outlineVariant.copy(alpha = 0.45f),
                        )

                        if (largeFont) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                HomeBriefingSubMetric(
                                    label = stringResource(R.string.home_overview_briefing_metric_requests),
                                    count = briefing.requestCount,
                                )
                                HomeBriefingSubMetric(
                                    label = stringResource(R.string.home_overview_briefing_metric_cancelled),
                                    count = briefing.cancelledCount,
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                            ) {
                                HomeBriefingSubMetric(
                                    label = stringResource(R.string.home_overview_briefing_metric_requests),
                                    count = briefing.requestCount,
                                    modifier = Modifier.weight(1f),
                                )
                                HomeBriefingSubMetric(
                                    label = stringResource(R.string.home_overview_briefing_metric_cancelled),
                                    count = briefing.cancelledCount,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }

        HomeTodayBriefingUiState.Error -> {
            val isDark = LocalDarkTheme.current
            val warningTint = if (isDark) AttentionDarkContent else AttentionLightContent
            val retryClickLabel = stringResource(R.string.home_overview_briefing_retry_label)
            Card(
                modifier = modifier.fillMaxWidth(),
                shape = LiquidGlassShapes.Card,
                colors = surfaceCardColors,
                border = liquidGlassContentBorder(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 144.dp)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_overview_briefing_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.onSurfaceVariant,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {},
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.WarningAmber,
                                tint = warningTint,
                                modifier = Modifier.size(18.dp),
                                contentDescription = null,
                            )
                            Text(
                                text = stringResource(R.string.home_overview_briefing_error_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                            )
                        }
                        Text(
                            text = stringResource(R.string.home_overview_briefing_error_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    LiquidGlassTonalButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics {
                                onClick(label = retryClickLabel, action = null)
                            },
                    ) {
                        Text(
                            text = stringResource(R.string.home_overview_briefing_retry),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeBriefingSubMetric(
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleLarge.copy(
                fontFeatureSettings = "tnum",
            ),
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
        )
    }
}

/**
 * Focus-active hero: makes the remaining focus countdown the clear focal point, paired with
 * lock/schedule metadata and the single contextual CTA ("View current focus").
 */
@Composable
fun HomeFocusHeroCard(
    focusHero: HomeFocusHeroUiState,
    primaryAction: HomeOverviewPrimaryAction,
    statusNotice: String?,
    onPrimaryActionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(cs.primaryContainer)
                    .semantics(mergeDescendants = true) {}
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                PerfIcon(
                    imageVector = if (focusHero.isLocked) PerfIcon.Lock else PerfIcon.Schedule,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(15.dp),
                    contentDescription = null,
                )
                Text(
                    text = focusHero.headerLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onPrimaryContainer,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HomeFocusCountdownText(
                    endEpochMs = focusHero.endEpochMs,
                    fallbackText = focusHero.fallbackRemainingText,
                    staticPreviewText = focusHero.staticCountdownPreview,
                )
                if (!focusHero.metaText.isNullOrBlank()) {
                    Text(
                        text = focusHero.metaText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            HomePrimaryActionButton(
                primaryAction = primaryAction,
                onClick = onPrimaryActionClick,
            )

            if (!statusNotice.isNullOrBlank()) {
                HomeStatusNoticeBox(notice = statusNotice)
            }
        }
    }
}

/**
 * Leaf composable isolating the 1-second focus countdown ticker so ticking never recomposes
 * surrounding sections or the scrolling backdrop container. Omits live-region semantics so
 * TalkBack is not interrupted every second.
 */
@Composable
private fun HomeFocusCountdownText(
    endEpochMs: Long?,
    fallbackText: String,
    staticPreviewText: String? = null,
) {
    val cs = MaterialTheme.colorScheme
    if (staticPreviewText != null) {
        val previewA11y = stringResource(R.string.home_overview_focus_a11y_remaining, staticPreviewText)
        Text(
            text = staticPreviewText,
            style = MaterialTheme.typography.displaySmall.copy(
                fontFeatureSettings = "tnum",
            ),
            fontWeight = FontWeight.Bold,
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .semantics { heading() }
                .clearAndSetSemantics {
                    contentDescription = previewA11y
                },
        )
        return
    }

    if (endEpochMs == null) {
        Text(
            text = fallbackText,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        return
    }

    var nowEpochMs by remember(endEpochMs) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(endEpochMs) {
        while (true) {
            val current = System.currentTimeMillis()
            nowEpochMs = current
            if (current >= endEpochMs) break
            val delayMs = ((endEpochMs - current) % 1000L).let { if (it <= 0L) 1000L else it }
            delay(delayMs.coerceIn(250L, 1000L))
        }
    }

    val remainingMs = HomeFocusSummaryPolicy.remainingMillis(endEpochMs, nowEpochMs)
    val countdown = HomeFocusSummaryPolicy.formatCountdown(remainingMs)
    val a11yText = stringResource(R.string.home_overview_focus_a11y_remaining, countdown)
    Text(
        text = countdown,
        style = MaterialTheme.typography.displaySmall.copy(
            fontFeatureSettings = "tnum",
        ),
        fontWeight = FontWeight.Bold,
        color = cs.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .semantics { heading() }
            .clearAndSetSemantics {
                contentDescription = a11yText
            },
    )
}

/**
 * Elevated focal card for recovery/exception states and first-time rule setup.
 */
@Composable
fun HomeStatusHeroCard(
    tone: HomeOverviewStatusTone,
    badge: String?,
    title: String,
    description: String,
    primaryAction: HomeOverviewPrimaryAction,
    statusNotice: String?,
    onPrimaryActionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!badge.isNullOrBlank()) {
                    HomeStatusBadge(tone = tone, text = badge)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            HomePrimaryActionButton(
                primaryAction = primaryAction,
                onClick = onPrimaryActionClick,
            )

            if (!statusNotice.isNullOrBlank()) {
                HomeStatusNoticeBox(notice = statusNotice)
            }
        }
    }
}

@Composable
private fun HomePrimaryActionButton(
    primaryAction: HomeOverviewPrimaryAction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val buttonContainerColor = if (primaryAction.enabled) {
        cs.primary
    } else {
        cs.surfaceContainerHighest
    }
    val buttonContentColor = if (primaryAction.enabled) {
        cs.onPrimary
    } else {
        cs.onSurfaceVariant
    }

    LiquidGlassButton(
        onClick = onClick,
        enabled = primaryAction.enabled,
        containerColor = buttonContainerColor,
        contentColor = buttonContentColor,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .semantics {
                if (primaryAction.onClickLabel != null && primaryAction.enabled) {
                    onClick(label = primaryAction.onClickLabel, action = null)
                }
                if (!primaryAction.enabled && primaryAction.disabledStateDescription != null) {
                    stateDescription = primaryAction.disabledStateDescription
                }
            },
    ) {
        Text(
            text = primaryAction.label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun HomeStatusNoticeBox(
    notice: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val innerShape = LiquidGlassGeometry.concentricShape(
        outerRadius = LiquidGlassShapes.CardRadius,
        insetPadding = 20.dp,
    )
    Surface(
        shape = innerShape,
        color = cs.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PerfIcon(
                imageVector = PerfIcon.Info,
                tint = cs.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(16.dp),
                contentDescription = null,
            )
            Text(
                text = notice,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun HomeStatusBadge(
    tone: HomeOverviewStatusTone,
    text: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalDarkTheme.current
    val (container, content, icon) = when (tone) {
        HomeOverviewStatusTone.ActionRequired -> Triple(
            cs.errorContainer,
            cs.onErrorContainer,
            PerfIcon.WarningAmber,
        )

        HomeOverviewStatusTone.Attention -> Triple(
            if (isDark) AttentionDarkContainer else AttentionLightContainer,
            if (isDark) AttentionDarkContent else AttentionLightContent,
            PerfIcon.WarningAmber,
        )

        HomeOverviewStatusTone.Switching,
        HomeOverviewStatusTone.Checking,
        -> Triple(
            cs.surfaceContainerHighest,
            cs.onSurfaceVariant,
            PerfIcon.Autorenew,
        )

        HomeOverviewStatusTone.Ready -> Triple(
            cs.primaryContainer,
            cs.onPrimaryContainer,
            PerfIcon.VerifiedUser,
        )
    }

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(container)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PerfIcon(
            imageVector = icon,
            tint = content,
            modifier = Modifier.size(15.dp),
            contentDescription = null,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = content,
        )
    }
}

/**
 * Lightweight inline secondary action rows organized by proximity and hairline dividers rather
 * than another competing card box.
 */
@Composable
fun HomeInlineSecondaryActions(
    items: List<HomeOverviewSecondaryAction>,
    onItemClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))
        items.forEachIndexed { index, item ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 48.dp),
                    color = cs.outlineVariant.copy(alpha = 0.35f),
                )
            }
            HomeSecondaryActionRow(
                item = item,
                onClick = { onItemClick(item.id) },
            )
        }
        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))
    }
}

@Composable
private fun HomeSecondaryActionRow(
    item: HomeOverviewSecondaryAction,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(LiquidGlassShapes.SmallControl)
            .semantics(mergeDescendants = true) {}
            .clickable(
                role = Role.Button,
                onClickLabel = item.onClickLabel,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(cs.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            PerfIcon(
                imageVector = item.icon,
                tint = cs.primary,
                modifier = Modifier.size(17.dp),
                contentDescription = null,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = cs.onSurface,
            )
            if (!item.supportingText.isNullOrBlank()) {
                Text(
                    text = item.supportingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            tint = cs.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
            contentDescription = null,
        )
    }
}

/**
 * Compact typography-and-whitespace Today's Briefing block rendered below Focus, Setup, or
 * Recovery heroes so Today's real data stays accessible without adding another competing card.
 */
@Composable
fun HomeTodayBriefingSection(
    briefing: HomeTodayBriefingUiState,
    onOpenTodayAnalytics: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    when (briefing) {
        HomeTodayBriefingUiState.Hidden -> Unit

        HomeTodayBriefingUiState.Loading -> {
            val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
            ) {
                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 4.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (reduceMotion) {
                        PerfIcon(
                            imageVector = PerfIcon.Schedule,
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                            contentDescription = null,
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = stringResource(R.string.home_overview_briefing_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }

        is HomeTodayBriefingUiState.Ready -> {
            val openLabel = stringResource(R.string.home_overview_briefing_open_today_analytics)
            val emptyTitle = stringResource(R.string.home_overview_briefing_empty_title)
            val emptyHint = stringResource(R.string.home_overview_briefing_empty_hint)
            val a11ySummary = briefing.accessibilitySummary(emptyHint)
            Column(modifier = modifier.fillMaxWidth()) {
                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(LiquidGlassShapes.SmallControl)
                        .semantics(mergeDescendants = true) {
                            onClick(label = openLabel, action = null)
                        }
                        .clickable(
                            role = Role.Button,
                            onClickLabel = openLabel,
                            onClick = onOpenTodayAnalytics,
                        )
                        .clearAndSetSemantics {
                            contentDescription = a11ySummary
                        }
                        .padding(horizontal = 4.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.home_overview_briefing_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                        )
                        if (briefing.showEmptyHint) {
                            Text(
                                text = emptyTitle,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = cs.onSurface,
                            )
                            Text(
                                text = emptyHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = stringResource(
                                    R.string.home_overview_briefing_counts,
                                    briefing.requestCount,
                                    briefing.cancelledCount,
                                    briefing.shownBlockCount,
                                ),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                fontWeight = FontWeight.Medium,
                                color = cs.onSurface,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.home_overview_briefing_view_details),
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.primary,
                    )
                    PerfIcon(
                        imageVector = PerfIcon.KeyboardArrowRight,
                        tint = cs.primary,
                        modifier = Modifier.size(18.dp),
                        contentDescription = null,
                    )
                }
            }
        }

        HomeTodayBriefingUiState.Error -> {
            val isDark = LocalDarkTheme.current
            val warningTint = if (isDark) AttentionDarkContent else AttentionLightContent
            val retryClickLabel = stringResource(R.string.home_overview_briefing_retry_label)
            Column(modifier = modifier.fillMaxWidth()) {
                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {},
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.WarningAmber,
                                tint = warningTint,
                                modifier = Modifier.size(18.dp),
                                contentDescription = null,
                            )
                            Text(
                                text = stringResource(R.string.home_overview_briefing_error_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                            )
                        }
                        Text(
                            text = stringResource(R.string.home_overview_briefing_error_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    LiquidGlassTonalButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics {
                                onClick(label = retryClickLabel, action = null)
                            },
                    ) {
                        Text(
                            text = stringResource(R.string.home_overview_briefing_retry),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}
