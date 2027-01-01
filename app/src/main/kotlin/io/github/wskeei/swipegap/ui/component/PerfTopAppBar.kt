package io.github.wskeei.swipegap.ui.component

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LiquidGlassScrollEdge
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassBackdrop
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette

/**
 * Signals to icon buttons placed inside PerfTopAppBar navigation/actions slots to render as
 * Apple iOS 26 circular floating Liquid Glass chrome pills.
 */
val LocalTopBarGlassChrome = staticCompositionLocalOf { false }

@Composable
fun PerfTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    expandedHeight: Dp = TopAppBarDefaults.TopAppBarExpandedHeight,
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = Color.Transparent,
        scrolledContainerColor = Color.Transparent,
        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        actionIconContentColor = MaterialTheme.colorScheme.onSurface,
    ),
    scrollBehavior: TopAppBarScrollBehavior? = null,
    canScroll: Boolean = true,
    isScrolled: (() -> Boolean)? = null,
    inlineTitleAlpha: (() -> Float)? = null,
) {
    val actualScrollBehavior = if (canScroll || scrollBehavior == null) {
        scrollBehavior
    } else {
        remember(scrollBehavior) {
            object : TopAppBarScrollBehavior by scrollBehavior {
                // disable inner scroll effect
                override val isPinned: Boolean
                    get() = true
            }
        }
    }
    val topInsets = (LocalActivity.current as MainActivity).topBarWindowInsets
    val density = LocalDensity.current
    val statusBarHeightDp = with(density) { topInsets.getTop(density).toDp() }

    val accessibility = LocalLiquidGlassAccessibility.current
    val palette = LocalLiquidGlassPalette.current
    val backdrop = LocalLiquidGlassBackdrop.current
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    // A restored list may already overlap the bar before Material receives nested scroll.
    // A permanently visible inline title alone does not indicate scroll on Material bars.
    val raised by remember(isScrolled, inlineTitleAlpha, actualScrollBehavior) {
        derivedStateOf(structuralEqualityPolicy()) {
            val state = actualScrollBehavior?.state
            isScrolled?.invoke() == true || if (state != null) {
                state.overlappedFraction > 0f || state.collapsedFraction > 0f
            } else {
                (inlineTitleAlpha?.invoke() ?: 0f) > 0f
            }
        }
    }
    val opacity by animateFloatAsState(
        targetValue = if (raised) 1f else 0f,
        animationSpec = LiquidGlassMotion.colorTween(accessibility.reduceMotion, 135),
        label = "scroll_chrome",
    )
    Box(modifier = modifier.fillMaxWidth()) {
        // Apple iOS 26 progressive scroll-edge veil behind transparent floating bar
        LiquidGlassScrollEdge(
            fromTop = true,
            height = statusBarHeightDp + expandedHeight + 10.dp,
            liveIntensity = {
                if (isScrolled == null && inlineTitleAlpha == null && actualScrollBehavior == null) {
                    0.35f
                } else {
                    val collapse = (actualScrollBehavior?.state?.collapsedFraction ?: 0f).coerceIn(0f, 1f)
                    opacity * (1f - collapse * 0.65f)
                }
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )
        // Keep title and status bar contrast crisp and layered across GPU-blur and fallback tiers.
        if (isScrolled != null || inlineTitleAlpha != null || actualScrollBehavior != null) {
            Box(
                Modifier.fillMaxWidth()
                    .height(statusBarHeightDp + expandedHeight)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        alpha = if (raised) 1f else opacity
                    }
                    .drawWithCache {
                        val statusH = statusBarHeightDp.toPx()
                        // Precompose against a solid backing once. Even a 5% live sample leaks
                        // high-contrast chart bars and switch tracks through the title.
                        val base = palette.opaqueAccessibleFill.copy(alpha = 1f)
                        val top = if (palette.isDark) Color(0xFF0E0F14) else Color.White
                        val bottom = if (palette.isDark) Color(0xFF161820) else Color(0xFFF6F7FB)
                        val frost = Brush.verticalGradient(
                            0f to if (accessibility.reduceTransparency) base else top.copy(alpha = 0.97f).compositeOver(base),
                            1f to if (accessibility.reduceTransparency) base else bottom.copy(alpha = 0.95f).compositeOver(base),
                        )
                        val rim = when {
                            accessibility.reduceTransparency -> Brush.horizontalGradient(
                                listOf(outlineVariant, outlineVariant),
                            )

                            palette.isDark -> Brush.horizontalGradient(
                                0f to Color(0x14FFFFFF),
                                0.5f to Color(0x38FFFFFF),
                                1f to Color(0x14FFFFFF),
                            )

                            else -> Brush.horizontalGradient(
                                0f to Color(0x0E000000),
                                0.5f to Color(0x1A000000),
                                1f to Color(0x0E000000),
                            )
                        }
                        val lightCatchlight = if (!accessibility.reduceTransparency && !palette.isDark) {
                            Brush.horizontalGradient(
                                0f to Color.Transparent,
                                0.5f to Color(0xCCFFFFFF),
                                1f to Color.Transparent,
                            )
                        } else {
                            null
                        }
                        val rimStrokePx = 0.75.dp.toPx()
                        val hairPx = 0.5.dp.toPx()
                        val darkBottomShadow = Color(0x52000000)

                        onDrawBehind {
                            val offset = actualScrollBehavior?.state?.heightOffset ?: 0f
                            val barBottom = LiquidGlassPolicy.topBarPaintHeight(size.height, statusH, offset)
                            if (barBottom <= 0.5f) return@onDrawBehind
                            drawRect(brush = frost, size = Size(size.width, barBottom))
                            drawLine(rim, Offset(0f, rimStrokePx / 2), Offset(size.width, rimStrokePx / 2), rimStrokePx)
                            if (lightCatchlight != null && barBottom > rimStrokePx + hairPx) {
                                val catchY = barBottom - rimStrokePx - hairPx
                                drawLine(
                                    brush = lightCatchlight,
                                    start = Offset(0f, catchY),
                                    end = Offset(size.width, catchY),
                                    strokeWidth = hairPx,
                                )
                            }
                            val lineY = (barBottom - rimStrokePx * 0.5f).coerceAtLeast(0f)
                            drawLine(
                                brush = rim,
                                start = Offset(0f, lineY),
                                end = Offset(size.width, lineY),
                                strokeWidth = rimStrokePx,
                            )
                            if (palette.isDark && !accessibility.reduceTransparency && barBottom < size.height) {
                                drawLine(
                                    color = darkBottomShadow,
                                    start = Offset(0f, barBottom + hairPx * 0.5f),
                                    end = Offset(size.width, barBottom + hairPx * 0.5f),
                                    strokeWidth = hairPx,
                                )
                            }
                        }
                    },
            )
        }
        key(MaterialTheme.colorScheme.surface) {
            TopAppBar(
                title = {
                    Box(
                        modifier = if (inlineTitleAlpha != null) {
                            Modifier.graphicsLayer {
                                val raw = inlineTitleAlpha().coerceIn(0f, 1f)
                                val eased = when {
                                    raw <= 0.001f -> 0f
                                    raw >= 0.999f || accessibility.reduceMotion -> raw
                                    else -> {
                                        val t = ((raw - 0.34f) / 0.66f).coerceIn(0f, 1f)
                                        t * t * (3f - 2f * t)
                                    }
                                }
                                alpha = eased
                                if (!accessibility.reduceMotion) {
                                    translationY = (1f - eased) * 5.dp.toPx()
                                }
                            }
                        } else {
                            Modifier
                        }
                    ) {
                        CompositionLocalProvider(
                            LocalTextStyle provides MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        ) {
                            title()
                        }
                    }
                },
                navigationIcon = {
                    CompositionLocalProvider(
                        LocalTopBarGlassChrome provides true,
                        LocalLiquidGlassBackdrop provides if (raised) null else backdrop,
                    ) {
                        Box(modifier = Modifier.padding(start = 6.dp, end = 4.dp)) {
                            navigationIcon()
                        }
                    }
                },
                actions = {
                    CompositionLocalProvider(
                        LocalTopBarGlassChrome provides true,
                        LocalLiquidGlassBackdrop provides if (raised) null else backdrop,
                    ) {
                        Row(
                            modifier = Modifier.padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            content = actions,
                        )
                    }
                },
                expandedHeight = expandedHeight,
                windowInsets = topInsets,
                colors = colors,
                scrollBehavior = actualScrollBehavior,
            )
        }
    }
}
