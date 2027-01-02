package io.github.wskeei.swipegap.ui.component

import android.os.SystemClock
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.pagesText

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.DropletMotionPolicy
import io.github.wskeei.swipegap.ui.style.DropletVeilPlacement
import io.github.wskeei.swipegap.ui.style.DropletVelocityState
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.dropletLens
import io.github.wskeei.swipegap.ui.style.dropletSource
import io.github.wskeei.swipegap.ui.style.rememberDropletSource
import io.github.wskeei.swipegap.util.throttle
import kotlin.math.abs

private val SwitchTrackWidth = 54.dp
private val SwitchTrackHeight = 30.dp
private val SwitchTrackPadding = 3.dp
private val SwitchThumbRestWidth = 28.dp
private val SwitchThumbPressedWidth = 33.dp
private val SwitchThumbHeight = 24.dp

/**
 * Apple iOS 26 Liquid Glass capsule toggle switch:
 * Elongated capsule track with subtle optical refraction cues and a living water-droplet thumb
 * that transforms from crisp porcelain white at rest into a crystal-clear magnifying bead on
 * press/drag, refracting the track edges and micro-glyphs underneath while strictly preserving
 * PerfSwitch API, throttling, thumbContent, null-callback passthrough, and flat neutral disabled
 * / locked states.
 */
@Composable
fun PerfSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    key: Any? = null,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors? = null,
    interactionSource: MutableInteractionSource? = null,
) = androidx.compose.runtime.key(key) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val view = LocalView.current
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val direction = if (isRtl) -1f else 1f
    val actualInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val interactionPressed by actualInteractionSource.collectIsPressedAsState()
    val throttledChange = onCheckedChange?.let { throttle(it) }

    val switchSpec = remember {
        DropletMotionPolicy.resolveMotionSpec(LiquidGlassPolicy.DropletRole.SwitchThumbDroplet)
    }

    var gesturePressed by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    var lastHalfState by remember { mutableStateOf(checked) }
    var velocityState by remember { mutableStateOf(DropletVelocityState()) }
    var decayClockMs by remember { mutableLongStateOf(0L) }
    var releaseVelocityFractionPerSec by remember { mutableFloatStateOf(0f) }
    val latestChecked by rememberUpdatedState(checked)
    val latestThrottledChange by rememberUpdatedState(throttledChange)
    val latestDensity by rememberUpdatedState(density.density)

    val pressed = (interactionPressed || gesturePressed) && enabled

    val activeTrackColor = if (enabled) palette.activeSwitchTrack else
        colors?.disabledCheckedTrackColor ?: palette.activeSwitchTrack.copy(alpha = 0.42f)
    val inactiveTrackColor = if (enabled) palette.inactiveSwitchTrack else
        colors?.disabledUncheckedTrackColor ?: palette.inactiveSwitchTrack.copy(alpha = 0.45f)
    val thumbColor = when {
        enabled -> palette.switchThumb
        colors == null -> palette.switchThumb.copy(alpha = 0.75f)
        checked -> colors.disabledCheckedThumbColor
        else -> colors.disabledUncheckedThumbColor
    }

    val touchEngagementState = animateFloatAsState(
        targetValue = if ((pressed || isDragging) && enabled && !a11y.reduceMotion) 1f else 0f,
        animationSpec = LiquidGlassMotion.dropletEngagementSpring(a11y.reduceMotion),
        label = "liquid_switch_engagement",
    )
    val touchEngagement by touchEngagementState
    val hasEngagement by remember(touchEngagementState) {
        derivedStateOf { touchEngagementState.value > 0.01f }
    }
    // Threshold-only scope invalidation; the continuously animated float stays in draw/layer.
    val dragTravelPx = with(density) {
        (SwitchTrackWidth - SwitchTrackPadding * 2 - SwitchThumbPressedWidth).toPx().coerceAtLeast(1f)
    }
    val progress = remember { Animatable(if (checked) 1f else 0f) }
    var releasing by remember { mutableStateOf(false) }
    // Only pay for live offscreen track capture + AGSL droplet shader while actively interacting
    // or animating; idle switches stay zero-layer analytical glass for 120Hz list pages.
    val isDropletActive = enabled &&
        !a11y.reduceTransparency &&
        !a11y.powerSaveMode &&
        (pressed || isDragging || releasing || progress.isRunning || hasEngagement)
    val trackSource = if (isDropletActive) rememberDropletSource() else null

    LaunchedEffect(checked, isDragging, releasing, a11y.reduceMotion) {
        if (isDragging) return@LaunchedEffect
        if (releasing) {
            progress.snapTo(dragProgress)
            releasing = false
            return@LaunchedEffect
        }
        val target = if (checked) 1f else 0f
        val initVel = if (a11y.reduceMotion) 0f else releaseVelocityFractionPerSec
        releaseVelocityFractionPerSec = 0f
        if (a11y.reduceMotion) {
            progress.snapTo(target)
        } else if (progress.value != target || abs(initVel) > 0.05f) {
            progress.animateTo(
                targetValue = target,
                animationSpec = LiquidGlassMotion.dropletSwitchSpring(
                    reduceMotion = false,
                    visibilityThreshold = 0.001f,
                ),
                initialVelocity = initVel,
            )
        }
    }

    LaunchedEffect(isDragging, velocityState, a11y.reduceMotion) {
        if (!isDragging || a11y.reduceMotion || abs(velocityState.filteredVelocityDpPerSec) < 8f) {
            return@LaunchedEffect
        }
        while (isDragging && abs(velocityState.filteredVelocityDpPerSec) >= 8f) {
            withFrameMillis {
                val now = SystemClock.uptimeMillis()
                decayClockMs = now
                if (abs(DropletMotionPolicy.decayVelocity(velocityState, now, switchSpec)) < 8f) {
                    velocityState = DropletVelocityState(0f, now)
                }
            }
        }
    }

    val interactiveModifier = if (throttledChange != null) {
        modifier
            .minimumInteractiveComponentSize()
            .then(
                if (enabled) {
                    Modifier.directionLockedHorizontalDrag(
                        dragTravelPx, direction,
                        onPressChange = { isDown -> gesturePressed = isDown },
                        onDragStartTimed = { _, uptimeMs, _ ->
                            val current = latestChecked
                            isDragging = true
                            dragProgress = progress.value.coerceIn(0f, 1f)
                            lastHalfState = current
                            velocityState = DropletVelocityState(0f, uptimeMs)
                            decayClockMs = uptimeMs
                            releaseVelocityFractionPerSec = 0f
                        },
                        onHorizontalDrag = { _, _, _ -> },
                        onHorizontalDragTimed = { _, dragAmount, uptimeMs, _ ->
                            val nextProgress = (dragProgress + direction * dragAmount / dragTravelPx).coerceIn(0f, 1f)
                            dragProgress = nextProgress
                            velocityState = DropletMotionPolicy.updateVelocity(
                                state = velocityState,
                                deltaPx = dragAmount,
                                uptimeMs = uptimeMs,
                                density = latestDensity,
                                spec = switchSpec,
                            )
                            decayClockMs = uptimeMs
                            val crossedHalf = nextProgress >= 0.5f
                            if (crossedHalf != lastHalfState) {
                                lastHalfState = crossedHalf
                                LiquidGlassHaptics.segmentTick(view)
                            }
                        },
                        onDragEnd = { velocityX ->
                            val current = latestChecked
                            val nextChecked = LiquidGlassMotion.resolveSwitchDragChecked(
                                progress = dragProgress,
                                velocityX = direction * velocityX,
                                currentChecked = current,
                            )
                            releaseVelocityFractionPerSec = ((direction * velocityX) / dragTravelPx)
                                .coerceIn(-12f, 12f)
                            velocityState = DropletVelocityState()
                            releasing = true
                            isDragging = false
                            gesturePressed = false
                            if (nextChecked != current) {
                                LiquidGlassHaptics.toggle(view, nextChecked)
                                latestThrottledChange?.invoke(nextChecked)
                            }
                        },
                        onDragCancel = {
                            releaseVelocityFractionPerSec = 0f
                            velocityState = DropletVelocityState()
                            releasing = true
                            isDragging = false
                            gesturePressed = false
                        },
                    )
                } else {
                    Modifier
                }
            )
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = actualInteractionSource,
                indication = null,
                onValueChange = { next ->
                    LiquidGlassHaptics.toggle(view, next)
                    throttledChange(next)
                },
            )
    } else {
        modifier
    }

    val effectiveCheckedForVisuals = if (isDragging) lastHalfState else checked
    val activeTrackRimColor = Color.White.copy(alpha = if (palette.isDark) 0.22f else 0.34f)
    val inactiveTrackRimColor = palette.cardHairlineBorder

    // Outer wrapper stays unclipped so lifted droplet thumb & shadow never clip against the 30dp track
    Box(
        modifier = interactiveModifier
            .semantics {
                stateDescription = if (checked) pagesText(R.string.i18n_pages_on) else pagesText(R.string.i18n_pages_off_f62876)
            }
            .size(width = SwitchTrackWidth, height = SwitchTrackHeight),
        contentAlignment = Alignment.CenterStart,
    ) {
        // Layer 1: Clipped capsule track recorded into DropletSource only while actively interacting
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .then(
                    if (trackSource != null) {
                        Modifier.dropletSource(trackSource, enabled = true)
                    } else {
                        Modifier
                    }
                )
                .drawWithCache {
                    val radius = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                    val strokePx = 0.8.dp.toPx()
                    val stroke = Stroke(width = strokePx)
                    val strokeInset = Offset(strokePx * 0.5f, strokePx * 0.5f)
                    val strokeSize = Size(
                        (size.width - strokePx).coerceAtLeast(0f),
                        (size.height - strokePx).coerceAtLeast(0f),
                    )
                    val innerDepth = if (enabled) {
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = if (palette.isDark) 0.28f else 0.16f),
                            0.38f to Color.Transparent,
                            0.78f to Color.Transparent,
                            1f to Color.White.copy(alpha = if (palette.isDark) 0.10f else 0.20f),
                        )
                    } else {
                        null
                    }
                    val grooveInsetX = 6.dp.toPx()
                    val grooveInsetY = 9.dp.toPx()
                    val grooveSize = Size(
                        (size.width - grooveInsetX * 2f).coerceAtLeast(0f),
                        (size.height - grooveInsetY * 2f).coerceAtLeast(0f),
                    )
                    val grooveCorner = CornerRadius(grooveSize.height * 0.5f, grooveSize.height * 0.5f)
                    val cueMarginX = 9.5.dp.toPx()
                    val cueBarHalfH = 4.2.dp.toPx()
                    val cueBarStroke = 1.6.dp.toPx()
                    val cueRingRadius = 3.8.dp.toPx()
                    val cueRingStroke = Stroke(width = 1.4.dp.toPx())

                    onDrawBehind {
                        val fraction = (if (isDragging || releasing) dragProgress else progress.value).coerceIn(0f, 1f)
                        drawRect(lerp(inactiveTrackColor, activeTrackColor, fraction))
                        if (enabled && innerDepth != null) {
                            drawRect(innerDepth)
                            if (!a11y.reduceTransparency && grooveSize.width > 1f && grooveSize.height > 1f) {
                                drawRoundRect(
                                    color = palette.dropletSwitchGroove,
                                    topLeft = Offset(grooveInsetX, grooveInsetY),
                                    size = grooveSize,
                                    cornerRadius = grooveCorner,
                                )
                                // Subtle ON (|) and OFF (o) optical cues that bend inside the crystal droplet
                                val onCueX = if (isRtl) size.width - cueMarginX else cueMarginX
                                val offCueX = if (isRtl) cueMarginX else size.width - cueMarginX
                                val midY = size.height * 0.5f
                                if (fraction > 0.08f) {
                                    drawLine(
                                        color = palette.dropletSwitchOnGlyph,
                                        start = Offset(onCueX, midY - cueBarHalfH),
                                        end = Offset(onCueX, midY + cueBarHalfH),
                                        strokeWidth = cueBarStroke,
                                        cap = StrokeCap.Round,
                                        alpha = fraction,
                                    )
                                }
                                if (fraction < 0.92f) {
                                    drawCircle(
                                        color = palette.dropletSwitchOffGlyph,
                                        radius = cueRingRadius,
                                        center = Offset(offCueX, midY),
                                        alpha = 1f - fraction,
                                        style = cueRingStroke,
                                    )
                                }
                            }
                        }
                        val rimColor = if (enabled) {
                            lerp(inactiveTrackRimColor, activeTrackRimColor, fraction)
                        } else {
                            inactiveTrackRimColor
                        }
                        drawRoundRect(
                            color = rimColor,
                            topLeft = strokeInset,
                            size = strokeSize,
                            cornerRadius = radius,
                            style = stroke,
                        )
                    }
                },
        )

        // Layer 2: Living water-droplet thumb (disabled/locked state stays strictly flat neutral)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(SwitchTrackPadding),
            contentAlignment = Alignment.CenterStart,
        ) {
            val restTravelDp = (SwitchTrackWidth - SwitchTrackPadding * 2 - SwitchThumbRestWidth).value
            val startCenterDp = SwitchTrackPadding.value + SwitchThumbRestWidth.value * 0.5f
            val trackWidthDp = SwitchTrackWidth.value
            val trackHeightDp = SwitchTrackHeight.value

            val thumbModifier = if (!enabled) {
                Modifier
                    .size(width = SwitchThumbRestWidth, height = SwitchThumbHeight)
                    .graphicsLayer {
                        val fraction = (if (isDragging || releasing) dragProgress else progress.value).coerceIn(0f, 1f)
                        translationX = direction * (fraction * restTravelDp.dp.toPx())
                        shape = CircleShape
                        clip = true
                    }
                    .drawWithCache {
                        onDrawBehind {
                            drawRect(thumbColor)
                        }
                    }
            } else {
                val baseTrackColor = if (effectiveCheckedForVisuals) activeTrackColor else inactiveTrackColor
                Modifier
                    .size(width = SwitchThumbRestWidth, height = SwitchThumbHeight)
                    .dropletLens(
                        source = trackSource,
                        role = LiquidGlassPolicy.DropletRole.SwitchThumbDroplet,
                        shape = CircleShape,
                        baseColor = baseTrackColor,
                        restVeilColor = thumbColor,
                        activeVeilColor = palette.dropletActiveVeil,
                        veilPlacement = DropletVeilPlacement.OverLocalSource,
                        elevationRest = 3.dp,
                        elevationActive = 8.dp,
                        enabled = true,
                        poseProvider = { out ->
                            val dens = density.density.coerceAtLeast(0.5f)
                            val fraction = (if (isDragging || releasing) dragProgress else progress.value).coerceIn(0f, 1f)
                            val velDp = if (isDragging) {
                                DropletMotionPolicy.decayVelocity(velocityState, decayClockMs, switchSpec)
                            } else {
                                direction * progress.velocity * restTravelDp
                            }
                            val targetFraction = if (checked) 1f else 0f
                            val flightEng = if (isDragging || a11y.reduceMotion) {
                                0f
                            } else {
                                DropletMotionPolicy.resolveFlightEngagement(
                                    velocityDpPerSec = velDp,
                                    remainingSlots = abs(targetFraction - fraction),
                                    spec = switchSpec,
                                )
                            }
                            val effectiveEng = if (a11y.reduceMotion) {
                                0f
                            } else {
                                maxOf(touchEngagement.coerceIn(0f, 1f), flightEng)
                            }
                            val logicalCenterDp = startCenterDp + fraction * restTravelDp
                            val rawPhysCenterDp = if (isRtl) trackWidthDp - logicalCenterDp else logicalCenterDp
                            val restPhysCenterDp = if (isRtl) trackWidthDp - startCenterDp else startCenterDp

                            DropletMotionPolicy.withDeformation(
                                spec = switchSpec,
                                engagement = effectiveEng,
                                velocityDpPerSec = velDp,
                                slotWidthDp = SwitchThumbRestWidth.value,
                                slotHeightDp = SwitchThumbHeight.value,
                                trackWidthDp = trackWidthDp,
                                rawCenterXDp = rawPhysCenterDp,
                                safePadXDp = 2f,
                                safePadYDp = 2.5f,
                                reduceMotion = a11y.reduceMotion,
                            ) { sx, sy, clampedCenterDp, _, velocityNorm ->
                                out.scaleX = sx
                                out.scaleY = sy
                                out.centerXPx = clampedCenterDp * dens
                                out.centerYPx = (trackHeightDp * 0.5f) * dens
                                out.translationXPx = (clampedCenterDp - restPhysCenterDp) * dens
                                out.translationYPx = 0f
                                out.engagement = effectiveEng
                                out.velocityNorm = velocityNorm
                                out.velocitySign = when {
                                    velDp > 1f -> 1f
                                    velDp < -1f -> -1f
                                    else -> 0f
                                }
                            }
                        },
                    )
            }

            Box(
                modifier = thumbModifier,
                contentAlignment = Alignment.Center,
            ) {
                if (thumbContent != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides if (effectiveCheckedForVisuals) {
                            palette.activeSwitchTrack
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    ) {
                        thumbContent()
                    }
                }
            }
        }
    }
}
