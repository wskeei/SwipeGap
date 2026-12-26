package io.github.wskeei.swipegap.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation.CelebrationParticle
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation.CelebrationTheme
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation.DurationLabels
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation.EmblemKind
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation.MetricKind
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation.ParticleShape
import io.github.wskeei.swipegap.ui.style.LiquidGlassColors
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.Snapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class CelebrationPalette(
    val accent: Color,
    val accentDeep: Color,
    val glow: Color,
    val badgeBg: Color,
    val badgeFg: Color,
    val cardBg: Color,
    val cardText: Color,
    val cardSubtext: Color,
    val insetBg: Color,
    val borderBrush: Brush,
    val particleColors: List<Color>,
)

@Composable
private fun rememberCelebrationPalette(
    theme: CelebrationTheme,
    isDark: Boolean,
    reduceTransparency: Boolean,
): CelebrationPalette {
    val forceDark = isDark || theme == CelebrationTheme.INDIGO_SLEEP
    val cardAlpha = if (reduceTransparency) 0.98f else if (forceDark) 0.93f else 0.96f
    return when (theme) {
        CelebrationTheme.EMERALD_WIN -> CelebrationPalette(
            accent = if (forceDark) LiquidGlassColors.DarkGreen else LiquidGlassColors.LightGreen,
            accentDeep = Color(0xFF0E9F58),
            glow = Color(0xFF34C759),
            badgeBg = if (forceDark) Color(0xFF133A22) else Color(0xFFE4F8EA),
            badgeFg = if (forceDark) Color(0xFF7BE89A) else Color(0xFF126B31),
            cardBg = (if (forceDark) Color(0xFF15191B) else Color(0xFFFBFCFD)).copy(alpha = cardAlpha),
            cardText = if (forceDark) Color(0xFFF5F7F6) else Color(0xFF171A1C),
            cardSubtext = if (forceDark) Color(0xFFB3C0B8) else Color(0xFF526058),
            insetBg = if (forceDark) Color(0xFF1E2623).copy(alpha = 0.84f) else Color(0xFFF1F7F3),
            borderBrush = Brush.linearGradient(
                listOf(
                    Color(0xFF34C759).copy(alpha = if (forceDark) 0.56f else 0.40f),
                    Color.White.copy(alpha = if (forceDark) 0.14f else 0.72f),
                    Color(0xFF30D158).copy(alpha = if (forceDark) 0.34f else 0.24f),
                ),
            ),
            particleColors = listOf(
                Color(0xFF34C759),
                Color(0xFF5CE1E6),
                Color(0xFFFFD60A),
                Color(0xFF38BDF8),
                Color(0xFFFF7A59),
                Color(0xFFA78BFA),
            ),
        )

        CelebrationTheme.GOLD_MILESTONE -> CelebrationPalette(
            accent = Color(0xFFF59E0B),
            accentDeep = Color(0xFFD97706),
            glow = Color(0xFFFFD60A),
            badgeBg = if (forceDark) Color(0xFF3A2A0A) else Color(0xFFFFF4D6),
            badgeFg = if (forceDark) Color(0xFFFFDA6B) else Color(0xFF8A5200),
            cardBg = (if (forceDark) Color(0xFF1B1712) else Color(0xFFFFFDF8)).copy(alpha = cardAlpha),
            cardText = if (forceDark) Color(0xFFFFFBF0) else Color(0xFF1E1912),
            cardSubtext = if (forceDark) Color(0xFFD4C5A8) else Color(0xFF665840),
            insetBg = if (forceDark) Color(0xFF282217).copy(alpha = 0.86f) else Color(0xFFFAF4E6),
            borderBrush = Brush.linearGradient(
                listOf(
                    Color(0xFFFFD60A).copy(alpha = if (forceDark) 0.68f else 0.52f),
                    Color(0xFFF59E0B).copy(alpha = 0.32f),
                    Color(0xFFFFE57F).copy(alpha = if (forceDark) 0.50f else 0.40f),
                ),
            ),
            particleColors = listOf(
                Color(0xFFFFD60A),
                Color(0xFFF59E0B),
                Color(0xFF34C759),
                Color(0xFFFF6B6B),
                Color(0xFF38BDF8),
                Color(0xFFC084FC),
            ),
        )

        CelebrationTheme.SKY_FOCUS -> CelebrationPalette(
            accent = if (forceDark) LiquidGlassColors.DarkBlue else LiquidGlassColors.LightBlue,
            accentDeep = Color(0xFF2563EB),
            glow = Color(0xFF38BDF8),
            badgeBg = if (forceDark) Color(0xFF0E2944) else Color(0xFFE5F2FF),
            badgeFg = if (forceDark) Color(0xFF88C8FF) else Color(0xFF004C99),
            cardBg = (if (forceDark) Color(0xFF131822) else Color(0xFFFAFCFF)).copy(alpha = cardAlpha),
            cardText = if (forceDark) Color(0xFFF2F7FF) else Color(0xFF131A26),
            cardSubtext = if (forceDark) Color(0xFFAABBD1) else Color(0xFF4F5E73),
            insetBg = if (forceDark) Color(0xFF1B2433).copy(alpha = 0.86f) else Color(0xFFEEF5FD),
            borderBrush = Brush.linearGradient(
                listOf(
                    Color(0xFF38BDF8).copy(alpha = if (forceDark) 0.56f else 0.42f),
                    Color.White.copy(alpha = if (forceDark) 0.14f else 0.72f),
                    Color(0xFF6366F1).copy(alpha = if (forceDark) 0.36f else 0.24f),
                ),
            ),
            particleColors = listOf(
                Color(0xFF38BDF8),
                Color(0xFF0A84FF),
                Color(0xFF34C759),
                Color(0xFFA78BFA),
                Color(0xFFFFD60A),
                Color(0xFF5EEAD4),
            ),
        )

        CelebrationTheme.INDIGO_SLEEP -> CelebrationPalette(
            accent = Color(0xFF818CF8),
            accentDeep = Color(0xFF4F46E5),
            glow = Color(0xFFA5B4FC),
            badgeBg = Color(0xFF232550),
            badgeFg = Color(0xFFC7D2FE),
            cardBg = Color(0xFF121528).copy(alpha = cardAlpha),
            cardText = Color(0xFFF0F2FF),
            cardSubtext = Color(0xFFA8B0D6),
            insetBg = Color(0xFF1B1F3A).copy(alpha = 0.84f),
            borderBrush = Brush.linearGradient(
                listOf(
                    Color(0xFFA5B4FC).copy(alpha = 0.46f),
                    Color(0xFF6366F1).copy(alpha = 0.18f),
                    Color(0xFFFDE68A).copy(alpha = 0.28f),
                ),
            ),
            particleColors = listOf(
                Color(0xFFC7D2FE),
                Color(0xFFFDE68A),
                Color(0xFFA5B4FC),
                Color(0xFFE0E7FF),
            ),
        )
    }
}

@Composable
fun rememberPositiveDurationLabels(): DurationLabels {
    val resources = LocalResources.current
    return remember(resources) {
        DurationLabels(
            seconds = { sec -> resources.getString(R.string.positive_reinforcement_duration_sec, sec) },
            minutes = { min -> resources.getString(R.string.positive_reinforcement_duration_min, min) },
            hours = { hr -> resources.getString(R.string.positive_reinforcement_duration_hour, hr) },
            hoursMinutes = { hr, min ->
                resources.getString(R.string.positive_reinforcement_duration_hour_min, hr, min)
            },
            zero = resources.getString(R.string.positive_reinforcement_duration_zero),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PositiveReinforcementCelebrationCard(
    snapshot: Snapshot,
    replayKey: Int = 0,
    autoDismissProgress: Float? = null,
    showDismissHint: Boolean = true,
    showGardenHint: Boolean = false,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val paletteState = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val theme = remember(snapshot) { PositiveReinforcementPresentation.resolveTheme(snapshot) }
    val emblem = remember(snapshot) { PositiveReinforcementPresentation.resolveEmblem(snapshot) }
    val calmStarlight = remember(snapshot) { PositiveReinforcementPresentation.isCalmStarlight(snapshot) }
    val metrics = remember(snapshot) { PositiveReinforcementPresentation.resolveMetrics(snapshot) }
    val durationLabels = rememberPositiveDurationLabels()
    val colors = rememberCelebrationPalette(theme, paletteState.isDark, a11y.reduceTransparency)

    val cardScale = remember(replayKey) { Animatable(if (a11y.reduceMotion) 1f else 0.86f) }
    val cardAlpha = remember(replayKey) { Animatable(0f) }
    val emblemProgress = remember(replayKey) { Animatable(if (a11y.reduceMotion) 1f else 0f) }
    val haloProgress = remember(replayKey) { Animatable(0f) }
    val particleProgress = remember(replayKey) { Animatable(0f) }
    val countRollProgress = remember(replayKey) { Animatable(if (a11y.reduceMotion) 1f else 0f) }

    LaunchedEffect(replayKey, snapshot.occurredAt, a11y.reduceMotion) {
        if (a11y.reduceMotion) {
            cardScale.snapTo(1f)
            emblemProgress.snapTo(1f)
            haloProgress.snapTo(0f)
            particleProgress.snapTo(0f)
            countRollProgress.snapTo(1f)
            cardAlpha.animateTo(1f, tween(150))
        } else {
            launch { cardAlpha.animateTo(1f, tween(180, easing = FastOutSlowInEasing)) }
            launch {
                cardScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = if (calmStarlight) 0.82f else 0.62f,
                        stiffness = if (calmStarlight) 300f else 420f,
                    ),
                )
            }
            launch {
                delay(70)
                haloProgress.animateTo(
                    1f,
                    tween(durationMillis = if (calmStarlight) 1_100 else 760, easing = FastOutSlowInEasing),
                )
            }
            launch {
                delay(110)
                emblemProgress.animateTo(
                    1f,
                    tween(durationMillis = if (calmStarlight) 640 else 480, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
                )
            }
            launch {
                delay(170)
                particleProgress.animateTo(
                    1f,
                    tween(durationMillis = if (calmStarlight) 1_850 else 1_280, easing = LinearEasing),
                )
            }
            launch {
                delay(150)
                countRollProgress.animateTo(
                    1f,
                    tween(durationMillis = 520, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    val particles = remember(snapshot.occurredAt, replayKey, calmStarlight) {
        PositiveReinforcementPresentation.generateParticles(
            seed = snapshot.occurredAt xor (replayKey.toLong() * 31_337L),
            count = if (calmStarlight) 22 else if (snapshot.isMilestone) 38 else 28,
            calmStarlight = calmStarlight,
        )
    }

    val badgeText = when {
        snapshot.eventType == PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED ->
            resources.getString(R.string.positive_reinforcement_badge_sleep_started)
        snapshot.isMilestone ->
            resources.getString(R.string.positive_reinforcement_badge_milestone)
        snapshot.eventType == PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END ->
            resources.getString(
                if (snapshot.isGroupTarget) R.string.positive_reinforcement_badge_app_blocker_group
                else R.string.positive_reinforcement_badge_app_blocker_app,
            )
        snapshot.eventType == PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT ->
            resources.getString(R.string.positive_reinforcement_badge_usage_app)
        snapshot.eventType == PositiveReinforcementEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT ->
            resources.getString(R.string.positive_reinforcement_badge_usage_rule)
        snapshot.eventType == PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED ||
            snapshot.eventType == PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED ->
            resources.getString(R.string.positive_reinforcement_badge_resisted)
        snapshot.eventType == PositiveReinforcementEvent.TYPE_FOCUS_MODE_ENTERED ->
            resources.getString(R.string.positive_reinforcement_badge_focus_started)
        snapshot.eventType == PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED ->
            resources.getString(R.string.positive_reinforcement_badge_focus_completed)
        else -> resources.getString(R.string.positive_reinforcement_badge_resisted)
    }

    val headlineText = when (snapshot.eventType) {
        PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END ->
            resources.getString(R.string.positive_reinforcement_title_app_blocker_early)
        PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT ->
            resources.getString(R.string.positive_reinforcement_title_usage_app_early)
        PositiveReinforcementEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT ->
            resources.getString(R.string.positive_reinforcement_title_usage_rule_early)
        PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED,
        PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED ->
            resources.getString(R.string.positive_reinforcement_title_resisted)
        PositiveReinforcementEvent.TYPE_FOCUS_MODE_ENTERED ->
            resources.getString(R.string.positive_reinforcement_title_focus_started)
        PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED ->
            resources.getString(R.string.positive_reinforcement_title_focus_completed)
        PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED ->
            resources.getString(R.string.positive_reinforcement_title_sleep_started)
        else -> resources.getString(R.string.positive_reinforcement_title_resisted)
    }

    val resolvedTargetLabel = if (
        snapshot.targetLabel == PositiveReinforcementPresentation.SLEEP_MODE_SENTINEL_LABEL
    ) {
        resources.getString(R.string.positive_reinforcement_sleep_mode_label)
    } else {
        snapshot.targetLabel
    }

    val animatedTotal = remember(snapshot.totalSuccessCount, countRollProgress.value) {
        val target = snapshot.totalSuccessCount.coerceAtLeast(1)
        val start = if (target > 1) (target - 1).coerceAtLeast(1) else 1
        (start + (target - start) * countRollProgress.value).roundToInt().coerceIn(1, target)
    }
    val totalCountText = resources.getString(R.string.positive_reinforcement_total_count, animatedTotal)
    val todayCountText = resources.getString(R.string.positive_reinforcement_today_count, snapshot.todaySuccessCount)
    val streakText = if (snapshot.streakDays >= 2) {
        resources.getString(R.string.positive_reinforcement_streak_days, snapshot.streakDays)
    } else {
        null
    }

    val semanticSummary = buildString {
        append(badgeText)
        append("，")
        append(headlineText)
        if (resolvedTargetLabel.isNotBlank()) {
            append("，")
            append(resolvedTargetLabel)
        }
        append("，")
        append(resources.getString(R.string.positive_reinforcement_total_count, snapshot.totalSuccessCount))
        if (streakText != null) {
            append("，")
            append(streakText)
        }
        for (metric in metrics) {
            append("，")
            append(metricLabel(metric.kind))
            append(" ")
            append(PositiveReinforcementPresentation.formatDuration(metric.durationMs, durationLabels))
        }
    }

    val cardShape = RoundedCornerShape(LiquidGlassShapes.DialogRadius)
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .widthIn(max = 360.dp)
            .graphicsLayer {
                scaleX = cardScale.value
                scaleY = cardScale.value
                alpha = cardAlpha.value
            },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = colors.cardBg,
            shape = cardShape,
            border = BorderStroke(1.dp, colors.borderBrush),
            shadowElevation = if (a11y.reduceTransparency) 4.dp else 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    contentDescription = semanticSummary
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = resources.getString(R.string.positive_reinforcement_dismiss_hint),
                    onClick = onDismiss,
                ),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Subtle top radial ambient glow + procedural confetti/starlight canvas
                if (!a11y.reduceMotion && particleProgress.value > 0f && particleProgress.value < 1f) {
                    CelebrationParticleLayer(
                        particles = particles,
                        progress = particleProgress.value,
                        paletteColors = colors.particleColors,
                        calmStarlight = calmStarlight,
                        modifier = Modifier.matchParentSize(),
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Animated Medal + Expanding Halo
                    PositiveCelebrationMedal(
                        emblem = emblem,
                        accent = colors.accent,
                        accentDeep = colors.accentDeep,
                        glow = colors.glow,
                        drawProgress = emblemProgress.value,
                        haloProgress = haloProgress.value,
                        reduceMotion = a11y.reduceMotion,
                    )

                    // Category / Milestone Badge Pill
                    OverlayStatusPill(
                        text = badgeText,
                        containerColor = colors.badgeBg,
                        contentColor = colors.badgeFg,
                    )

                    // Headline + Target subtitle
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = headlineText,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.cardText,
                            textAlign = TextAlign.Center,
                        )
                        if (resolvedTargetLabel.isNotBlank()) {
                            Text(
                                text = resolvedTargetLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.cardSubtext,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    // Achievement Chips: Total count, Today count, Streak flame
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ReinforcementStatChip(
                            text = totalCountText,
                            bg = colors.accent.copy(alpha = 0.16f),
                            fg = colors.accent,
                            bold = true,
                        )
                        ReinforcementStatChip(
                            text = todayCountText,
                            bg = colors.insetBg,
                            fg = colors.cardSubtext,
                            bold = false,
                        )
                        if (streakText != null) {
                            ReinforcementStatChip(
                                text = streakText,
                                bg = Color(0xFFF59E0B).copy(alpha = 0.18f),
                                fg = Color(0xFFF59E0B),
                                bold = true,
                            )
                        }
                    }

                    // Concrete Duration Feedback Panel
                    if (metrics.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.insetBg)
                                .border(
                                    0.5.dp,
                                    colors.accent.copy(alpha = 0.22f),
                                    RoundedCornerShape(16.dp),
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            metrics.forEach { metric ->
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = metricLabel(metric.kind),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.cardSubtext,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = PositiveReinforcementPresentation.formatDuration(
                                            metric.durationMs,
                                            durationLabels,
                                        ),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = if (metric.emphasize) colors.accent else colors.cardText,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    if (showGardenHint) {
                        val whisperText = when (
                            io.github.wskeei.swipegap.util.DigitalGardenEngine.resolveGrowthWhisper(snapshot.eventType)
                        ) {
                            io.github.wskeei.swipegap.util.DigitalGardenEngine.GardenGrowthWhisper.STEM_GROWN ->
                                resources.getString(R.string.digital_garden_whisper_stem)
                            io.github.wskeei.swipegap.util.DigitalGardenEngine.GardenGrowthWhisper.BLOOM_OPENED ->
                                resources.getString(R.string.digital_garden_whisper_bloom)
                            io.github.wskeei.swipegap.util.DigitalGardenEngine.GardenGrowthWhisper.NIGHT_VEIL ->
                                resources.getString(R.string.digital_garden_whisper_night)
                            io.github.wskeei.swipegap.util.DigitalGardenEngine.GardenGrowthWhisper.DEW_SETTLED ->
                                resources.getString(R.string.digital_garden_whisper_dew)
                        }
                        Text(
                            text = whisperText,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.cardSubtext.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                        )
                    }

                    // Dismiss CTA pill + subtle auto-dismiss bar
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val ctaText = resources.getString(
                            if (calmStarlight) R.string.positive_reinforcement_dismiss_sleep
                            else R.string.positive_reinforcement_dismiss_default,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(colors.accent.copy(alpha = if (calmStarlight) 0.24f else 0.16f))
                                .clickable(role = Role.Button, onClick = onDismiss)
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = ctaText,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.accent,
                            )
                        }

                        if (autoDismissProgress != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.45f)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(colors.cardSubtext.copy(alpha = 0.18f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(autoDismissProgress.coerceIn(0f, 1f))
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent.copy(alpha = 0.72f)),
                                )
                            }
                        } else if (showDismissHint) {
                            Spacer(modifier = Modifier.height(2.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun metricLabel(kind: MetricKind): String {
    val resources = LocalResources.current
    return when (kind) {
        MetricKind.USED -> resources.getString(R.string.positive_reinforcement_metric_used)
        MetricKind.SAVED -> resources.getString(R.string.positive_reinforcement_metric_saved)
        MetricKind.TOTAL_SAVED -> resources.getString(R.string.positive_reinforcement_metric_total_saved)
        MetricKind.PLANNED -> resources.getString(R.string.positive_reinforcement_metric_planned)
        MetricKind.FOCUSED -> resources.getString(R.string.positive_reinforcement_metric_focused)
    }
}

@Composable
private fun ReinforcementStatChip(
    text: String,
    bg: Color,
    fg: Color,
    bold: Boolean,
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun PositiveCelebrationMedal(
    emblem: EmblemKind,
    accent: Color,
    accentDeep: Color,
    glow: Color,
    drawProgress: Float,
    haloProgress: Float,
    reduceMotion: Boolean,
) {
    val medalSize = 76.dp
    val popScale = if (reduceMotion) {
        1f
    } else {
        // Gentle celebratory pop peaking right as the stroke finishes
        1f + 0.08f * sin(drawProgress * PI).toFloat()
    }

    Box(
        modifier = Modifier.size(96.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = popScale
                    scaleY = popScale
                },
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = medalSize.toPx() / 2f

            // Expanding translucent halo shockwave ring
            if (!reduceMotion && haloProgress > 0f && haloProgress < 1f) {
                val ringRadius = baseRadius * (1.0f + haloProgress * 0.56f)
                val ringAlpha = (1f - haloProgress) * 0.52f
                drawCircle(
                    color = glow.copy(alpha = ringAlpha),
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = (3.5f * (1f - haloProgress) + 1f).dp.toPx()),
                )
            }

            // Soft radial ambient glow behind medal
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glow.copy(alpha = 0.28f), Color.Transparent),
                    center = center,
                    radius = baseRadius * 1.45f,
                ),
                radius = baseRadius * 1.45f,
                center = center,
            )

            // Glossy Liquid Glass circular medal body
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(accent, accentDeep),
                    start = Offset(center.x - baseRadius, center.y - baseRadius),
                    end = Offset(center.x + baseRadius, center.y + baseRadius),
                ),
                radius = baseRadius,
                center = center,
            )

            // Specular upper glass crescent sheen
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.34f), Color.Transparent),
                    startY = center.y - baseRadius,
                    endY = center.y + baseRadius * 0.1f,
                ),
                radius = baseRadius - 1.dp.toPx(),
                center = center,
            )

            // Crisp outer glass rim
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = baseRadius,
                center = center,
                style = Stroke(width = 1.25.dp.toPx()),
            )

            // Animated inner emblem
            when (emblem) {
                EmblemKind.CHECK_SPARK -> drawAnimatedCheckmark(center, baseRadius, drawProgress)
                EmblemKind.SHIELD_CHECK -> drawAnimatedShieldCheck(center, baseRadius, drawProgress)
                EmblemKind.FOCUS_BOLT -> drawAnimatedFocusTarget(center, baseRadius, drawProgress)
                EmblemKind.MOON_STARS -> drawAnimatedMoonAndStars(center, baseRadius, drawProgress)
                EmblemKind.TROPHY_STAR -> drawAnimatedMilestoneStar(center, baseRadius, drawProgress)
            }
        }
    }
}

private fun DrawScope.drawAnimatedCheckmark(center: Offset, r: Float, progress: Float) {
    val fullPath = Path().apply {
        moveTo(center.x - r * 0.34f, center.y + r * 0.02f)
        lineTo(center.x - r * 0.08f, center.y + r * 0.28f)
        lineTo(center.x + r * 0.38f, center.y - r * 0.24f)
    }
    drawMeasuredStroke(fullPath, progress, Color.White, strokeWidth = 4.2.dp.toPx())
}

private fun DrawScope.drawAnimatedShieldCheck(center: Offset, r: Float, progress: Float) {
    val shield = Path().apply {
        moveTo(center.x, center.y - r * 0.48f)
        lineTo(center.x + r * 0.38f, center.y - r * 0.30f)
        lineTo(center.x + r * 0.34f, center.y + r * 0.12f)
        cubicTo(
            center.x + r * 0.26f, center.y + r * 0.36f,
            center.x + r * 0.08f, center.y + r * 0.48f,
            center.x, center.y + r * 0.52f,
        )
        cubicTo(
            center.x - r * 0.08f, center.y + r * 0.48f,
            center.x - r * 0.26f, center.y + r * 0.36f,
            center.x - r * 0.34f, center.y + r * 0.12f,
        )
        lineTo(center.x - r * 0.38f, center.y - r * 0.30f)
        close()
    }
    val shieldAlpha = (progress * 1.4f).coerceIn(0f, 1f)
    drawPath(
        path = shield,
        color = Color.White.copy(alpha = 0.24f * shieldAlpha),
    )
    drawPath(
        path = shield,
        color = Color.White.copy(alpha = 0.85f * shieldAlpha),
        style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round),
    )
    val checkProgress = ((progress - 0.22f) / 0.78f).coerceIn(0f, 1f)
    val check = Path().apply {
        moveTo(center.x - r * 0.18f, center.y + r * 0.02f)
        lineTo(center.x - r * 0.03f, center.y + r * 0.17f)
        lineTo(center.x + r * 0.22f, center.y - r * 0.14f)
    }
    drawMeasuredStroke(check, checkProgress, Color.White, strokeWidth = 3.2.dp.toPx())
}

private fun DrawScope.drawAnimatedFocusTarget(center: Offset, r: Float, progress: Float) {
    val ringAlpha = (progress * 1.3f).coerceIn(0f, 1f)
    drawCircle(
        color = Color.White.copy(alpha = 0.85f * ringAlpha),
        radius = r * 0.46f * (0.7f + 0.3f * ringAlpha),
        center = center,
        style = Stroke(width = 2.6.dp.toPx()),
    )
    val innerCheck = ((progress - 0.2f) / 0.8f).coerceIn(0f, 1f)
    drawCircle(
        color = Color.White.copy(alpha = innerCheck),
        radius = r * 0.16f * innerCheck,
        center = center,
    )
    // Four crisp compass ticks
    val tickLen = r * 0.14f * innerCheck
    val outer = r * 0.54f
    for (angleDeg in listOf(0f, 90f, 180f, 270f)) {
        val rad = angleDeg * (PI / 180.0)
        val dx = cos(rad).toFloat()
        val dy = sin(rad).toFloat()
        drawLine(
            color = Color.White.copy(alpha = 0.9f * innerCheck),
            start = Offset(center.x + dx * (outer - tickLen), center.y + dy * (outer - tickLen)),
            end = Offset(center.x + dx * (outer + tickLen * 0.5f), center.y + dy * (outer + tickLen * 0.5f)),
            strokeWidth = 2.4.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawAnimatedMoonAndStars(center: Offset, r: Float, progress: Float) {
    val alpha = progress.coerceIn(0f, 1f)
    // Crisp crescent moon using two overlapping arcs in a path
    val moonRadius = r * 0.42f
    val moonPath = Path().apply {
        val steps = 36
        for (i in 0..steps) {
            val t = (-0.72 * PI) + (1.44 * PI * i / steps)
            val x = center.x - r * 0.04f + cos(t).toFloat() * moonRadius
            val y = center.y + sin(t).toFloat() * moonRadius
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        for (i in steps downTo 0) {
            val t = (-0.58 * PI) + (1.16 * PI * i / steps)
            val x = center.x + r * 0.18f + cos(t).toFloat() * (moonRadius * 0.82f)
            val y = center.y - r * 0.08f + sin(t).toFloat() * (moonRadius * 0.82f)
            lineTo(x, y)
        }
        close()
    }
    drawPath(path = moonPath, color = Color(0xFFFFF8DC).copy(alpha = alpha))

    // Two twinkling four-point stars beside the crescent
    val starAlpha = ((progress - 0.35f) / 0.65f).coerceIn(0f, 1f)
    if (starAlpha > 0f) {
        drawFourPointStar(
            center = Offset(center.x + r * 0.28f, center.y - r * 0.22f),
            radius = r * 0.14f * starAlpha,
            color = Color(0xFFFDE68A).copy(alpha = starAlpha),
        )
        drawFourPointStar(
            center = Offset(center.x + r * 0.16f, center.y + r * 0.24f),
            radius = r * 0.09f * starAlpha,
            color = Color.White.copy(alpha = starAlpha * 0.85f),
        )
    }
}

private fun DrawScope.drawAnimatedMilestoneStar(center: Offset, r: Float, progress: Float) {
    val scale = progress.coerceIn(0f, 1f)
    if (scale <= 0f) return
    val outerR = r * 0.50f * scale
    val innerR = outerR * 0.45f
    val starPath = Path().apply {
        for (i in 0 until 10) {
            val angle = (-PI / 2.0) + (i * PI / 5.0)
            val rad = if (i % 2 == 0) outerR else innerR
            val x = center.x + cos(angle).toFloat() * rad
            val y = center.y + sin(angle).toFloat() * rad
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    drawPath(path = starPath, color = Color.White.copy(alpha = 0.96f))
}

private fun DrawScope.drawMeasuredStroke(
    fullPath: Path,
    progress: Float,
    color: Color,
    strokeWidth: Float,
) {
    if (progress <= 0f) return
    val measure = PathMeasure().apply { setPath(fullPath, false) }
    val segment = Path()
    measure.getSegment(0f, measure.length * progress.coerceIn(0f, 1f), segment, true)
    drawPath(
        path = segment,
        color = color,
        style = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        ),
    )
}

private fun DrawScope.drawFourPointStar(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path = path, color = color)
}

@Composable
private fun CelebrationParticleLayer(
    particles: List<CelebrationParticle>,
    progress: Float,
    paletteColors: List<Color>,
    calmStarlight: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (size.width <= 1f || size.height <= 1f) return@Canvas
        val origin = Offset(size.width * 0.5f, 68.dp.toPx().coerceAtMost(size.height * 0.35f))
        val spread = maxOf(size.width, size.height) * 0.58f

        for (p in particles) {
            val color = paletteColors[p.colorIndex % paletteColors.size]
            val pxSize = p.sizeDp.dp.toPx()

            if (calmStarlight) {
                // Slow rising firefly/starlight drift with soft twinkle
                val ease = FastOutSlowInEasing.transform(progress)
                val x = size.width * (0.5f + p.startOffsetX) +
                    sin(progress * 4.5f + p.flutterPhase) * 14.dp.toPx()
                val y = size.height * p.startOffsetY - ease * size.height * 0.42f * p.speedFraction
                val twinkle = (0.45f + 0.55f * sin(progress * 8f + p.flutterPhase)).coerceIn(0f, 1f)
                val fade = when {
                    progress < 0.2f -> progress / 0.2f
                    progress > 0.72f -> ((1f - progress) / 0.28f).coerceIn(0f, 1f)
                    else -> 1f
                }
                val alpha = (fade * twinkle * 0.82f).coerceIn(0f, 1f)
                if (alpha > 0.02f) {
                    if (p.shape == ParticleShape.STAR) {
                        drawFourPointStar(Offset(x, y), pxSize * 0.9f, color.copy(alpha = alpha))
                    } else {
                        drawCircle(color.copy(alpha = alpha), radius = pxSize * 0.45f, center = Offset(x, y))
                    }
                }
            } else {
                // Duolingo-style radial burst with drag + gravity arc + spin
                val drag = 1f - (1f - progress) * (1f - progress) * (1f - progress)
                val distance = spread * p.speedFraction * drag
                val gravityY = progress * progress * size.height * 0.34f
                val flutterX = sin(progress * 10f + p.flutterPhase) * 7.dp.toPx() * progress
                val x = origin.x + cos(p.angleRad) * distance + flutterX
                val y = origin.y + sin(p.angleRad) * distance + gravityY
                val alpha = if (progress > 0.65f) {
                    ((1f - progress) / 0.35f).coerceIn(0f, 1f)
                } else {
                    1f
                }
                if (alpha > 0.02f) {
                    val particleColor = color.copy(alpha = alpha * 0.92f)
                    rotate(degrees = p.spinSpeed * progress, pivot = Offset(x, y)) {
                        when (p.shape) {
                            ParticleShape.PILL -> drawRoundRect(
                                color = particleColor,
                                topLeft = Offset(x - pxSize * 0.9f, y - pxSize * 0.35f),
                                size = Size(pxSize * 1.8f, pxSize * 0.7f),
                                cornerRadius = CornerRadius(pxSize * 0.35f, pxSize * 0.35f),
                            )

                            ParticleShape.DIAMOND -> {
                                val d = Path().apply {
                                    moveTo(x, y - pxSize * 0.7f)
                                    lineTo(x + pxSize * 0.55f, y)
                                    lineTo(x, y + pxSize * 0.7f)
                                    lineTo(x - pxSize * 0.55f, y)
                                    close()
                                }
                                drawPath(d, particleColor)
                            }

                            ParticleShape.STAR -> drawFourPointStar(
                                Offset(x, y),
                                pxSize * 0.85f,
                                particleColor,
                            )

                            ParticleShape.CIRCLE -> drawCircle(
                                color = particleColor,
                                radius = pxSize * 0.42f,
                                center = Offset(x, y),
                            )
                        }
                    }
                }
            }
        }
    }
}
