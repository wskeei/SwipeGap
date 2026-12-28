package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.util.AnnualLifeMapPolicy.DailyLifeMetrics
import io.github.wskeei.swipegap.util.AnnualLifeMapPolicy.LifeMapMetric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AnnualLifeMapPolicyTest {

    @Test
    fun `builds 52 to 54 Monday-aligned week columns covering full year across all 7 metrics`() {
        val d1 = LocalDate.of(2026, 2, 10)
        val d2 = LocalDate.of(2026, 2, 11)
        val d3 = LocalDate.of(2026, 6, 15)
        val metrics = mapOf(
            d1 to DailyLifeMetrics(d1, focusMinutes = 30, requestCount = 2, earlyExitCount = 1, consecutiveUsageCount = 1, sleepRegularityScore = 92, ruleTempDisableCount = 1, entertainmentMinutes = 25),
            d2 to DailyLifeMetrics(d2, focusMinutes = 120, requestCount = 5, earlyExitCount = 3, consecutiveUsageCount = 2, sleepRegularityScore = 70, ruleTempDisableCount = 2, entertainmentMinutes = 80),
            d3 to DailyLifeMetrics(d3, focusMinutes = 60, requestCount = 1, earlyExitCount = 2, consecutiveUsageCount = 0, sleepRegularityScore = null, ruleTempDisableCount = 0, entertainmentMinutes = 40),
        )
        val today = LocalDate.of(2026, 12, 31)

        LifeMapMetric.entries.forEach { metric ->
            val snap = AnnualLifeMapPolicy.buildAnnualMap(2026, metric, metrics, today)
            assertTrue(snap.weeks.size in 52..54)
            assertEquals(12, snap.monthSummaries.size)
            snap.weeks.forEach { week -> assertEquals(7, week.days.size) }
            val inYearDays = snap.weeks.flatMap { it.days }.count { it.inTargetYear }
            assertEquals(365, inYearDays)
        }

        val focusSnap = AnnualLifeMapPolicy.buildAnnualMap(2026, LifeMapMetric.FOCUS_MINUTES, metrics, today)
        assertEquals(3, focusSnap.activeDays)
        assertEquals(210L, focusSnap.totalValue)
        assertEquals(d2, focusSnap.peakDate)
        assertEquals(120, focusSnap.peakValue)
        assertEquals(2, focusSnap.longestActiveRunDays)

        val sleepSnap = AnnualLifeMapPolicy.buildAnnualMap(2026, LifeMapMetric.SLEEP_REGULARITY, metrics, today)
        assertEquals(2, sleepSnap.activeDays)
        val missingDayCell = sleepSnap.weeks.flatMap { it.days }.first { it.date == d3 }
        assertNull(missingDayCell.metricValue)
        assertEquals(0, missingDayCell.level)
    }

    @Test
    fun `sleep regularity score penalizes large deviation and returns null for missing inputs`() {
        assertNull(AnnualLifeMapPolicy.computeSleepRegularityScore(null, null))
        assertEquals(100, AnnualLifeMapPolicy.computeSleepRegularityScore(10L, 12L))
        val moderate = AnnualLifeMapPolicy.computeSleepRegularityScore(60L, 60L)!!
        val irregular = AnnualLifeMapPolicy.computeSleepRegularityScore(180L, 180L)!!
        assertTrue(moderate in 65..85)
        assertEquals(10, irregular)
    }

    @Test
    fun `no retained day is unknown not a recorded zero`() {
        val d = LocalDate.of(2026, 2, 10)
        val saved = mapOf(d to DailyLifeMetrics(d, requestCount = 1))
        val snap = AnnualLifeMapPolicy.buildAnnualMap(2026, LifeMapMetric.FOCUS_MINUTES, saved, d.plusDays(1))
        assertNull(snap.weeks.flatMap { it.days }.first { it.date == d.plusDays(1) }.metricValue)
    }


    @Test
    fun regularityUsesRecordedDayMeansInsteadOfAddingPercentages() {
        val today = LocalDate.of(2026, 12, 31)
        val days = (0L..9L).associate { offset ->
            val date = today.minusDays(offset)
            date to DailyLifeMetrics(date, sleepRegularityScore = if (offset < 5) 80 else 90)
        }
        val result = AnnualLifeMapPolicy.buildAnnualMap(2026, LifeMapMetric.SLEEP_REGULARITY, days, today)
        assertEquals(85L, result.monthSummaries.last().totalValue)
        assertEquals(85L, result.totalValue)
        assertEquals(10, result.activeDays)
    }
}
