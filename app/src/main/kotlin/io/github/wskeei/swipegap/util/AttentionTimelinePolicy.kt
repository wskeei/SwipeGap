package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.AppBlockerUsageLog
import io.github.wskeei.swipegap.data.FocusSession
import io.github.wskeei.swipegap.data.FocusSessionLog
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.SleepEstimateDay
import io.github.wskeei.swipegap.data.SleepEstimateSource
import io.github.wskeei.swipegap.data.UsageGuardRecord
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

/**
 * Pure aggregation policy answering "When is my attention most easily interrupted?"
 *
 * Combines Sleep estimates, Focus sessions, Usage Guard grants, App Blocker allowed-window
 * usage, Interception bursts, and Voluntary exits/resists into a unified chronological
 * 24-hour timeline and hourly rhythm profile.
 */
object AttentionTimelinePolicy {

    const val STRIP_DAYS = 7

    fun visibleDate(selected: LocalDate?, today: LocalDate): LocalDate =
        selected?.takeIf { it in today.minusDays(STRIP_DAYS - 1L)..today } ?: today

    enum class TimelineKind {
        WAKE_UP,
        BEDTIME,
        FOCUS,
        USAGE_SESSION,
        INTERCEPTION,
        VOLUNTARY_RESIST,
        EARLY_EXIT,
    }

    data class TimelineEntry(
        val id: String,
        val kind: TimelineKind,
        val startAt: Long,
        val endAt: Long,
        val title: String,
        val targetKey: String? = null,
        val count: Int = 1,
        val durationMs: Long = (endAt - startAt).coerceAtLeast(0L),
        val savedDurationMs: Long = 0L,
        val endedEarly: Boolean = false,
        val isActiveNow: Boolean = false,
        val blockerUsage: Boolean = false,
        val eventKind: Int? = null,
        val appId: String = "",
        val selectorKey: String = "",
        val requestedMinutes: Int = 0,
    )

    data class HourBucket(
        val hour: Int,
        val focusMinutes: Int,
        val usageMinutes: Int,
        val interruptionCount: Int,
        val resistCount: Int,
    ) {
        val totalActivityScore: Int get() = interruptionCount * 3 + usageMinutes + focusMinutes + resistCount
    }

    data class PeakInterruptionWindow(
        val startHour: Int,
        val endHourExclusive: Int,
        val interruptionCount: Int,
        val topTargetLabel: String?,
        val topTargetCount: Int,
    )

    data class DayStripSummary(
        val date: LocalDate,
        val interruptionCount: Int,
        val focusMinutes: Int,
        val voluntaryWinCount: Int,
        val hasAnyActivity: Boolean,
    )

    data class DailyTimelineSnapshot(
        val date: LocalDate,
        val zoneId: ZoneId,
        val dayStartAt: Long,
        val dayEndAt: Long,
        val entries: List<TimelineEntry>,
        val hourlyProfile: List<HourBucket>,
        val peakWindow: PeakInterruptionWindow?,
        val totalFocusMs: Long,
        val totalUsageMs: Long,
        val totalInterruptions: Int,
        val totalVoluntaryWins: Int,
        val wakeTimeAt: Long?,
        val bedtimeAt: Long?,
        val sleepDurationMs: Long?,
    ) {
        val isEmpty: Boolean get() = entries.isEmpty()
    }

    private const val INTERCEPT_CLUSTER_WINDOW_MS = 2L * 60_000L

    fun buildDailyTimeline(
        date: LocalDate,
        zoneId: ZoneId,
        nowEpochMs: Long,
        usageRecords: List<UsageGuardRecord>,
        attemptEvents: List<SelfControlAttemptEvent>,
        focusSessionLogs: List<FocusSessionLog>,
        activeFocusSession: FocusSession? = null,
        positiveEvents: List<PositiveReinforcementEvent> = emptyList(),
        appBlockerUsageLogs: List<AppBlockerUsageLog> = emptyList(),
        sleepDay: SleepEstimateDay? = null,
        nextSleepDay: SleepEstimateDay? = null,
        appNameResolver: (String) -> String? = { null },
        defaultFocusLabel: String = "专注",
    ): DailyTimelineSnapshot {
        val dayStart = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val dayEnd = date.plusDays(1L).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val effectiveNow = nowEpochMs.coerceAtMost(dayEnd)

        val entries = mutableListOf<TimelineEntry>()
        val focusIntervals = mutableListOf<Pair<Long, Long>>()
        val usageIntervals = mutableListOf<Pair<Long, Long>>()
        val interruptionPoints = mutableListOf<Pair<Long, String>>()
        val resistPoints = mutableListOf<Long>()

        // 1. Sleep & Wake markers
        var wakeTimeAt: Long? = null
        var bedtimeAt: Long? = null
        var sleepDurationMs: Long? = null
        if (sleepDay != null && sleepDay.source != SleepEstimateSource.MISSING) {
            val wakeMs = sleepDay.wakeTime?.toEpochMilli()
            if (wakeMs != null && wakeMs in dayStart until dayEnd) {
                wakeTimeAt = wakeMs
                sleepDurationMs = sleepDay.durationMinutes?.takeIf { it > 0L }?.times(60_000L)
                entries.add(
                    TimelineEntry(
                        id = "wake_${date}_$wakeMs",
                        kind = TimelineKind.WAKE_UP,
                        startAt = wakeMs,
                        endAt = wakeMs,
                        title = "",
                        durationMs = sleepDurationMs ?: 0L,
                    ),
                )
            }
        }
        // Bedtime occurring on this evening (either stored on nextSleepDay or on sleepDay if bedtime >= dayStart)
        val eveningBedMs = listOfNotNull(
            nextSleepDay?.takeIf { it.source != SleepEstimateSource.MISSING }?.bedtime?.toEpochMilli(),
            sleepDay?.takeIf { it.source != SleepEstimateSource.MISSING }?.bedtime?.toEpochMilli(),
        ).firstOrNull { it in dayStart until dayEnd }
        if (eveningBedMs != null) {
            bedtimeAt = eveningBedMs
            entries.add(
                TimelineEntry(
                    id = "bed_${date}_$eveningBedMs",
                    kind = TimelineKind.BEDTIME,
                    startAt = eveningBedMs,
                    endAt = eveningBedMs,
                    title = "",
                ),
            )
        }

        // 2. Focus sessions (from FocusSessionLog, plus fallback to live FocusSession & pre-v39 PositiveReinforcementEvent)
        val resolvedFocusLogs = collectFocusSpans(
            dayStart = dayStart,
            dayEnd = dayEnd,
            effectiveNow = effectiveNow,
            focusSessionLogs = focusSessionLogs,
            activeFocusSession = activeFocusSession,
            positiveEvents = positiveEvents,
            defaultFocusLabel = defaultFocusLabel,
        )
        resolvedFocusLogs.forEach { span ->
            focusIntervals.add(span.startAt to span.endAt)
            entries.add(span)
        }

        // 3. Usage Guard granted sessions
        usageRecords.forEach { record ->
            val rawStart = record.grantedAt.takeIf { it > 0L } ?: record.requestedAt
            val rawEnd = when {
                record.endedAt > 0L -> record.endedAt
                record.endReason == UsageGuardRecord.END_REASON_ACTIVE -> min(record.expiresAt, effectiveNow)
                else -> max(rawStart, min(record.expiresAt, rawStart + record.requestedDurationMinutes * 60_000L))
            }.coerceAtLeast(rawStart)
            val label = record.appName.ifBlank { appNameResolver(record.appId) ?: record.appId }
            if (record.requestedAt in dayStart until dayEnd) interruptionPoints.add(record.requestedAt to label)
            val endedEarly = record.endReason == UsageGuardRecord.END_REASON_USER_TERMINATED &&
                record.endedAt in rawStart until record.expiresAt
            val endedEarlyToday = endedEarly && record.endedAt in dayStart until dayEnd
            if (endedEarlyToday) resistPoints.add(record.endedAt)
            if (rawEnd <= dayStart || rawStart >= dayEnd) return@forEach
            val clippedStart = max(rawStart, dayStart)
            val clippedEnd = min(rawEnd, dayEnd)
            val savedMs = if (endedEarlyToday) (record.expiresAt - record.endedAt).coerceAtLeast(0L) else 0L
            usageIntervals.add(clippedStart to clippedEnd)
            entries.add(
                TimelineEntry(
                    id = "usage_${record.id}",
                    kind = TimelineKind.USAGE_SESSION,
                    startAt = clippedStart,
                    endAt = clippedEnd,
                    title = label,
                    targetKey = record.effectiveTargetKey,
                    appId = record.appId,
                    requestedMinutes = record.requestedDurationMinutes,
                    durationMs = (clippedEnd - clippedStart).coerceAtLeast(0L),
                    savedDurationMs = savedMs,
                    endedEarly = endedEarlyToday,
                    isActiveNow = nowEpochMs < dayEnd && record.endReason == UsageGuardRecord.END_REASON_ACTIVE &&
                        record.expiresAt > nowEpochMs,
                ),
            )
        }

        // 4. App Blocker allowed-window usage logs (only spans not already overlapping a usage guard grant for the same app)
        val representedUsage = mutableMapOf<String, MutableList<Pair<Long, Long>>>()
        usageRecords.forEach { record ->
            val start = record.grantedAt.takeIf { it > 0L } ?: record.requestedAt
            val end = if (record.endedAt > 0L) record.endedAt else min(record.expiresAt, effectiveNow)
            if (end > start) representedUsage.getOrPut(record.appId) { mutableListOf() }.add(start to end)
        }
        appBlockerUsageLogs.sortedWith(compareBy<AppBlockerUsageLog> { it.startedAt }.thenBy { it.id }).forEach { log ->
            if (log.endedAt <= dayStart || log.startedAt >= dayEnd || log.durationMs <= 0L) return@forEach
            val clippedStart = max(log.startedAt, dayStart)
            val clippedEnd = min(log.endedAt, dayEnd)
            if (clippedEnd - clippedStart < 15_000L) return@forEach
            val label = log.targetLabel.ifBlank { appNameResolver(log.packageName) ?: log.packageName }
            val existing = representedUsage.getOrPut(log.packageName) { mutableListOf() }
            var cursor = clippedStart
            val uncovered = mutableListOf<Pair<Long, Long>>()
            mergeIntervals(existing).forEach { (start, end) ->
                if (end > cursor && start < clippedEnd) {
                    if (start > cursor) uncovered.add(cursor to min(start, clippedEnd))
                    cursor = max(cursor, end)
                }
            }
            if (cursor < clippedEnd) uncovered.add(cursor to clippedEnd)
            uncovered.forEachIndexed { index, (start, end) ->
                if (end - start < 15_000L) return@forEachIndexed
                usageIntervals.add(start to end)
                existing.add(start to end)
                entries.add(
                    TimelineEntry(
                        id = "blocker_usage_${log.id}_$index",
                        kind = TimelineKind.USAGE_SESSION,
                        startAt = start,
                        endAt = end,
                        title = label,
                        targetKey = log.packageName,
                        appId = log.packageName,
                        blockerUsage = true,
                        durationMs = end - start,
                    ),
                )
            }
        }

        // 5. Interceptions (clustered within 2 minutes per target so rapid retries stay legible)
        val dayAttempts = attemptEvents
            .filter { it.occurredAt in dayStart until dayEnd }
            .sortedWith(compareBy<SelfControlAttemptEvent> { it.occurredAt }.thenBy { it.id })

        val interceptEvents = dayAttempts.filter { SelfControlAttempt.isInterceptKind(it.eventKind) }
        val clusteredIntercepts = clusterIntercepts(interceptEvents, appNameResolver)
        interceptEvents.forEach { ev ->
            interruptionPoints.add(ev.occurredAt to ev.subjectLabel.ifBlank { appNameResolver(ev.subjectId) ?: ev.subjectId })
        }
        entries.addAll(clusteredIntercepts)

        // 6. Voluntary request cancellations (resisted prompts)
        val cancelledEvents = dayAttempts.filter { it.eventKind == SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED }
        val clusteredCancels = clusterCancellations(cancelledEvents, appNameResolver)
        cancelledEvents.forEach { resistPoints.add(it.occurredAt) }
        entries.addAll(clusteredCancels)

        // 7. Standalone App Blocker early-end wins from PositiveReinforcementEvent
        positiveEvents
            .filter {
                it.occurredAt in dayStart until dayEnd &&
                    it.eventType == PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END
            }
            .forEach { event ->
                resistPoints.add(event.occurredAt)
                entries.add(
                    TimelineEntry(
                        id = "pos_early_${event.id}",
                        kind = TimelineKind.EARLY_EXIT,
                        startAt = event.occurredAt,
                        endAt = event.occurredAt,
                        title = event.targetLabel.ifBlank { event.targetKey },
                        targetKey = event.targetKey,
                        savedDurationMs = event.savedDurationMs,
                        endedEarly = true,
                    ),
                )
            }

        val sortedEntries = entries.sortedWith(
            compareBy<TimelineEntry> { it.startAt }
                .thenBy { kindSortOrder(it.kind) }
                .thenBy { it.id },
        )

        val hourly = buildHourlyProfile(
            dayStart = dayStart,
            dayEnd = dayEnd,
            zoneId = zoneId,
            focusIntervals = focusIntervals,
            usageIntervals = usageIntervals,
            interruptionPoints = interruptionPoints,
            resistPoints = resistPoints,
        )

        val peakWindow = computePeakInterruptionWindow(
            dayStart = dayStart,
            zoneId = zoneId,
            interruptionPoints = interruptionPoints,
        )

        return DailyTimelineSnapshot(
            date = date,
            zoneId = zoneId,
            dayStartAt = dayStart,
            dayEndAt = dayEnd,
            entries = sortedEntries,
            hourlyProfile = hourly,
            peakWindow = peakWindow,
            totalFocusMs = mergeIntervalsTotalMs(focusIntervals),
            totalUsageMs = mergeIntervalsTotalMs(usageIntervals),
            totalInterruptions = interruptionPoints.size,
            totalVoluntaryWins = resistPoints.size,
            wakeTimeAt = wakeTimeAt,
            bedtimeAt = bedtimeAt,
            sleepDurationMs = sleepDurationMs,
        )
    }

    fun buildDayStrip(
        endDate: LocalDate,
        days: Int,
        zoneId: ZoneId,
        nowEpochMs: Long,
        usageRecords: List<UsageGuardRecord>,
        attemptEvents: List<SelfControlAttemptEvent>,
        focusSessionLogs: List<FocusSessionLog>,
        activeFocusSession: FocusSession? = null,
        positiveEvents: List<PositiveReinforcementEvent> = emptyList(),
    ): List<DayStripSummary> {
        val count = days.coerceAtLeast(1)
        val startDate = endDate.minusDays((count - 1).toLong())
        return (0 until count).map { offset ->
            val day = startDate.plusDays(offset.toLong())
            val dayStart = day.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val dayEnd = day.plusDays(1L).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val effectiveNow = nowEpochMs.coerceAtMost(dayEnd)

            val dayRequests = usageRecords.count { it.requestedAt in dayStart until dayEnd }
            val dayAttempts = attemptEvents.filter { it.occurredAt in dayStart until dayEnd }
            val dayIntercepts = dayAttempts.count { SelfControlAttempt.isInterceptKind(it.eventKind) }
            val dayCancels = dayAttempts.count { it.eventKind == SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED }
            val dayEarlyExits = usageRecords.count {
                it.endReason == UsageGuardRecord.END_REASON_USER_TERMINATED && it.endedAt in dayStart until dayEnd
            } + positiveEvents.count {
                it.eventType == PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END &&
                    it.occurredAt in dayStart until dayEnd
            }
            val focusSpans = collectFocusSpans(
                dayStart = dayStart,
                dayEnd = dayEnd,
                effectiveNow = effectiveNow,
                focusSessionLogs = focusSessionLogs,
                activeFocusSession = activeFocusSession,
                positiveEvents = positiveEvents,
                defaultFocusLabel = "",
            )
            val focusMs = mergeIntervalsTotalMs(focusSpans.map { it.startAt to it.endAt })
            val interruptions = dayRequests + dayIntercepts
            val wins = dayCancels + dayEarlyExits
            DayStripSummary(
                date = day,
                interruptionCount = interruptions,
                focusMinutes = (focusMs / 60_000L).toInt(),
                voluntaryWinCount = wins,
                hasAnyActivity = interruptions > 0 || focusMs > 0L || wins > 0,
            )
        }
    }

    internal fun collectFocusSpans(
        dayStart: Long,
        dayEnd: Long,
        effectiveNow: Long,
        focusSessionLogs: List<FocusSessionLog>,
        activeFocusSession: FocusSession?,
        positiveEvents: List<PositiveReinforcementEvent>,
        defaultFocusLabel: String,
    ): List<TimelineEntry> {
        val result = mutableListOf<TimelineEntry>()
        val coveredStartAnchors = mutableListOf<Long>()

        focusSessionLogs.forEach { log ->
            val rawEnd = when {
                log.endedAt > 0L -> log.endedAt
                log.endReason == FocusSessionLog.END_ACTIVE -> min(log.plannedEndAt, effectiveNow)
                else -> log.plannedEndAt
            }.coerceAtLeast(log.startedAt)
            if (rawEnd <= dayStart || log.startedAt >= dayEnd) return@forEach
            val clippedStart = max(log.startedAt, dayStart)
            val clippedEnd = min(rawEnd, dayEnd)
            coveredStartAnchors.add(log.startedAt)
            result.add(
                TimelineEntry(
                    id = "focus_log_${log.id}",
                    kind = TimelineKind.FOCUS,
                    startAt = clippedStart,
                    endAt = clippedEnd,
                    title = log.sessionLabel.ifBlank { defaultFocusLabel },
                    targetKey = log.ruleId?.let { "focus_rule:$it" } ?: "focus_mode",
                    durationMs = (clippedEnd - clippedStart).coerceAtLeast(0L),
                    isActiveNow = effectiveNow < dayEnd && log.endReason == FocusSessionLog.END_ACTIVE &&
                        log.plannedEndAt > effectiveNow,
                ),
            )
        }

        // Active FocusSession fallback if not yet logged
        if (activeFocusSession != null && activeFocusSession.isActive && activeFocusSession.startTime > 0L) {
            val alreadyCovered = coveredStartAnchors.any { kotlin.math.abs(it - activeFocusSession.startTime) < 15_000L }
            if (!alreadyCovered) {
                val rawEnd = min(activeFocusSession.endTime, effectiveNow).coerceAtLeast(activeFocusSession.startTime)
                if (rawEnd > dayStart && activeFocusSession.startTime < dayEnd) {
                    val clippedStart = max(activeFocusSession.startTime, dayStart)
                    val clippedEnd = min(rawEnd, dayEnd)
                    coveredStartAnchors.add(activeFocusSession.startTime)
                    result.add(
                        TimelineEntry(
                            id = "focus_active_${activeFocusSession.startTime}",
                            kind = TimelineKind.FOCUS,
                            startAt = clippedStart,
                            endAt = clippedEnd,
                            title = defaultFocusLabel,
                            targetKey = activeFocusSession.ruleId?.let { "focus_rule:$it" } ?: "focus_mode",
                            durationMs = (clippedEnd - clippedStart).coerceAtLeast(0L),
                            isActiveNow = effectiveNow < dayEnd && activeFocusSession.endTime > effectiveNow,
                        ),
                    )
                }
            }
        }

        // Pre-v39 historical backfill from PositiveReinforcementEvent focus completions & entries
        val focusPositive = positiveEvents
            .filter {
                it.eventType == PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED ||
                    it.eventType == PositiveReinforcementEvent.TYPE_FOCUS_MODE_ENTERED
            }
            .sortedBy { it.occurredAt }

        focusPositive.filter { it.eventType == PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED }.forEach { ev ->
            val duration = ev.usedDurationMs.takeIf { it > 0L } ?: ev.plannedDurationMs
            if (duration <= 0L) return@forEach
            val rawStart = (ev.occurredAt - duration).coerceAtLeast(0L)
            val alreadyCovered = coveredStartAnchors.any { kotlin.math.abs(it - rawStart) < 120_000L }
            if (alreadyCovered || ev.occurredAt <= dayStart || rawStart >= dayEnd) return@forEach
            val clippedStart = max(rawStart, dayStart)
            val clippedEnd = min(ev.occurredAt, dayEnd)
            coveredStartAnchors.add(rawStart)
            result.add(
                TimelineEntry(
                    id = "focus_pos_comp_${ev.id}",
                    kind = TimelineKind.FOCUS,
                    startAt = clippedStart,
                    endAt = clippedEnd,
                    title = ev.targetLabel.ifBlank { defaultFocusLabel },
                    targetKey = ev.targetKey,
                    durationMs = (clippedEnd - clippedStart).coerceAtLeast(0L),
                ),
            )
        }

        focusPositive.filter { it.eventType == PositiveReinforcementEvent.TYPE_FOCUS_MODE_ENTERED }.forEach { ev ->
            val planned = ev.plannedDurationMs.takeIf { it > 0L } ?: 25L * 60_000L
            val rawStart = ev.occurredAt
            val rawEnd = min(rawStart + planned, effectiveNow)
            val alreadyCovered = coveredStartAnchors.any { kotlin.math.abs(it - rawStart) < 120_000L }
            if (alreadyCovered || rawEnd <= dayStart || rawStart >= dayEnd) return@forEach
            val clippedStart = max(rawStart, dayStart)
            val clippedEnd = min(rawEnd, dayEnd)
            coveredStartAnchors.add(rawStart)
            result.add(
                TimelineEntry(
                    id = "focus_pos_ent_${ev.id}",
                    kind = TimelineKind.FOCUS,
                    startAt = clippedStart,
                    endAt = clippedEnd,
                    title = ev.targetLabel.ifBlank { defaultFocusLabel },
                    targetKey = ev.targetKey,
                    durationMs = (clippedEnd - clippedStart).coerceAtLeast(0L),
                ),
            )
        }

        return result
    }

    private fun clusterIntercepts(
        events: List<SelfControlAttemptEvent>,
        appNameResolver: (String) -> String?,
    ): List<TimelineEntry> {
        if (events.isEmpty()) return emptyList()
        val clusters = mutableListOf<TimelineEntry>()
        for (ev in events) {
            val label = ev.subjectLabel.ifBlank { appNameResolver(ev.subjectId) ?: ev.subjectId }
            val key = DigitalSelfDisciplineReviewPolicy.targetKey(ev)
            val last = clusters.lastOrNull()
            if (last != null &&
                last.targetKey == key &&
                ev.occurredAt - last.endAt <= INTERCEPT_CLUSTER_WINDOW_MS
            ) {
                clusters[clusters.lastIndex] = last.copy(
                    endAt = ev.occurredAt,
                    count = last.count + 1,
                    durationMs = (ev.occurredAt - last.startAt).coerceAtLeast(0L),
                )
            } else {
                clusters.add(
                    TimelineEntry(
                        id = "intercept_${ev.id}",
                        kind = TimelineKind.INTERCEPTION,
                        startAt = ev.occurredAt,
                        endAt = ev.occurredAt,
                        title = label,
                        targetKey = key,
                        selectorKey = if (ev.eventKind == SelfControlAttempt.KIND_SELECTOR_INTERCEPT) ev.eventKey else "",
                        count = 1,
                        eventKind = ev.eventKind,
                        appId = ev.subjectId,
                    ),
                )
            }
        }
        return clusters
    }

    private fun clusterCancellations(
        events: List<SelfControlAttemptEvent>,
        appNameResolver: (String) -> String?,
    ): List<TimelineEntry> {
        if (events.isEmpty()) return emptyList()
        val clusters = mutableListOf<TimelineEntry>()
        for (ev in events) {
            val label = ev.subjectLabel.ifBlank { appNameResolver(ev.subjectId) ?: ev.subjectId }
            val last = clusters.lastOrNull()
            if (last != null &&
                last.targetKey == ev.subjectId &&
                ev.occurredAt - last.endAt <= INTERCEPT_CLUSTER_WINDOW_MS
            ) {
                clusters[clusters.lastIndex] = last.copy(
                    endAt = ev.occurredAt,
                    count = last.count + 1,
                )
            } else {
                clusters.add(
                    TimelineEntry(
                        id = "resist_${ev.id}",
                        kind = TimelineKind.VOLUNTARY_RESIST,
                        startAt = ev.occurredAt,
                        endAt = ev.occurredAt,
                        title = label,
                        targetKey = ev.subjectId,
                        count = 1,
                        eventKind = ev.eventKind,
                        appId = ev.subjectId,
                    ),
                )
            }
        }
        return clusters
    }

    private fun buildHourlyProfile(
        dayStart: Long,
        dayEnd: Long,
        zoneId: ZoneId,
        focusIntervals: List<Pair<Long, Long>>,
        usageIntervals: List<Pair<Long, Long>>,
        interruptionPoints: List<Pair<Long, String>>,
        resistPoints: List<Long>,
    ): List<HourBucket> {
        val interruptionsByHour = IntArray(24)
        interruptionPoints.forEach { (ts, _) ->
            if (ts in dayStart until dayEnd) {
                val h = Instant.ofEpochMilli(ts).atZone(zoneId).hour.coerceIn(0, 23)
                interruptionsByHour[h]++
            }
        }
        val resistsByHour = IntArray(24)
        resistPoints.forEach { ts ->
            if (ts in dayStart until dayEnd) {
                val h = Instant.ofEpochMilli(ts).atZone(zoneId).hour.coerceIn(0, 23)
                resistsByHour[h]++
            }
        }
        val mergedFocus = mergeIntervals(focusIntervals)
        val mergedUsage = mergeIntervals(usageIntervals)
        // Preserve local wall-clock bins across missing/repeated hours, including half-hour DST shifts.
        val focusByHour = LongArray(24)
        val usageByHour = LongArray(24)
        var cursor = dayStart
        while (cursor < dayEnd) {
            val instant = Instant.ofEpochMilli(cursor)
            val local = instant.atZone(zoneId)
            val elapsedInHour = (local.minute * 60L + local.second) * 1_000L + local.nano / 1_000_000L
            val nextHour = cursor + 3_600_000L - elapsedInHour
            val transition = zoneId.rules.nextTransition(instant)?.instant?.toEpochMilli() ?: Long.MAX_VALUE
            val end = minOf(dayEnd, nextHour, transition)
            focusByHour[local.hour] += overlapMs(mergedFocus, cursor, end)
            usageByHour[local.hour] += overlapMs(mergedUsage, cursor, end)
            cursor = end
        }
        return (0 until 24).map { hour ->
            val fMin = (focusByHour[hour] / 60_000L).toInt().coerceIn(0, 60)
            val uMin = (usageByHour[hour] / 60_000L).toInt().coerceIn(0, 60)
            HourBucket(
                hour = hour,
                focusMinutes = fMin,
                usageMinutes = uMin,
                interruptionCount = interruptionsByHour[hour],
                resistCount = resistsByHour[hour],
            )
        }
    }

    private fun computePeakInterruptionWindow(
        dayStart: Long,
        zoneId: ZoneId,
        interruptionPoints: List<Pair<Long, String>>,
    ): PeakInterruptionWindow? {
        if (interruptionPoints.isEmpty()) return null
        val byHour = Array(24) { mutableListOf<String>() }
        interruptionPoints.forEach { (ts, label) ->
            if (ts >= dayStart) {
                val h = Instant.ofEpochMilli(ts).atZone(zoneId).hour.coerceIn(0, 23)
                byHour[h].add(label)
            }
        }
        var bestStart = -1
        var bestCount = 0
        for (start in 0..22) {
            val count = byHour[start].size + byHour[start + 1].size
            if (count > bestCount) {
                bestCount = count
                bestStart = start
            }
        }
        if (bestStart < 0 || bestCount <= 0) return null
        val labels = byHour[bestStart] + byHour[bestStart + 1]
        val topTarget = labels.groupingBy { it }.eachCount().maxWithOrNull(
            compareBy<Map.Entry<String, Int>> { it.value }.thenByDescending { it.key },
        )
        return PeakInterruptionWindow(
            startHour = bestStart,
            endHourExclusive = bestStart + 2,
            interruptionCount = bestCount,
            topTargetLabel = topTarget?.key,
            topTargetCount = topTarget?.value ?: 0,
        )
    }

    internal fun mergeIntervals(intervals: List<Pair<Long, Long>>): List<Pair<Long, Long>> {
        val valid = intervals.filter { it.second > it.first }.sortedBy { it.first }
        if (valid.isEmpty()) return emptyList()
        val merged = mutableListOf(valid.first())
        for (i in 1 until valid.size) {
            val (s, e) = valid[i]
            val last = merged.last()
            if (s <= last.second) {
                merged[merged.lastIndex] = last.first to max(last.second, e)
            } else {
                merged.add(s to e)
            }
        }
        return merged
    }

    private fun mergeIntervalsTotalMs(intervals: List<Pair<Long, Long>>): Long =
        mergeIntervals(intervals).sumOf { (s, e) -> (e - s).coerceAtLeast(0L) }

    private fun overlapMs(merged: List<Pair<Long, Long>>, start: Long, end: Long): Long =
        merged.sumOf { (s, e) -> (min(e, end) - max(s, start)).coerceAtLeast(0L) }

    private fun kindSortOrder(kind: TimelineKind): Int = when (kind) {
        TimelineKind.WAKE_UP -> 0
        TimelineKind.FOCUS -> 1
        TimelineKind.USAGE_SESSION -> 2
        TimelineKind.INTERCEPTION -> 3
        TimelineKind.VOLUNTARY_RESIST -> 4
        TimelineKind.EARLY_EXIT -> 5
        TimelineKind.BEDTIME -> 6
    }
}
