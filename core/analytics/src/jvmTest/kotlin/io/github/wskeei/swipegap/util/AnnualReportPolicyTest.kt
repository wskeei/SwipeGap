package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.GardenEvent
import io.github.wskeei.swipegap.util.AnnualReportPolicy.EarlyExitInput
import io.github.wskeei.swipegap.util.AnnualReportPolicy.FocusSessionInput
import io.github.wskeei.swipegap.util.AnnualReportPolicy.RuleChangeInput
import io.github.wskeei.swipegap.util.AnnualReportPolicy.SleepNightInput
import io.github.wskeei.swipegap.util.AnnualReportPolicy.UsageRequestInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class AnnualReportPolicyTest {

    private val zone = ZoneId.of("UTC")

    private fun ts(year: Int, month: Int, day: Int, hour: Int): Long =
        LocalDate.of(year, month, day).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private class FakeGardenEvent(
        override val id: Long,
        override val eventType: Int,
        override val usedDurationMs: Long,
        override val savedDurationMs: Long,
        override val localDate: String,
        override val occurredAt: Long,
        override val focusCategory: Int = GardenEvent.FOCUS_CATEGORY_DEEP_WORK,
    ) : GardenEvent

    @Test
    fun `builds complete annual yearbook covering focus, early exits, stable window, rules, quarterly shift, and garden`() {
        val focusSessions = listOf(
            FocusSessionInput("f1", ts(2026, 2, 10, 9), ts(2026, 2, 10, 10), "Deep Work", DigitalGardenEngine.PlantSpecies.CEDAR_PINE, true),
            FocusSessionInput("f2", ts(2026, 5, 12, 9), ts(2026, 5, 12, 11), "Deep Study", DigitalGardenEngine.PlantSpecies.BAMBOO_CULM, true),
            FocusSessionInput("f3", ts(2026, 8, 20, 9), ts(2026, 8, 20, 10), "Writing", DigitalGardenEngine.PlantSpecies.GINKGO_FERN, true),
        )
        val requests = listOf(
            UsageRequestInput(1, "app:video", "VideoApp", ts(2026, 2, 10, 20), 15 * 60_000L, 120 * 60_000L, endedEarly = true, savedDurationMs = 10 * 60_000L),
            UsageRequestInput(2, "app:video", "VideoApp", ts(2026, 5, 1, 20), 15 * 60_000L, 10 * 60_000L, endedEarly = true, savedDurationMs = 8 * 60_000L),
            UsageRequestInput(3, "app:video", "VideoApp", ts(2026, 5, 2, 21), 15 * 60_000L, 12 * 60_000L, endedEarly = false, savedDurationMs = 0L),
            UsageRequestInput(4, "app:social", "SocialApp", ts(2026, 5, 3, 21), 10 * 60_000L, 5 * 60_000L, endedEarly = false, savedDurationMs = 0L),
            UsageRequestInput(5, "app:social", "SocialApp", ts(2026, 5, 4, 21), 10 * 60_000L, 6 * 60_000L, endedEarly = false, savedDurationMs = 0L),
        )
        val extraExits = listOf(
            EarlyExitInput("app:video", "VideoApp", ts(2026, 6, 1, 19), 5 * 60_000L),
        )
        val ruleChanges = listOf(
            RuleChangeInput("rule:video", "Video Limit", AnnualReportPolicy.ACTION_ENABLED, ts(2026, 1, 5, 8)),
            RuleChangeInput("rule:video", "Video Limit", AnnualReportPolicy.ACTION_DISABLED, ts(2026, 3, 10, 22)),
            RuleChangeInput("rule:video", "Video Limit", AnnualReportPolicy.ACTION_AUTO_REENABLED, ts(2026, 3, 11, 0)),
        )
        val sleepNights = listOf(
            SleepNightInput(LocalDate.of(2026, 5, 1), 450L, -30, 420),
            SleepNightInput(LocalDate.of(2026, 5, 2), 460L, -25, 430),
            SleepNightInput(LocalDate.of(2026, 5, 3), 440L, -35, 415),
        )
        val garden = listOf(
            FakeGardenEvent(1, GardenEvent.TYPE_FOCUS_SESSION_COMPLETED, 120 * 60_000L, 0L, "2026-05-12", ts(2026, 5, 12, 11)),
        )

        val report = AnnualReportPolicy.buildReport(
            year = 2026,
            zoneId = zone,
            focusSessions = focusSessions,
            usageRequests = requests,
            extraEarlyExits = extraExits,
            interceptionTimestamps = listOf(ts(2026, 5, 2, 21)),
            ruleChanges = ruleChanges,
            sleepNights = sleepNights,
            gardenEvents = garden,
        )

        assertFalse(report.isEmpty)
        assertEquals(3, report.completedFocusCount)
        assertEquals(240L * 60_000L, report.totalFocusMs)
        assertEquals(120L * 60_000L, report.longestFocusSession?.durationMs)
        assertEquals(LocalDate.of(2026, 5, 12), report.longestFocusSession?.localDate)

        // Early exits ranking
        assertEquals(3, report.totalEarlyExitCount)
        assertEquals("VideoApp", report.topEarlyExitApps.first().appLabel)
        assertEquals(23L * 60_000L, report.totalSavedMs)

        // Most stable period covers morning focus (09:00)
        assertNotNull(report.stableLifePeriod)
        assertTrue(9 in report.stableLifePeriod!!.startHour until report.stableLifePeriod!!.endHourExclusive)
        assertNotNull(report.stableLifePeriod!!.sleepConsistencyScore)

        // Rule evolution
        assertEquals(3, report.ruleEvolution.totalTransitions)
        assertEquals(1, report.ruleEvolution.enabledCount)
        assertEquals(1, report.ruleEvolution.tempDisabledCount)
        assertEquals(1, report.ruleEvolution.autoReenabledCount)
        assertEquals("Video Limit", report.ruleEvolution.mostAdjustedRuleLabel)

        // Quarterly rhythm shift identifies Q2 spike vs Q1
        assertEquals(2, report.quarterlyShift.biggestShiftQuarter)
        assertEquals(1, report.quarterlyShift.comparedToQuarter)

        // Sanitized Markdown export respects app-name redaction toggle
        val anonMd = AnnualReportPolicy.toSanitizedMarkdown(report, includeAppNames = false)
        assertFalse(anonMd.contains("VideoApp"))
        val namedMd = AnnualReportPolicy.toSanitizedMarkdown(report, includeAppNames = true)
        assertTrue(namedMd.contains("VideoApp"))
        val zh = AnnualReportPolicy.toSanitizedMarkdown(report, language = "zh-CN")
        assertTrue(zh.contains("专注时长"))
        assertFalse(zh.contains("VideoApp"))
    }

    @Test
    fun `cross-midnight overlapping focus is unioned and allocated to real dates and months`() {
        val species = DigitalGardenEngine.PlantSpecies.CEDAR_PINE
        val first = FocusSessionInput("a", ts(2026, 1, 31, 23), ts(2026, 2, 1, 1), "Focus", species, false)
        val second = FocusSessionInput("b", ts(2026, 2, 1, 0), ts(2026, 2, 1, 2), "Focus", species, true)
        val report = AnnualReportPolicy.buildReport(2026, zone, listOf(first, second), emptyList())
        assertEquals(180L * 60_000L, report.totalFocusMs)
        assertEquals(60L, report.focusByMonthMinutes[0])
        assertEquals(120L, report.focusByMonthMinutes[1])
        assertEquals(2, report.totalActiveDays)
        assertEquals(1, report.completedFocusCount)
    }

    @Test
    fun `intercept-only year is not empty and no unobserved calm window is invented`() {
        val report = AnnualReportPolicy.buildReport(
            2026, zone, emptyList(), emptyList(),
            interceptionTimestamps = listOf(ts(2026, 3, 1, 22)),
        )
        assertFalse(report.isEmpty)
        assertEquals(1, report.totalActiveDays)
        assertEquals(null, report.stableLifePeriod)
    }
}
