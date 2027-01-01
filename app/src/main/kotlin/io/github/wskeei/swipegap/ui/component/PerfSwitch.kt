package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.pagesText

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.glassMotionFrameRate
import io.github.wskeei.swipegap.util.throttle

private val SwitchTrackWidth = 54.dp
private val SwitchTrackHeight = 30.dp
private val SwitchTrackPadding = 3.dp
private val SwitchThumbRestWidth = 28.dp
private val SwitchThumbPressedWidth = 33.dp
private val SwitchThumbHeight = 24.dp

/**
 * Apple iOS 26 Liquid Glass capsule toggle switch:
 * Elongated capsule track with spring-gliding luminous pill thumb that stretches on press,
 * supports direct horizontal drag-to-toggle with live color interpolation and tactile haptics,
 * while strictly preserving PerfSwitch API, throttling, thumbContent, and null-callback passthrough.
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
    val actualInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by actualInteractionSource.collectIsPressedAsState()
    val throttledChange = onCheckedChange?.let { throttle(it) }

    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    var lastHalfState by remember { mutableStateOf(checked) }
    val latestChecked by rememberUpdatedState(checked)
    val latestThrottledChange by rememberUpdatedState(throttledChange)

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

    val stretch by animateFloatAsState(
        targetValue = if ((pressed || isDragging) && enabled && !a11y.reduceMotion) 1f else 0f,
        animationSpec = LiquidGlassMotion.pressSpring(a11y.reduceMotion),
        label = "liquid_switch_stretch",
    )
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val dragTravelPx = with(density) {
        (SwitchTrackWidth - SwitchTrackPadding * 2 - SwitchThumbPressedWidth).toPx().coerceAtLeast(1f)
    }
    val progress = remember { Animatable(if (checked) 1f else 0f) }
    var releasing by remember { mutableStateOf(false) }
    LaunchedEffect(checked, isDragging, releasing, a11y.reduceMotion) {
        if (isDragging) return@LaunchedEffect
        if (releasing) {
            // Keep the last finger position until the spring takes ownership of the layer.
            progress.snapTo(dragProgress)
            releasing = false
            return@LaunchedEffect
        }
        val target = if (checked) 1f else 0f
        if (a11y.reduceMotion) progress.snapTo(target)
        else if (progress.value != target) progress.animateTo(target, LiquidGlassMotion.snappySpring())
    }

    val thumbRimBrush = remember(palette) {
        Brush.linearGradient(
            colors = listOf(
                Color.White,
                Color.White.copy(alpha = 0.7f),
                Color.Black.copy(alpha = 0.08f),
            )
        )
    }

    val interactiveModifier = if (throttledChange != null) {
        modifier
            .minimumInteractiveComponentSize()
            .then(
                if (enabled) {
                    Modifier.directionLockedHorizontalDrag(
                        dragTravelPx, direction,
                        onDragStart = { _, _ ->
                            val current = latestChecked
                            isDragging = true
                            dragProgress = progress.value.coerceIn(0f, 1f)
                            lastHalfState = current
                        },
                        onHorizontalDrag = { _, dragAmount, _ ->
                            val nextProgress = (dragProgress + direction * dragAmount / dragTravelPx).coerceIn(0f, 1f)
                            dragProgress = nextProgress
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
                            releasing = true
                            isDragging = false
                            if (nextChecked != current) {
                                LiquidGlassHaptics.toggle(view, nextChecked)
                                latestThrottledChange?.invoke(nextChecked)
                            }
                        },
                        onDragCancel = {
                            releasing = true
                            isDragging = false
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
    val activeTrackRimColor = Color.White.copy(alpha = if (palette.isDark) 0.18f else 0.28f)
    val inactiveTrackRimColor = palette.cardHairlineBorder

    Box(
        modifier = interactiveModifier
            .semantics {
                stateDescription = if (checked) pagesText(R.string.i18n_pages_on) else pagesText(R.string.i18n_pages_off_f62876)
            }
            .size(width = SwitchTrackWidth, height = SwitchTrackHeight)
            .clip(CircleShape)
            .drawWithCache {
                val radius = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                val strokePx = 0.6.dp.toPx()
                val stroke = Stroke(width = strokePx)
                val strokeInset = Offset(strokePx * 0.5f, strokePx * 0.5f)
                val strokeSize = Size(
                    (size.width - strokePx).coerceAtLeast(0f),
                    (size.height - strokePx).coerceAtLeast(0f),
                )
                val innerDepth = if (enabled) {
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = if (palette.isDark) 0.22f else 0.10f),
                        0.36f to Color.Transparent,
                        0.82f to Color.Transparent,
                        1f to Color.White.copy(alpha = if (palette.isDark) 0.08f else 0.16f),
                    )
                } else {
                    null
                }
                onDrawBehind {
                    val fraction = (if (isDragging || releasing) dragProgress else progress.value).coerceIn(0f, 1f)
                    drawRect(lerp(inactiveTrackColor, activeTrackColor, fraction))
                    if (innerDepth != null) {
                        drawRect(innerDepth)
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
            }
            .padding(SwitchTrackPadding),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .glassMotionFrameRate()
                .size(width = SwitchThumbRestWidth, height = SwitchThumbHeight)
                .graphicsLayer {
                    val extra = (SwitchThumbPressedWidth - SwitchThumbRestWidth).toPx() * stretch
                    val travel = (SwitchTrackWidth - SwitchTrackPadding * 2 - SwitchThumbRestWidth).toPx() - extra
                    val fraction = if (isDragging || releasing) dragProgress else progress.value
                    scaleX = 1f + extra / SwitchThumbRestWidth.toPx()
                    translationX = direction * (extra / 2f + fraction * travel)
                }
                .shadow(
                    elevation = if (enabled) (if (isDragging) 5.dp else 3.dp) else 0.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.24f),
                    spotColor = Color.Black.copy(alpha = 0.24f),
                )
                .clip(CircleShape)
                .drawWithCache {
                    val radius = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                    val strokePx = 0.75.dp.toPx()
                    val stroke = Stroke(width = strokePx)
                    val strokeInset = Offset(strokePx * 0.5f, strokePx * 0.5f)
                    val strokeSize = Size(
                        (size.width - strokePx).coerceAtLeast(0f),
                        (size.height - strokePx).coerceAtLeast(0f),
                    )
                    val thumbFill = if (enabled) {
                        Brush.verticalGradient(
                            0f to thumbColor,
                            0.62f to thumbColor,
                            1f to lerp(thumbColor, Color(0xFFE6E6EE), if (palette.isDark) 0.08f else 0.14f),
                        )
                    } else {
                        null
                    }
                    onDrawBehind {
                        if (thumbFill != null) {
                            drawRect(thumbFill)
                            drawRoundRect(
                                brush = thumbRimBrush,
                                topLeft = strokeInset,
                                size = strokeSize,
                                cornerRadius = radius,
                                style = stroke,
                            )
                        } else {
                            drawRect(thumbColor)
                        }
                    }
                },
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
