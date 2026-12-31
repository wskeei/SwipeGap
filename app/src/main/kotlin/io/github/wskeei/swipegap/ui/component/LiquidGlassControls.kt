package io.github.wskeei.swipegap.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette

enum class LiquidGlassButtonHaptic {
    CONFIRM,
    SOFT_TAP,
    REJECT,
    LOCK_ENGAGE,
    NONE,
}

/**
 * Apple iOS 26 primary capsule button with gel press scaling and tactile haptic feedback.
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    destructiveHaptic: Boolean = false,
    hapticStyle: LiquidGlassButtonHaptic? = null,
    disabledAlpha: Float = 0.45f,
    content: @Composable RowScope.() -> Unit,
) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = LiquidGlassPolicy.pressScaleTarget(
            pressed = pressed && enabled,
            reduceMotion = a11y.reduceMotion,
        ),
        animationSpec = LiquidGlassMotion.pressSpring(a11y.reduceMotion),
        label = "glass_btn_scale",
    )
    val pressGlow by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = LiquidGlassMotion.pressSpring(a11y.reduceMotion),
        label = "glass_btn_glow",
    )
    val borderBrush = remember(palette, a11y.reduceTransparency) {
        if (a11y.reduceTransparency) {
            Brush.verticalGradient(listOf(palette.cardHairlineBorder, palette.cardHairlineBorder))
        } else {
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (palette.isDark) 0.28f else 0.42f),
                0.55f to Color.White.copy(alpha = 0.08f),
                1f to Color.White.copy(alpha = if (palette.isDark) 0.14f else 0.18f),
            )
        }
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else disabledAlpha
            }
            .clip(CircleShape)
            .drawWithCache {
                val topSheen = if (a11y.reduceTransparency) {
                    null
                } else {
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = if (palette.isDark) 0.10f else 0.14f),
                        0.55f to Color.Transparent,
                    )
                }
                val pressLight = Brush.radialGradient(
                    colors = listOf(Color.White, Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = maxOf(size.width, size.height, 1f) * 0.65f,
                )
                onDrawBehind {
                    drawRect(containerColor)
                    if (topSheen != null) drawRect(topSheen)
                    val glow = pressGlow.coerceIn(0f, 1f)
                    if (glow > 0.01f) {
                        drawRect(pressLight, alpha = glow * (if (palette.isDark) 0.14f else 0.18f))
                    }
                }
            }
            .border(
                border = BorderStroke(0.75.dp, borderBrush),
                shape = CircleShape,
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    val effectiveHaptic = hapticStyle ?: if (destructiveHaptic) {
                        LiquidGlassButtonHaptic.REJECT
                    } else {
                        LiquidGlassButtonHaptic.CONFIRM
                    }
                    when (effectiveHaptic) {
                        LiquidGlassButtonHaptic.REJECT -> LiquidGlassHaptics.reject(view)
                        LiquidGlassButtonHaptic.LOCK_ENGAGE -> LiquidGlassHaptics.lockEngage(view)
                        LiquidGlassButtonHaptic.CONFIRM -> LiquidGlassHaptics.confirm(view)
                        LiquidGlassButtonHaptic.SOFT_TAP -> LiquidGlassHaptics.softTap(view)
                        LiquidGlassButtonHaptic.NONE -> Unit
                    }
                    onClick()
                },
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            LocalTextStyle provides MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
            ),
        ) {
            content()
        }
    }
}

/**
 * Restrained neutral tonal capsule button for secondary actions.
 */
@Composable
fun LiquidGlassTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
    content: @Composable RowScope.() -> Unit,
) {
    LiquidGlassButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentPadding = contentPadding,
        hapticStyle = LiquidGlassButtonHaptic.SOFT_TAP,
        content = content,
    )
}

/**
 * Semantic destructive capsule button using Apple System Red with rejection/warning haptics.
 */
@Composable
fun LiquidGlassDestructiveButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tonal: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    hapticStyle: LiquidGlassButtonHaptic? = null,
    content: @Composable RowScope.() -> Unit,
) {
    LiquidGlassButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = if (tonal) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.error
        },
        contentColor = if (tonal) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onError
        },
        contentPadding = contentPadding,
        destructiveHaptic = true,
        hapticStyle = hapticStyle,
        content = content,
    )
}

/**
 * Apple iOS 26 capsule choice/filter chip replacing Material 3 FilterChip & AssistChip.
 */
@Composable
fun LiquidGlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    playHaptic: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    maxLines: Int = 1,
) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = LiquidGlassPolicy.pressScaleTarget(
            pressed = pressed && enabled,
            reduceMotion = a11y.reduceMotion,
        ),
        animationSpec = LiquidGlassMotion.pressSpring(a11y.reduceMotion),
        label = "glass_chip_scale",
    )
    val pressGlow by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = LiquidGlassMotion.pressSpring(a11y.reduceMotion),
        label = "glass_chip_glow",
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = LiquidGlassMotion.colorTween(a11y.reduceMotion, 160),
        label = "glass_chip_bg",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = LiquidGlassMotion.colorTween(a11y.reduceMotion, 160),
        label = "glass_chip_fg",
    )

    val chipShape = if (maxLines > 1) RoundedCornerShape(16.dp) else CircleShape
    Row(
        modifier = modifier
            .heightIn(min = 34.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(chipShape)
            .drawWithCache {
                val sheen = if (a11y.reduceTransparency) {
                    null
                } else {
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = if (selected) 0.16f else if (palette.isDark) 0.06f else 0.24f),
                        0.55f to Color.Transparent,
                    )
                }
                val pressLight = Brush.radialGradient(
                    colors = listOf(Color.White, Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = maxOf(size.width, size.height, 1f) * 0.65f,
                )
                onDrawBehind {
                    drawRect(bgColor)
                    if (sheen != null) drawRect(sheen)
                    val glow = pressGlow.coerceIn(0f, 1f)
                    if (glow > 0.01f) {
                        drawRect(pressLight, alpha = glow * (if (palette.isDark) 0.14f else 0.18f))
                    }
                }
            }
            .border(
                border = BorderStroke(
                    width = if (selected) 0.75.dp else 0.5.dp,
                    color = if (selected) {
                        Color.White.copy(alpha = 0.25f)
                    } else {
                        palette.cardHairlineBorder
                    },
                ),
                shape = chipShape,
            )
            .semantics { this.selected = selected }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = {
                    if (playHaptic) {
                        LiquidGlassHaptics.selectionChip(view)
                    }
                    onClick()
                },
            )
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (leadingIcon != null) {
            CompositionLocalProvider(LocalContentColor provides textColor) {
                leadingIcon()
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Refined Apple grouped filled text field with smooth primary focus ring and 14dp control corners.
 */
@Composable
fun LiquidGlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val palette = LocalLiquidGlassPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        readOnly = readOnly,
        textStyle = textStyle,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        supportingText = supportingText,
        trailingIcon = trailingIcon,
        isError = isError,
        visualTransformation = visualTransformation,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = LiquidGlassShapes.Control,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f),
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = palette.cardHairlineBorder,
            errorBorderColor = MaterialTheme.colorScheme.error,
        ),
    )
}

/**
 * PullToRefreshBox with a clean circular Liquid Glass refresh indicator.
 */
@Composable
fun LiquidGlassPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: PullToRefreshState = rememberPullToRefreshState(),
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val view = LocalView.current
    val thresholdCrossed by remember(state, isRefreshing) {
        derivedStateOf { !isRefreshing && state.distanceFraction >= 1f }
    }
    LaunchedEffect(thresholdCrossed) {
        if (thresholdCrossed) {
            LiquidGlassHaptics.pullRefreshThreshold(view)
        }
    }
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        state = state,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = if (a11y.reduceTransparency) {
                    palette.opaqueAccessibleFill
                } else {
                    palette.regularTopFill
                },
                color = MaterialTheme.colorScheme.primary,
            )
        },
        content = content,
    )
}
