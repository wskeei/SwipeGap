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
    query: (FilmWeek) -> Flow<List<FilmRecord>>,
): Flow<FilmPage> = combine(days, offsets, retry) { day, offset, _ ->
    FilmWeek(day, offset)
}.flatMapLatest { week ->
    flow<FilmPage> {
        emit(FilmPage.Loading(week))
        query(week).distinctUntilChanged().collect {
            emit(FilmPage.Ready(week, FilmStrip(it)))
        }
    }.catch { emit(FilmPage.Error(week)) }
}

// Timeline IDs distinguish split intervals and overlapping sources. Coordinates are in dp.
// Leave room for two close events, but never require a long swipe through an idle night.
internal data class FilmFrameKey(val kind: Int, val id: String)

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
    Activity,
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
                    FilmEventTone.Cancelled -> cancelled += row.count
                    FilmEventTone.Blocked -> blocked += row.count
                    FilmEventTone.Activity -> Unit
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

internal fun FilmPhysics.eventTone(kind: Int): FilmEventTone = when (kind) {
    FilmRecord.GRANTED -> FilmEventTone.Granted
    SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED -> FilmEventTone.Cancelled
    FilmRecord.NAP, FilmRecord.WAKE, FilmRecord.BED, FilmRecord.FOCUS, FilmRecord.MANAGED_USE, FilmRecord.EARLY_EXIT -> FilmEventTone.Activity
    else -> FilmEventTone.Blocked
}
