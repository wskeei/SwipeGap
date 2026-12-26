package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.FilmRecord
import io.github.wskeei.swipegap.ui.LocalDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class FilmWeekTest {
    private val today = LocalDay(LocalDate.of(2026, 3, 9), ZoneId.of("America/New_York"))

    private fun strip(vararg times: Long) = FilmStrip(times.mapIndexed { index, minutes ->
        FilmRecord(index.toLong(), minutes * 60_000, "test.app", FilmRecord.GRANTED, 10)
    })

    @Test
    fun localMidnightsRespectSpringAndAutumnClockChanges() {
        fun hours(day: FilmWeek) = (day.end - day.start) / 3_600_000
        val previous = FilmWeek(today, 1)
        assertEquals(23L, hours(previous))
        assertEquals(FilmWeek(today, 0).start, previous.end)
        assertEquals(25L, hours(FilmWeek(today.copy(date = LocalDate.of(2026, 11, 1)), 0)))
        assertEquals(today.date.minusDays(6), FilmWeek(today, FilmWeek.LAST_DAY).date)
    }

    @Test
    fun dragHandlesEmptySingleDuplicateAndLongGaps() {
        assertEquals(-1, strip().nearest(1f))
        assertEquals(0, strip(0).target(-20f, 2000f, false))
        val reel = strip(0, 0, 20, 1400)
        assertEquals(84f, reel[1], 0f)
        assertEquals(184f, reel[3] - reel[2], 0f)
        assertEquals(0, reel.nearest(42f))
        assertEquals(1, reel.nearest(43f))
        assertEquals(0, reel.target(30f, -2000f, false))
        assertEquals(3, reel.target(reel.end + 40f, 2000f, false))
        assertEquals(2, reel.target(reel[1], 700f, false))
        assertEquals(1, reel.target(reel[1], 700f, true))
    }

    @Test
    fun changingDaysCancelsPreviousSourceAndRetryRecoversWithoutFabricatedEmptyRecords() = runBlocking {
        val days = MutableStateFlow(today)
        val offset = MutableStateFlow(0)
        val retry = MutableStateFlow(0)
        val live = MutableStateFlow(strip(5).rows)
        val pages = mutableListOf<FilmPage>()
        var fails = true
        val job = launch(Dispatchers.Unconfined) {
            filmDays(days, offset, retry) { start, end ->
                assertTrue(start < end)
                if (start == FilmWeek(today, 0).start) live
                else if (fails) error("synthetic failure")
                else flowOf(emptyList())
            }.toList(pages)
        }
        assertEquals(1, (pages.last() as FilmPage.Ready).strip.rows.size)
        offset.value = 1
        assertEquals(0, live.subscriptionCount.value)
        assertTrue(pages.last() is FilmPage.Error)
        fails = false
        retry.value++
        assertTrue(pages[pages.lastIndex - 1] is FilmPage.Loading)
        assertTrue((pages.last() as FilmPage.Ready).strip.rows.isEmpty())
        days.value = today.copy(zoneId = ZoneOffset.UTC)
        assertEquals(ZoneOffset.UTC, pages.last().week.today.zoneId)
        days.value = days.value.copy(date = today.date.plusDays(1))
        assertEquals(today.date, pages.last().week.date)
        job.cancelAndJoin()
        assertEquals(0, days.subscriptionCount.value)
    }
}
