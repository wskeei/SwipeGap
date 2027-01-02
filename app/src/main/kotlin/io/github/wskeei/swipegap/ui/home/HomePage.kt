package io.github.wskeei.swipegap.ui.home

import android.os.Build
import io.github.wskeei.swipegap.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.glassScrubTrack
import io.github.wskeei.swipegap.ui.component.rememberGlassScrub
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.DropletVeilPlacement
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LiquidGlassScrollEdge
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassBackdrop
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.dropletLens
import io.github.wskeei.swipegap.ui.style.dropletSource
import io.github.wskeei.swipegap.ui.style.glassMotionFrameRate
import io.github.wskeei.swipegap.ui.style.liquidGlassBackdropSource
import io.github.wskeei.swipegap.ui.style.rememberDropletSource
import io.github.wskeei.swipegap.ui.style.rememberLiquidGlassBackdropState

sealed class BottomNavItem(
    val key: Int,
    private val labelRes: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
) {
    val label: String
        @Composable get() = androidx.compose.ui.res.stringResource(labelRes)

    object Control : BottomNavItem(
        key = 0,
        labelRes = R.string.i18n_home_home,
        icon = PerfIcon.Home,
        selectedIcon = PerfIcon.HomeFilled,
    )

    object SubsManage : BottomNavItem(
        key = 1,
        labelRes = R.string.pause_hub_title,
        icon = PerfIcon.Mindful,
    )

    object Analytics : BottomNavItem(
        key = 4,
        labelRes = R.string.i18n_home_analytics,
        icon = PerfIcon.Analytics,
        selectedIcon = PerfIcon.AnalyticsFilled,
    )

    object Settings : BottomNavItem(
        key = 3,
        labelRes = R.string.i18n_home_settings,
        icon = PerfIcon.Settings,
        selectedIcon = PerfIcon.SettingsFilled,
    )

    companion object {
        // This key still appears in shortcuts from releases with a separate Applications tab.
        internal const val LEGACY_APP_LIST_KEY = 2
        val allSubObjects by lazy { arrayOf(Control, SubsManage, Analytics, Settings) }

        internal fun visibleKey(key: Int): Int =
            if (key == LEGACY_APP_LIST_KEY) Settings.key else key
    }
}

@Serializable
data object HomeRoute : NavKey

@Composable
fun HomePage() {
    val mainVm = LocalMainViewModel.current
    viewModel<HomeVm>() // init state
    val tab by mainVm.tabFlow.collectAsState()
    val pages = arrayOf(
        useControlPage(),
        useSubsManagePage(),
        useAnalyticsPage(),
        useSettingsPage(),
    )
    val selectedIndex = pages.indexOfFirst { it.navItem.key == BottomNavItem.visibleKey(tab) }.coerceAtLeast(0)
    val page = pages[selectedIndex]
    val backdropState = rememberLiquidGlassBackdropState()
    val a11y = LocalLiquidGlassAccessibility.current
    val density = LocalDensity.current

    var isTabBarMinimized by remember { mutableStateOf(false) }
    var scrollAccumulatorPx by remember { mutableFloatStateOf(0f) }

    // Always restore the floating Tab Bar when switching tabs or when Reduce Motion is active
    LaunchedEffect(selectedIndex, a11y.reduceMotion) {
        isTabBarMinimized = false
        scrollAccumulatorPx = 0f
    }

    val tabBarScrollConnection = remember(a11y.reduceMotion, density) {
        val downThresholdPx = with(density) { 42.dp.toPx() }
        val upThresholdPx = with(density) { 18.dp.toPx() }
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                // React only to actual list scrolling so short/non-scrollable pages never minimize the bar
                val dy = consumed.y
                if (dy != 0f) {
                    if ((dy < 0f && scrollAccumulatorPx > 0f) || (dy > 0f && scrollAccumulatorPx < 0f)) {
                        scrollAccumulatorPx = 0f
                    }
                    scrollAccumulatorPx += dy
                    val nextMinimized = LiquidGlassMotion.resolveTabBarMinimized(
                        currentMinimized = isTabBarMinimized,
                        accumulatedScrollY = scrollAccumulatorPx,
                        minimizeThresholdPx = downThresholdPx,
                        expandThresholdPx = upThresholdPx,
                        reduceMotion = a11y.reduceMotion,
                    )
                    if (nextMinimized != isTabBarMinimized) {
                        isTabBarMinimized = nextMinimized
                        scrollAccumulatorPx = 0f
                    }
                }
                return Offset.Zero
            }
        }
    }

    CompositionLocalProvider(LocalLiquidGlassBackdrop provides backdropState) {
        Scaffold(
            modifier = page.modifier.nestedScroll(tabBarScrollConnection),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = page.topBar,
            floatingActionButton = page.floatingActionButton,
            bottomBar = {
                LiquidGlassFloatingTabBar(
                    pages = pages,
                    selectedIndex = selectedIndex,
                    minimized = isTabBarMinimized,
                    onSelect = {
                        isTabBarMinimized = false
                        mainVm.handleClickTab(it.navItem)
                    },
                )
            },
            content = { contentPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .glassMotionFrameRate()
                        .liquidGlassBackdropSource(backdropState),
                ) {
                    // Prevent any glass pill inside page content (e.g. chart tooltips) from
                    // recursively sampling backdropState.contentLayer while it is recording.
                    CompositionLocalProvider(LocalLiquidGlassBackdrop provides null) {
                        page.content(contentPadding)
                    }
                }
            },
        )
    }
}

/**
 * Apple iOS 26 floating Liquid Glass capsule Tab Bar:
 * - Floats above the bottom safe area over a progressive blur scroll-edge veil
 * - Caps width on tablets/landscape (`widthIn(max = 420.dp)`)
 * - Smooth scroll-aware minimization when browsing long lists
 * - Direct horizontal drag-to-scrub active lens with gel stretch and segment haptics
 * - Filled selected icons vs Outlined unselected icons
 */
@Composable
private fun LiquidGlassFloatingTabBar(
    pages: Array<ScaffoldExt>,
    selectedIndex: Int,
    minimized: Boolean,
    onSelect: (ScaffoldExt) -> Unit,
) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val backdrop = LocalLiquidGlassBackdrop.current
    val view = LocalView.current
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val scrub = rememberGlassScrub(
        selected = selectedIndex,
        count = pages.size,
        role = LiquidGlassPolicy.DropletRole.BottomBarDroplet,
    )
    val tabSource = rememberDropletSource()
    val isScrubbing = scrub.dragging

    val effectiveMinimized = minimized && !isScrubbing && !a11y.reduceMotion
    // Keep the optical sampling bounds constant throughout the spring. Animating the measured
    // height used to resize/rebuild the blur surface on every frame of a long list scroll.
    val minimizedFraction by animateFloatAsState(
        targetValue = if (effectiveMinimized) 1f else 0f,
        animationSpec = LiquidGlassMotion.gentleSpring(a11y.reduceMotion),
        label = "tab_bar_minimization",
    )
    val labelAlpha by animateFloatAsState(
        targetValue = if (effectiveMinimized) 0.80f else 1f,
        animationSpec = LiquidGlassMotion.colorTween(a11y.reduceMotion, durationMillis = 160),
        label = "tab_label_alpha",
    )
    val touchEngagement by animateFloatAsState(
        targetValue = if ((scrub.dragging || scrub.pressed) && !a11y.reduceMotion) 1f else 0f,
        animationSpec = LiquidGlassMotion.dropletEngagementSpring(a11y.reduceMotion),
        label = "tab_droplet_engagement",
    )

    val innerPadding = 5.dp
    val activeIndex = if (isScrubbing) scrub.previewIndex else selectedIndex
    val hasLiveClearShell = Build.VERSION.SDK_INT >= 33 &&
        !a11y.reduceTransparency &&
        !a11y.powerSaveMode &&
        backdrop != null

    val barHeightDp = remember(density.fontScale) {
        if (density.fontScale > 1.25f) 70.dp else 62.dp
    }
    val barHeightValue = barHeightDp.value
    val navBarBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Progressive blur scroll-edge veil aligned cleanly with gesture & 3-button navigation insets
        LiquidGlassScrollEdge(
            fromTop = false,
            height = navBarBottomDp + if (effectiveMinimized) 74.dp else (barHeightDp + 28.dp),
            intensity = if (effectiveMinimized) 0.62f else 0.76f,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        LiquidGlassContainer(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 10.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .height(barHeightDp)
                .graphicsLayer {
                    val compressedHeight = 1f - (10f / barHeightValue) * minimizedFraction
                    scaleX = 1f - 0.06f * minimizedFraction
                    scaleY = scaleX * compressedHeight
                    translationY = 9.dp.toPx() * minimizedFraction
                },
            shape = CircleShape,
            variant = if (hasLiveClearShell) {
                LiquidGlassPolicy.GlassVariant.Clear
            } else {
                LiquidGlassPolicy.GlassVariant.Regular
            },
            opticalRole = LiquidGlassPolicy.OpticalSurfaceRole.TabBar,
            elevation = if (effectiveMinimized) 12.dp else 16.dp,
            borderWidth = 1.dp,
            pressHighlight = { touchEngagement * 0.65f },
            contentAlignment = Alignment.Center,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .glassScrubTrack(scrub, pages.size, selectedIndex) { index -> onSelect(pages[index]) },
            ) {
                val tabWidth = maxWidth / pages.size
                val tabWidthPx = with(density) { tabWidth.toPx() }
                val trackWidthPx = with(density) { maxWidth.toPx() }
                val slotHeightPx = with(density) { maxHeight.toPx() }
                val primaryColor = MaterialTheme.colorScheme.primary

                // Single interactive tab row recorded into DropletSource (unique semantics & clicks)
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .dropletSource(tabSource)
                        .semantics { testTagsAsResourceId = true },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    pages.forEachIndexed { index, itemPage ->
                        val isSelected = index == activeIndex
                        val interactionSource = remember(itemPage.navItem.key) {
                            MutableInteractionSource()
                        }
                        val pressed by interactionSource.collectIsPressedAsState()
                        val itemScale by animateFloatAsState(
                            targetValue = LiquidGlassPolicy.pressScaleTarget(
                                pressed = pressed && !isScrubbing,
                                reduceMotion = a11y.reduceMotion,
                            ),
                            animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
                            label = "tab_item_scale_${itemPage.navItem.key}",
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected && !a11y.reduceMotion) 1.08f else 1f,
                            animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
                            label = "tab_icon_scale",
                        )
                        val contentColor by animateColorAsState(
                            targetValue = when {
                                a11y.reduceTransparency && isSelected ->
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                a11y.reduceTransparency ->
                                    MaterialTheme.colorScheme.onSurface
                                isSelected ->
                                    primaryColor
                                else ->
                                    MaterialTheme.colorScheme.onSurface.copy(
                                        alpha = if (palette.isDark) 0.86f else 0.84f,
                                    )
                            },
                            animationSpec = LiquidGlassMotion.colorTween(a11y.reduceMotion),
                            label = "tab_item_color_${itemPage.navItem.key}",
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .graphicsLayer {
                                    scaleX = itemScale
                                    // Keep icons and labels in proportion while the capsule compresses.
                                    scaleY = itemScale / (1f - (10f / barHeightValue) * minimizedFraction)
                                }
                                .clip(CircleShape)
                                .testTag("swipegap_tab_${itemPage.navItem.key}")
                                .semantics {
                                    selected = index == selectedIndex
                                }
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = {
                                        if (index != selectedIndex) {
                                            LiquidGlassHaptics.tabSelect(view)
                                        }
                                        onSelect(itemPage)
                                    },
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                        ) {
                            PerfIcon(
                                imageVector = if (isSelected) {
                                    itemPage.navItem.selectedIcon
                                } else {
                                    itemPage.navItem.icon
                                },
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp).graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                            )
                            BasicText(
                                text = itemPage.navItem.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = { contentColor.copy(alpha = contentColor.alpha * labelAlpha) },
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                }

                // Single-pass zero-blur water-droplet lens refracting live page backdrop + tab row
                Box(
                    modifier = Modifier
                        .width(tabWidth)
                        .fillMaxHeight()
                        .dropletLens(
                            source = tabSource,
                            role = LiquidGlassPolicy.DropletRole.BottomBarDroplet,
                            shape = CircleShape,
                            backingBackdrop = backdrop,
                            baseColor = palette.scrollEdgeColor,
                            restVeilColor = palette.dropletRestVeil,
                            activeVeilColor = palette.dropletActiveVeil,
                            primaryWashColor = primaryColor,
                            veilPlacement = DropletVeilPlacement.BehindLocalSource,
                            elevationRest = 2.dp,
                            elevationActive = 8.dp,
                            poseProvider = { out ->
                                scrub.populateDropletPose(
                                    out = out,
                                    selectedIndex = selectedIndex,
                                    slotWidthPx = tabWidthPx,
                                    slotHeightPx = slotHeightPx,
                                    trackWidthPx = trackWidthPx,
                                    safePadXDp = 4f,
                                    safePadYDp = 4f,
                                    density = density.density,
                                    rtl = rtl,
                                    reduceMotion = a11y.reduceMotion,
                                    touchEngagement = touchEngagement,
                                )
                            },
                        ),
                )
            }
        }
    }
}
