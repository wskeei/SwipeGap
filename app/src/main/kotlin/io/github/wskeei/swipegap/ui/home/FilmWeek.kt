package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.FilmRecord
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.ui.LocalDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlin.math.abs
import kotlin.math.exp

internal data class FilmWeek(val today: LocalDay, val offset: Int) {
    val date = today.date.minusDays(offset.toLong())
    val start = date.atStartOfDay(today.zoneId).toInstant().toEpochMilli()
    val end = date.plusDays(1).atStartOfDay(today.zoneId).toInstant().toEpochMilli()

    companion object {
        const val LAST_DAY = 6
    }
}

internal sealed interface FilmPage {
    val week: FilmWeek
    data class Loading(override val week: FilmWeek) : FilmPage
    data class Error(override val week: FilmWeek) : FilmPage
    data class Ready(override val week: FilmWeek, val strip: FilmStrip) : FilmPage
}

internal fun filmDays(
    days: Flow<LocalDay>,
    offsets: Flow<Int>,
    retry: Flow<Int>,
    query: (Long, Long) -> Flow<List<FilmRecord>>,
): Flow<FilmPage> = combine(days, offsets, retry) { day, offset, _ ->
    FilmWeek(day, offset)
}.flatMapLatest { week ->
    flow<FilmPage> {
        emit(FilmPage.Loading(week))
        query(week.start, week.end).distinctUntilChanged().collect {
            emit(FilmPage.Ready(week, FilmStrip(it)))
        }
    }.catch { emit(FilmPage.Error(week)) }
}

// Room returns chronological rows with kind/id tie-breakers. Coordinates are in dp.
// Leave room for two close events, but never require a long swipe through an idle night.
internal data class FilmFrameKey(val kind: Int, val id: Long)

internal val FilmRecord.frameKey: FilmFrameKey get() = FilmFrameKey(kind, id)

/** Only the animation that owns the current generation may update drag state. */
internal class FilmMotionGeneration {
    private var value = 0L
    fun next(): Long = ++value
    fun isCurrent(generation: Long): Boolean = generation == value
}

internal class FilmStrip(val rows: List<FilmRecord>) {
    fun indexOf(key: FilmFrameKey?): Int =
        if (key == null) -1 else rows.indexOfFirst { it.kind == key.kind && it.id == key.id }

    fun initialIndex(pinned: FilmFrameKey?): Int = indexOf(pinned).takeIf { it >= 0 } ?: rows.lastIndex

    private val centers = FloatArray(rows.size)

    init {
        for (i in 1 until rows.size) {
            val gapMinutes = (rows[i].atMillis - rows[i - 1].atMillis) / 60_000f
            centers[i] = centers[i - 1] + 84f + (gapMinutes * .95f).coerceIn(0f, 100f)
        }
    }

    val end get() = centers.lastOrNull() ?: 0f
    operator fun get(index: Int) = centers[index]

    fun nearest(position: Float): Int {
        if (centers.isEmpty()) return -1
        val result = centers.binarySearch(position)
        if (result >= 0) return result
        val next = -result - 1
        if (next == 0 || next == centers.size) return next.coerceAtMost(centers.lastIndex)
        return if (abs(position - centers[next - 1]) <= abs(centers[next] - position)) next - 1 else next
    }

    fun target(position: Float, velocity: Float, reduced: Boolean): Int =
        nearest(position + if (reduced) 0f else (velocity * .148f).coerceIn(-510f, 510f))
}

internal enum class FilmEventTone {
    Granted,
    Cancelled,
    Blocked,
}

internal data class FilmDaySummary(
    val total: Int,
    val granted: Int,
    val cancelled: Int,
    val blocked: Int,
) {
    companion object {
        fun from(rows: List<FilmRecord>): FilmDaySummary {
            var granted = 0
            var cancelled = 0
            var blocked = 0
            for (row in rows) {
                when (FilmPhysics.eventTone(row.kind)) {
                    FilmEventTone.Granted -> granted++
                    FilmEventTone.Cancelled -> cancelled++
                    FilmEventTone.Blocked -> blocked++
                }
            }
            return FilmDaySummary(rows.size, granted, cancelled, blocked)
        }
    }
}

internal data class FilmGap(
    val hours: Int,
    val minutes: Int,
    val seconds: Int,
) {
    companion object {
        fun between(previousMillis: Long, currentMillis: Long): FilmGap {
            val totalSeconds = ((currentMillis - previousMillis) / 1000L).coerceAtLeast(0L)
            return FilmGap(
                hours = (totalSeconds / 3600L).toInt(),
                minutes = ((totalSeconds % 3600L) / 60L).toInt(),
                seconds = (totalSeconds % 60L).toInt(),
            )
        }
    }
}

internal data class StickerPose(
    val focus: Float,
    val scale: Float,
    val rotationZ: Float,
    val rotationY: Float,
    val liftDp: Float,
    val elevationDp: Float,
)

internal object FilmPhysics {
    const val MAX_OVERSCROLL_DP = 44f
    private const val RUBBER_COEFF = 0.55f

    /**
     * Progressive asymptotic rubber-band resistance past [0, end].
     * Strictly monotonic with raw pull distance so dragging slowly past the edge
     * never drifts backward toward the boundary.
     */
    fun rubberBand(rawPosition: Float, end: Float, limit: Float = MAX_OVERSCROLL_DP): Float {
        val bound = rawPosition.coerceIn(0f, end)
        val excess = rawPosition - bound
        if (excess == 0f || limit <= 0f) return bound
        val sign = if (excess > 0f) 1f else -1f
        val d = abs(excess)
        val damped = (1f - 1f / ((d * RUBBER_COEFF / limit) + 1f)) * limit
        return bound + sign * damped
    }

    /** Maps a visible position back to its virtual raw position to pick up a drag smoothly. */
    fun inverseRubberBand(visiblePosition: Float, end: Float, limit: Float = MAX_OVERSCROLL_DP): Float {
        val bound = visiblePosition.coerceIn(0f, end)
        val damped = abs(visiblePosition - bound)
        if (damped == 0f || limit <= 0f) return bound
        val sign = if (visiblePosition > bound) 1f else -1f
        val clamped = damped.coerceAtMost(limit * 0.98f)
        val rawExcess = (clamped * limit) / (RUBBER_COEFF * (limit - clamped))
        return bound + sign * rawExcess
    }

    /**
     * Computes physical sticker focus, scale, subtle hand-placed tilt, gentle 3D reel
     * perspective, and elevation. In reduced-motion mode, drops tilt/perspective while
     * preserving clear static emphasis on the selected exposure.
     */
    fun stickerPose(
        index: Int,
        offsetDp: Float,
        isSelected: Boolean,
        velocityDpPerSec: Float,
        reduced: Boolean,
    ): StickerPose {
        if (reduced) {
            return StickerPose(
                focus = if (isSelected) 1f else 0f,
                scale = if (isSelected) 1f else 0.84f,
                rotationZ = 0f,
                rotationY = 0f,
                liftDp = if (isSelected) 2f else 0f,
                elevationDp = if (isSelected) 8f else 2f,
            )
        }
        val focus = exp(-(offsetDp * offsetDp) / 3600f)
        val baseAngle = (((index * 7 + 3) % 11) - 5) * 1.15f
        val inertialLean = (-velocityDpPerSec / 600f).coerceIn(-3.2f, 3.2f) * (0.35f + 0.65f * focus)
        val rotationZ = baseAngle * (1f - focus) + inertialLean
        val rotationY = (-offsetDp / 24f).coerceIn(-13f, 13f) * (1f - 0.55f * focus)
        return StickerPose(
            focus = focus,
            scale = 0.78f + 0.25f * focus,
            rotationZ = rotationZ,
            rotationY = rotationY,
            liftDp = 3.5f * focus,
            elevationDp = 3f + 9f * focus,
        )
    }

    /** Returns +1 when advancing chronologically (digits roll up), -1 when going backward. */
    fun rollDirection(previousIndex: Int, currentIndex: Int): Int =
        if (currentIndex >= previousIndex) 1 else -1

    fun eventTone(kind: Int): FilmEventTone = when (kind) {
        FilmRecord.GRANTED -> FilmEventTone.Granted
        SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED -> FilmEventTone.Cancelled
        else -> FilmEventTone.Blocked
    }

    /** Formats a positive 1-based film edge-code frame label (01, 01A, 02, ...). */
    fun edgeCodeLabel(halfStep: Int): String? {
        if (halfStep < 0) return null
        val frame = (halfStep / 2) + 1
        val num = frame.toString().padStart(2, '0')
        return if (halfStep % 2 == 0) "▶ $num" else "${num}A"
    }
}
