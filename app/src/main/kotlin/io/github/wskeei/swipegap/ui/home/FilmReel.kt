package io.github.wskeei.swipegap.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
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
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt

@Stable
internal class FilmTransport(
    val strip: FilmStrip,
    initial: Int,
    private val scope: CoroutineScope,
    private val reduced: Boolean,
) {
    var position by mutableFloatStateOf(strip[initial])
        private set
    val selected by derivedStateOf { strip.nearest(position) }
    private var motion: Job? = null

    fun stop() {
        motion?.cancel()
    }

    fun drag(delta: Float) {
        motion?.cancel()
        val next = position + delta
        val bound = next.coerceIn(0f, strip.end)
        position = bound + ((next - bound) * .55f).coerceIn(-38f, 38f)
    }

    fun settle(speed: Float) = seek(strip.target(position, speed, reduced), speed)

    fun seek(index: Int, speed: Float = 0f) {
        motion?.cancel()
        val target = strip[index]
        if (reduced) {
            position = target
            return
        }
        motion = scope.launch {
            // A jump from the full history shouldn't scrub thousands of icons in one frame.
            val start = position.coerceIn(target - 540f, target + 540f)
            animate(start, target, speed.coerceIn(-3200f, 3200f), spring(.87f, 415f)) { value, _ ->
                position = value.coerceIn(-38f, strip.end + 38f)
            }
        }
    }
}

@Composable
internal fun FilmIcon(record: FilmRecord, modifier: Modifier) {
    val badge = LocalFilmBadges.current[record.appId]
    if (badge != null) {
        badge.icon(modifier)
    } else if (record.appId.isEmpty() || LocalInspectionMode.current) {
        PerfIcon(PerfIcon.Block, contentDescription = null, modifier = modifier, tint = Color(0xFF635C54))
    } else {
        AppIcon(appId = record.appId, modifier = modifier)
    }
}

@Composable
internal fun FilmReel(
    transport: FilmTransport,
    summary: String,
    onDetails: () -> Unit,
) {
    val strip = transport.strip
    val density = LocalDensity.current.density
    val view = LocalView.current
    val reduced = LocalLiquidGlassAccessibility.current.reduceMotion
    // The day is keyed by the caller. Feed in the new reel only on entry,
    // never when Room refreshes the same day or when the user changes frames.
    val feed = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(reduced) {
        if (reduced) feed.snapTo(1f) else feed.animateTo(1f, spring(.8f, 360f))
    }
    val details = stringResource(R.string.film_details)
    val openDetails by rememberUpdatedState(onDetails)
    val dragState = rememberDraggableState { delta ->
        val before = transport.selected
        transport.drag(-delta / density)
        if (before != transport.selected) LiquidGlassHaptics.segmentTick(view)
    }
    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(198.dp)
            .graphicsLayer {
                val remaining = 1f - feed.value
                rotationX = -22f * remaining
                translationY = -14.dp.toPx() * remaining
                alpha = feed.value.coerceIn(0f, 1f)
                cameraDistance = 16f * density
            }
            .clipToBounds()
            .clearAndSetSemantics {
                contentDescription = summary
                onClick(details) { onDetails(); true }
                if (strip.rows.size > 1) {
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        transport.selected.toFloat(), 0f..strip.rows.lastIndex.toFloat(), strip.rows.size - 2,
                    )
                    setProgress {
                        transport.seek(it.roundToInt().coerceIn(strip.rows.indices))
                        true
                    }
                }
            }
            .draggable(
                state = dragState,
                orientation = Orientation.Horizontal,
                onDragStarted = { transport.drag(0f) },
                onDragStopped = { transport.settle(-it / density) },
            )
            .pointerInput(transport) {
                detectTapGestures { point ->
                    val offset = (point.x - size.width / 2f) / density
                    val index = strip.nearest(transport.position + offset)
                    if (abs(strip[index] - transport.position - offset) < 46f) {
                        if (index == transport.selected) openDetails() else transport.seek(index)
                    }
                }
            }
            .emulsion(transport, MaterialTheme.colorScheme.onSurface),
    ) {
        val radius = (maxWidth.value / 168).roundToInt() + 2
        val center = transport.selected
        for (index in maxOf(0, center - radius)..minOf(strip.rows.lastIndex, center + radius)) {
            key(index) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(66.dp)
                        .graphicsLayer {
                            val x = strip[index] - transport.position
                            val focus = if (reduced) 1f else exp(-x * x / 4800f)
                            translationX = x * density
                            translationY = (-6f - 2f * focus) * density
                            scaleX = .77f + .23f * focus
                            scaleY = scaleX
                            rotationZ = ((index * 7 % 13) - 6) * (1f - focus)
                            shadowElevation = 5.dp.toPx()
                            shape = RoundedCornerShape(16.dp)
                            clip = true
                        }
                        .background(Color(0xFFFFFDF9), RoundedCornerShape(16.dp)),
                ) {
                    FilmIcon(strip.rows[index], Modifier.size(63.dp))
                }
            }
        }
    }
}

@Composable
internal fun UnexposedFilm() {
    Box(Modifier.fillMaxWidth().height(198.dp).clipToBounds().emulsion(null, MaterialTheme.colorScheme.onSurface))
}

// The moving film and fixed gate share a single drawing layer. Cache lighting, lettering
// and grain across frames; only the small visible range is traversed during scrubbing.
private fun Modifier.emulsion(transport: FilmTransport?, ink: Color) = drawWithCache {
    val d = density
    val w = size.width
    val mid = w / 2f
    val film = Brush.verticalGradient(
        0f to Color(0xFF544E44), .02f to Color(0xFF25231F), .18f to Color(0xFF37342D),
        .22f to Color(0xFF171613), .8f to Color(0xFF151512), .98f to Color(0xFF302E27),
        1f to Color(0xFF5A554C), endY = 144 * d,
    )
    val exposure = Brush.verticalGradient(listOf(Color(0xFF47443E), Color(0xFF272622)), 27 * d, 117 * d)
    val gloss = Brush.linearGradient(
        0f to Color(0x44000000), .12f to Color(0x26FFFFFF), .22f to Color.Transparent,
        .67f to Color.Transparent, .84f to Color(0x21FFFFFF), 1f to Color(0x44000000),
        end = Offset(w, 64 * d),
    )
    val shadow = Brush.verticalGradient(listOf(Color(0x420F0B04), Color.Transparent), 144 * d, 160 * d)
    val letters = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        typeface = android.graphics.Typeface.MONOSPACE
        textSize = 7 * d
        color = 0xFFE6B269.toInt()
    }
    val random = kotlin.random.Random(35)
    val grain = FloatArray((w / d).toInt() * 8) { random.nextFloat() }
    for (i in grain.indices step 2) {
        grain[i] *= w + 21 * d
        grain[i + 1] *= 144 * d
    }
    val dust = android.graphics.Paint().apply {
        color = 0x23FFFFFF
        strokeWidth = .55f * d
    }
    val path = Path()
    val pointer = Path().apply {
        moveTo(mid - 7 * d, -7 * d)
        lineTo(mid, 5 * d)
        lineTo(mid + 7 * d, -7 * d)
        close()
        moveTo(mid - 7 * d, 151 * d)
        lineTo(mid, 139 * d)
        lineTo(mid + 7 * d, 151 * d)
        close()
    }
    val leader = android.graphics.Paint(letters).apply {
        textSize = 12 * d
        textAlign = android.graphics.Paint.Align.CENTER
        letterSpacing = .18f
        color = 0xA6E6B269.toInt()
    }
    val orange = Color(0xFFFF601F)
    val strip = transport?.strip
    onDrawWithContent {
        val pos = transport?.position ?: 0f
        val half = mid / d
        val first = floor((pos - half) / 21f).toInt() - 1
        val last = first + (w / (21 * d)).toInt() + 3
        translate(top = 21 * d) {
            drawRect(shadow, Offset(0f, 144 * d), Size(w, 16 * d))
            path.rewind()
            path.fillType = PathFillType.EvenOdd
            path.addRect(androidx.compose.ui.geometry.Rect(0f, 0f, w, 144 * d))
            for (n in first..last) {
                val x = mid + (n * 21 - pos) * d
                for (row in 0..1) {
                    val y = (5 + 125 * row) * d
                    path.addRoundRect(RoundRect(x - 6 * d, y, x + 6 * d, y + 9 * d, CornerRadius(2 * d)))
                }
            }
            clipPath(path) {
                drawRect(film)
                if (strip == null) {
                    drawContext.canvas.nativeCanvas.drawText("S W I P E G A P", mid, 76 * d, leader)
                } else {
                    for (i in strip.nearest(pos - half)..strip.nearest(pos + half)) {
                        val l = if (i == 0) strip[i] - 60 else (strip[i - 1] + strip[i]) / 2
                        val r = if (i == strip.rows.lastIndex) strip[i] + 60 else (strip[i + 1] + strip[i]) / 2
                        drawRoundRect(
                            exposure, Offset(mid + (l - pos + 2) * d, 27 * d),
                            Size((r - l - 4) * d, 90 * d), CornerRadius(4 * d),
                        )
                    }
                    // Printed film leader at either end, outside the selectable exposures.
                    fun leaderAt(x: Float, label: String) {
                        if (x < -45 * d || x > w + 45 * d) return
                        drawContext.canvas.nativeCanvas.drawText(label, x, 76 * d, leader)
                        for (sign in -1..1 step 2) {
                            val y = (72 + sign * 21) * d
                            drawLine(Color(0x66E6B269), Offset(x - 24 * d, y), Offset(x + 24 * d, y), d)
                        }
                    }
                    leaderAt(mid + (strip.end - pos + 114) * d, "END")
                    leaderAt(mid - (pos + 114) * d, "START")
                }
                translate(left = -(pos % 21f) * d) { drawContext.canvas.nativeCanvas.drawPoints(grain, dust) }
                for (n in first - 4..last) {
                    if (n % 5 != 0) continue
                    val x = mid + (n * 21 - pos) * d
                    drawContext.canvas.nativeCanvas.drawText("SG  400", x, 23 * d, letters)
                    drawContext.canvas.nativeCanvas.drawText("▶  ${(n / 5 + 100) % 100} A", x + 12 * d, 127 * d, letters)
                }
                drawRect(gloss)
            }
            for (n in first * 3..last * 3) {
                val x = mid + (n * 7 - pos) * d
                drawLine(ink.copy(alpha = .36f), Offset(x, 159 * d), Offset(x, (if (n % 5 == 0) 170 else 164) * d), .8f * d)
            }
            drawPath(pointer, orange)
            drawLine(orange, Offset(mid, 157 * d), Offset(mid, 174 * d), 2 * d)
        }
        drawContent()
    }
}
