package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.ActionLog
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.data.UsageReviewRow
import io.github.wskeei.swipegap.ui.reviewId
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.ReviewMetric
import io.github.wskeei.swipegap.ui.home.HomeDashboardPolicy.BreakdownTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.Locale
import java.time.LocalDate
import java.time.ZoneId

class HomeDashboardPolicyTest {
    private lateinit var previousLocale: Locale

    @Before
    fun selectChineseForExistingFixtures() {
        previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.SIMPLIFIED_CHINESE)
    }

    @After
    fun restoreLocale() { Locale.setDefault(previousLocale) }

    @Test
    fun tabNameReflectsTheNewLocaleWithoutRecreatingTheEnum() {
        val tab = HomeDashboardPolicy.BreakdownTab.TopApps
        assertEquals("申请次数排行", tab.label)
        Locale.setDefault(Locale.US)
        assertEquals("Requests by app", tab.label)
        assertEquals("Requests: 2; blocks: 3; cancelled: 4; automatic actions: 5.",
            HomePhrase.REQUESTS_BLOCKS_ABANDONED_AUTOMATIC_ACTIONS.text(2, 3, 4, 5))
    }

    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 8, 12)

    @Test
    fun emptyStateProducesSixTodayPeriodsAndUnknownMetrics() {
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            DigitalSelfDisciplineReviewPolicy.Range.Today,
            today,
            zone,
        )
        val snapshot = HomeDashboardPolicy.summarize(
            range = DigitalSelfDisciplineReviewPolicy.Range.Today,
            today = today,
            zoneId = zone,
            currentUsageRows = emptyList(),
            currentInterceptEvents = emptyList(),
            previousUsageRows = emptyList(),
            previousInterceptEvents = emptyList(),
            currentUsageRecords = emptyList(),
            nowEpochMs = bounds.endAt - 1L,
        )

        assertTrue(snapshot.isEmpty)
        assertEquals(6, snapshot.barColumns.size)
        assertEquals(listOf("凌晨", "上午", "午间", "下午", "晚间", "夜间"), snapshot.barColumns.map { it.label })
        assertEquals(0, snapshot.heroMetrics.interceptCount)
        assertEquals(0, snapshot.heroMetrics.requestCount)
        assertEquals("—", snapshot.heroMetrics.averageRatioText)
        assertEquals("—", snapshot.heroMetrics.averageGapText)
        assertEquals("—", snapshot.heroMetrics.averageInterceptIntervalText)
        assertEquals("—", snapshot.heroMetrics.requestPeak)
        assertTrue(snapshot.interceptSourceSlices.isEmpty())
        assertTrue(snapshot.topAppSlices.isEmpty())
        assertTrue(snapshot.requestTagSlices.isEmpty())
        assertEquals(6, snapshot.barTextRows.size)
    }

    @Test
    fun todayPeriodsAndBreakdownsAggregateAccurately() {
        val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val hourMs = 3_600_000L
        val minMs = 60_000L

        val usageRows = listOf(
            UsageReviewRow(
                id = 1L,
                appId = "com.example.video",
                appName = "短视频",
                tagNames = listOf("放松"),
                requestedDurationMinutes = 10,
                requestedAt = dayStart + 9 * hourMs, // 上午
                endReason = UsageGuardRecord.END_REASON_EXPIRED,
                requestGapMs = 60 * minMs, // ratio = 6.0
            ),
            UsageReviewRow(
                id = 2L,
                appId = "com.example.video",
                appName = "短视频",
                tagNames = listOf("放松", "查资料"),
                requestedDurationMinutes = 15,
                requestedAt = dayStart + 20 * hourMs, // 晚间
                endReason = UsageGuardRecord.END_REASON_USER_TERMINATED,
                requestGapMs = 30 * minMs, // ratio = 2.0
            ),
        )
        val usageRecords = usageRows.map { row ->
            UsageGuardRecord(
                id = row.id,
                appId = row.appId,
                appName = row.appName,
                tagNames = row.tagNames,
                reasonText = "SENSITIVE_PRIVATE_REASON",
                requestedDurationMinutes = row.requestedDurationMinutes,
                grantMode = 1,
                requestedAt = row.requestedAt,
                grantedAt = row.requestedAt + 1_000L,
                expiresAt = row.requestedAt + row.requestedDurationMinutes * minMs,
                endedAt = row.requestedAt + 300_000L,
                endReason = row.endReason,
                lastUsageEndedAt = row.requestedAt - (row.requestGapMs ?: 0L),
                requestGapMs = row.requestGapMs,
            )
        }
        val interceptEvents = listOf(
            SelfControlAttemptEvent(
                id = 10L,
                eventKey = "app:video",
                eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
                subjectId = "com.example.video",
                subjectLabel = "短视频",
                occurredAt = dayStart + 19 * hourMs, // 晚间
                intervalMs = 45 * minMs,
            ),
            SelfControlAttemptEvent(
                id = 11L,
                eventKey = "selector:feed",
                eventKind = SelfControlAttempt.KIND_SELECTOR_INTERCEPT,
                subjectId = "com.example.feed",
                subjectLabel = "信息流",
                occurredAt = dayStart + 20 * hourMs + 15 * minMs, // 晚间
                intervalMs = 30 * minMs,
            ),
            SelfControlAttemptEvent(
                id = 12L,
                eventKey = "url:browser",
                eventKind = SelfControlAttempt.KIND_URL_INTERCEPT,
                subjectId = "com.example.browser",
                subjectLabel = "浏览器",
                occurredAt = dayStart + 22 * hourMs, // 夜间
                intervalMs = null,
            ),
        )

        val snapshot = HomeDashboardPolicy.summarize(
            range = DigitalSelfDisciplineReviewPolicy.Range.Today,
            today = today,
            zoneId = zone,
            currentUsageRows = usageRows,
            currentInterceptEvents = interceptEvents,
            previousUsageRows = emptyList(),
            previousInterceptEvents = emptyList(),
            currentUsageRecords = usageRecords,
            nowEpochMs = dayStart + 23 * hourMs,
        )

        assertFalse(snapshot.isEmpty)
        assertEquals(3, snapshot.heroMetrics.interceptCount)
        assertEquals(2, snapshot.heroMetrics.requestCount)
        assertEquals(25L, snapshot.heroMetrics.totalRequestedMinutes)
        assertEquals("4.0×", snapshot.heroMetrics.averageRatioText)
        assertEquals(2, snapshot.heroMetrics.validInterceptIntervals)

        val morning = snapshot.barColumns.first { it.key == "morning" }
        val evening = snapshot.barColumns.first { it.key == "evening" }
        val night = snapshot.barColumns.first { it.key == "night" }
        assertEquals(1, morning.requestCount)
        assertEquals(0, morning.interceptCount)
        assertEquals(1, evening.requestCount)
        assertEquals(2, evening.interceptCount)
        assertEquals(0, night.requestCount)
        assertEquals(1, night.interceptCount)

        assertEquals(3, snapshot.interceptSourceSlices.size)
        assertEquals("短视频", snapshot.topAppSlices.first().label)
        assertEquals(2, snapshot.topAppSlices.first().count)
        assertEquals("放松", snapshot.requestTagSlices.first().label)
        assertEquals(2, snapshot.requestTagSlices.first().count)

        // Ensure sensitive reason text never leaks into dashboard text or semantics
        val allText = buildString {
            append(snapshot.barSemanticSummary)
            append(snapshot.barTextRows.joinToString(" "))
            append(snapshot.heroMetrics.interceptPeak)
            append(snapshot.usageRatioTrend.semanticSummary)
            append(snapshot.usageGapTrend.semanticSummary)
            append(snapshot.interceptIntervalTrend.semanticSummary)
            HomeDashboardPolicy.BreakdownTab.entries.forEach { tab ->
                append(snapshot.breakdownSemanticSummary(tab))
            }
        }
        assertFalse(allText.contains("SENSITIVE_PRIVATE_REASON"))
    }

    @Test
    fun sevenDayAndThirtyDayRangesCreateExpectedChronologicalColumns() {
        val sevenBounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            DigitalSelfDisciplineReviewPolicy.Range.SevenDays,
            today,
            zone,
        )
        val sevenEvents = listOf(
            SelfControlAttemptEvent(
                id = 1L,
                eventKey = "app_blocker:a",
                eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
                subjectId = "app.a",
                subjectLabel = "应用A",
                occurredAt = sevenBounds.startAt + 3_600_000L,
                intervalMs = 600_000L,
            ),
            SelfControlAttemptEvent(
                id = 2L,
                eventKey = "app_blocker:a",
                eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
                subjectId = "app.a",
                subjectLabel = "应用A",
                occurredAt = sevenBounds.endAt - 3_600_000L,
                intervalMs = 1_200_000L,
            ),
        )
        val seven = HomeDashboardPolicy.summarize(
            range = DigitalSelfDisciplineReviewPolicy.Range.SevenDays,
            today = today,
            zoneId = zone,
            currentUsageRows = emptyList(),
            currentInterceptEvents = sevenEvents,
            previousUsageRows = emptyList(),
            previousInterceptEvents = emptyList(),
            currentUsageRecords = emptyList(),
            nowEpochMs = sevenBounds.endAt - 1L,
        )
        assertFalse(seven.isEmpty)
        assertEquals("最高日期", seven.heroMetrics.peakTitle)
        assertTrue(seven.heroMetrics.interceptPeak.contains("并列"))
        assertEquals(7, seven.barColumns.size)
        assertEquals("08-06", seven.barColumns.first().label)
        assertEquals("08-12", seven.barColumns.last().label)
        assertEquals(1, seven.barColumns.first().interceptCount)
        assertEquals(1, seven.barColumns.last().interceptCount)

        val thirtyBounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            DigitalSelfDisciplineReviewPolicy.Range.ThirtyDays,
            today,
            zone,
        )
        val thirtyRows = listOf(
            UsageReviewRow(
                id = 10L,
                appId = "app.a",
                appName = "应用A",
                tagNames = listOf("测试"),
                requestedDurationMinutes = 10,
                requestedAt = thirtyBounds.startAt + 3_600_000L,
                endReason = UsageGuardRecord.END_REASON_EXPIRED,
                requestGapMs = 1_800_000L,
            ),
        )
        val thirty = HomeDashboardPolicy.summarize(
            range = DigitalSelfDisciplineReviewPolicy.Range.ThirtyDays,
            today = today,
            zoneId = zone,
            currentUsageRows = thirtyRows,
            currentInterceptEvents = sevenEvents,
            previousUsageRows = emptyList(),
            previousInterceptEvents = emptyList(),
            currentUsageRecords = emptyList(),
            nowEpochMs = thirtyBounds.endAt - 1L,
        )
        assertFalse(thirty.isEmpty)
        assertEquals(6, thirty.barColumns.size)
        assertEquals("最高五日区间", thirty.heroMetrics.peakTitle)
        assertTrue(thirty.heroMetrics.requestPeak.contains("07-14 ~ 07-18"))
        assertEquals(30, thirty.usageGapTrend.points.size)
        assertEquals(1, thirty.usageGapTrend.points.count { it.value != null })
        assertEquals(2, thirty.heroMetrics.interceptCount)
        assertEquals(1, thirty.heroMetrics.requestCount)
    }

    @Test
    fun topAppsBucketsOverflowBeyondFiveIntoOtherSlice() {
        val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val events = (1..7).map { idx ->
            SelfControlAttemptEvent(
                id = idx.toLong(),
                eventKey = "k$idx",
                eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
                subjectId = "app.$idx",
                subjectLabel = "应用$idx",
                occurredAt = dayStart + idx * 60_000L,
                intervalMs = 60_000L,
            )
        }
        val snapshot = HomeDashboardPolicy.summarize(
            range = DigitalSelfDisciplineReviewPolicy.Range.Today,
            today = today,
            zoneId = zone,
            currentUsageRows = events.map {
                UsageReviewRow(it.id, it.subjectId, it.subjectLabel, emptyList(), 1, it.occurredAt, 1, null)
            },
            currentInterceptEvents = events,
            previousUsageRows = emptyList(),
            previousInterceptEvents = emptyList(),
            currentUsageRecords = emptyList(),
            nowEpochMs = dayStart + 3_600_000L,
        )

        assertEquals(7, snapshot.interceptTargetSlices.sumOf { it.count })
        assertEquals(2, snapshot.interceptTargetSlices.last().count)
        assertEquals(7, snapshot.topAppSlices.sumOf { it.count })
        assertEquals(6, snapshot.topAppSlices.size)
        assertEquals("其他", snapshot.topAppSlices.last().label)
        assertEquals(2, snapshot.topAppSlices.last().count)
    }

    @Test
    fun protectionReadinessCountsActivePillarsAccurately() {
        val none = HomeDashboardPolicy.evaluateProtectionReadiness(
            serviceRunning = false,
            usageGuardEnabled = false,
            focusModeActive = false,
            appBlockerActive = false,
            urlBlockerEnabled = false,
        )
        assertEquals(0, none.activePillarCount)
        assertEquals(0f, none.readinessFraction, 0.001f)

        val partial = HomeDashboardPolicy.evaluateProtectionReadiness(
            serviceRunning = true,
            usageGuardEnabled = true,
            focusModeActive = false,
            appBlockerActive = true,
            urlBlockerEnabled = false,
        )
        assertEquals(3, partial.activePillarCount)
        assertEquals(0.6f, partial.readinessFraction, 0.001f)
        assertEquals(listOf(true, true, false, true, false), partial.activePillars)
    }

    @Test
    fun focusInterceptsResistedOpensAutoActionsAndAppNameResolverWorkTogether() {
        val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val hourMs = 3_600_000L
        val minMs = 60_000L

        val usageRows = listOf(
            UsageReviewRow(
                id = 1L,
                appId = "com.example.video",
                appName = "短视频",
                tagNames = listOf("放松"),
                requestedDurationMinutes = 10,
                requestedAt = dayStart + 10 * hourMs,
                endReason = UsageGuardRecord.END_REASON_USER_TERMINATED,
                requestGapMs = 90 * minMs,
            ),
        )
        val usageRecords = listOf(
            UsageGuardRecord(
                id = 1L,
                appId = "com.example.video",
                appName = "短视频",
                tagNames = listOf("放松"),
                reasonText = "",
                requestedDurationMinutes = 10,
                grantMode = 1,
                requestedAt = dayStart + 10 * hourMs,
                grantedAt = dayStart + 10 * hourMs,
                expiresAt = dayStart + 10 * hourMs + 10 * minMs,
                endedAt = dayStart + 10 * hourMs + 4 * minMs,
                endReason = UsageGuardRecord.END_REASON_USER_TERMINATED,
                lastUsageEndedAt = dayStart + 10 * hourMs - 90 * minMs,
                requestGapMs = 90 * minMs,
            ),
        )
        val events = listOf(
            // Historical AppBlocker event where subjectLabel is raw package name
            SelfControlAttemptEvent(
                id = 10L,
                eventKey = "app_blocker:com.example.video",
                eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
                subjectId = "com.example.video",
                subjectLabel = "com.example.video",
                occurredAt = dayStart + 11 * hourMs,
                intervalMs = 40 * minMs,
            ),
            // New Focus Mode intercept
            SelfControlAttemptEvent(
                id = 11L,
                eventKey = "focus_intercept:com.example.video",
                eventKind = SelfControlAttempt.KIND_FOCUS_INTERCEPT,
                subjectId = "com.example.video",
                subjectLabel = "com.example.video",
                occurredAt = dayStart + 12 * hourMs,
                intervalMs = 60 * minMs,
            ),
            // Cancelled usage guard prompt (resisted open - must NOT inflate interceptCount)
            SelfControlAttemptEvent(
                id = 12L,
                eventKey = "usage_guard_cancelled:com.example.video",
                eventKind = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
                subjectId = "com.example.video",
                subjectLabel = "短视频",
                occurredAt = dayStart + 13 * hourMs,
                intervalMs = null,
            ),
        )
        val actionLogs = listOf(
            ActionLog(
                id = 1,
                ctime = dayStart + 14 * hourMs,
                appId = "com.tencent.mm",
                subsId = -2L,
                subsVersion = 1,
                groupKey = 1,
                groupType = 2,
                ruleIndex = 0,
                outcome = ActionLog.OUTCOME_ACTION_EXECUTED,
            ),
            ActionLog(
                id = 2,
                ctime = dayStart + 15 * hourMs,
                appId = "com.tencent.mm",
                subsId = -2L,
                subsVersion = 1,
                groupKey = 1,
                groupType = 2,
                ruleIndex = 0,
                outcome = ActionLog.OUTCOME_INTERCEPTED,
            ),
        )

        val snapshot = HomeDashboardPolicy.summarize(
            range = DigitalSelfDisciplineReviewPolicy.Range.Today,
            today = today,
            zoneId = zone,
            currentUsageRows = usageRows,
            currentInterceptEvents = events,
            previousUsageRows = emptyList(),
            previousInterceptEvents = emptyList(),
            currentUsageRecords = usageRecords,
            nowEpochMs = dayStart + 16 * hourMs,
            currentActionLogs = actionLogs,
            installEventCount = 2,
            appNameResolver = { id -> if (id == "com.example.video") "短视频" else null },
        )

        // 2 real intercepts (AppBlocker + Focus), 1 resisted open (excluded from intercepts)
        assertEquals(2, snapshot.heroMetrics.interceptCount)
        assertEquals(1, snapshot.heroMetrics.resistedCount)
        assertEquals("50.0%", snapshot.heroMetrics.resistRateText)
        assertEquals(1, snapshot.heroMetrics.endedCount)
        assertEquals(1, snapshot.heroMetrics.autoActionCount)
        assertEquals(2, snapshot.heroMetrics.installEventCount)
        assertTrue(snapshot.interceptSourceSlices.any { it.label == "专注拦截" && it.count == 1 })

        assertEquals(1, snapshot.topAppSlices.size)
        assertEquals("短视频", snapshot.topAppSlices.first().label)
        assertEquals(1, snapshot.topAppSlices.first().count)
        assertEquals(2, snapshot.interceptTargetSlices.size)
    }

    @Test
    fun stableTargetsSeparateNamesAndConserveTotals() {
        val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val rows = listOf("a", "a", "b").mapIndexed { i, id ->
            UsageReviewRow(id = i.toLong(), appId = id, appName = if (i == 0) "Old" else "Same",
                requestedAt = start + i, requestedDurationMinutes = 5, tagNames = emptyList(),
                endReason = 1, requestGapMs = null)
        }
        val events = List(4) {
            SelfControlAttemptEvent(id = it.toLong(), eventKey = "url:1",
                eventKind = SelfControlAttempt.KIND_URL_INTERCEPT, subjectId = "1",
                subjectLabel = "Same", occurredAt = start, intervalMs = null)
        }
        val result = HomeDashboardPolicy.summarize(DigitalSelfDisciplineReviewPolicy.Range.Today,
            today, zone, rows, events, emptyList(), emptyList(), emptyList(), start + 10)
        assertEquals(listOf(2, 1), result.topAppSlices.map { it.count })
        assertEquals(2, result.topAppSlices.distinctBy { it.key }.size)
        assertEquals(4, result.interceptTargetSlices.single().count)
        assertEquals(3, result.barColumns.sumOf { it.requestCount })
        assertEquals(4, result.barColumns.sumOf { it.interceptCount })
    }

    @Test
    fun peaksAndGapsUseOnlyTheirOwnEvents() {
        val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val request = UsageReviewRow(1, "a", "A", emptyList(), 5, start + 9 * 3600000, 1, 1200000)
        val blocks = List(12) {
            SelfControlAttemptEvent(it.toLong(), "app:a", SelfControlAttempt.KIND_APP_BLOCKER,
                "a", "A", start + 22 * 3600000, 10800000)
        }
        fun snapshot(rows: List<UsageReviewRow>) = HomeDashboardPolicy.summarize(
            DigitalSelfDisciplineReviewPolicy.Range.Today, today, zone, rows, blocks,
            emptyList(), emptyList(), emptyList(), start + 23 * 3600000,
        ).heroMetrics
        val result = snapshot(listOf(request))
        assertTrue(result.requestPeak.contains("上午"))
        assertTrue(result.interceptPeak.contains("夜间"))
        assertTrue(result.longestGapText.contains("20分"))
        assertEquals("—", snapshot(emptyList()).longestGapText)
        assertTrue(snapshot(listOf(request, request.copy(requestedAt = start))).requestPeak.contains("并列"))
    }

    @Test
    fun optionalFailuresDoNotEraseCoreCountsOrImplyZero() {
        val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val requests = List(3) { UsageReviewRow(it.toLong(), "a", "A", emptyList(), 1, start, 1, null) }
        val cancel = SelfControlAttemptEvent(1, "cancel:a", SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
            "a", "A", start, null)
        val result = HomeDashboardPolicy.summarize(
            DigitalSelfDisciplineReviewPolicy.Range.Today, today, zone, requests, listOf(cancel),
            emptyList(), emptyList(), null, start, currentActionLogs = null, installEventCount = null,
        )
        assertEquals(3, result.heroMetrics.requestCount)
        assertEquals("25.0%", result.heroMetrics.resistRateText)
        assertEquals(0, result.heroMetrics.interceptCount)
        assertEquals(null, result.heroMetrics.autoActionCount)
        assertEquals(null, result.heroMetrics.installEventCount)
        assertEquals("—", result.heroMetrics.totalUsedDurationText)
    }

    private val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
    private val action = ActionLog(
        ctime = dayStart, appId = "example.chat", subsId = -2L, subsVersion = 1,
        groupType = 2, groupKey = 1, ruleIndex = 0, groupNameSnapshot = "Channels",
        outcome = ActionLog.OUTCOME_ACTION_EXECUTED,
    )

    private val request = UsageReviewRow(1, "a", "A", emptyList(), 5, dayStart, 1, 60_000)
    private val block = SelfControlAttemptEvent(
        1, "app:a", SelfControlAttempt.KIND_APP_BLOCKER, "a", "A", dayStart, 120_000,
    )

    private fun dashboard(
        requests: List<UsageReviewRow> = emptyList(),
        events: List<SelfControlAttemptEvent> = emptyList(),
        logs: List<ActionLog>? = emptyList(),
    ) = HomeDashboardPolicy.summarize(
        DigitalSelfDisciplineReviewPolicy.Range.Today, today, zone, requests, events,
        emptyList(), emptyList(), emptyList(), dayStart + 23 * 3_600_000L,
        currentActionLogs = logs,
    )

    @Test
    fun guardedCountIncludesCancellationsAndExecutedActionsWithoutCountingBlocksTwice() {
        val cancelled = block.copy(id = 2, eventKind = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED)
        val events = listOf(block, cancelled)
        val logs = listOf(action, action.copy(outcome = ActionLog.OUTCOME_INTERCEPTED))
        assertEquals(3, dashboard(listOf(request), events, logs).heroMetrics.totalGuardedCount)
        val partial = dashboard(events = events, logs = null)
        assertEquals(null, partial.heroMetrics.totalGuardedCount)
        assertEquals(1, partial.heroMetrics.resistedCount)
        assertEquals(1, partial.heroMetrics.interceptCount)
    }

    @Test
    fun overviewPeakUsesCombinedCountsAndShortLabelsInPeriodOrder() {
        assertEquals("—", dashboard().heroMetrics.peakOverviewLabel)
        val result = dashboard(listOf(request), listOf(block), listOf(action))
        assertEquals("${result.barColumns.first().label} · 3", result.heroMetrics.peakOverviewLabel)
        val tied = dashboard(listOf(request), listOf(block.copy(occurredAt = dayStart + 12 * 3_600_000L)))
        val labels = tied.barColumns.filter { it.totalCount == 1 }.joinToString(", ") { it.label }
        assertEquals("${HomePhrase.TIE.text()} · $labels · 1", tied.heroMetrics.peakOverviewLabel)
    }

    @Test
    fun breakdownDefaultsToLargestSliceTotalWithStableTiePriority() {
        assertEquals(BreakdownTab.TopApps, dashboard().preferredBreakdownTab)
        assertEquals(BreakdownTab.AutoActions, dashboard(logs = listOf(action)).preferredBreakdownTab)
        val tied = dashboard(listOf(request), listOf(block), listOf(action))
        assertEquals(BreakdownTab.AutoActions, tied.preferredBreakdownTab)
        val blocks = dashboard(listOf(request), listOf(block, block.copy(id = 2)), listOf(action))
        assertEquals(BreakdownTab.InterceptTargets, blocks.preferredBreakdownTab)
        val requests = dashboard(listOf(request, request.copy(id = 2)), listOf(block), listOf(action))
        assertEquals(BreakdownTab.TopApps, requests.preferredBreakdownTab)
    }

    @Test
    fun trendPrefersUsageGapsUnlessOnlyInterceptIntervalsAreAvailable() {
        assertEquals(ReviewMetric.USAGE_GAP, dashboard().preferredTrendMetric)
        val intervals = dashboard(events = listOf(block))
        assertEquals(ReviewMetric.INTERCEPT_INTERVAL, intervals.preferredTrendMetric)
        val both = dashboard(listOf(request), listOf(block))
        assertFalse(both.usageGapTrend.empty)
        assertEquals(ReviewMetric.USAGE_GAP, both.preferredTrendMetric)
    }

    private fun actionsOnly(logs: List<ActionLog>?) = HomeDashboardPolicy.summarize(
        DigitalSelfDisciplineReviewPolicy.Range.Today, today, zone,
        emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), dayStart,
        currentActionLogs = logs,
        appNameResolver = { if (it == "example.chat") "Chat" else " " },
    )

    @Test
    fun automaticActionsAlonePopulatePeriodsAndSeparateGroupsWithinAnApp() {
        val morning = dayStart + 5 * 3_600_000L
        val end = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val result = actionsOnly(listOf(
            action,
            action.copy(ctime = morning, ruleIndex = 1),
            action.copy(ctime = morning + 1, groupKey = 2, groupNameSnapshot = "Chat News"),
            action.copy(ctime = end - 1, subsId = 7L, groupNameSnapshot = " ", ruleNameSnapshot = "Feed"),
            action.copy(ctime = dayStart - 1),
            action.copy(ctime = end),
            action.copy(outcome = ActionLog.OUTCOME_INTERCEPTED),
        ))
        assertFalse(result.isEmpty)
        assertEquals(4, result.heroMetrics.autoActionCount)
        assertEquals(0, result.heroMetrics.interceptCount)
        assertEquals(listOf(1, 2, 0, 0, 0, 1), result.barColumns.map { it.autoActionCount })
        assertEquals(4, result.barColumns.sumOf { it.totalCount })
        assertEquals("${result.barColumns[1].fullLabel} × 2", result.heroMetrics.autoActionPeak)
        assertTrue(result.barTextRows[1].contains("自动执行 2 次"))
        assertFalse(result.barTextRows[2].contains("自动执行"))
        val slices = result.slicesFor(HomeDashboardPolicy.BreakdownTab.AutoActions)
        assertEquals(listOf("Chat · Channels", "Chat News", "Chat · Feed"), slices.map { it.label })
        assertEquals(listOf(2, 1, 1), slices.map { it.count })
        assertEquals("auto_${reviewId("-2:example.chat:2:1")}", slices.first().key)
        assertTrue(slices.all { it.actionLogGroup?.appId == "example.chat" })
        assertEquals(listOf(-2L, -2L, 7L), slices.map { it.actionLogGroup?.subsId })
    }

    @Test
    fun drillDownScopesMatchOverviewAndEveryGroupAndPeriodCount() {
        val end = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val logs = listOf(
            action.copy(id = 1),
            action.copy(id = 2, ctime = dayStart + 5 * 3_600_000L),
            action.copy(id = 3, groupKey = 2),
            action.copy(id = 4, groupType = 1),
            action.copy(id = 5, subsId = 7L),
            action.copy(id = 6, appId = "another.app"),
            action.copy(id = 7, ctime = dayStart - 1),
            action.copy(id = 8, ctime = end),
            action.copy(id = 9, outcome = ActionLog.OUTCOME_INTERCEPTED),
        )
        val result = actionsOnly(logs)
        assertEquals((1..6).toList(), logs.filter(result.autoActionScope::includes).map { it.id })
        val matchingGroup = result.autoActionSlices.first { it.count == 2 }
        val groupScope = checkNotNull(result.automaticActionsFor(matchingGroup))
        assertEquals(listOf(1, 2), logs.filter(groupScope::includes).map { it.id })
        result.barColumns.forEach { period ->
            val scope = result.automaticActionsFor(period)
            assertEquals(period.autoActionCount, logs.count(scope::includes))
        }
        assertEquals(listOf(2), logs.filter(result.automaticActionsFor(result.barColumns[1])::includes).map { it.id })
    }

    @Test
    fun automaticActionTiesUseStableKeysAndOverflowConservesCounts() {
        val logs = (7 downTo 1).map { action.copy(groupKey = it) }
        val result = actionsOnly(logs)
        val slices = result.autoActionSlices
        assertEquals(6, slices.size)
        assertEquals((1..5).map { "auto_${reviewId("-2:example.chat:2:$it")}" }, slices.take(5).map { it.key })
        assertEquals(result.heroMetrics.autoActionCount, slices.sumOf { it.count })
        val other = slices.last()
        assertEquals("other_auto", other.key)
        assertEquals(HomePhrase.OTHER.text(), other.label)
        assertTrue(other.isRemainder)
        assertEquals(2, other.count)
        assertEquals(null, result.automaticActionsFor(other))
    }

    @Test
    fun automaticActionLabelsFallBackWhenNamesAreBlank() {
        val unnamed = action.copy(appId = " ", groupNameSnapshot = null)
        val slices = actionsOnly(listOf(
            unnamed.copy(subsNameSnapshot = "Subscription"),
            unnamed.copy(appId = "example.app"),
            unnamed.copy(groupType = 1),
            unnamed.copy(appId = "example.chat"),
        )).autoActionSlices
        assertEquals(setOf("Subscription", "example.app", HomePhrase.UNKNOWN_TARGET.text(), "Chat"),
            slices.map { it.label }.toSet())
        assertEquals(" ", slices.single { it.label == "Subscription" }.actionLogGroup?.appId)
    }

    @Test
    fun missingActionSourceRemainsUnknownWithoutCreatingActivity() {
        val result = actionsOnly(null)
        assertFalse(result.isEmpty)
        assertEquals(null, result.heroMetrics.autoActionCount)
        assertEquals(null, result.heroMetrics.totalGuardedCount)
        assertEquals(HomePhrase.AUTO_ACTIONS_UNAVAILABLE.text(), result.breakdownSemanticSummary(BreakdownTab.AutoActions))
        assertTrue(result.barSemanticSummary.contains(HomePhrase.UNAVAILABLE.text()))
        assertEquals("—", result.heroMetrics.autoActionPeak)
        assertTrue(result.autoActionSlices.isEmpty())
        assertTrue(result.barColumns.all { it.autoActionCount == 0 && it.totalCount == 0 })
        val intercepted = actionsOnly(listOf(action.copy(outcome = ActionLog.OUTCOME_INTERCEPTED)))
        assertTrue(intercepted.isEmpty)
        assertEquals(0, intercepted.heroMetrics.autoActionCount)
        assertEquals(0, intercepted.heroMetrics.totalGuardedCount)
    }

    @Test
    fun comparisonCoverageAndInclusiveDatesFollowEachRange() {
        val request = UsageReviewRow(1, "a", "A", emptyList(), 5, dayStart, 1, 1200000)
        val block = SelfControlAttemptEvent(1, "app:a", SelfControlAttempt.KIND_APP_BLOCKER,
            "a", "A", dayStart, 10800000)
        val spans = mapOf(
            DigitalSelfDisciplineReviewPolicy.Range.Today to ("08-12" to "08-11"),
            DigitalSelfDisciplineReviewPolicy.Range.SevenDays to ("08-06 ~ 08-12" to "07-30 ~ 08-05"),
            DigitalSelfDisciplineReviewPolicy.Range.ThirtyDays to ("07-14 ~ 08-12" to "06-14 ~ 07-13"),
        )
        for ((range, dates) in spans) {
            val before = DigitalSelfDisciplineReviewPolicy.rangeBounds(range, today, zone).startAt - 1
            val metrics = HomeDashboardPolicy.summarize(
                range, today, zone,
                listOf(request, request.copy(id = 2, requestGapMs = null), request.copy(id = 3, requestedAt = before)),
                listOf(block, block.copy(id = 2), block.copy(id = 3, intervalMs = null),
                    block.copy(id = 4, occurredAt = before)),
                emptyList(), emptyList(), emptyList(), dayStart,
            ).heroMetrics
            assertEquals(1, metrics.usageGapValidSamples)
            assertEquals(2, metrics.usageGapTotalRecords)
            assertEquals(2, metrics.interceptValidSamples)
            assertEquals(3, metrics.interceptTotalRecords)
            assertEquals(dates.first, metrics.currentPeriodRangeText)
            assertEquals(dates.second, metrics.previousPeriodRangeText)
        }
    }

    @Test
    fun periodBoundariesCoverLocalDaysIncludingClockChangesExactlyOnce() {
        val zone = ZoneId.of("America/New_York")
        for (day in listOf(LocalDate.of(2026, 3, 8), LocalDate.of(2026, 11, 1))) {
            for (range in DigitalSelfDisciplineReviewPolicy.Range.entries) {
                val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(range, day, zone)
                val columns = HomeDashboardPolicy.periods(bounds)
                assertEquals(bounds.startAt, columns.first().startAt)
                assertEquals(bounds.endAt, columns.last().endAt)
                columns.zipWithNext().forEach { (a, b) -> assertEquals(a.endAt, b.startAt) }
                assertTrue(columns.all { it.startAt < it.endAt })
            }
        }
    }

    @Test
    fun appAndRuleKeepSeparateLabelsAndCancellationCountsOnce() {
        val app = UsageReviewRow(1, "example", "Chat", emptyList(), 5, dayStart + 1, 1, null)
        val rule = app.copy(id = 2, targetKey = "rule:1:example:3", appName = "Chat · Feed")
        val cancel = SelfControlAttemptEvent(1, "cancel:rule", SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
            rule.targetKey, rule.appName, dayStart + 2, null)
        val result = HomeDashboardPolicy.summarize(
            DigitalSelfDisciplineReviewPolicy.Range.Today, today, zone, listOf(app, rule), listOf(cancel),
            emptyList(), emptyList(), null, dayStart + 3,
        )
        assertEquals(setOf("Chat", "Chat · Feed"), result.topAppSlices.map { it.label }.toSet())
        assertEquals(2, result.heroMetrics.requestCount)
        assertEquals(1, result.heroMetrics.resistedCount)
        assertEquals(0, result.heroMetrics.interceptCount)
    }

    @Test
    fun interceptResolverReceivesPackageWithoutKindPrefixAndHidesUnknownRuleIds() {
        val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val app = SelfControlAttemptEvent(1, "app", SelfControlAttempt.KIND_APP_BLOCKER, "example.app", "", start, null)
        val url = app.copy(id = 2, eventKind = SelfControlAttempt.KIND_URL_INTERCEPT, subjectId = "42", subjectLabel = "42")
        val snapshot = HomeDashboardPolicy.summarize(
            DigitalSelfDisciplineReviewPolicy.Range.Today, today, zone, emptyList(), listOf(app, url),
            emptyList(), emptyList(), emptyList(), start + 10,
            appNameResolver = { if (it == "example.app") "Example" else null },
        )
        val labels = snapshot.interceptTargetSlices.map { it.label }
        assertTrue("Example" in labels)
        assertTrue(labels.none { it.contains("42") })
    }

    @Test
    fun heroUsesAggregateDurationForLongGrants() {
        val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val record = UsageGuardRecord(
            appId = "sample", appName = "Sample", tagNames = emptyList(), reasonText = "",
            requestedDurationMinutes = 91, requestedAt = start, grantedAt = start,
            expiresAt = start + 91 * 60_000L, endedAt = start + 90 * 60_000L + 30_000L,
        )
        val snapshot = HomeDashboardPolicy.summarize(
            range = DigitalSelfDisciplineReviewPolicy.Range.Today,
            today = today,
            zoneId = zone,
            currentUsageRows = emptyList(),
            currentInterceptEvents = emptyList(),
            previousUsageRows = emptyList(),
            previousInterceptEvents = emptyList(),
            currentUsageRecords = listOf(record),
            nowEpochMs = record.expiresAt,
        )
        assertEquals("1小时 30分", snapshot.heroMetrics.totalUsedDurationText)
    }
}
