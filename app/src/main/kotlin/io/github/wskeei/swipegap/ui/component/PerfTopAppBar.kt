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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassScrollEdge
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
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
    // Large titles already expose normalized collapse even on pinned pages without
    // a Material scroll behavior. Only invalidate composition on threshold crossings.
    val raised by remember(inlineTitleAlpha, actualScrollBehavior) {
        derivedStateOf(structuralEqualityPolicy()) {
            (inlineTitleAlpha?.invoke() ?: actualScrollBehavior?.state?.overlappedFraction ?: 0f) > 0.04f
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
                if (inlineTitleAlpha == null && actualScrollBehavior == null) 0.35f else opacity
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )
        // Keep title and status bar contrast independent of GPU blur availability.
        if (inlineTitleAlpha != null || actualScrollBehavior != null) {
            Box(
                Modifier.fillMaxWidth()
                    .height(statusBarHeightDp + expandedHeight)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        alpha = opacity
                    }
                    .drawWithCache {
                        val fill = palette.opaqueAccessibleFill
                        val strength = if (accessibility.reduceTransparency) 1f else 0.94f
                        val frost = Brush.verticalGradient(
                            listOf(fill.copy(alpha = strength), fill.copy(alpha = if (strength == 1f) 1f else 0.89f)),
                        )
                        val rim = Brush.horizontalGradient(
                            listOf(palette.cardHairlineBorder, palette.specularTopHighlight, palette.cardHairlineBorder),
                        )
                        onDrawBehind {
                            drawRect(frost)
                            drawLine(rim, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f))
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
                                val value = inlineTitleAlpha().coerceIn(0f, 1f)
                                alpha = if (value < 0.999f) value else 1f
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
                    CompositionLocalProvider(LocalTopBarGlassChrome provides true) {
                        Box(modifier = Modifier.padding(start = 6.dp, end = 4.dp)) {
                            navigationIcon()
                        }
                    }
                },
                actions = {
                    CompositionLocalProvider(LocalTopBarGlassChrome provides true) {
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
