package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.AppBlockerUsageLog
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class AppBlockerAnalyticsPresentationTest {
    @Test
    fun axisScaleRoundsUpCleanly() {
        assertEquals(5, AppBlockerAnalyticsPresentation.computeAxisScale(0L).topMinutes)
        assertEquals(10, AppBlockerAnalyticsPresentation.computeAxisScale(7 * 60_000L).topMinutes)
        assertEquals(60, AppBlockerAnalyticsPresentation.computeAxisScale(45 * 60_000L).topMinutes)
        assertEquals(120, AppBlockerAnalyticsPresentation.computeAxisScale(90 * 60_000L).topMinutes)
        assertEquals("0", AppBlockerAnalyticsPresentation.formatAxisTickMinutes(0))
        assertEquals("30m", AppBlockerAnalyticsPresentation.formatAxisTickMinutes(30))
        assertEquals("2h", AppBlockerAnalyticsPresentation.formatAxisTickMinutes(120))
    }

    @Test
    fun compactDeltaBadgesFormatTrendDirections() {
        assertEquals(
            "↓ 25%",
            AppBlockerAnalyticsPresentation.formatCompactDeltaBadge(
                AppBlockerAnalyticsPolicy.UsageTrendDirection.Decreased,
                -25.2,
            ),
        )
        assertEquals(
            "↑ 12%",
            AppBlockerAnalyticsPresentation.formatCompactDeltaBadge(
                AppBlockerAnalyticsPolicy.UsageTrendDirection.Increased,
                11.8,
            ),
        )
        assertEquals(
            "0%",
            AppBlockerAnalyticsPresentation.formatCompactDeltaBadge(
                AppBlockerAnalyticsPolicy.UsageTrendDirection.Flat,
                0.0,
            ),
        )
        assertNull(
            AppBlockerAnalyticsPresentation.formatCompactDeltaBadge(
                AppBlockerAnalyticsPolicy.UsageTrendDirection.Unavailable,
                null,
            ),
        )
    }

    @Test
    fun filterColumnsSeparateGroupsAndApps() {
        val today = LocalDate.of(2026, 12, 24)
        val group = AppGroup(id = 1, name = "短视频").withAppList(listOf("com.video.a"))
        val logs = listOf(
            AppBlockerUsageLog(
                targetType = BlockTimeRule.TARGET_TYPE_GROUP,
                targetId = "1",
                targetLabel = "短视频",
                packageName = "com.video.a",
                ruleId = 1,
                localDate = today.toString(),
                windowKey = "1:0",
                startedAt = 1_000L,
                endedAt = 601_000L,
                durationMs = 600_000L,
            ),
            AppBlockerUsageLog(
                targetType = BlockTimeRule.TARGET_TYPE_APP,
                targetId = "com.chat.b",
                targetLabel = "Chat",
                packageName = "com.chat.b",
                ruleId = 2,
                localDate = today.toString(),
                windowKey = "2:0",
                startedAt = 700_000L,
                endedAt = 1_000_000L,
                durationMs = 300_000L,
            ),
        )
        val snapshot = AppBlockerAnalyticsPolicy.snapshot(
            range = Range.SevenDays,
            today = today,
            logs = logs + listOf(
                logs.first().copy(localDate = today.minusDays(7).toString()),
                logs.first().copy(localDate = today.minusDays(7).toString(), targetId = "overlapping-group"),
                logs.last().copy(localDate = today.minusDays(7).toString()),
            ),
            groups = listOf(group),
        )
        val allCols = AppBlockerAnalyticsPresentation.columnsForFilter(snapshot, AppBlockerAnalyticsPolicy.TargetFilter.All)
        val groupCols = AppBlockerAnalyticsPresentation.columnsForFilter(snapshot, AppBlockerAnalyticsPolicy.TargetFilter.Groups)
        val appCols = AppBlockerAnalyticsPresentation.columnsForFilter(snapshot, AppBlockerAnalyticsPolicy.TargetFilter.Apps)
        assertEquals(7, allCols.size)
        assertEquals(900_000L, allCols.last().currentMs)
        assertEquals(600_000L, groupCols.last().currentMs)
        assertEquals(300_000L, appCols.last().currentMs)
        assertEquals(900_000L, allCols.last().previousMs)
        assertEquals(600_000L, groupCols.last().previousMs)
        assertEquals(300_000L, appCols.last().previousMs)
    }

    @Test
    fun axisLabelsPreserveFractionalMidpointsAndHours() {
        val scale = AppBlockerAnalyticsPresentation.computeAxisScale(300_000L)
        assertEquals(5, scale.topMinutes)
        assertEquals(2.5, scale.midMinutesExact, 0.0)
        assertEquals("5m", scale.topLabel)
        assertEquals("2.5m", scale.midLabel)
        with(AppBlockerAnalyticsPresentation) {
            assertEquals("0", formatAxisTickMinutes(0.0))
            assertEquals("30m", formatAxisTickMinutes(30.0))
            assertEquals("1h", formatAxisTickMinutes(60))
            assertEquals("1.5h", formatAxisTickMinutes(90))
            assertEquals("10.5h", formatAxisTickMinutes(630.0))
            assertEquals("1.3h", formatAxisTickMinutes(80))
        }
    }
}
