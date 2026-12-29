package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.FocusSession
import io.github.wskeei.swipegap.data.FocusSessionLog
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.data.RuleLifecycleEvent
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.SleepEstimateDay
import io.github.wskeei.swipegap.data.SleepEstimateSource
import io.github.wskeei.swipegap.data.AppBlockerUsageLog
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.data.UsageReviewRow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/** Rolling calendar periods compared with the immediately preceding equal number of days. */
object WeeklyReportPolicy {

    enum class MetricKind {
        FOCUS_DURATION,
        VOLUNTARY_WINS,
        RAPID_REOPENS,
        REQUEST_INTERVAL,
        INTERCEPT_COUNT,
        SLEEP_AVERAGE,
    }

    enum class RawEventCategory {
        ALL,
        FOCUS,
        USAGE_REQUEST,
        ALLOWED_USAGE,
        INTERCEPTION,
        VOLUNTARY_WIN,
        RULE_TOGGLE,
    }

    data class MetricTrendCard(
        val kind: MetricKind,
        val currentValue: Long?,
        val previousValue: Long?,
        val delta: Long?,
        val secondaryCount: Int = 0,
        val higherIsCalmer: Boolean = true,
        val dailySparkline: List<Long?>,
    )

    data class DailyRhythmBar(
        val date: LocalDate,
        val focusMinutes: Int,
        val requestCount: Int,
        val interceptCount: Int,
        val voluntaryWinCount: Int,
        val rapidReopenCount: Int,
        val sleepMinutes: Int?,
        val medianGapMs: Long?,
    ) {
        val totalEvents: Int get() = requestCount + interceptCount + voluntaryWinCount
    }

    data class RawReportEvent(
        val id: String,
        val category: RawEventCategory,
        val occurredAt: Long,
        val title: String,
        val targetKey: String? = null,
        val durationMs: Long? = null,
        val gapMs: Long? = null,
        val actionCode: Int? = null,
    )

    data class WeeklyReportSnapshot(
        val range: DigitalSelfDisciplineReviewPolicy.Range,
        val periodOffset: Int,
        val startDate: LocalDate,
        val endDate: LocalDate,
        val previousStartDate: LocalDate,
        val previousEndDate: LocalDate,
        val isInProgress: Boolean,
        val totalFocusMs: Long,
        val previousFocusMs: Long,
        val focusSessionCount: Int,
        val totalRequests: Int,
        val previousRequests: Int,
        val totalIntercepts: Int,
        val previousIntercepts: Int,
        val totalVoluntaryWins: Int,
        val previousVoluntaryWins: Int,
        val totalSavedMs: Long,
        val rapidReopenCount: Int,
        val previousRapidReopenCount: Int,
        val dominantReopenPeriod: ReopenHabitPolicy.DayPeriod?,
        val dominantReopenPeriodCount: Int,
        val medianRequestGapMs: Long?,
        val previousMedianRequestGapMs: Long?,
        val longestCalmGapMs: Long?,
        val averageSleepMinutes: Long?,
        val previousAverageSleepMinutes: Long?,
        val trackedSleepNights: Int,
        val peakHourWindow: AttentionTimelinePolicy.PeakInterruptionWindow?,
        val topLoopApp: ReopenHabitPolicy.AppReopenHabit?,
        val topDisabledRule: RuleEffectivenessPolicy.RuleReviewSummary?,
        val metricCards: List<MetricTrendCard>,
        val dailyBars: List<DailyRhythmBar>,
        val rawEvents: List<RawReportEvent>,
    ) {
        val isEmpty: Boolean
            get() = totalFocusMs == 0L && totalRequests == 0 && totalIntercepts == 0 &&
                totalVoluntaryWins == 0 && trackedSleepNights == 0 && rawEvents.isEmpty()
    }

    fun periodBounds(
        range: DigitalSelfDisciplineReviewPolicy.Range,
        today: LocalDate,
        periodOffset: Int,
        zoneId: ZoneId,
    ) = DigitalSelfDisciplineReviewPolicy.rangeBounds(
        range, today.minusDays(periodOffset.coerceAtLeast(0) * range.days), zoneId,
    )

    fun buildReport(
        today: LocalDate,
        periodOffset: Int = 0,
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowEpochMs: Long = System.currentTimeMillis(),
        usageRecords: List<UsageGuardRecord>,
        attemptEvents: List<SelfControlAttemptEvent>,
        focusSessionLogs: List<FocusSessionLog>,
        range: DigitalSelfDisciplineReviewPolicy.Range = DigitalSelfDisciplineReviewPolicy.Range.SevenDays,
        activeFocusSession: FocusSession? = null,
        positiveEvents: List<PositiveReinforcementEvent> = emptyList(),
        lifecycleEvents: List<RuleLifecycleEvent> = emptyList(),
        sleepDays: List<SleepEstimateDay> = emptyList(),
        ruleCatalog: RuleEffectivenessPolicy.RuleReviewCatalog? = null,
        appNameResolver: (String) -> String? = { null },
        defaultFocusLabel: String = "专注",
        blockerUsageLogs: List<AppBlockerUsageLog> = emptyList(),
    ): WeeklyReportSnapshot {
        val normalizedOffset = periodOffset.coerceAtLeast(0)
        val bounds = periodBounds(range, today, normalizedOffset, zoneId)
        val startDate = bounds.startDate
        val endDate = bounds.endDateExclusive.minusDays(1)
        val prevStartDate = bounds.previousStartDate
        val prevEndDate = bounds.previousEndDateExclusive.minusDays(1)
        val startAt = bounds.startAt
        val endAt = bounds.endAt
        val prevStartAt = bounds.previousStartAt
        val prevEndAt = bounds.previousEndAt

        val curUsage = usageRecords.filter { it.requestedAt in startAt until endAt }
        val prevUsage = usageRecords.filter { it.requestedAt in prevStartAt until prevEndAt }
        val curAttempts = attemptEvents.filter { it.occurredAt in startAt until endAt }
        val prevAttempts = attemptEvents.filter { it.occurredAt in prevStartAt until prevEndAt }
        val curPositive = positiveEvents.filter { it.occurredAt in startAt until endAt }
        val prevPositive = positiveEvents.filter { it.occurredAt in prevStartAt until prevEndAt }
        val curLifecycle = lifecycleEvents.filter { it.occurredAt in startAt until endAt }

        val curIntercepts = curAttempts.filter { SelfControlAttempt.isInterceptKind(it.eventKind) }
        val prevIntercepts = prevAttempts.filter { SelfControlAttempt.isInterceptKind(it.eventKind) }
        val curCancels = curAttempts.filter { it.eventKind == SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED }
        val prevCancels = prevAttempts.filter { it.eventKind == SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED }

        val earlyUsage = usageRecords.filter {
            it.endReason == UsageGuardRecord.END_REASON_USER_TERMINATED && it.endedAt >= it.grantedAt && it.endedAt < it.expiresAt
        }
        val curEarlyUsage = earlyUsage.filter { it.endedAt in startAt until endAt }
        val prevEarlyUsage = earlyUsage.filter { it.endedAt in prevStartAt until prevEndAt }
        val curEarlyExits = curEarlyUsage.size +
            curPositive.count { it.eventType == PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END }
        val prevEarlyExits = prevEarlyUsage.size +
            prevPositive.count { it.eventType == PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END }

        val curVoluntaryWins = curCancels.size + curEarlyExits
        val prevVoluntaryWins = prevCancels.size + prevEarlyExits
        // The usage record is authoritative, including sessions completed before reinforcement existed.
        val usageEarlyExitTypes = setOf(
            PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT,
            PositiveReinforcementEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT,
        )
        val totalSavedMs = curEarlyUsage.sumOf { (it.expiresAt - it.endedAt).coerceAtLeast(0L) } +
            curPositive.filter { it.eventType !in usageEarlyExitTypes }.sumOf { it.savedDurationMs }

        // Focus totals (with per-day breakdown)
        val curFocusSpans = AttentionTimelinePolicy.collectFocusSpans(
            dayStart = startAt,
            dayEnd = endAt,
            effectiveNow = min(nowEpochMs, endAt),
            focusSessionLogs = focusSessionLogs,
            activeFocusSession = activeFocusSession,
            positiveEvents = positiveEvents,
            defaultFocusLabel = defaultFocusLabel,
        )
        val prevFocusSpans = AttentionTimelinePolicy.collectFocusSpans(
            dayStart = prevStartAt,
            dayEnd = prevEndAt,
            effectiveNow = prevEndAt,
            focusSessionLogs = focusSessionLogs,
            activeFocusSession = activeFocusSession,
            positiveEvents = positiveEvents,
            defaultFocusLabel = defaultFocusLabel,
        )
        val totalFocusMs = AttentionTimelinePolicy.mergeIntervals(curFocusSpans.map { it.startAt to it.endAt })
            .sumOf { (s, e) -> (e - s).coerceAtLeast(0L) }
        val previousFocusMs = AttentionTimelinePolicy.mergeIntervals(prevFocusSpans.map { it.startAt to it.endAt })
            .sumOf { (s, e) -> (e - s).coerceAtLeast(0L) }

        // Reopen habits
        val curReviewRows = curUsage.map { it.toReviewRow() }
        val prevReviewRows = prevUsage.map { it.toReviewRow() }
        val habit = ReopenHabitPolicy.analyze(
            rangeDays = range.days,
            currentUsageRows = curReviewRows,
            currentAttemptEvents = curAttempts,
            previousUsageRows = prevReviewRows,
            zoneId = zoneId,
            appNameResolver = appNameResolver,
        )

        val curGaps = curUsage.mapNotNull { it.requestGapMs?.takeIf { g -> g >= 0L } }.sorted()
        val prevGaps = prevUsage.mapNotNull { it.requestGapMs?.takeIf { g -> g >= 0L } }.sorted()
        val medianGapMs = medianOfSorted(curGaps)
        val prevMedianGapMs = medianOfSorted(prevGaps)
        val longestCalmGapMs = listOfNotNull(
            curGaps.maxOrNull(),
            curIntercepts.mapNotNull { it.intervalMs?.takeIf { g -> g >= 0L } }.maxOrNull(),
        ).maxOrNull()

        // Sleep averages
        val sleepByDate = sleepDays.associateBy { it.wakeDate }
        val curSleepMinutes = (0L until range.days).mapNotNull { offset ->
            sleepByDate[startDate.plusDays(offset)]
                ?.takeIf { it.source != SleepEstimateSource.MISSING }
                ?.durationMinutes?.takeIf { it > 0L }
        }
        val prevSleepMinutes = (0L until range.days).mapNotNull { offset ->
            sleepByDate[prevStartDate.plusDays(offset)]
                ?.takeIf { it.source != SleepEstimateSource.MISSING }
                ?.durationMinutes?.takeIf { it > 0L }
        }
        val avgSleepMin = curSleepMinutes.takeIf { it.isNotEmpty() }?.let { it.average().roundToLong() }
        val prevAvgSleepMin = prevSleepMinutes.takeIf { it.isNotEmpty() }?.let { it.average().roundToLong() }

        // Daily bars
        val dailyBars = (0L until range.days).map { offset ->
            val day = startDate.plusDays(offset)
            val dStart = day.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val dEnd = day.plusDays(1L).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val dayFocusSpans = AttentionTimelinePolicy.collectFocusSpans(
                dayStart = dStart,
                dayEnd = dEnd,
                effectiveNow = min(nowEpochMs, dEnd),
                focusSessionLogs = focusSessionLogs,
                activeFocusSession = activeFocusSession,
                positiveEvents = positiveEvents,
                defaultFocusLabel = defaultFocusLabel,
            )
            val dayFocusMin = (
                AttentionTimelinePolicy.mergeIntervals(dayFocusSpans.map { it.startAt to it.endAt })
                    .sumOf { (s, e) -> (e - s).coerceAtLeast(0L) } / 60_000L
                ).toInt()
            val dayUsage = curUsage.filter { it.requestedAt in dStart until dEnd }
            val dayInt = curIntercepts.count { it.occurredAt in dStart until dEnd }
            val dayCan = curCancels.count { it.occurredAt in dStart until dEnd }
            val dayEarly = curEarlyUsage.count { it.endedAt in dStart until dEnd } +
                curPositive.count {
                    it.eventType == PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END &&
                        it.occurredAt in dStart until dEnd
                }
            val dayRapid = dayUsage.count {
                val g = it.requestGapMs
                g != null && g in 0L..ReopenHabitPolicy.DEFAULT_RAPID_THRESHOLD_MS
            }
            val daySleep = sleepByDate[day]
                ?.takeIf { it.source != SleepEstimateSource.MISSING }
                ?.durationMinutes?.toInt()?.takeIf { it > 0 }
            DailyRhythmBar(
                date = day,
                focusMinutes = dayFocusMin,
                requestCount = dayUsage.size,
                interceptCount = dayInt,
                voluntaryWinCount = dayCan + dayEarly,
                rapidReopenCount = dayRapid,
                sleepMinutes = daySleep,
                medianGapMs = medianOfSorted(
                    dayUsage.mapNotNull { it.requestGapMs?.takeIf { gap -> gap >= 0L } }.sorted(),
                ),
            )
        }

        // Peak 2h interruption window across the selected period
        val interruptionPoints = buildList {
            curUsage.forEach { rec ->
                add(rec.requestedAt to rec.appName.ifBlank { appNameResolver(rec.appId) ?: rec.appId })
            }
            curIntercepts.forEach { ev ->
                add(ev.occurredAt to ev.analyticsLabel(appNameResolver))
            }
        }
        val peakWindow = computePeakWindow(interruptionPoints, zoneId)

        // Metric comparison cards
        val metricCards = buildList {
            add(
                MetricTrendCard(
                    kind = MetricKind.FOCUS_DURATION,
                    currentValue = totalFocusMs / 60_000L,
                    previousValue = previousFocusMs / 60_000L,
                    delta = (totalFocusMs - previousFocusMs) / 60_000L,
                    secondaryCount = curFocusSpans.size,
                    higherIsCalmer = true,
                    dailySparkline = dailyBars.map { it.focusMinutes.toLong() },
                ),
            )
            add(
                MetricTrendCard(
                    kind = MetricKind.VOLUNTARY_WINS,
                    currentValue = curVoluntaryWins.toLong(),
                    previousValue = prevVoluntaryWins.toLong(),
                    delta = (curVoluntaryWins - prevVoluntaryWins).toLong(),
                    secondaryCount = curCancels.size,
                    higherIsCalmer = true,
                    dailySparkline = dailyBars.map { it.voluntaryWinCount.toLong() },
                ),
            )
            add(
                MetricTrendCard(
                    kind = MetricKind.RAPID_REOPENS,
                    currentValue = habit.rapidReRequestCount.toLong(),
                    previousValue = habit.previousRapidReRequestCount?.toLong(),
                    delta = habit.rapidReRequestDelta?.toLong(),
                    secondaryCount = habit.rapidReBlockCount,
                    higherIsCalmer = false,
                    dailySparkline = dailyBars.map { it.rapidReopenCount.toLong() },
                ),
            )
            add(
                MetricTrendCard(
                    kind = MetricKind.REQUEST_INTERVAL,
                    currentValue = medianGapMs,
                    previousValue = prevMedianGapMs,
                    delta = if (medianGapMs != null && prevMedianGapMs != null) medianGapMs - prevMedianGapMs else null,
                    secondaryCount = curGaps.size,
                    higherIsCalmer = true,
                    dailySparkline = dailyBars.map { it.medianGapMs },
                ),
            )
            add(
                MetricTrendCard(
                    kind = MetricKind.INTERCEPT_COUNT,
                    currentValue = curIntercepts.size.toLong(),
                    previousValue = prevIntercepts.size.toLong(),
                    delta = (curIntercepts.size - prevIntercepts.size).toLong(),
                    secondaryCount = curUsage.size,
                    higherIsCalmer = false,
                    dailySparkline = dailyBars.map { it.interceptCount.toLong() },
                ),
            )
            if (avgSleepMin != null || prevAvgSleepMin != null) {
                add(
                    MetricTrendCard(
                        kind = MetricKind.SLEEP_AVERAGE,
                        currentValue = avgSleepMin,
                        previousValue = prevAvgSleepMin,
                        delta = if (avgSleepMin != null && prevAvgSleepMin != null) avgSleepMin - prevAvgSleepMin else null,
                        secondaryCount = curSleepMinutes.size,
                        higherIsCalmer = true,
                        dailySparkline = dailyBars.map { it.sleepMinutes?.toLong() },
                    ),
                )
            }
        }

        // Unified raw events explorer (privacy-safe: no reason text, no raw URLs)
        val rawEvents = buildRawEvents(
            focusSpans = curFocusSpans,
            windows = ManagedUsagePolicy.segments(
                usageRecords, blockerUsageLogs, startAt, endAt, nowEpochMs, appNameResolver,
            ).filter { it.targets.isNotEmpty() },
            usageRecords = curUsage,
            earlyUsageRecords = curEarlyUsage,
            intercepts = curIntercepts,
            cancels = curCancels,
            positiveEvents = curPositive,
            lifecycleEvents = curLifecycle,
            appNameResolver = appNameResolver,
        )

        return WeeklyReportSnapshot(
            range = range,
            periodOffset = normalizedOffset,
            startDate = startDate,
            endDate = endDate,
            previousStartDate = prevStartDate,
            previousEndDate = prevEndDate,
            isInProgress = normalizedOffset == 0,
            totalFocusMs = totalFocusMs,
            previousFocusMs = previousFocusMs,
            focusSessionCount = curFocusSpans.count { it.focusEvidence != AttentionTimelinePolicy.FocusEvidence.ENTRY_ONLY },
            totalRequests = curUsage.size,
            previousRequests = prevUsage.size,
            totalIntercepts = curIntercepts.size,
            previousIntercepts = prevIntercepts.size,
            totalVoluntaryWins = curVoluntaryWins,
            previousVoluntaryWins = prevVoluntaryWins,
            totalSavedMs = totalSavedMs,
            rapidReopenCount = habit.rapidReRequestCount,
            previousRapidReopenCount = habit.previousRapidReRequestCount ?: 0,
            dominantReopenPeriod = habit.dominantPeriod?.period,
            dominantReopenPeriodCount = habit.dominantPeriod?.count ?: 0,
            medianRequestGapMs = medianGapMs,
            previousMedianRequestGapMs = prevMedianGapMs,
            longestCalmGapMs = longestCalmGapMs,
            averageSleepMinutes = avgSleepMin,
            previousAverageSleepMinutes = prevAvgSleepMin,
            trackedSleepNights = curSleepMinutes.size,
            peakHourWindow = peakWindow,
            topLoopApp = habit.appLoops.firstOrNull(),
            topDisabledRule = ruleCatalog?.frequentlyDisabledRules?.firstOrNull(),
            metricCards = if (normalizedOffset == 0) metricCards.map { card ->
                when (card.kind) {
                    MetricKind.SLEEP_AVERAGE, MetricKind.REQUEST_INTERVAL -> card
                    else -> card.copy(delta = null)
                }
            } else metricCards,
            dailyBars = dailyBars,
            rawEvents = rawEvents,
        )
    }

    private fun computePeakWindow(
        points: List<Pair<Long, String>>,
        zoneId: ZoneId,
    ): AttentionTimelinePolicy.PeakInterruptionWindow? {
        if (points.isEmpty()) return null
        val byHour = Array(24) { mutableListOf<String>() }
        points.forEach { (ts, label) ->
            val h = Instant.ofEpochMilli(ts).atZone(zoneId).hour.coerceIn(0, 23)
            byHour[h].add(label)
        }
        var bestStart = -1
        var bestCount = 0
        for (h in 0..22) {
            val count = byHour[h].size + byHour[h + 1].size
            if (count > bestCount) {
                bestCount = count
                bestStart = h
            }
        }
        if (bestStart < 0 || bestCount == 0) return null
        val labels = byHour[bestStart] + byHour[bestStart + 1]
        val top = labels.groupingBy { it }.eachCount().maxWithOrNull(
            compareBy<Map.Entry<String, Int>> { it.value }.thenByDescending { it.key },
        )
        return AttentionTimelinePolicy.PeakInterruptionWindow(
            startHour = bestStart,
            endHourExclusive = bestStart + 2,
            interruptionCount = bestCount,
            topTargetLabel = top?.key,
            topTargetCount = top?.value ?: 0,
        )
    }

    private fun buildRawEvents(
        focusSpans: List<AttentionTimelinePolicy.TimelineEntry>,
        windows: List<ManagedUsagePolicy.Segment>,
        usageRecords: List<UsageGuardRecord>,
        earlyUsageRecords: List<UsageGuardRecord>,
        intercepts: List<SelfControlAttemptEvent>,
        cancels: List<SelfControlAttemptEvent>,
        positiveEvents: List<PositiveReinforcementEvent>,
        lifecycleEvents: List<RuleLifecycleEvent>,
        appNameResolver: (String) -> String?,
    ): List<RawReportEvent> {
        val list = mutableListOf<RawReportEvent>()
        windows.forEach { span ->
            list.add(
                RawReportEvent(
                    id = "window_${span.id}",
                    category = RawEventCategory.ALLOWED_USAGE,
                    occurredAt = span.start,
                    title = span.targets.map { it.label }.distinct().joinToString(" · "),
                    targetKey = span.targets.joinToString("|") { it.key },
                    durationMs = span.end - span.start,
                ),
            )
        }
        focusSpans.forEach { span ->
            list.add(
                RawReportEvent(
                    id = span.id,
                    category = RawEventCategory.FOCUS,
                    occurredAt = span.startAt,
                    title = span.title,
                    targetKey = span.targetKey,
                    durationMs = span.durationMs.takeUnless { span.focusEvidence == AttentionTimelinePolicy.FocusEvidence.ENTRY_ONLY },
                ),
            )
        }
        usageRecords.forEach { rec ->
            val label = rec.appName.ifBlank { appNameResolver(rec.appId) ?: rec.appId }
            list.add(
                RawReportEvent(
                    id = "raw_req_${rec.id}",
                    category = RawEventCategory.USAGE_REQUEST,
                    occurredAt = rec.requestedAt,
                    title = label,
                    targetKey = rec.effectiveTargetKey,
                    durationMs = rec.requestedDurationMinutes * 60_000L,
                    gapMs = rec.requestGapMs,
                    actionCode = rec.endReason,
                ),
            )
        }
        earlyUsageRecords.forEach { rec ->
            val label = rec.appName.ifBlank { appNameResolver(rec.appId) ?: rec.appId }
            list.add(
                RawReportEvent(
                    id = "raw_early_${rec.id}",
                    category = RawEventCategory.VOLUNTARY_WIN,
                    occurredAt = rec.endedAt,
                    title = label,
                    targetKey = rec.effectiveTargetKey,
                    durationMs = (rec.expiresAt - rec.endedAt).coerceAtLeast(0L),
                    actionCode = if (rec.isRuleTarget) PositiveReinforcementEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT
                        else PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT,
                ),
            )
        }
        intercepts.forEach { ev ->
            list.add(
                RawReportEvent(
                    id = "raw_int_${ev.id}",
                    category = RawEventCategory.INTERCEPTION,
                    occurredAt = ev.occurredAt,
                    title = ev.analyticsLabel(appNameResolver),
                    targetKey = DigitalSelfDisciplineReviewPolicy.targetKey(ev),
                    gapMs = ev.intervalMs,
                    actionCode = ev.eventKind,
                ),
            )
        }
        cancels.forEach { ev ->
            list.add(
                RawReportEvent(
                    id = "raw_can_${ev.id}",
                    category = RawEventCategory.VOLUNTARY_WIN,
                    occurredAt = ev.occurredAt,
                    title = ev.analyticsLabel(appNameResolver),
                    targetKey = ev.subjectId,
                    actionCode = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
                ),
            )
        }
        positiveEvents
            .filter { it.eventType == PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END }
            .forEach { ev ->
                list.add(
                    RawReportEvent(
                        id = "raw_pos_${ev.id}",
                        category = RawEventCategory.VOLUNTARY_WIN,
                        occurredAt = ev.occurredAt,
                        title = ev.targetLabel.displayName() ?: appNameResolver(ev.targetKey)?.displayName() ?: ev.targetKey.displayName() ?: "—",
                        targetKey = ev.targetKey,
                        durationMs = ev.savedDurationMs,
                        actionCode = ev.eventType,
                    ),
                )
            }
        lifecycleEvents.forEach { ev ->
            list.add(
                RawReportEvent(
                    id = "raw_life_${ev.id}",
                    category = RawEventCategory.RULE_TOGGLE,
                    occurredAt = ev.occurredAt,
                    title = ev.ruleLabel,
                    targetKey = ev.ruleKey,
                    actionCode = ev.action,
                ),
            )
        }
        return list.sortedByDescending { it.occurredAt }.take(200)
    }

    private fun UsageGuardRecord.toReviewRow(): UsageReviewRow = UsageReviewRow(
        id = id,
        appId = appId,
        appName = appName,
        tagNames = tagNames,
        requestedDurationMinutes = requestedDurationMinutes,
        requestedAt = requestedAt,
        endReason = endReason,
        requestGapMs = requestGapMs,
        targetKey = targetKey,
    )

    private fun medianOfSorted(sorted: List<Long>): Long? {
        if (sorted.isEmpty()) return null
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else sorted[mid - 1] + (sorted[mid] - sorted[mid - 1]) / 2L
    }
}
