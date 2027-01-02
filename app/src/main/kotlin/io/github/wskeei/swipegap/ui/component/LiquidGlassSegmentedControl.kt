package io.github.wskeei.swipegap.ui.component

import android.os.SystemClock
import io.github.wskeei.swipegap.R

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.DropletMotionPolicy
import io.github.wskeei.swipegap.ui.style.DropletMotionSpec
import io.github.wskeei.swipegap.ui.style.DropletPoseOut
import io.github.wskeei.swipegap.ui.style.DropletVeilPlacement
import io.github.wskeei.swipegap.ui.style.DropletVelocityState
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.dropletLens
import io.github.wskeei.swipegap.ui.style.dropletSource
import io.github.wskeei.swipegap.ui.style.glassMotionFrameRate
import io.github.wskeei.swipegap.ui.style.rememberDropletSource
import kotlin.math.abs

/**
 * One scrub previews positions continuously but commits at most one selection, on release.
 * Position is measured in logical slots from the start of the track, independent of density.
 */
internal class GlassScrubGesture {
    private var target: Int? = null

    /** Return a haptic/preview update only on entry or on crossing a boundary. */
    fun cross(positionFromStart: Float, width: Float, count: Int): Int? {
        val next = LiquidGlassMotion.resolveScrubIndex(positionFromStart, width, count)
        if (next == target) return null
        target = next
        return next
    }

    fun finish(commit: Boolean, selected: Int): Int? {
        val final = target
        target = null
        return final?.takeIf { commit && it != selected }
    }
}

@Stable
internal class GlassScrubState(
    initialIndex: Int,
    val itemCount: Int = 1,
    role: LiquidGlassPolicy.DropletRole = LiquidGlassPolicy.DropletRole.SegmentedDroplet,
) {
    var dragging by mutableStateOf(false)
        private set
    var pressed by mutableStateOf(false)
        private set
    var previewIndex by mutableIntStateOf(initialIndex)
        private set
    var position by mutableFloatStateOf(initialIndex.toFloat())
        private set
    var deltaPx by mutableFloatStateOf(0f)
        private set
    var releaseCount by mutableIntStateOf(0)
        private set
    var settlingFrom by mutableFloatStateOf(Float.NaN)
        private set
    var velocityState by mutableStateOf(DropletVelocityState())
        private set
    var releaseVelocitySlotsPerSec by mutableFloatStateOf(0f)
        private set
    var decayClockMs by mutableLongStateOf(0L)
        private set
    var lastSlotWidthPx by mutableFloatStateOf(0f)
        private set
    val settled = Animatable(initialIndex.toFloat())
    val motionSpec: DropletMotionSpec = DropletMotionPolicy.resolveMotionSpec(role)
    private val gesture = GlassScrubGesture()

    fun onPressChanged(isPressed: Boolean) {
        pressed = isPressed
        if (isPressed && !dragging) {
            releaseVelocitySlotsPerSec = 0f
        }
    }

    fun move(x: Float, width: Float, count: Int, rtl: Boolean, delta: Float): Boolean {
        if (count <= 0 || width <= 0f) return false
        lastSlotWidthPx = width / count.toFloat()
        val logicalX = if (rtl) width - x else x
        val next = gesture.cross(logicalX, width, count)
        if (next != null) previewIndex = next
        if (!dragging) {
            settlingFrom = Float.NaN
            releaseVelocitySlotsPerSec = 0f
        }
        dragging = true
        position = (logicalX / width * count - 0.5f).coerceIn(0f, (count - 1).toFloat())
        deltaPx = delta
        return next != null
    }

    fun moveTimed(
        x: Float,
        width: Float,
        count: Int,
        rtl: Boolean,
        delta: Float,
        uptimeMs: Long,
        density: Float,
    ): Boolean {
        if (count <= 0 || width <= 0f) return false
        val wasDragging = dragging
        val crossed = move(x, width, count, rtl, delta)
        velocityState = if (!wasDragging) {
            DropletVelocityState(0f, uptimeMs)
        } else {
            DropletMotionPolicy.updateVelocity(
                state = velocityState,
                deltaPx = delta,
                uptimeMs = uptimeMs,
                density = density,
                spec = motionSpec,
            )
        }
        decayClockMs = uptimeMs
        return crossed
    }

    fun tickIdleDecay(nowUptimeMs: Long) {
        decayClockMs = nowUptimeMs
        if (abs(DropletMotionPolicy.decayVelocity(velocityState, nowUptimeMs, motionSpec)) < 8f) {
            velocityState = DropletVelocityState(0f, nowUptimeMs)
        }
    }

    fun finish(commit: Boolean, selected: Int, onSelect: (Int) -> Unit) {
        finish(
            commit = commit,
            selected = selected,
            velocityXPxPerSec = 0f,
            slotWidthPx = lastSlotWidthPx.coerceAtLeast(1f),
            rtl = false,
            onSelect = onSelect,
        )
    }

    fun finish(
        commit: Boolean,
        selected: Int,
        velocityXPxPerSec: Float,
        slotWidthPx: Float,
        rtl: Boolean,
        onSelect: (Int) -> Unit,
    ) {
        if (!dragging) return
        settlingFrom = position
        dragging = false
        pressed = false
        velocityState = DropletVelocityState()
        releaseVelocitySlotsPerSec = if (commit) {
            DropletMotionPolicy.resolveReleaseVelocitySlotsPerSec(
                velocityPxPerSec = velocityXPxPerSec,
                slotWidthPx = slotWidthPx.takeIf { it > 0f } ?: lastSlotWidthPx.coerceAtLeast(1f),
                rtl = rtl,
            )
        } else {
            0f
        }
        releaseCount++
        gesture.finish(commit, selected)?.let(onSelect)
    }

    suspend fun settle(selected: Int, reduceMotion: Boolean) {
        if (dragging) return
        if (!settlingFrom.isNaN()) {
            settled.snapTo(settlingFrom)
            settlingFrom = Float.NaN
        }
        val initialVelocity = if (reduceMotion) 0f else releaseVelocitySlotsPerSec
        releaseVelocitySlotsPerSec = 0f
        if (reduceMotion) {
            settled.snapTo(selected.toFloat())
        } else if (settled.value != selected.toFloat() || abs(initialVelocity) > 0.05f) {
            settled.animateTo(
                targetValue = selected.toFloat(),
                animationSpec = LiquidGlassMotion.dropletPositionSpring(
                    reduceMotion = false,
                    visibilityThreshold = 0.001f,
                ),
                initialVelocity = initialVelocity,
            )
        }
    }

    fun populateDropletPose(
        out: DropletPoseOut,
        selectedIndex: Int,
        slotWidthPx: Float,
        slotHeightPx: Float,
        trackWidthPx: Float,
        safePadXDp: Float,
        safePadYDp: Float,
        density: Float,
        rtl: Boolean,
        reduceMotion: Boolean,
        touchEngagement: Float,
    ) {
        val safeDensity = density.coerceAtLeast(0.5f)
        val slotPos = when {
            dragging -> position
            !settlingFrom.isNaN() -> settlingFrom
            else -> settled.value
        }
        val velocityDpPerSec = if (dragging) {
            DropletMotionPolicy.decayVelocity(velocityState, decayClockMs, motionSpec)
        } else {
            val physicalSlotVel = if (rtl) -settled.velocity else settled.velocity
            physicalSlotVel * (slotWidthPx / safeDensity)
        }
        val remainingSlots = abs(selectedIndex.toFloat() - slotPos)
        val flightEngagement = if (dragging || reduceMotion) {
            0f
        } else {
            DropletMotionPolicy.resolveFlightEngagement(
                velocityDpPerSec = velocityDpPerSec,
                remainingSlots = remainingSlots,
                spec = motionSpec,
            )
        }
        val effectiveEngagement = if (reduceMotion) {
            0f
        } else {
            maxOf(touchEngagement.coerceIn(0f, 1f), flightEngagement)
        }
        val trackWidthDp = trackWidthPx / safeDensity
        val slotWidthDp = slotWidthPx / safeDensity
        val slotHeightDp = slotHeightPx / safeDensity
        val logicalCenterXDp = (slotPos + 0.5f) * slotWidthDp
        val rawPhysicalCenterXDp = if (rtl) trackWidthDp - logicalCenterXDp else logicalCenterXDp
        val restPhysicalCenterXPx = if (rtl) trackWidthPx - slotWidthPx * 0.5f else slotWidthPx * 0.5f

        DropletMotionPolicy.withDeformation(
            spec = motionSpec,
            engagement = effectiveEngagement,
            velocityDpPerSec = velocityDpPerSec,
            slotWidthDp = slotWidthDp,
            slotHeightDp = slotHeightDp,
            trackWidthDp = trackWidthDp,
            rawCenterXDp = rawPhysicalCenterXDp,
            safePadXDp = safePadXDp,
            safePadYDp = safePadYDp,
            reduceMotion = reduceMotion,
        ) { sx, sy, clampedCenterXDp, _, velocityNorm ->
            val clampedCenterXPx = clampedCenterXDp * safeDensity
            out.scaleX = sx
            out.scaleY = sy
            out.centerXPx = clampedCenterXPx
            out.centerYPx = slotHeightPx * 0.5f
            out.translationXPx = clampedCenterXPx - restPhysicalCenterXPx
            out.translationYPx = 0f
            out.engagement = effectiveEngagement
            out.velocityNorm = velocityNorm
            out.velocitySign = when {
                velocityDpPerSec > 1f -> 1f
                velocityDpPerSec < -1f -> -1f
                else -> 0f
            }
        }
    }
}

@Composable
internal fun rememberGlassScrub(
    selected: Int,
    count: Int,
    role: LiquidGlassPolicy.DropletRole = LiquidGlassPolicy.DropletRole.SegmentedDroplet,
): GlassScrubState {
    val rtl = LocalLayoutDirection.current
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val state = remember(count, rtl, role) {
        GlassScrubState(initialIndex = selected, itemCount = count.coerceAtLeast(1), role = role)
    }
    LaunchedEffect(state, state.dragging, state.releaseCount, selected, reduceMotion) {
        state.settle(selected, reduceMotion)
    }
    LaunchedEffect(state, state.dragging, state.velocityState, reduceMotion) {
        if (!state.dragging || reduceMotion || abs(state.velocityState.filteredVelocityDpPerSec) < 8f) {
            return@LaunchedEffect
        }
        while (state.dragging && abs(state.velocityState.filteredVelocityDpPerSec) >= 8f) {
            withFrameMillis {
                state.tickIdleDecay(SystemClock.uptimeMillis())
            }
        }
    }
    return state
}

@Composable
internal fun Modifier.glassScrubTrack(
    state: GlassScrubState,
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
): Modifier {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current.density
    val view = LocalView.current
    val latestSelect by rememberUpdatedState(onSelect)
    val latestSelected by rememberUpdatedState(selected)
    val latestCount by rememberUpdatedState(count)
    val latestRtl by rememberUpdatedState(rtl)
    val latestDensity by rememberUpdatedState(density)
    return directionLockedHorizontalDrag(
        state,
        view,
        onPressChange = { isPressed -> state.onPressChanged(isPressed) },
        onDragStartTimed = { point, uptimeMs, size ->
            if (state.moveTimed(point.x, size.width.toFloat(), latestCount, latestRtl, 0f, uptimeMs, latestDensity)) {
                LiquidGlassHaptics.segmentTick(view)
            }
        },
        onHorizontalDrag = { _, _, _ -> },
        onHorizontalDragTimed = { position, amount, uptimeMs, size ->
            if (state.moveTimed(position.x, size.width.toFloat(), latestCount, latestRtl, amount, uptimeMs, latestDensity)) {
                LiquidGlassHaptics.segmentTick(view)
            }
        },
        onDragEnd = { velocityX ->
            state.finish(
                commit = true,
                selected = latestSelected,
                velocityXPxPerSec = velocityX,
                slotWidthPx = state.lastSlotWidthPx,
                rtl = latestRtl,
                onSelect = latestSelect,
            )
        },
        onDragCancel = {
            state.finish(
                commit = false,
                selected = latestSelected,
                velocityXPxPerSec = 0f,
                slotWidthPx = state.lastSlotWidthPx,
                rtl = latestRtl,
                onSelect = latestSelect,
            )
        },
    )
}

@Composable
internal fun Modifier.glassScrubLens(state: GlassScrubState, slotWidthPx: Float): Modifier {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current.density
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val engagement by animateFloatAsState(
        targetValue = if ((state.dragging || state.pressed) && !reduceMotion) 1f else 0f,
        animationSpec = LiquidGlassMotion.dropletEngagementSpring(reduceMotion),
        label = "scrub_lens_engagement",
    )
    val pose = remember { DropletPoseOut() }
    // Read per-pointer positions and per-frame animation values only in the layer phase.
    return glassMotionFrameRate().graphicsLayer {
        val safeSlot = slotWidthPx.coerceAtLeast(1f)
        val trackW = (safeSlot * state.itemCount).coerceAtLeast(size.width)
        state.populateDropletPose(
            out = pose,
            selectedIndex = state.previewIndex,
            slotWidthPx = safeSlot,
            slotHeightPx = size.height.coerceAtLeast(1f),
            trackWidthPx = trackW,
            safePadXDp = 4f,
            safePadYDp = 4f,
            density = density,
            rtl = rtl,
            reduceMotion = reduceMotion,
            touchEngagement = engagement,
        )
        translationX = pose.translationXPx
        scaleX = pose.scaleX
        scaleY = pose.scaleY
    }
}

/**
 * Apple iOS 26 Liquid Glass segmented control:
 * Capsule track with a fluid gliding specular-highlighted active capsule lens that supports both
 * tap selection and direct horizontal drag-to-scrub with lens lift and segment haptic feedback.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> LiquidGlassSegmentedControl(
    items: List<T>,
    selectedIndex: Int,
    labelProvider: (T) -> String,
    onSelect: (Int, T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    if (items.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val view = LocalView.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val trackPadding = 3.dp
    val labelStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)

    val scrub = rememberGlassScrub(
        selected = safeIndex,
        count = items.size,
        role = LiquidGlassPolicy.DropletRole.SegmentedDroplet,
    )
    val segSource = rememberDropletSource()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isScrubbing = scrub.dragging
    val activeIndex = if (isScrubbing) scrub.previewIndex else safeIndex
    val touchEngagement by animateFloatAsState(
        targetValue = if ((scrub.dragging || scrub.pressed) && !a11y.reduceMotion) 1f else 0f,
        animationSpec = LiquidGlassMotion.dropletEngagementSpring(a11y.reduceMotion),
        label = "segmented_droplet_engagement",
    )

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val innerTrackWidth = (maxWidth - trackPadding * 2).coerceAtLeast(0.dp)
        val segmentWidth = innerTrackWidth / items.size
        val segmentWidthPx = with(density) { segmentWidth.toPx() }
        val innerTrackWidthPx = with(density) { innerTrackWidth.toPx() }
        val innerSlotHeightPx = with(density) { 34.dp.toPx() }
        val minHorizontalInsetPx = with(density) { 12.dp.toPx() }
        val maxLabelWidthPx = items.maxOf { item ->
            textMeasurer.measure(labelProvider(item), style = labelStyle, maxLines = 1).size.width.toFloat()
        }
        val fitsSegmented = density.fontScale <= 1.3f &&
            (maxLabelWidthPx + minHorizontalInsetPx) <= segmentWidthPx

        if (!fitsSegmented) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEachIndexed { index, item ->
                    val label = labelProvider(item)
                    val isSelected = index == safeIndex
                    LiquidGlassChip(
                        label = label,
                        selected = isSelected,
                        maxLines = 2,
                        onClick = { onSelect(index, item) },
                        modifier = Modifier.semantics {
                            selected = isSelected
                            stateDescription = if (isSelected) {
                                pageResources.getString(R.string.i18n_pages_selected, label)
                            } else {
                                pageResources.getString(R.string.i18n_pages_not_selected, label)
                            }
                        },
                    )
                }
            }
            return@BoxWithConstraints
        }

        val trackColor = if (a11y.reduceTransparency) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            palette.segmentedTrack
        }
        val opaqueTrackBase = trackColor.compositeOver(MaterialTheme.colorScheme.surfaceContainer)
        val primaryColor = MaterialTheme.colorScheme.primary

        // Outer wrapper stays unclipped so lifted droplet shadows breathe cleanly above the 40dp track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .glassScrubTrack(scrub, items.size, safeIndex) { index -> onSelect(index, items[index]) },
        ) {
            // Clipped capsule track background
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(trackColor)
                    .border(
                        width = 0.5.dp,
                        color = palette.cardHairlineBorder,
                        shape = CircleShape,
                    ),
            )

            // Inner padded lane holding the single label row (DropletSource) and droplet lens
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(trackPadding),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .dropletSource(segSource),
                ) {
                    items.forEachIndexed { index, item ->
                        val isSelected = index == activeIndex
                        val label = labelProvider(item)
                        val interactionSource = remember(index) { MutableInteractionSource() }
                        val labelColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = LiquidGlassMotion.colorTween(a11y.reduceMotion, 140),
                            label = "segment_label_color_$index",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .semantics {
                                    selected = index == safeIndex
                                    stateDescription = if (index == safeIndex) {
                                        pageResources.getString(R.string.i18n_pages_selected, label)
                                    } else {
                                        pageResources.getString(R.string.i18n_pages_not_selected, label)
                                    }
                                }
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.RadioButton,
                                    onClick = {
                                        if (index != safeIndex) {
                                            LiquidGlassHaptics.segmentTick(view)
                                        }
                                        onSelect(index, item)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = { labelColor },
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                }

                // Single-pass zero-blur water-droplet lens refracting the label row
                Box(
                    modifier = Modifier
                        .width(segmentWidth)
                        .fillMaxHeight()
                        .dropletLens(
                            source = segSource,
                            role = LiquidGlassPolicy.DropletRole.SegmentedDroplet,
                            shape = CircleShape,
                            baseColor = opaqueTrackBase,
                            restVeilColor = palette.dropletRestVeil,
                            activeVeilColor = palette.dropletActiveVeil,
                            primaryWashColor = primaryColor,
                            veilPlacement = DropletVeilPlacement.BehindLocalSource,
                            elevationRest = if (palette.isDark) 4.dp else 3.dp,
                            elevationActive = 9.dp,
                            poseProvider = { out ->
                                scrub.populateDropletPose(
                                    out = out,
                                    selectedIndex = safeIndex,
                                    slotWidthPx = segmentWidthPx,
                                    slotHeightPx = innerSlotHeightPx,
                                    trackWidthPx = innerTrackWidthPx,
                                    safePadXDp = 2.5f,
                                    safePadYDp = 3f,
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
