package io.github.wskeei.swipegap.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.FilmRecord
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.directionLockedHorizontalDrag
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.glassMotionFrameRate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

@Stable
internal class FilmTransport(
    val strip: FilmStrip,
    initial: Int,
    private val scope: CoroutineScope,
    private val reduced: Boolean,
) {
    var position by mutableFloatStateOf(strip[initial])
        private set
    var velocity by mutableFloatStateOf(0f)
        private set
    val selected by derivedStateOf { strip.nearest(position) }

    private var motion: Job? = null
    private val motionGeneration = FilmMotionGeneration()
    private var rawDragPosition: Float = strip[initial]
    private var overscrollSign: Int = 0

    private fun cancelMotion(): Long {
        val generation = motionGeneration.next()
        motion?.cancel()
        motion = null
        return generation
    }

    fun stop() {
        cancelMotion()
        velocity = 0f
    }

    /** Freeze the selected frame before opening or navigating a details sheet. */
    fun snapTo(index: Int) {
        cancelMotion()
        position = strip[index]
        velocity = 0f
        rawDragPosition = position
        overscrollSign = 0
    }

    fun beginDrag() {
        cancelMotion()
        velocity = 0f
        rawDragPosition = FilmPhysics.inverseRubberBand(position, strip.end)
        overscrollSign = boundarySign(position)
    }

    /**
     * Applies an incremental drag delta in dp. Returns true on the frame that crosses
     * into rubber-band overscroll so the UI can emit a subtle tactile boundary cue.
     */
    fun drag(delta: Float): Boolean {
        // Cancellation finalizers from an earlier animation must not re-anchor a new drag.
        if (motion != null) cancelMotion()
        rawDragPosition += delta
        position = FilmPhysics.rubberBand(rawDragPosition, strip.end)
        velocity = if (reduced) 0f else (delta * 55f).coerceIn(-1600f, 1600f)
        val newSign = boundarySign(position)
        val hitEdge = newSign != 0 && newSign != overscrollSign
        overscrollSign = newSign
        return hitEdge
    }

    fun settle(speed: Float) = seek(strip.target(position, speed, reduced), speed, fromFling = true)

    fun seek(index: Int, speed: Float = 0f, fromFling: Boolean = false) {
        val generation = cancelMotion()
        val target = strip[index]
        if (reduced) {
            snapTo(index)
            return
        }
        val wasOverscrolled = position < 0f || position > strip.end
        motion = scope.launch {
            try {
                // A jump from the full history shouldn't scrub thousands of icons in one frame.
                val start = position.coerceIn(target - 560f, target + 560f)
                val spec = when {
                    wasOverscrolled -> spring<Float>(dampingRatio = 0.78f, stiffness = 340f)
                    fromFling && abs(target - start) > 90f -> spring<Float>(dampingRatio = 0.89f, stiffness = 220f)
                    else -> spring<Float>(dampingRatio = 0.86f, stiffness = 360f)
                }
                animate(
                    initialValue = start,
                    targetValue = target,
                    initialVelocity = speed.coerceIn(-2800f, 2800f),
                    animationSpec = spec,
                ) { value, currentVelocity ->
                    if (motionGeneration.isCurrent(generation)) {
                        position = value.coerceIn(
                            -FilmPhysics.MAX_OVERSCROLL_DP,
                            strip.end + FilmPhysics.MAX_OVERSCROLL_DP,
                        )
                        velocity = currentVelocity
                    }
                }
            } finally {
                if (motionGeneration.isCurrent(generation)) {
                    velocity = 0f
                    rawDragPosition = position
                    overscrollSign = boundarySign(position)
                }
            }
        }
    }

    private fun boundarySign(pos: Float): Int = when {
        pos < -0.5f -> -1
        pos > strip.end + 0.5f -> 1
        else -> 0
    }
}

internal fun filmToneColor(tone: FilmEventTone, isDark: Boolean): Color = when (tone) {
    FilmEventTone.Activity -> if (isDark) Color(0xFF8C9EFF) else Color(0xFF4F62B5)
    FilmEventTone.Cancelled -> if (isDark) Color(0xFF4CD98B) else Color(0xFF1F9D55)
    FilmEventTone.Granted -> if (isDark) Color(0xFFF0BC62) else Color(0xFFC27A14)
    FilmEventTone.Blocked -> if (isDark) Color(0xFFFF7256) else Color(0xFFD94A2B)
}

internal fun filmRecordToneColor(kind: Int, isDark: Boolean): Color = when (kind) {
    FilmRecord.NAP -> if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
    else -> filmToneColor(FilmPhysics.eventTone(kind), isDark)
}

private fun emulsionRecordToneColor(kind: Int): Color = when (kind) {
    FilmRecord.NAP -> Color(0xFFFCD34D)
    else -> emulsionToneColor(FilmPhysics.eventTone(kind))
}

private fun emulsionToneColor(tone: FilmEventTone): Color = when (tone) {
    FilmEventTone.Activity -> Color(0xFF9BAAFF)
    FilmEventTone.Cancelled -> Color(0xFF4EDB8D)
    FilmEventTone.Granted -> Color(0xFFECB962)
    FilmEventTone.Blocked -> Color(0xFFFF6D4F)
}

@Composable
private fun FilmFallbackBadge(
    modifier: Modifier,
    background: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        PerfIcon(
            icon,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(0.56f),
            tint = tint,
        )
    }
}

@Composable
internal fun FilmIcon(resolved: ResolvedFilmRecord, modifier: Modifier) {
    when (resolved.iconMode) {
        FilmIconMode.Badge -> {
            val badge = LocalFilmBadges.current[resolved.iconAppId]
            if (badge != null) {
                badge.icon(modifier)
            } else {
                FilmFallbackBadge(
                    modifier = modifier,
                    background = Color(0xFFECEAE6),
                    icon = PerfIcon.Apps,
                    tint = Color(0xFF5D574F),
                )
            }
        }

        FilmIconMode.Nap -> FilmFallbackBadge(
            modifier = modifier,
            background = Color(0xFFFFF1D6),
            icon = PerfIcon.LightMode,
            tint = Color(0xFFB45309),
        )

        FilmIconMode.Wake, FilmIconMode.Bed, FilmIconMode.Focus, FilmIconMode.Exit -> FilmFallbackBadge(
            modifier = modifier,
            background = Color(0xFFEEEAF9),
            icon = when (resolved.iconMode) {
                FilmIconMode.Wake -> PerfIcon.LightMode
                FilmIconMode.Bed -> PerfIcon.DarkMode
                FilmIconMode.Exit -> PerfIcon.Check
                else -> PerfIcon.Schedule
            },
            tint = Color(0xFF56428A),
        )

        FilmIconMode.Web -> FilmFallbackBadge(
            modifier = modifier,
            background = Color(0xFFEAF0F7),
            icon = PerfIcon.Block,
            tint = Color(0xFF3F5268),
        )

        FilmIconMode.Rule -> FilmFallbackBadge(
            modifier = modifier,
            background = Color(0xFFEEEAF9),
            icon = PerfIcon.VerifiedUser,
            tint = Color(0xFF56428A),
        )

        FilmIconMode.App -> if (LocalInspectionMode.current) {
            FilmFallbackBadge(
                modifier = modifier,
                background = Color(0xFFECEAE6),
                icon = PerfIcon.Apps,
                tint = Color(0xFF5D574F),
            )
        } else {
            AppIcon(appId = resolved.iconAppId, modifier = modifier)
        }
    }
}

@Composable
internal fun FilmReel(
    transport: FilmTransport,
    resolvedRows: List<ResolvedFilmRecord>,
    summary: String,
    onDetails: () -> Unit,
) {
    val stickerShape = remember { RoundedCornerShape(16.dp) }
    val strip = transport.strip
    val density = LocalDensity.current.density
    val view = LocalView.current
    val isDark = LocalDarkTheme.current
    val reduced = LocalLiquidGlassAccessibility.current.reduceMotion

    // The day is keyed by the caller. Feed in the new reel only on entry,
    // never when Room refreshes the same day or when the user changes frames.
    val feed = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(reduced) {
        if (reduced) feed.snapTo(1f) else feed.animateTo(1f, spring(0.82f, 340f))
    }

    // Fire crisp mechanical watch-crown detents across both manual drag and fling momentum.
    LaunchedEffect(transport) {
        snapshotFlow { transport.selected }
            .drop(1)
            .collect { LiquidGlassHaptics.wheelDetent(view) }
    }

    val details = stringResource(R.string.film_details)
    val openDetails by rememberUpdatedState(onDetails)

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(208.dp)
            .glassMotionFrameRate()
            .graphicsLayer {
                val remaining = 1f - feed.value
                rotationX = -18f * remaining
                translationY = -12.dp.toPx() * remaining
                alpha = feed.value.coerceIn(0f, 1f)
                cameraDistance = 16f * density
            }
            .clipToBounds()
            .clearAndSetSemantics {
                contentDescription = summary
                onClick(details) { onDetails(); true }
                if (strip.rows.size > 1) {
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        transport.selected.toFloat(),
                        0f..strip.rows.lastIndex.toFloat(),
                        strip.rows.size - 2,
                    )
                    setProgress {
                        transport.seek(it.roundToInt().coerceIn(strip.rows.indices))
                        true
                    }
                }
            }
            .directionLockedHorizontalDrag(
                transport,
                onTap = { point, size ->
                    val offset = (point.x - size.width / 2f) / density
                    val index = strip.nearest(transport.position + offset)
                    if (abs(strip[index] - transport.position - offset) < 46f) {
                        if (index == transport.selected) {
                            LiquidGlassHaptics.softTap(view)
                            openDetails()
                        } else {
                            transport.seek(index)
                        }
                    }
                },
                onDragStart = { _, _ -> transport.beginDrag() },
                onHorizontalDrag = { _, deltaX, _ ->
                    if (transport.drag(-deltaX / density)) {
                        LiquidGlassHaptics.boundary(view)
                    }
                },
                onDragEnd = { velocityX -> transport.settle(-velocityX / density) },
                onDragCancel = { transport.settle(0f) },
            )
            .emulsion(transport, MaterialTheme.colorScheme.onSurface, isDark, reduced),
    ) {
        val radius = (maxWidth.value / 150).roundToInt() + 2
        val center = transport.selected
        for (index in maxOf(0, center - radius)..minOf(strip.rows.lastIndex, center + radius)) {
            key(index) {
                val resolved = resolvedRows[index]
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(68.dp)
                        .graphicsLayer {
                            val x = strip[index] - transport.position
                            FilmPhysics.withStickerPose(
                                index = index,
                                offsetDp = x,
                                isSelected = index == transport.selected,
                                velocityDpPerSec = transport.velocity,
                                reduced = reduced,
                            ) { _, zoom, tilt, perspective, lift, elevation ->
                                translationX = x * density
                                translationY = (-7f - lift) * density
                                scaleX = zoom
                                scaleY = zoom
                                rotationZ = tilt
                                rotationY = perspective
                                cameraDistance = 14f * density
                                shadowElevation = elevation * density
                            }
                            shape = stickerShape
                            clip = true
                        }
                        .background(Color(0xFFFFFDF9), stickerShape)
                        .padding(3.5.dp)
                        .clip(RoundedCornerShape(12.5.dp))
                        .border(0.5.dp, Color(0x16000000), RoundedCornerShape(12.5.dp)),
                ) {
                    FilmIcon(resolved, Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
internal fun UnexposedFilm() {
    val isDark = LocalDarkTheme.current
    val reduced = LocalLiquidGlassAccessibility.current.reduceMotion
    Box(
        Modifier
            .fillMaxWidth()
            .height(208.dp)
            .clipToBounds()
            .emulsion(null, MaterialTheme.colorScheme.onSurface, isDark, reduced),
    )
}

private const val FILM_TOP_DP = 24f
private const val FILM_HEIGHT_DP = 146f
private const val SPROCKET_PITCH_DP = 21f
private const val GRAIN_TILE_DP = SPROCKET_PITCH_DP * 5f // 105dp, locked seamlessly to sprocket pitch

// The moving film and fixed viewing gate share a single cached drawing layer.
// Only the small visible window is traversed during scrubbing with zero per-frame allocations.
private fun Modifier.emulsion(
    transport: FilmTransport?,
    ink: Color,
    isDark: Boolean,
    reduced: Boolean,
) = drawWithCache {
    val d = density
    val w = size.width
    val mid = w / 2f
    val filmH = FILM_HEIGHT_DP * d
    val tilePx = GRAIN_TILE_DP * d

    val filmBase = Brush.verticalGradient(
        0f to if (isDark) Color(0xFF4F4A42) else Color(0xFF5A5348),
        0.025f to Color(0xFF282521),
        0.17f to Color(0xFF34312B),
        0.195f to Color(0xFF171613),
        0.805f to Color(0xFF151412),
        0.83f to Color(0xFF2B2823),
        0.975f to Color(0xFF25231E),
        1f to if (isDark) Color(0xFF4A453C) else Color(0xFF565047),
        endY = filmH,
    )
    val exposureBase = Brush.verticalGradient(
        listOf(Color(0xFF3B3832), Color(0xFF23211D)),
        startY = 27 * d,
        endY = 119 * d,
    )
    val exposureInnerShadow = Brush.verticalGradient(
        listOf(Color(0x5A000000), Color.Transparent),
        startY = 27 * d,
        endY = 39 * d,
    )
    val edgeVignette = Brush.horizontalGradient(
        0f to Color(0x52000000),
        0.14f to Color.Transparent,
        0.86f to Color.Transparent,
        1f to Color(0x52000000),
        endX = w,
    )
    val contactShadow = Brush.verticalGradient(
        listOf(
            if (isDark) Color(0x88000000) else Color(0x4D0D0904),
            Color.Transparent,
        ),
        startY = filmH,
        endY = filmH + 5 * d,
    )
    val ambientShadow = Brush.verticalGradient(
        listOf(
            if (isDark) Color(0x44000000) else Color(0x2A0F0A04),
            Color.Transparent,
        ),
        startY = filmH,
        endY = filmH + 20 * d,
    )
    val topSprocketBevel = Brush.verticalGradient(
        listOf(Color(0x78000000), Color(0x3EFFEED8)),
        startY = 5.5f * d,
        endY = 14.5f * d,
    )
    val bottomSprocketBevel = Brush.verticalGradient(
        listOf(Color(0x78000000), Color(0x3EFFEED8)),
        startY = 131.5f * d,
        endY = 140.5f * d,
    )
    val gateBacklight = Brush.radialGradient(
        colors = listOf(Color(0x28FFE7C2), Color.Transparent),
        center = Offset(mid, 73 * d),
        radius = 56 * d,
    )
    val glossBase = Brush.linearGradient(
        0f to Color.Transparent,
        0.18f to Color(0x1CFFFFFF),
        0.26f to Color.Transparent,
        0.72f to Color.Transparent,
        0.82f to Color(0x18FFFFFF),
        0.91f to Color.Transparent,
        start = Offset(0f, 0f),
        end = Offset(w, 74 * d),
    )

    val letters = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        typeface = android.graphics.Typeface.MONOSPACE
        textSize = 6.8f * d
        letterSpacing = 0.08f
        color = 0xD9E8B76E.toInt()
    }
    val leaderPaint = android.graphics.Paint(letters).apply {
        textSize = 11.5f * d
        textAlign = android.graphics.Paint.Align.CENTER
        letterSpacing = 0.22f
        color = 0xB3E8B76E.toInt()
    }
    val gapDotsPaint = android.graphics.Paint(letters).apply {
        textSize = 10 * d
        textAlign = android.graphics.Paint.Align.CENTER
        letterSpacing = 0.25f
        color = 0x5CE8B76E.toInt()
    }

    // Tile-locked silver-halide emulsion grain: moves 1:1 with the strip without ever strobing.
    val random = kotlin.random.Random(35)
    val lightGrain = FloatArray(140)
    val darkGrain = FloatArray(120)
    for (i in lightGrain.indices step 2) {
        lightGrain[i] = random.nextFloat() * tilePx
        lightGrain[i + 1] = random.nextFloat() * filmH
    }
    for (i in darkGrain.indices step 2) {
        darkGrain[i] = random.nextFloat() * tilePx
        darkGrain[i + 1] = random.nextFloat() * filmH
    }
    val lightDust = android.graphics.Paint().apply {
        color = 0x1AFFFFFF
        strokeWidth = 0.6f * d
    }
    val darkDust = android.graphics.Paint().apply {
        color = 0x22000000
        strokeWidth = 0.65f * d
    }

    // Repeat a cached perforation mask by one pitch. Its extra margins cover either
    // direction of travel, including negative rubber-band offsets at the leader.
    val pitch = SPROCKET_PITCH_DP * d
    val filmClipPath = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(Rect(-2f * pitch, 0f, w + 2f * pitch, filmH))
        for (n in -2..(w / pitch).toInt() + 3) {
            val x = n * pitch
            for (row in 0..1) {
                val y = (5.5f + 126f * row) * d
                addRoundRect(RoundRect(x - 6 * d, y, x + 6 * d, y + 9 * d, CornerRadius(2.2f * d)))
            }
        }
    }
    val labels = arrayOfNulls<String>(32)
    val labelIndices = IntArray(labels.size) { -1 }
    val pointer = Path().apply {
        moveTo(mid - 6.5f * d, -8 * d)
        lineTo(mid, 4.5f * d)
        lineTo(mid + 6.5f * d, -8 * d)
        close()
        moveTo(mid - 6.5f * d, filmH + 8 * d)
        lineTo(mid, filmH - 4.5f * d)
        lineTo(mid + 6.5f * d, filmH + 8 * d)
        close()
    }
    val pointerShadow = Path().apply {
        moveTo(mid - 6.5f * d, -7 * d)
        lineTo(mid, 5.5f * d)
        lineTo(mid + 6.5f * d, -7 * d)
        close()
        moveTo(mid - 6.5f * d, filmH + 9 * d)
        lineTo(mid, filmH - 3.5f * d)
        lineTo(mid + 6.5f * d, filmH + 9 * d)
        close()
    }

    val orange = Color(0xFFFF5A1F)
    val trackLineColor = Color(0x28E8D8BE)
    val topRimColor = if (isDark) Color(0x45FFF3E0) else Color(0x58FFFFFF)
    val bottomRimColor = if (isDark) Color(0x30E8D6BC) else Color(0x38000000)
    val exposureBorder = Color(0xFF0E0D0B)
    val bracketBaseColor = Color(0xFFFFF0DC)
    val strokeHair = Stroke(width = 0.9f * d)
    val strokeBorder = Stroke(width = 1.1f * d)
    val strip = transport?.strip

    onDrawWithContent {
        val pos = transport?.position ?: 0f
        val half = mid / d
        val first = floor((pos - half) / SPROCKET_PITCH_DP).toInt() - 1
        val last = first + (w / (SPROCKET_PITCH_DP * d)).toInt() + 3

        translate(top = FILM_TOP_DP * d) {
            // Layered physical shadows under the filmstrip.
            drawRect(ambientShadow, Offset(0f, filmH), Size(w, 20 * d))
            drawRect(contactShadow, Offset(0f, filmH), Size(w, 5 * d))

            val phase = (mid - pos * d) % pitch
            withTransform({
                translate(phase, 0f)
                clipPath(filmClipPath)
                translate(-phase, 0f)
            }) {
                drawRect(filmBase, Offset.Zero, Size(w, filmH))

                // Subtle top & bottom optical gate rail lines separating sprocket margins from exposures.
                drawLine(trackLineColor, Offset(0f, 26.2f * d), Offset(w, 26.2f * d), 0.6f * d)
                drawLine(trackLineColor, Offset(0f, 119.8f * d), Offset(w, 119.8f * d), 0.6f * d)

                if (strip == null) {
                    drawContext.canvas.nativeCanvas.drawText("S W I P E G A P", mid, 77 * d, leaderPaint)
                    for (sign in -1..1 step 2) {
                        val y = (73 + sign * 22) * d
                        drawLine(Color(0x52E8B76E), Offset(mid - 52 * d, y), Offset(mid + 52 * d, y), 0.8f * d)
                    }
                } else {
                    val startIdx = strip.nearest(pos - half - 46f).coerceAtLeast(0)
                    val endIdx = strip.nearest(pos + half + 46f).coerceAtMost(strip.rows.lastIndex)

                    // Subtle warm light-table illumination behind the center viewing gate.
                    drawRect(gateBacklight, Offset(mid - 56 * d, 26 * d), Size(112 * d, 94 * d))

                    for (i in startIdx..endIdx) {
                        val cx = mid + (strip[i] - pos) * d
                        val frameW = 76 * d
                        val frameLeft = cx - frameW / 2f
                        val frameTop = 27 * d
                        val frameH = 92 * d
                        val radius = CornerRadius(4.5f * d)

                        // Recessed 35mm exposure window.
                        drawRoundRect(exposureBase, Offset(frameLeft, frameTop), Size(frameW, frameH), radius)
                        drawRoundRect(exposureInnerShadow, Offset(frameLeft, frameTop), Size(frameW, 12 * d), radius)
                        drawRoundRect(
                            color = exposureBorder,
                            topLeft = Offset(frameLeft, frameTop),
                            size = Size(frameW, frameH),
                            cornerRadius = radius,
                            style = strokeBorder,
                        )
                        // Subtle bottom recess catchlight, softly brightening at center focus.
                        val dxDp = strip[i] - pos
                        val nearCenter = exp(-(dxDp * dxDp) / 3600f)
                        drawLine(
                            Color.White.copy(alpha = 0.10f + 0.16f * nearCenter),
                            Offset(frameLeft + 5 * d, frameTop + frameH - 0.8f * d),
                            Offset(frameLeft + frameW - 5 * d, frameTop + frameH - 0.8f * d),
                            0.75f * d,
                        )

                        // Restrained event-kind optical indicator notch at the bottom of the frame.
                        val toneColor = emulsionRecordToneColor(strip.rows[i].kind)
                        val pipW = (12f + 4f * nearCenter) * d
                        drawRoundRect(
                            color = toneColor.copy(alpha = 0.55f + 0.40f * nearCenter),
                            topLeft = Offset(cx - pipW / 2f, 113.5f * d),
                            size = Size(pipW, 2.4f * d),
                            cornerRadius = CornerRadius(1.2f * d),
                        )

                        // Delicate time-compression cue on dark film stock between distant exposures.
                        if (i > 0 && strip[i] - strip[i - 1] >= 112f) {
                            val gapCenterX = mid + ((strip[i - 1] + strip[i]) / 2f - pos) * d
                            if (gapCenterX > -24 * d && gapCenterX < w + 24 * d) {
                                drawContext.canvas.nativeCanvas.drawText("···", gapCenterX, 76 * d, gapDotsPaint)
                            }
                        }
                    }

                    // Printed film leader markings at either end of the roll.
                    fun leaderAt(x: Float, label: String) {
                        if (x < -56 * d || x > w + 56 * d) return
                        drawContext.canvas.nativeCanvas.drawText(label, x, 77 * d, leaderPaint)
                        for (sign in -1..1 step 2) {
                            val y = (73 + sign * 21) * d
                            drawLine(Color(0x5CE8B76E), Offset(x - 24 * d, y), Offset(x + 24 * d, y), 0.9f * d)
                        }
                    }
                    leaderAt(mid - (pos + 92f) * d, "START")
                    leaderAt(mid + (strip.end - pos + 92f) * d, "END")
                }

                // Seamless tile-locked silver-halide grain.
                val firstTile = floor((pos - half) / GRAIN_TILE_DP).toInt()
                val lastTile = floor((pos + half) / GRAIN_TILE_DP).toInt() + 1
                for (tile in firstTile..lastTile) {
                    val left = mid + (tile * GRAIN_TILE_DP - pos) * d
                    translate(left = left) {
                        drawContext.canvas.nativeCanvas.drawPoints(lightGrain, lightDust)
                        drawContext.canvas.nativeCanvas.drawPoints(darkGrain, darkDust)
                    }
                }

                // Authentic Kodak/Fuji-style edge markings, optically centered in upper/lower rails.
                val minExposed = if (strip == null) Float.NEGATIVE_INFINITY else -42f
                val maxExposed = if (strip == null) Float.POSITIVE_INFINITY else strip.end + 42f
                for (n in first - 3..last + 1) {
                    if (n % 4 != 0) continue
                    val stripDp = n * SPROCKET_PITCH_DP
                    if (stripDp < minExposed || stripDp > maxExposed) continue
                    val x = mid + (stripDp - pos) * d
                    val halfStep = n / 4
                    if (halfStep % 2 == 0) {
                        drawContext.canvas.nativeCanvas.drawText("SG 400", x - 6 * d, 22.8f * d, letters)
                    }
                    if (halfStep < 0) continue
                    val slot = halfStep % labels.size
                    if (labelIndices[slot] != halfStep) {
                        labelIndices[slot] = halfStep
                        labels[slot] = FilmPhysics.edgeCodeLabel(halfStep)
                    }
                    val frameLabel = labels[slot]
                    if (frameLabel != null) {
                        drawContext.canvas.nativeCanvas.drawText(frameLabel, x - 4 * d, 127.6f * d, letters)
                    }
                }

                // Subtle acetate specular reflection that glides smoothly as the film moves.
                val sheenShift = if (reduced) 0f else (sin(pos * 0.012f) * 28f) * d
                translate(left = sheenShift) {
                    drawRect(glossBase, Offset(-48 * d, 0f), Size(w + 96 * d, filmH))
                }

                // Cylindrical edge vignette + crisp top/bottom acetate rim highlights.
                drawRect(edgeVignette, Offset.Zero, Size(w, filmH))
                drawLine(topRimColor, Offset(0f, 0.5f * d), Offset(w, 0.5f * d), 1f * d)
                drawLine(bottomRimColor, Offset(0f, filmH - 0.5f * d), Offset(w, filmH - 0.5f * d), 1f * d)
            }

            // Inner bevel rim on each punched sprocket hole for physical acetate thickness.
            for (n in first..last) {
                val x = mid + (n * SPROCKET_PITCH_DP - pos) * d
                for (row in 0..1) {
                    val y = (5.5f + 126f * row) * d
                    drawRoundRect(
                        brush = if (row == 0) topSprocketBevel else bottomSprocketBevel,
                        topLeft = Offset(x - 6 * d, y),
                        size = Size(12 * d, 9 * d),
                        cornerRadius = CornerRadius(2.2f * d),
                        style = strokeHair,
                    )
                }
            }

            // Delicate viewfinder corner L-brackets framing the center viewing gate,
            // subtly illuminating as the active exposure locks dead-center.
            if (strip != null) {
                val activeDx = strip[transport.selected] - pos
                val centerLock = exp(-(activeDx * activeDx) / 320f)
                val bracketColor = bracketBaseColor.copy(alpha = 0.28f + 0.42f * centerLock)
                val gx = 40.5f * d
                val topY = 25.5f * d
                val botY = 120.5f * d
                val arm = 6.5f * d
                val bStroke = (1.15f + 0.25f * centerLock) * d
                // Top-left & Top-right
                drawLine(bracketColor, Offset(mid - gx, topY), Offset(mid - gx + arm, topY), bStroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(mid - gx, topY), Offset(mid - gx, topY + arm), bStroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(mid + gx, topY), Offset(mid + gx - arm, topY), bStroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(mid + gx, topY), Offset(mid + gx, topY + arm), bStroke, StrokeCap.Round)
                // Bottom-left & Bottom-right
                drawLine(bracketColor, Offset(mid - gx, botY), Offset(mid - gx + arm, botY), bStroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(mid - gx, botY), Offset(mid - gx, botY - arm), bStroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(mid + gx, botY), Offset(mid + gx - arm, botY), bStroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(mid + gx, botY), Offset(mid + gx, botY - arm), bStroke, StrokeCap.Round)
            }

            // Precision vernier ruler below the film with graceful horizontal edge fade.
            val tickPitch = 7f
            for (n in first * 3..last * 3) {
                val x = mid + (n * tickPitch - pos) * d
                val edgeRatio = (abs(x - mid) / (mid * 0.94f)).coerceIn(0f, 1f)
                val edgeFade = (1f - edgeRatio * edgeRatio).coerceIn(0f, 1f)
                if (edgeFade <= 0.02f) continue
                val isMajor = n % 5 == 0
                val tickAlpha = (if (isMajor) 0.44f else 0.24f) * edgeFade
                drawLine(
                    color = ink.copy(alpha = tickAlpha),
                    start = Offset(x, 160 * d),
                    end = Offset(x, (if (isMajor) 171f else 165.5f) * d),
                    strokeWidth = (if (isMajor) 1.0f else 0.75f) * d,
                    cap = StrokeCap.Round,
                )
            }

            // Machined vermilion viewing-gate index pointers + center vernier needle.
            drawPath(pointerShadow, Color(0x36000000))
            drawPath(pointer, orange)
            drawLine(
                color = orange,
                start = Offset(mid, 158 * d),
                end = Offset(mid, 174.5f * d),
                strokeWidth = 2f * d,
                cap = StrokeCap.Round,
            )
        }
        drawContent()
    }
}
