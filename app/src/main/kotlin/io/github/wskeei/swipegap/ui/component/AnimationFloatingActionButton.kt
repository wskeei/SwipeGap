package io.github.wskeei.swipegap.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationConstants.DefaultDurationMillis
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.DropletMotionPolicy
import io.github.wskeei.swipegap.ui.style.DropletVeilPlacement
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LocalInsideLiquidGlass
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassBackdrop
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.dropletLens
import io.github.wskeei.swipegap.util.throttle

/**
 * Apple Liquid Glass circular tinted floating action water-droplet orb with single-pass
 * zero-blur sea-glass refraction, dual-crescent Fresnel highlights, and buoyant press lift.
 */
@Composable
fun AnimationFloatingActionButton(
    visible: Boolean,
    onClick: () -> Unit,
    imageVector: ImageVector,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
    contentDescription: String? = getIconDefaultDesc(imageVector),
) {
    val density = LocalDensity.current
    val view = LocalView.current
    val a11y = LocalLiquidGlassAccessibility.current
    val palette = LocalLiquidGlassPalette.current
    val backdrop = LocalLiquidGlassBackdrop.current
    val maxTranslationX = remember(density.density) { density.run { 24.dp.toPx() } }
    var innerVisible by remember { mutableStateOf(visible) }
    val percent = remember { Animatable(if (visible) 1f else 0f) }

    LaunchedEffect(visible, a11y.reduceMotion) {
        if (visible != innerVisible) {
            if (visible) {
                innerVisible = true
                if (a11y.reduceMotion) {
                    percent.snapTo(1f)
                } else {
                    percent.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.72f,
                            stiffness = 380f,
                        ),
                    )
                }
            } else {
                if (a11y.reduceMotion) {
                    percent.snapTo(0f)
                } else {
                    percent.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = DefaultDurationMillis),
                    )
                }
                innerVisible = false
            }
        }
    }
    if (innerVisible) {
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val pressLift by animateFloatAsState(
            targetValue = DropletMotionPolicy.resolvePressLiftScale(
                role = LiquidGlassPolicy.DropletRole.FloatingChromeDroplet,
                pressed = pressed,
                reduceMotion = a11y.reduceMotion,
            ),
            animationSpec = LiquidGlassMotion.dropletEngagementSpring(a11y.reduceMotion),
            label = "glass_fab_lift",
        )
        val pressEngagement by animateFloatAsState(
            targetValue = if (pressed && !a11y.reduceMotion) 1f else 0f,
            animationSpec = LiquidGlassMotion.dropletEngagementSpring(a11y.reduceMotion),
            label = "glass_fab_engagement",
        )
        val primaryColor = MaterialTheme.colorScheme.primary
        val orbSizePx = with(density) { 56.dp.toPx() }

        TooltipIconButtonBox(contentDescription) {
            Box(
                modifier = modifier
                    .size(56.dp)
                    .graphicsLayer {
                        val p = percent.value.coerceIn(0f, 1f)
                        alpha = p
                        translationX = (1f - p) * maxTranslationX
                        val entryScale = 0.85f + 0.15f * p
                        scaleX = entryScale
                        scaleY = entryScale
                    }
                    .dropletLens(
                        source = null,
                        role = LiquidGlassPolicy.DropletRole.FloatingChromeDroplet,
                        shape = CircleShape,
                        backingBackdrop = backdrop,
                        baseColor = primaryColor,
                        restVeilColor = primaryColor,
                        activeVeilColor = primaryColor,
                        restVeilAlphaOverride = if (palette.isDark) 0.78f else 0.84f,
                        activeVeilAlphaOverride = if (palette.isDark) 0.66f else 0.72f,
                        veilPlacement = DropletVeilPlacement.BehindLocalSource,
                        elevationRest = 10.dp,
                        elevationActive = 15.dp,
                        poseProvider = { out ->
                            out.centerXPx = orbSizePx * 0.5f
                            out.centerYPx = orbSizePx * 0.5f
                            out.translationXPx = 0f
                            out.translationYPx = 0f
                            out.scaleX = pressLift
                            out.scaleY = pressLift
                            out.engagement = pressEngagement
                            out.velocityNorm = 0f
                            out.velocitySign = 0f
                        },
                    )
                    .semantics {
                        if (contentDescription != null) {
                            this.contentDescription = contentDescription
                        }
                        if (onClickLabel != null) {
                            this.onClick(label = onClickLabel, action = null)
                        }
                    }
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = throttle {
                            LiquidGlassHaptics.confirm(view)
                            onClick()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(
                    LocalInsideLiquidGlass provides true,
                    LocalContentColor provides MaterialTheme.colorScheme.onPrimary,
                ) {
                    PerfIcon(
                        imageVector = imageVector,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}
