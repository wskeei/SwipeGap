package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.SleepEstimateDay
import io.github.wskeei.swipegap.data.SleepEstimateRange
import io.github.wskeei.swipegap.data.SleepEstimateSource
import io.github.wskeei.swipegap.data.SleepGoalConfig
import io.github.wskeei.swipegap.data.summarizeSleepEstimates
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

class SleepEstimatePresentationTest {
    private lateinit var previousLocale: Locale

    @Before
    fun selectChineseForExistingFixtures() {
        previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.SIMPLIFIED_CHINESE)
    }

    @After
    fun restoreLocale() {
        Locale.setDefault(previousLocale)
    }

    private val date = LocalDate.parse("2026-12-18")
    private val zone = ZoneOffset.ofHours(8)
    private val bedtime = Instant.parse("2026-12-17T15:45:30Z") // 12-17 23:45:30 +08
    private val wakeTime = Instant.parse("2026-12-17T22:15:30Z") // 12-18 06:15:30 +08
    private val now = Instant.parse("2026-12-18T04:00:00Z")

    @Test
    fun englishLocaleLocalizesTheDayDurationAndValidation() {
        Locale.setDefault(Locale.US)
        assertEquals("Dec 18", sleepDayLabel(date))
        assertEquals("1 hr 2 min", sleepDurationLabel(62))
        assertEquals("Under 1 min", sleepDurationLabel(0))
        assertEquals("7h 45m", sleepCompactDurationLabel(465))
        assertEquals("7D", sleepRangeLabel(SleepEstimateRange.WEEK))
        val draft = SleepCorrectionDraft(date, zone, date.minusDays(1), null, null)
        val invalid = draft.resolve(now) as SleepCorrectionResolution.Invalid
        assertEquals("Select a bedtime and wake time.", invalid.message)
    }

    @Test
    fun showsBothCalendarDatesUsingTheRecordsOwnZone() {
        val row = render(date, bedtime, wakeTime, SleepEstimateSource.MANUAL)
        assertEquals("12月18日", row.dateLabel)
        assertEquals("12月17日 23:45", row.bedtimeLabel)
        assertEquals("12月18日 06:15", row.wakeTimeLabel)
        assertEquals("23:45", row.bedtimeClockLabel)
        assertEquals("06:15", row.wakeClockLabel)
        assertEquals(390L, row.minutes)
        assertEquals("6 小时 30 分钟", sleepDurationLabel(row.minutes!!))
        assertEquals("不足 1 分钟", sleepDurationLabel(0))
    }

    @Test
    fun trendKeepsMissingDatesButNeverAveragesThemAsZero() {
        val missing = render(date, null, null, SleepEstimateSource.MISSING)
        val valid = render(date.minusDays(1), bedtime.minusSeconds(86400), wakeTime.minusSeconds(86400))
        val partial = render(date.minusDays(2), bedtime.minusSeconds(172800), null, SleepEstimateSource.MISSING)
        val older = render(date.minusDays(7), bedtime.minusSeconds(7L * 86400L), wakeTime.minusSeconds(7L * 86400L))
        val newestFirst = listOf(missing, valid, partial) +
            (3L..6L).map { render(date.minusDays(it), null, null, SleepEstimateSource.MISSING) } + older

        val trend = SleepTrendPresentation.from(newestFirst)
        assertEquals(7, trend.oldestFirst.size)
        assertEquals(date.minusDays(6), trend.oldestFirst.first().day.wakeDate)
        assertEquals(date, trend.oldestFirst.last().day.wakeDate)
        assertEquals(1, trend.completeCount)
        assertEquals(390L, trend.meanMinutes)
        assertNull(partial.minutes)
        assertNull(SleepTrendPresentation.from(listOf(missing)).meanMinutes)
    }

    @Test
    fun missingTimesMustBePickedBeforeAManualRecordCanBeSaved() {
        val empty = SleepCorrectionDraft.from(render(date, null, null, SleepEstimateSource.MISSING).day)
        assertNull(empty.bedtime)
        assertNull(empty.wakeTime)
        assertFalse(empty.hasBothTimes)
        assertFalse(empty.hasExistingRecord)
        assertTrue(empty.resolve(now) is SleepCorrectionResolution.Invalid)
        val bedtimeOnly = empty.copy(bedtime = LocalTime.of(23, 45))
        val wakeOnly = empty.copy(wakeTime = LocalTime.of(6, 15))
        assertFalse(bedtimeOnly.hasBothTimes)
        assertFalse(wakeOnly.hasBothTimes)
        assertTrue(bedtimeOnly.resolve(now) is SleepCorrectionResolution.Invalid)
        assertTrue(wakeOnly.resolve(now) is SleepCorrectionResolution.Invalid)
        val complete = bedtimeOnly.copy(wakeTime = wakeOnly.wakeTime)
        assertTrue(complete.hasBothTimes)
        assertEquals(390L, complete.previewMinutes)
        assertTrue(complete.resolve(now) is SleepCorrectionResolution.Valid)
    }

    @Test
    fun editStartsFromExistingValuesAndRejectsInvalidPairs() {
        val draft = SleepCorrectionDraft.from(render(date, bedtime, wakeTime).day)
        assertEquals(SleepCorrectionResolution.Valid(bedtime, wakeTime), draft.resolve(now))
        assertTrue(draft.copy(bedtimeDate = date, bedtime = LocalTime.of(8, 0)).resolve(now) is SleepCorrectionResolution.Invalid)
        assertTrue(draft.copy(wakeTime = LocalTime.of(13, 30)).resolve(now) is SleepCorrectionResolution.Invalid)
        assertTrue(draft.copy(bedtimeDate = date.minusDays(2)).resolve(now) is SleepCorrectionResolution.Invalid)
        assertTrue(
            draft.copy(bedtime = LocalTime.MIDNIGHT, wakeTime = LocalTime.MIDNIGHT).resolve(now)
                is SleepCorrectionResolution.Invalid,
        )
    }

    @Test
    fun manualEditorRejectsSkippedClockTimesAndUsesEarlierOverlappingOffset() {
        val newYork = ZoneId.of("America/New_York")
        val springDay = LocalDate.parse("2026-03-08")
        val spring = SleepCorrectionDraft(
            wakeDate = springDay,
            zone = newYork,
            bedtimeDate = springDay.minusDays(1),
            bedtime = LocalTime.of(23, 0),
            wakeTime = LocalTime.of(2, 30),
        )
        assertTrue(spring.resolve(now) is SleepCorrectionResolution.Invalid)
        val fallDay = LocalDate.parse("2026-11-01")
        val fall = spring.copy(wakeDate = fallDay, bedtimeDate = fallDay.minusDays(1), wakeTime = LocalTime.of(1, 30))
        val resolved = fall.resolve(now) as SleepCorrectionResolution.Valid
        assertEquals(Instant.parse("2026-11-01T05:30:00Z"), resolved.wakeTime)
    }

    @Test
    fun quickStepAdjustsBedtimeAcrossMidnightAndClampsWakeTime() {
        val draft = SleepCorrectionDraft(
            wakeDate = date,
            zone = zone,
            bedtimeDate = date.minusDays(1),
            bedtime = LocalTime.of(23, 50),
            wakeTime = LocalTime.of(7, 45),
        )
        val crossedForward = draft.shiftBedtime(15)
        assertEquals(date, crossedForward.bedtimeDate)
        assertEquals(LocalTime.of(0, 5), crossedForward.bedtime)

        val crossedBack = crossedForward.shiftBedtime(-15)
        assertEquals(date.minusDays(1), crossedBack.bedtimeDate)
        assertEquals(LocalTime.of(23, 50), crossedBack.bedtime)

        val earlierWake = draft.shiftWakeTime(-15)
        assertEquals(LocalTime.of(7, 30), earlierWake.wakeTime)
        assertEquals(460L, earlierWake.previewMinutes)
    }

    @Test
    fun goalDraftComputesWrappedDurationAndValidatesBounds() {
        val goal = SleepGoalDraft.from(SleepGoalConfig(enabled = true, targetBedtimeMinutes = 23 * 60 + 30, targetWakeMinutes = 7 * 60 + 30))
        assertEquals(480, goal.durationMinutes)
        assertNull(goal.validate())

        val shifted = goal.shiftBedtime(45) // 00:15 -> 07:30 = 7h 15m
        assertEquals(LocalTime.of(0, 15), shifted.targetBedtime)
        assertEquals(435, shifted.durationMinutes)
        assertNull(shifted.validate())

        val tooShort = SleepGoalDraft(enabled = true, targetBedtime = LocalTime.of(6, 0), targetWake = LocalTime.of(7, 0))
        assertNotNull(tooShort.validate())
    }

    @Test
    fun scheduleChartAlignsMidnightBarsAndDynamicAxisBounds() {
        val day0 = SleepEstimateDay(
            wakeDate = date,
            bedtime = date.minusDays(1).atTime(23, 30).atZone(zone).toInstant(),
            wakeTime = date.atTime(7, 45).atZone(zone).toInstant(),
            source = SleepEstimateSource.AUTOMATIC,
            zoneId = zone,
            nightWakeCount = 1,
        )
        val day1 = SleepEstimateDay(
            wakeDate = date.minusDays(1),
            bedtime = date.minusDays(1).atTime(0, 30).atZone(zone).toInstant(),
            wakeTime = date.minusDays(1).atTime(8, 0).atZone(zone).toInstant(),
            source = SleepEstimateSource.MANUAL,
            zoneId = zone,
        )
        val missing = SleepEstimateDay(date.minusDays(2), null, null, SleepEstimateSource.MISSING, zone)
        val goal = SleepGoalConfig(enabled = true, targetBedtimeMinutes = 23 * 60, targetWakeMinutes = 7 * 60)
        val summary = summarizeSleepEstimates(listOf(day0, day1, missing), SleepEstimateRange.WEEK, goal)
        val chart = SleepChartPresentation.from(summary, goal)

        assertTrue(chart.hasAnyRecord)
        assertEquals(3, chart.bars.size)
        // Oldest first: missing, day1, day0
        assertFalse(chart.bars[0].hasRecord)
        assertEquals(30f, chart.bars[1].bedtimeOffsetMinutes)
        assertEquals(480f, chart.bars[1].wakeOffsetMinutes)
        assertEquals(-30f, chart.bars[2].bedtimeOffsetMinutes)
        assertEquals(465f, chart.bars[2].wakeOffsetMinutes)
        assertEquals(-60f, chart.targetBedtimeOffset)
        assertEquals(420f, chart.targetWakeOffset)
        assertTrue(chart.scheduleMinMinute <= -60)
        assertTrue(chart.scheduleMaxMinute >= 480)
        assertTrue(chart.durationMaxMinutes in 480..720)
        assertTrue(chart.scheduleSemanticSummary.contains("平均入睡"))
        assertTrue(chart.durationSemanticSummary.contains("平均时长"))
    }

    @Test
    fun summaryPresentationFormatsAveragesSpreadsAndDeltas() {
        val goal = SleepGoalConfig(enabled = true, targetBedtimeMinutes = 23 * 60, targetWakeMinutes = 7 * 60)
        // Create 14 days: current 7 days avg 8h, previous 7 days avg 7h -> +1h delta
        val days = List(14) { index ->
            val d = date.minusDays(index.toLong())
            val durationMin = if (index < 7) 480L else 420L
            val wake = d.atTime(7, 30).atZone(zone).toInstant()
            SleepEstimateDay(
                wakeDate = d,
                bedtime = wake.minusSeconds(durationMin * 60),
                wakeTime = wake,
                source = SleepEstimateSource.AUTOMATIC,
                zoneId = zone,
                nightWakeCount = if (index == 0) 2 else 0,
            )
        }
        val summary = summarizeSleepEstimates(days, SleepEstimateRange.WEEK, goal)
        val presentation = SleepSummaryPresentation.from(summary, goal)

        assertEquals("8 小时", presentation.avgDurationText)
        assertEquals("23:30", presentation.avgBedtimeText)
        assertEquals("07:30", presentation.avgWakeText)
        assertEquals("较上期 +1小时", presentation.deltaText)
        assertEquals(true, presentation.deltaPositive)
        assertEquals("7/7 天达标", presentation.goalMetText)
        assertEquals("连续 7 天", presentation.goalStreakText)
        assertNotNull(presentation.weekdayAvgText)
        assertNotNull(presentation.weekendAvgText)
        assertNotNull(presentation.nightWakeAvgText)
    }

    private fun render(
        date: LocalDate,
        bedtime: Instant?,
        wakeTime: Instant?,
        source: SleepEstimateSource = SleepEstimateSource.AUTOMATIC,
    ) = SleepDayPresentation.from(SleepEstimateDay(date, bedtime, wakeTime, source, zone))
}
