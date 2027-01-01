package io.github.wskeei.swipegap.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility

/**
 * Apple iOS 26 circular Liquid Glass checkbox with smooth spring check scale and tactile tick.
 * Preserves the exact PerfCheckbox API and null-callback passthrough for parent-clickable rows.
 */
@Composable
fun PerfCheckbox(
    checked: Boolean,
    modifier: Modifier = Modifier,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    key: Any? = null,
    enabled: Boolean = true,
    colors: CheckboxColors = CheckboxDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) = androidx.compose.runtime.key(key) {
    val a11y = LocalLiquidGlassAccessibility.current
    val view = LocalView.current
    val actualInteraction = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by actualInteraction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled && !a11y.reduceMotion) 0.90f else 1f,
        animationSpec = LiquidGlassMotion.pressSpring(a11y.reduceMotion),
        label = "liquid_checkbox_press",
    )

    val activeFill = MaterialTheme.colorScheme.primary
    val fill by animateColorAsState(
        targetValue = when {
            checked && enabled -> activeFill
            checked && !enabled -> activeFill.copy(alpha = 0.42f)
            else -> Color.Transparent
        },
        animationSpec = LiquidGlassMotion.colorTween(a11y.reduceMotion, 160),
        label = "liquid_checkbox_fill",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            checked -> Color.Transparent
            enabled -> MaterialTheme.colorScheme.outline
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        },
        animationSpec = LiquidGlassMotion.colorTween(a11y.reduceMotion, 160),
        label = "liquid_checkbox_border",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
        label = "liquid_checkbox_scale",
    )

    val interactiveMod = if (onCheckedChange != null) {
        modifier
            .minimumInteractiveComponentSize()
            .triStateToggleable(
                state = ToggleableState(checked),
                enabled = enabled,
                role = Role.Checkbox,
                interactionSource = actualInteraction,
                indication = null,
                onClick = {
                    val next = !checked
                    LiquidGlassHaptics.toggle(view, next)
                    onCheckedChange(next)
                },
            )
    } else {
        modifier
    }

    Box(
        modifier = interactiveMod,
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(CircleShape)
                .drawWithCache {
                    val stroke = Stroke(1.5.dp.toPx())
                    val specularSheen = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.28f),
                        0.55f to Color.Transparent,
                    )
                    onDrawBehind {
                        drawCircle(fill)
                        if (enabled && !a11y.reduceTransparency && fill.alpha > 0.05f) {
                            drawCircle(brush = specularSheen, alpha = fill.alpha)
                        }
                        drawCircle(borderColor, radius = (size.minDimension - stroke.width) / 2f, style = stroke)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            PerfIcon(
                imageVector = PerfIcon.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .size(14.dp)
                    .graphicsLayer {
                        val zoom = checkScale.coerceAtLeast(0f)
                        scaleX = zoom
                        scaleY = zoom
                    },
            )
        }
    }
}
