package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.FilmRecord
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
internal class FilmStrip(val rows: List<FilmRecord>) {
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
