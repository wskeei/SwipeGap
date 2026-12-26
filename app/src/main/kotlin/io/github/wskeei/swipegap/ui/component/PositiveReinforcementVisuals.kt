package io.github.wskeei.swipegap.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class CelebrationPalette(
    val accent: Color,
    val accentDeep: Color,
    val glow: Color,
    val auroraSecondary: Color,
    val rayColor: Color,
    val scrimTop: Color,
    val scrimBottom: Color,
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
    val cardAlpha = if (reduceTransparency) 0.98f else if (forceDark) 0.88f else 0.93f
    return when (theme) {
        CelebrationTheme.EMERALD_WIN -> CelebrationPalette(
            accent = if (forceDark) LiquidGlassColors.DarkGreen else LiquidGlassColors.LightGreen,
            accentDeep = Color(0xFF0E9F58),
            glow = Color(0xFF34C759),
            auroraSecondary = Color(0xFF2DD4BF),
            rayColor = Color(0xFF4ADE80),
            scrimTop = if (forceDark) Color(0xFF07160F) else Color(0xFFEBF9F0),
            scrimBottom = if (forceDark) Color(0xFF0B1114) else Color(0xFFF6FBF8),
            badgeBg = if (forceDark) Color(0xFF133A22) else Color(0xFFE4F8EA),
            badgeFg = if (forceDark) Color(0xFF7BE89A) else Color(0xFF126B31),
            cardBg = (if (forceDark) Color(0xFF131B18) else Color(0xFFFFFFFF)).copy(alpha = cardAlpha),
            cardText = if (forceDark) Color(0xFFF5F7F6) else Color(0xFF131A16),
            cardSubtext = if (forceDark) Color(0xFFB3C5BA) else Color(0xFF4D5E54),
            insetBg = if (forceDark) Color(0xFF1C2823).copy(alpha = 0.86f) else Color(0xFFF0F8F3),
            borderBrush = Brush.linearGradient(
                listOf(
                    Color(0xFF34C759).copy(alpha = if (forceDark) 0.62f else 0.44f),
                    Color.White.copy(alpha = if (forceDark) 0.18f else 0.80f),
                    Color(0xFF2DD4BF).copy(alpha = if (forceDark) 0.38f else 0.28f),
                ),
            ),
            particleColors = listOf(
                Color(0xFF34C759),
                Color(0xFF2DD4BF),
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
            auroraSecondary = Color(0xFFFF7A59),
            rayColor = Color(0xFFFDE047),
            scrimTop = if (forceDark) Color(0xFF1A1205) else Color(0xFFFFF8E6),
            scrimBottom = if (forceDark) Color(0xFF120E0B) else Color(0xFFFFFCF5),
            badgeBg = if (forceDark) Color(0xFF3A2A0A) else Color(0xFFFFF4D6),
            badgeFg = if (forceDark) Color(0xFFFFDA6B) else Color(0xFF8A5200),
            cardBg = (if (forceDark) Color(0xFF1C1710) else Color(0xFFFFFEFA)).copy(alpha = cardAlpha),
            cardText = if (forceDark) Color(0xFFFFFBF0) else Color(0xFF1E1810),
            cardSubtext = if (forceDark) Color(0xFFD6C5A5) else Color(0xFF66573E),
            insetBg = if (forceDark) Color(0xFF2A2215).copy(alpha = 0.88f) else Color(0xFFFAF3E3),
            borderBrush = Brush.linearGradient(
                listOf(
                    Color(0xFFFFD60A).copy(alpha = if (forceDark) 0.74f else 0.56f),
                    Color(0xFFF59E0B).copy(alpha = 0.38f),
                    Color(0xFFFFE57F).copy(alpha = if (forceDark) 0.56f else 0.44f),
                ),
            ),
            particleColors = listOf(
                Color(0xFFFFD60A),
                Color(0xFFF59E0B),
                Color(0xFFFF8A3D),
                Color(0xFF34C759),
                Color(0xFF38BDF8),
                Color(0xFFF472B6),
            ),
        )

        CelebrationTheme.SKY_FOCUS -> CelebrationPalette(
            accent = if (forceDark) LiquidGlassColors.DarkBlue else LiquidGlassColors.LightBlue,
            accentDeep = Color(0xFF2563EB),
            glow = Color(0xFF38BDF8),
            auroraSecondary = Color(0xFF818CF8),
            rayColor = Color(0xFF60A5FA),
            scrimTop = if (forceDark) Color(0xFF071224) else Color(0xFFEAF4FF),
            scrimBottom = if (forceDark) Color(0xFF0B101B) else Color(0xFFF6FAFF),
            badgeBg = if (forceDark) Color(0xFF0E2944) else Color(0xFFE5F2FF),
            badgeFg = if (forceDark) Color(0xFF88C8FF) else Color(0xFF004C99),
            cardBg = (if (forceDark) Color(0xFF121926) else Color(0xFFFFFFFF)).copy(alpha = cardAlpha),
            cardText = if (forceDark) Color(0xFFF2F7FF) else Color(0xFF121A26),
            cardSubtext = if (forceDark) Color(0xFFAABDD4) else Color(0xFF4D5D73),
            insetBg = if (forceDark) Color(0xFF1A2538).copy(alpha = 0.88f) else Color(0xFFEEF5FE),
            borderBrush = Brush.linearGradient(
                listOf(
                    Color(0xFF38BDF8).copy(alpha = if (forceDark) 0.62f else 0.46f),
                    Color.White.copy(alpha = if (forceDark) 0.18f else 0.80f),
                    Color(0xFF6366F1).copy(alpha = if (forceDark) 0.42f else 0.28f),
                ),
            ),
            particleColors = listOf(
                Color(0xFF38BDF8),
                Color(0xFF0A84FF),
                Color(0xFF5EEAD4),
                Color(0xFFA78BFA),
                Color(0xFFFFD60A),
                Color(0xFF34C759),
            ),
        )

        CelebrationTheme.INDIGO_SLEEP -> CelebrationPalette(
            accent = Color(0xFF818CF8),
            accentDeep = Color(0xFF4F46E5),
            glow = Color(0xFFA5B4FC),
            auroraSecondary = Color(0xFF4CC3D9),
            rayColor = Color(0xFFC7D2FE),
            scrimTop = Color(0xFF06091A),
            scrimBottom = Color(0xFF11193B),
            badgeBg = Color(0xFF232654),
            badgeFg = Color(0xFFC7D2FE),
            cardBg = Color(0xFF12162E).copy(alpha = cardAlpha),
            cardText = Color(0xFFF2F4FF),
            cardSubtext = Color(0xFFAAB3DA),
            insetBg = Color(0xFF1B2040).copy(alpha = 0.86f),
            borderBrush = Brush.linearGradient(
                listOf(
                    Color(0xFFA5B4FC).copy(alpha = 0.50f),
                    Color(0xFF6366F1).copy(alpha = 0.22f),
                    Color(0xFFFDE68A).copy(alpha = 0.32f),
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

/**
 * Immersive full-screen positive reinforcement celebration stage used by both the system
 * overlay service and the Settings interactive preview.
 *
 * Combines:
 * - Full-screen themed atmospheric backdrop (blur-aware scrim + aurora glow + sunburst rays +
 *   dual full-screen expanding shockwave rings)
 * - Multi-wave full-screen confetti, curling ribbons & 3D tumbling foil (background & foreground depth)
 * - Centered hero Liquid Glass medal & achievement panel with elastic spring choreography
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PositiveReinforcementFullScreenStage(
    snapshot: Snapshot,
    replayKey: Int = 0,
    autoDismissProgress: Float? = null,
    isWindowBlurActive: Boolean = false,
    tapBackdropToDismiss: Boolean = true,
    showDismissHint: Boolean = true,
    showGardenHint: Boolean = false,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    bottomOverlayContent: (@Composable BoxScope.() -> Unit)? = null,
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

    val backdropAlpha = remember(replayKey) { Animatable(0f) }
    val medalScale = remember(replayKey) { Animatable(if (a11y.reduceMotion) 1f else 0.42f) }
    val cardScale = remember(replayKey) { Animatable(if (a11y.reduceMotion) 1f else 0.88f) }
    val cardAlpha = remember(replayKey) { Animatable(0f) }
    val cardOffsetDp = remember(replayKey) { Animatable(if (a11y.reduceMotion) 0f else 28f) }
    val emblemProgress = remember(replayKey) { Animatable(if (a11y.reduceMotion) 1f else 0f) }
    val haloProgress = remember(replayKey) { Animatable(0f) }
    val secondaryHaloProgress = remember(replayKey) { Animatable(0f) }
    val particleProgress = remember(replayKey) { Animatable(0f) }
    val countRollProgress = remember(replayKey) { Animatable(if (a11y.reduceMotion) 1f else 0f) }

    val particleDurationMs = remember(snapshot) {
        PositiveReinforcementPresentation.particleAnimationDurationMs(snapshot)
    }

    LaunchedEffect(replayKey, snapshot.occurredAt, a11y.reduceMotion, particleDurationMs) {
        if (a11y.reduceMotion) {
            backdropAlpha.animateTo(1f, tween(160))
            medalScale.snapTo(1f)
            cardScale.snapTo(1f)
            cardOffsetDp.snapTo(0f)
            emblemProgress.snapTo(1f)
            haloProgress.snapTo(0f)
            secondaryHaloProgress.snapTo(0f)
            particleProgress.snapTo(0f)
            countRollProgress.snapTo(1f)
            cardAlpha.animateTo(1f, tween(160))
        } else {
            launch { backdropAlpha.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
            launch {
                medalScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = if (calmStarlight) 0.84f else 0.56f,
                        stiffness = if (calmStarlight) 260f else 380f,
                    ),
                )
            }
            launch {
                delay(55)
                cardAlpha.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
            }
            launch {
                delay(55)
                cardScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = if (calmStarlight) 0.84f else 0.66f,
                        stiffness = if (calmStarlight) 280f else 390f,
                    ),
                )
            }
            launch {
                delay(55)
                cardOffsetDp.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = 340f,
                    ),
                )
            }
            launch {
                delay(70)
                haloProgress.animateTo(
                    1f,
                    tween(
                        durationMillis = if (calmStarlight) 1_400 else 960,
                        easing = FastOutSlowInEasing,
                    ),
                )
            }
            launch {
                delay(210)
                secondaryHaloProgress.animateTo(
                    1f,
                    tween(
                        durationMillis = if (calmStarlight) 1_550 else 1_120,
                        easing = FastOutSlowInEasing,
                    ),
                )
            }
            launch {
                delay(105)
                emblemProgress.animateTo(
                    1f,
                    tween(
                        durationMillis = if (calmStarlight) 680 else 480,
                        easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                    ),
                )
            }
            launch {
                delay(85)
                particleProgress.animateTo(
                    1f,
                    tween(durationMillis = particleDurationMs, easing = LinearEasing),
                )
            }
            launch {
                delay(160)
                countRollProgress.animateTo(
                    1f,
                    tween(durationMillis = 560, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    val particles = remember(snapshot.occurredAt, replayKey, calmStarlight, snapshot.isMilestone) {
        PositiveReinforcementPresentation.generateParticles(
            seed = snapshot.occurredAt xor (replayKey.toLong() * 31_337L),
            count = PositiveReinforcementPresentation.particleCount(snapshot),
            calmStarlight = calmStarlight,
            isMilestone = snapshot.isMilestone,
        )
    }
    val backgroundParticles = remember(particles) { particles.filter { !it.foreground } }
    val foregroundParticles = remember(particles) { particles.filter { it.foreground } }


    val badgeText = resolveBadgeText(snapshot)
    val headlineText = resolveHeadlineText(snapshot)
    val resolvedTargetLabel = if (
        snapshot.targetLabel == PositiveReinforcementPresentation.SLEEP_MODE_SENTINEL_LABEL
    ) {
        resources.getString(R.string.positive_reinforcement_sleep_mode_label)
    } else {
        snapshot.targetLabel
    }

    val animatedTotal by remember(snapshot.totalSuccessCount, countRollProgress) {
        val target = snapshot.totalSuccessCount.coerceAtLeast(1)
        val start = if (target > 1) (target - 1).coerceAtLeast(1) else 1
        derivedStateOf { (start + (target - start) * countRollProgress.value).roundToInt().coerceIn(1, target) }
    }
    val totalCountText = resources.getString(R.string.positive_reinforcement_total_count, animatedTotal)
    val todayCountText = resources.getString(R.string.positive_reinforcement_today_count, snapshot.todaySuccessCount)
    val streakText = if (snapshot.streakDays >= 2) {
        resources.getString(R.string.positive_reinforcement_streak_days, snapshot.streakDays)
    } else {
        null
    }

    val semanticSummary = buildSemanticSummary(
        snapshot = snapshot,
        badgeText = badgeText,
        headlineText = headlineText,
        resolvedTargetLabel = resolvedTargetLabel,
        streakText = streakText,
        metrics = metrics,
        durationLabels = durationLabels,
    )

    val backdropInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (tapBackdropToDismiss) {
                    Modifier.clickable(
                        interactionSource = backdropInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = resources.getString(R.string.positive_reinforcement_dismiss_hint),
                        onClick = onDismiss,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        // Layer 1: Full-screen atmospheric backdrop, sunburst/aurora, and expanding shockwaves
        FullScreenCelebrationBackdrop(
            colors = colors,
            isDark = paletteState.isDark || calmStarlight,
            isWindowBlurActive = isWindowBlurActive,
            reduceTransparency = a11y.reduceTransparency,
            reduceMotion = a11y.reduceMotion,
            calmStarlight = calmStarlight,
            isMilestone = snapshot.isMilestone,
            backdropAlpha = { backdropAlpha.value },
            haloProgress = { haloProgress.value },
            secondaryHaloProgress = { secondaryHaloProgress.value },
            modifier = Modifier.fillMaxSize(),
        )

        // Layer 2: Background full-screen confetti, curling ribbons, and starlight
        if (!a11y.reduceMotion) {
            CelebrationParticleLayer(
                particles = backgroundParticles,
                progress = { particleProgress.value },
                paletteColors = colors.particleColors,
                calmStarlight = calmStarlight,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Layer 3: Centered full-screen hero composition
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            val compactHeight = maxHeight < 600.dp
            val hasBottomDock = bottomOverlayContent != null
            val medalStageSize = if (compactHeight) 96.dp else 124.dp
            val medalBodySize = if (compactHeight) 74.dp else 94.dp
            val topPad = if (compactHeight) 16.dp else 28.dp
            val bottomPad = when {
                hasBottomDock && compactHeight -> 148.dp
                hasBottomDock -> 176.dp
                compactHeight -> 18.dp
                else -> 36.dp
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = 22.dp,
                        end = 22.dp,
                        top = topPad,
                        bottom = bottomPad,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // Hero Floating Medal
                Box(
                    modifier = Modifier.graphicsLayer {
                        scaleX = medalScale.value
                        scaleY = medalScale.value
                        alpha = backdropAlpha.value
                    },
                ) {
                    PositiveCelebrationMedal(
                        emblem = emblem,
                        accent = colors.accent,
                        accentDeep = colors.accentDeep,
                        glow = colors.glow,
                        drawProgress = { emblemProgress.value },
                        haloProgress = { haloProgress.value },
                        reduceMotion = a11y.reduceMotion,
                        stageSize = medalStageSize,
                        medalSize = medalBodySize,
                    )
                }

                Spacer(modifier = Modifier.height(if (compactHeight) 12.dp else 18.dp))

                // Elevated Liquid Glass Achievement Card
                val cardShape = RoundedCornerShape(LiquidGlassShapes.DialogRadius)
                Surface(
                    color = colors.cardBg,
                    shape = cardShape,
                    border = BorderStroke(1.dp, colors.borderBrush),
                    shadowElevation = if (a11y.reduceTransparency) 4.dp else 18.dp,
                    modifier = Modifier
                        .widthIn(max = 400.dp)
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = cardScale.value
                            scaleY = cardScale.value
                            alpha = cardAlpha.value
                            translationY = cardOffsetDp.value.dp.toPx()
                        }
                        .semantics(mergeDescendants = true) {
                            contentDescription = semanticSummary
                        }
                        .then(
                            if (tapBackdropToDismiss) {
                                Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Button,
                                    onClickLabel = resources.getString(R.string.positive_reinforcement_dismiss_hint),
                                    onClick = onDismiss,
                                )
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = 24.dp,
                                vertical = if (compactHeight) 18.dp else 22.dp,
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (compactHeight) 10.dp else 14.dp),
                    ) {
                        OverlayStatusPill(
                            text = badgeText,
                            containerColor = colors.badgeBg,
                            contentColor = colors.badgeFg,
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = headlineText,
                                style = (
                                    if (compactHeight) MaterialTheme.typography.titleLarge
                                    else MaterialTheme.typography.headlineSmall
                                    ).copy(fontWeight = FontWeight.Bold),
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

                        if (metrics.isNotEmpty()) {
                            MetricsFeedbackPanel(
                                metrics = metrics,
                                durationLabels = durationLabels,
                                colors = colors,
                            )
                        }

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
                                    .background(colors.accent.copy(alpha = if (calmStarlight) 0.24f else 0.18f))
                                    .border(
                                        width = 0.75.dp,
                                        color = colors.accent.copy(alpha = 0.34f),
                                        shape = CircleShape,
                                    )
                                    .clickable(role = Role.Button, onClick = onDismiss)
                                    .padding(vertical = 12.dp),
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
                                            .background(colors.accent.copy(alpha = 0.76f)),
                                    )
                                }
                            }

                            if (showGardenHint && io.github.wskeei.swipegap.util.DigitalGardenEngine.isGardenEvent(snapshot.eventType)) {
                                val hint = when (io.github.wskeei.swipegap.util.DigitalGardenEngine.resolveGrowthWhisper(snapshot.eventType)) {
                                    io.github.wskeei.swipegap.util.DigitalGardenEngine.GardenGrowthWhisper.STEM_GROWN -> R.string.digital_garden_whisper_stem
                                    io.github.wskeei.swipegap.util.DigitalGardenEngine.GardenGrowthWhisper.BLOOM_OPENED -> R.string.digital_garden_whisper_bloom
                                    io.github.wskeei.swipegap.util.DigitalGardenEngine.GardenGrowthWhisper.NIGHT_VEIL -> R.string.digital_garden_whisper_night
                                    io.github.wskeei.swipegap.util.DigitalGardenEngine.GardenGrowthWhisper.DEW_SETTLED -> R.string.digital_garden_whisper_dew
                                }
                                Text(
                                    text = resources.getString(hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.cardSubtext.copy(alpha = 0.85f),
                                    textAlign = TextAlign.Center,
                                )
                            }

                            if (showDismissHint) {
                                Text(
                                    text = resources.getString(R.string.positive_reinforcement_dismiss_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.cardSubtext.copy(alpha = 0.78f),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Layer 4: Foreground confetti & curling ribbon accent pass for real spatial depth
        if (!a11y.reduceMotion) {
            CelebrationParticleLayer(
                particles = foregroundParticles,
                progress = { particleProgress.value },
                paletteColors = colors.particleColors,
                calmStarlight = calmStarlight,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Layer 5: Optional floating bottom overlay dock (used by Settings interactive preview)
        if (bottomOverlayContent != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.BottomCenter,
                content = bottomOverlayContent,
            )
        }
    }
}

/**
 * Standalone card composable retained for backwards compatibility if embedded in narrow containers.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PositiveReinforcementCelebrationCard(
    snapshot: Snapshot,
    replayKey: Int = 0,
    autoDismissProgress: Float? = null,
    showDismissHint: Boolean = true,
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

    val particleDurationMs = remember(snapshot) {
        PositiveReinforcementPresentation.particleAnimationDurationMs(snapshot)
    }

    LaunchedEffect(replayKey, snapshot.occurredAt, a11y.reduceMotion, particleDurationMs) {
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
                delay(100)
                particleProgress.animateTo(
                    1f,
                    tween(durationMillis = particleDurationMs, easing = LinearEasing),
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

    val particles = remember(snapshot.occurredAt, replayKey, calmStarlight, snapshot.isMilestone) {
        PositiveReinforcementPresentation.generateParticles(
            seed = snapshot.occurredAt xor (replayKey.toLong() * 31_337L),
            count = (PositiveReinforcementPresentation.particleCount(snapshot) / 2).coerceAtLeast(24),
            calmStarlight = calmStarlight,
            isMilestone = snapshot.isMilestone,
        )
    }

    val badgeText = resolveBadgeText(snapshot)
    val headlineText = resolveHeadlineText(snapshot)
    val resolvedTargetLabel = if (
        snapshot.targetLabel == PositiveReinforcementPresentation.SLEEP_MODE_SENTINEL_LABEL
    ) {
        resources.getString(R.string.positive_reinforcement_sleep_mode_label)
    } else {
        snapshot.targetLabel
    }

    val animatedTotal by remember(snapshot.totalSuccessCount, countRollProgress) {
        val target = snapshot.totalSuccessCount.coerceAtLeast(1)
        val start = if (target > 1) (target - 1).coerceAtLeast(1) else 1
        derivedStateOf { (start + (target - start) * countRollProgress.value).roundToInt().coerceIn(1, target) }
    }
    val totalCountText = resources.getString(R.string.positive_reinforcement_total_count, animatedTotal)
    val todayCountText = resources.getString(R.string.positive_reinforcement_today_count, snapshot.todaySuccessCount)
    val streakText = if (snapshot.streakDays >= 2) {
        resources.getString(R.string.positive_reinforcement_streak_days, snapshot.streakDays)
    } else {
        null
    }

    val semanticSummary = buildSemanticSummary(
        snapshot = snapshot,
        badgeText = badgeText,
        headlineText = headlineText,
        resolvedTargetLabel = resolvedTargetLabel,
        streakText = streakText,
        metrics = metrics,
        durationLabels = durationLabels,
    )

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
                if (!a11y.reduceMotion) {
                    CelebrationParticleLayer(
                        particles = particles,
                        progress = { particleProgress.value },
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
                    PositiveCelebrationMedal(
                        emblem = emblem,
                        accent = colors.accent,
                        accentDeep = colors.accentDeep,
                        glow = colors.glow,
                        drawProgress = { emblemProgress.value },
                        haloProgress = { haloProgress.value },
                        reduceMotion = a11y.reduceMotion,
                    )

                    OverlayStatusPill(
                        text = badgeText,
                        containerColor = colors.badgeBg,
                        contentColor = colors.badgeFg,
                    )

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

                    if (metrics.isNotEmpty()) {
                        MetricsFeedbackPanel(
                            metrics = metrics,
                            durationLabels = durationLabels,
                            colors = colors,
                        )
                    }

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
private fun FullScreenCelebrationBackdrop(
    colors: CelebrationPalette,
    isDark: Boolean,
    isWindowBlurActive: Boolean,
    reduceTransparency: Boolean,
    reduceMotion: Boolean,
    calmStarlight: Boolean,
    isMilestone: Boolean,
    backdropAlpha: () -> Float,
    haloProgress: () -> Float,
    secondaryHaloProgress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val scrimAlpha = when {
        reduceTransparency -> 0.96f
        calmStarlight && isWindowBlurActive -> 0.80f
        calmStarlight -> 0.94f
        isWindowBlurActive -> if (isDark) 0.68f else 0.74f
        else -> if (isDark) 0.88f else 0.90f
    }

    Box(
        modifier = modifier
            .drawBehind {
                val alpha = scrimAlpha * backdropAlpha().coerceIn(0f, 1f)
                drawRect(Brush.verticalGradient(listOf(
                    colors.scrimTop.copy(alpha = alpha),
                    colors.scrimBottom.copy(alpha = alpha),
                )))
            },
    ) {
        if (!reduceTransparency) {
            val rayPath = remember { Path() }
            // Keep ambient state reads in the draw phase: the achievement card does not
            // need to recompose every frame of the background animation.
            val ambientTransition = if (!reduceMotion) {
                rememberInfiniteTransition(label = "positive_fullscreen_ambient")
            } else {
                null
            }
            val ambientBreath = ambientTransition?.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = if (calmStarlight) 4_400 else 2_800, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "ambient_breath",
            )
            val rayRotation = if (!calmStarlight) {
                ambientTransition?.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 28_000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                    label = "ray_rotation",
                )
            } else {
                null
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                val w = size.width
                val h = size.height
                val backdropAlpha = backdropAlpha()
                val haloProgress = haloProgress()
                val secondaryHaloProgress = secondaryHaloProgress()
                val focal = Offset(w * 0.5f, h * 0.34f)
                val maxDim = maxOf(w, h)
                val breathe = ambientBreath?.value ?: 0.5f

                // Primary hero radial bloom spanning the viewport
                val primaryGlowAlpha = (
                    when {
                        calmStarlight -> 0.24f + 0.08f * breathe
                        isMilestone -> 0.34f + 0.08f * breathe
                        isDark -> 0.26f + 0.07f * breathe
                        else -> 0.20f + 0.06f * breathe
                    }
                    ) * backdropAlpha
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.glow.copy(alpha = primaryGlowAlpha),
                            colors.accent.copy(alpha = primaryGlowAlpha * 0.34f),
                            Color.Transparent,
                        ),
                        center = focal,
                        radius = maxDim * (0.62f + 0.06f * breathe),
                    ),
                    radius = maxDim * (0.62f + 0.06f * breathe),
                    center = focal,
                )

                // Twin lower-corner aurora washes anchoring the side party cannons / sleep glow
                val cornerAlpha = (if (calmStarlight) 0.14f else 0.16f) * backdropAlpha
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.auroraSecondary.copy(alpha = cornerAlpha * (0.85f + 0.25f * breathe)),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.10f, h * 0.84f),
                        radius = w * 0.72f,
                    ),
                    radius = w * 0.72f,
                    center = Offset(w * 0.10f, h * 0.84f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.glow.copy(alpha = cornerAlpha * (0.80f + 0.25f * (1f - breathe))),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.90f, h * 0.82f),
                        radius = w * 0.70f,
                    ),
                    radius = w * 0.70f,
                    center = Offset(w * 0.90f, h * 0.82f),
                )

                // Subtle rotating celebratory sunburst rays for daytime victories & milestones
                if (!calmStarlight && !reduceMotion) {
                    val rayCount = if (isMilestone) 10 else 8
                    val rayLength = maxDim * 0.92f
                    val rayAlpha = (if (isMilestone) 0.12f else 0.075f) * backdropAlpha * (0.85f + 0.15f * breathe)
                    val rayHalfAngle = if (isMilestone) 9.5f else 8.0f
                    for (i in 0 until rayCount) {
                        val centerDeg = (rayRotation?.value ?: 0f) + (360f / rayCount) * i
                        val a1 = (centerDeg - rayHalfAngle) * (PI / 180.0)
                        val a2 = (centerDeg + rayHalfAngle) * (PI / 180.0)
                        rayPath.reset()
                        rayPath.moveTo(focal.x, focal.y)
                        rayPath.lineTo(
                            focal.x + cos(a1).toFloat() * rayLength,
                            focal.y + sin(a1).toFloat() * rayLength,
                        )
                        rayPath.lineTo(
                            focal.x + cos(a2).toFloat() * rayLength,
                            focal.y + sin(a2).toFloat() * rayLength,
                        )
                        rayPath.close()
                        drawPath(
                            path = rayPath,
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    colors.rayColor.copy(alpha = rayAlpha),
                                    Color.Transparent,
                                ),
                                center = focal,
                                radius = rayLength * 0.82f,
                            ),
                        )
                    }
                }

                // Dual full-screen expanding luminous shockwave rings
                if (!reduceMotion && haloProgress > 0f && haloProgress < 1f) {
                    val ringRadius = maxDim * (0.08f + haloProgress * 0.74f)
                    val ringAlpha = (1f - haloProgress) * (1f - haloProgress) *
                        (if (calmStarlight) 0.28f else if (isMilestone) 0.56f else 0.44f)
                    drawCircle(
                        color = colors.glow.copy(alpha = ringAlpha),
                        radius = ringRadius,
                        center = focal,
                        style = Stroke(width = ((4.5f * (1f - haloProgress)) + 1.2f).dp.toPx()),
                    )
                }
                if (!reduceMotion && secondaryHaloProgress > 0f && secondaryHaloProgress < 1f) {
                    val ring2Radius = maxDim * (0.06f + secondaryHaloProgress * 0.82f)
                    val ring2Alpha = (1f - secondaryHaloProgress) * (1f - secondaryHaloProgress) *
                        (if (calmStarlight) 0.22f else if (isMilestone) 0.42f else 0.30f)
                    drawCircle(
                        color = colors.auroraSecondary.copy(alpha = ring2Alpha),
                        radius = ring2Radius,
                        center = focal,
                        style = Stroke(width = ((3.2f * (1f - secondaryHaloProgress)) + 0.9f).dp.toPx()),
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricsFeedbackPanel(
    metrics: List<PositiveReinforcementPresentation.MetricDisplay>,
    durationLabels: DurationLabels,
    colors: CelebrationPalette,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.insetBg)
            .border(
                0.5.dp,
                colors.accent.copy(alpha = 0.24f),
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

@Composable
private fun resolveBadgeText(snapshot: Snapshot): String {
    val resources = LocalResources.current
    return when {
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
}

@Composable
private fun resolveHeadlineText(snapshot: Snapshot): String {
    val resources = LocalResources.current
    return when (snapshot.eventType) {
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
}

@Composable
private fun buildSemanticSummary(
    snapshot: Snapshot,
    badgeText: String,
    headlineText: String,
    resolvedTargetLabel: String,
    streakText: String?,
    metrics: List<PositiveReinforcementPresentation.MetricDisplay>,
    durationLabels: DurationLabels,
): String {
    val resources = LocalResources.current
    return buildString {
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
    drawProgress: () -> Float,
    haloProgress: () -> Float,
    reduceMotion: Boolean,
    stageSize: Dp = 96.dp,
    medalSize: Dp = 76.dp,
) {
    Box(
        modifier = Modifier.size(stageSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val popScale = if (reduceMotion) 1f else 1f + 0.09f * sin(drawProgress() * PI).toFloat()
                    scaleX = popScale
                    scaleY = popScale
                },
        ) {
            val drawProgress = drawProgress()
            val haloProgress = haloProgress()
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = medalSize.toPx() / 2f

            // Expanding translucent halo shockwave ring around medal
            if (!reduceMotion && haloProgress > 0f && haloProgress < 1f) {
                val ringRadius = baseRadius * (1.0f + haloProgress * 0.62f)
                val ringAlpha = (1f - haloProgress) * 0.56f
                drawCircle(
                    color = glow.copy(alpha = ringAlpha),
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = (3.8f * (1f - haloProgress) + 1f).dp.toPx()),
                )
            }

            // Soft radial ambient glow behind medal
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glow.copy(alpha = 0.36f), Color.Transparent),
                    center = center,
                    radius = baseRadius * 1.55f,
                ),
                radius = baseRadius * 1.55f,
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
                    colors = listOf(Color.White.copy(alpha = 0.38f), Color.Transparent),
                    startY = center.y - baseRadius,
                    endY = center.y + baseRadius * 0.12f,
                ),
                radius = baseRadius - 1.dp.toPx(),
                center = center,
            )

            // Crisp outer glass rim
            drawCircle(
                color = Color.White.copy(alpha = 0.52f),
                radius = baseRadius,
                center = center,
                style = Stroke(width = 1.4.dp.toPx()),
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
    drawMeasuredStroke(fullPath, progress, Color.White, strokeWidth = (r * 0.115f).coerceAtLeast(3.8.dp.toPx()))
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
        color = Color.White.copy(alpha = 0.88f * shieldAlpha),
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
        color = Color.White.copy(alpha = 0.88f * ringAlpha),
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
    val tickLen = r * 0.14f * innerCheck
    val outer = r * 0.54f
    for (angleDeg in listOf(0f, 90f, 180f, 270f)) {
        val rad = angleDeg * (PI / 180.0)
        val dx = cos(rad).toFloat()
        val dy = sin(rad).toFloat()
        drawLine(
            color = Color.White.copy(alpha = 0.92f * innerCheck),
            start = Offset(center.x + dx * (outer - tickLen), center.y + dy * (outer - tickLen)),
            end = Offset(center.x + dx * (outer + tickLen * 0.5f), center.y + dy * (outer + tickLen * 0.5f)),
            strokeWidth = 2.4.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawAnimatedMoonAndStars(center: Offset, r: Float, progress: Float) {
    val alpha = progress.coerceIn(0f, 1f)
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

private fun DrawScope.drawFourPointStar(
    center: Offset,
    radius: Float,
    color: Color,
    path: Path = Path(),
) {
    path.reset()
    path.moveTo(center.x, center.y - radius)
    path.quadraticTo(center.x, center.y, center.x + radius, center.y)
    path.quadraticTo(center.x, center.y, center.x, center.y + radius)
    path.quadraticTo(center.x, center.y, center.x - radius, center.y)
    path.quadraticTo(center.x, center.y, center.x, center.y - radius)
    path.close()
    drawPath(path = path, color = color)
}

@Composable
private fun CelebrationParticleLayer(
    particles: List<CelebrationParticle>,
    progress: () -> Float,
    paletteColors: List<Color>,
    calmStarlight: Boolean,
    modifier: Modifier = Modifier,
) {
    val reusablePath = remember { Path() }
    Canvas(modifier = modifier) {
        if (size.width <= 1f || size.height <= 1f) return@Canvas
        val fraction = progress()
        if (fraction <= 0f || fraction >= 1f) return@Canvas
        val densityPx = density

        for (p in particles) {
            val sample = PositiveReinforcementPresentation.sampleParticle(
                particle = p,
                globalProgress = fraction,
                widthPx = size.width,
                heightPx = size.height,
                density = densityPx,
            ) ?: continue

            if (sample.alpha <= 0.02f) continue
            val baseColor = paletteColors[p.colorIndex % paletteColors.size]
            val pxSize = p.sizeDp.dp.toPx() * sample.scale

            // Cull particles far outside the visible viewport
            val cullMargin = pxSize * p.ribbonLengthRatio + 24f
            if (sample.x < -cullMargin || sample.x > size.width + cullMargin ||
                sample.y < -cullMargin || sample.y > size.height + cullMargin
            ) {
                continue
            }

            if (calmStarlight) {
                val center = Offset(sample.x, sample.y)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            baseColor.copy(alpha = sample.alpha * 0.34f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = pxSize * 2.1f,
                    ),
                    radius = pxSize * 2.1f,
                    center = center,
                )
                if (p.shape == ParticleShape.STAR) {
                    drawFourPointStar(center, pxSize * 0.95f, baseColor.copy(alpha = sample.alpha), reusablePath)
                } else {
                    drawCircle(
                        color = baseColor.copy(alpha = sample.alpha),
                        radius = pxSize * 0.48f,
                        center = center,
                    )
                }
            } else {
                val absTumble = abs(sample.tumbleCos)
                val tumbleScale = absTumble.coerceAtLeast(0.18f)
                // Simulate paper underside shading and metallic foil specular glint
                val shadedColor = when {
                    sample.tumbleCos < 0f -> lerp(baseColor, Color.Black, 0.16f)
                    absTumble > 0.88f -> lerp(baseColor, Color.White, 0.30f)
                    else -> baseColor
                }
                val particleColor = shadedColor.copy(alpha = sample.alpha * 0.94f)
                val center = Offset(sample.x, sample.y)

                rotate(degrees = sample.rotationDeg, pivot = center) {
                    when (p.shape) {
                        ParticleShape.RIBBON -> {
                            val ribbonLen = pxSize * p.ribbonLengthRatio
                            val halfLen = ribbonLen * 0.5f
                            val waveAmp = pxSize * 0.44f * (0.55f + 0.45f * tumbleScale)
                            val strokeW = (pxSize * 0.34f * (0.5f + 0.5f * tumbleScale))
                                .coerceAtLeast(1.8.dp.toPx())
                            reusablePath.reset()
                            val segments = 8
                            for (s in 0..segments) {
                                val frac = s.toFloat() / segments.toFloat()
                                val ry = center.y - halfLen + frac * ribbonLen
                                val rx = center.x + sin(frac * 2.2f * PI.toFloat() + sample.ribbonPhase) * waveAmp
                                if (s == 0) reusablePath.moveTo(rx, ry) else reusablePath.lineTo(rx, ry)
                            }
                            drawPath(
                                path = reusablePath,
                                color = particleColor,
                                style = Stroke(
                                    width = strokeW,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                            // Satin highlight along ribbon crest
                            if (absTumble > 0.65f) {
                                drawPath(
                                    path = reusablePath,
                                    color = Color.White.copy(alpha = sample.alpha * 0.28f),
                                    style = Stroke(
                                        width = (strokeW * 0.36f).coerceAtLeast(1f),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round,
                                    ),
                                )
                            }
                        }

                        ParticleShape.FOIL -> {
                            val w = pxSize * 1.45f
                            val h = pxSize * 0.88f * tumbleScale
                            drawRoundRect(
                                color = particleColor,
                                topLeft = Offset(center.x - w * 0.5f, center.y - h * 0.5f),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                            )
                        }

                        ParticleShape.PILL -> {
                            val w = pxSize * 1.85f
                            val h = pxSize * 0.72f * tumbleScale
                            drawRoundRect(
                                color = particleColor,
                                topLeft = Offset(center.x - w * 0.5f, center.y - h * 0.5f),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(h * 0.5f, h * 0.5f),
                            )
                        }

                        ParticleShape.DIAMOND -> {
                            val halfH = pxSize * 0.76f * tumbleScale
                            val halfW = pxSize * 0.56f
                            reusablePath.reset()
                            reusablePath.moveTo(center.x, center.y - halfH)
                            reusablePath.lineTo(center.x + halfW, center.y)
                            reusablePath.lineTo(center.x, center.y + halfH)
                            reusablePath.lineTo(center.x - halfW, center.y)
                            reusablePath.close()
                            drawPath(reusablePath, particleColor)
                        }

                        ParticleShape.STAR -> drawFourPointStar(
                            center = center,
                            radius = pxSize * 0.90f,
                            color = particleColor,
                            path = reusablePath,
                        )

                        ParticleShape.CIRCLE -> drawCircle(
                            color = particleColor,
                            radius = pxSize * 0.44f,
                            center = center,
                        )
                    }
                }
            }
        }
    }
}
