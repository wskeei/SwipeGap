package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.FilmRecord
import io.github.wskeei.swipegap.data.SelfControlAttempt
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
        FilmRecord(index.toString(), minutes * 60_000, "test.app", FilmRecord.GRANTED, 10)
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
            filmDays(days, offset, retry) { week ->
                val start = week.start
                val end = week.end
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

    @Test
    fun rubberBandOverscrollIsMonotonicBoundedAndInvertible() {
        val end = 320f
        assertEquals(120f, FilmPhysics.rubberBand(120f, end), 0.001f)
        assertEquals(0f, FilmPhysics.rubberBand(0f, end), 0.001f)
        assertEquals(end, FilmPhysics.rubberBand(end, end), 0.001f)

        // Pulling further past either edge strictly increases visible displacement without drifting backward.
        val pull1 = FilmPhysics.rubberBand(-20f, end)
        val pull2 = FilmPhysics.rubberBand(-80f, end)
        val pull3 = FilmPhysics.rubberBand(-400f, end)
        assertTrue(pull1 < 0f && pull2 < pull1 && pull3 < pull2)
        assertTrue(pull3 > -FilmPhysics.MAX_OVERSCROLL_DP)

        val endPull1 = FilmPhysics.rubberBand(end + 20f, end)
        val endPull2 = FilmPhysics.rubberBand(end + 120f, end)
        assertTrue(endPull1 > end && endPull2 > endPull1 && endPull2 < end + FilmPhysics.MAX_OVERSCROLL_DP)

        // Round-trip inversion allows re-grabbing mid-overscroll without jumping.
        assertEquals(-80f, FilmPhysics.inverseRubberBand(pull2, end), 0.05f)
        assertEquals(end + 120f, FilmPhysics.inverseRubberBand(endPull2, end), 0.05f)
    }

    @Test
    fun stickerPoseRespectsFocusPerspectiveAndReducedMotionFallback() {
        val center = FilmPhysics.stickerPose(index = 3, offsetDp = 0f, isSelected = true, velocityDpPerSec = 0f, reduced = false)
        val side = FilmPhysics.stickerPose(index = 3, offsetDp = 96f, isSelected = false, velocityDpPerSec = 0f, reduced = false)
        assertTrue(center.scale > side.scale)
        assertTrue(center.elevationDp > side.elevationDp)
        assertTrue(center.liftDp > side.liftDp)
        assertEquals(0f, center.rotationZ, 0.001f)
        assertEquals(0f, center.rotationY, 0.001f)
        assertTrue(side.rotationY < 0f)

        // Reduced motion removes rotation/perspective while keeping clear static selection hierarchy.
        val reducedSelected = FilmPhysics.stickerPose(index = 3, offsetDp = 0f, isSelected = true, velocityDpPerSec = 900f, reduced = true)
        val reducedIdle = FilmPhysics.stickerPose(index = 3, offsetDp = 96f, isSelected = false, velocityDpPerSec = 900f, reduced = true)
        assertEquals(0f, reducedSelected.rotationZ, 0f)
        assertEquals(0f, reducedSelected.rotationY, 0f)
        assertEquals(0f, reducedIdle.rotationZ, 0f)
        assertEquals(0f, reducedIdle.rotationY, 0f)
        assertTrue(reducedSelected.scale > reducedIdle.scale)
        assertTrue(reducedSelected.elevationDp > reducedIdle.elevationDp)
    }

    @Test
    fun rollDirectionGapFormattingEdgeCodesAndDaySummaryHandleBoundaries() {
        assertEquals(1, FilmPhysics.rollDirection(previousIndex = 2, currentIndex = 3))
        assertEquals(1, FilmPhysics.rollDirection(previousIndex = 2, currentIndex = 2))
        assertEquals(-1, FilmPhysics.rollDirection(previousIndex = 3, currentIndex = 2))

        assertEquals(FilmGap(0, 0, 0), FilmGap.between(10_000L, 5_000L))
        assertEquals(FilmGap(0, 4, 35), FilmGap.between(0L, 275_000L))
        assertEquals(FilmGap(2, 15, 3), FilmGap.between(0L, (2 * 3600 + 15 * 60 + 3) * 1000L))

        assertEquals(null, FilmPhysics.edgeCodeLabel(-1))
        assertEquals("▶ 01", FilmPhysics.edgeCodeLabel(0))
        assertEquals("01A", FilmPhysics.edgeCodeLabel(1))
        assertEquals("▶ 02", FilmPhysics.edgeCodeLabel(2))

        val summary = FilmDaySummary.from(
            listOf(
                FilmRecord("1", 1000L, "a", FilmRecord.GRANTED, 10),
                FilmRecord("2", 2000L, "b", SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED, 0),
                FilmRecord("3", 3000L, "c", SelfControlAttempt.KIND_APP_BLOCKER, 0),
                FilmRecord("4", 4000L, "", SelfControlAttempt.KIND_URL_INTERCEPT, 0),
                FilmRecord("5", 5000L, "d", SelfControlAttempt.KIND_FOCUS_INTERCEPT, 0),
            ),
        )
        assertEquals(FilmDaySummary(total = 5, granted = 1, cancelled = 1, blocked = 3), summary)
    }

    @Test
    fun stableFrameKeysPreserveSelectedDetailWhenLiveRowsChange() {
        val granted = FilmRecord("10", 10_000L, "example", FilmRecord.GRANTED, 5)
        val blocked = FilmRecord("10", 11_000L, "example", SelfControlAttempt.KIND_APP_BLOCKER, 0)
        val later = FilmRecord("11", 12_000L, "example", FilmRecord.GRANTED, 15)
        val original = FilmStrip(listOf(granted, blocked))
        val updated = FilmStrip(listOf(granted.copy(minutes = 6), blocked, later))
        assertEquals(1, original.initialIndex(blocked.frameKey))
        assertEquals(1, updated.initialIndex(blocked.frameKey))
        assertEquals(0, updated.initialIndex(granted.frameKey))
        assertEquals(2, updated.initialIndex(null)) // live edge
        assertEquals(-1, FilmStrip(listOf(later)).indexOf(blocked.frameKey))
    }

    @Test
    fun cancelledMotionGenerationCannotFinalizeAfterRegrab() {
        val ownership = FilmMotionGeneration()
        val fling = ownership.next()
        assertTrue(ownership.isCurrent(fling))
        val drag = ownership.next()
        assertTrue(!ownership.isCurrent(fling))
        assertTrue(ownership.isCurrent(drag))
        val secondFling = ownership.next()
        assertTrue(!ownership.isCurrent(drag))
        assertTrue(ownership.isCurrent(secondFling))
    }
}
