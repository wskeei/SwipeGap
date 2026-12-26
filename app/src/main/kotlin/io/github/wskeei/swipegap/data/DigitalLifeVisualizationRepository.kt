package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.util.AnnualLifeMapPolicy
import io.github.wskeei.swipegap.util.AnnualReportPolicy
import io.github.wskeei.swipegap.util.AttentionRiverPolicy
import io.github.wskeei.swipegap.util.AttentionTimelinePolicy
import io.github.wskeei.swipegap.util.BehaviorFlowPolicy
import io.github.wskeei.swipegap.util.DigitalGardenEngine
import io.github.wskeei.swipegap.util.ReopenHabitPolicy
import io.github.wskeei.swipegap.util.RecordedIntervalBuckets
import io.github.wskeei.swipegap.util.appInfoMapFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Unified local-only repository powering Digital Life Visualization 2.0 (7.1–7.5).
 *
 * Strictly privacy-safe: never reads or forwards usage request reasons, raw URLs, or node text.
 * Honors all existing table retention windows without enlarging collection or retention.
 */
object DigitalLifeVisualizationRepository {

    data class AttentionRiverBundle(
        val date: LocalDate,
        val river: AttentionRiverPolicy.AttentionRiverSnapshot,
        val recentDays: List<AttentionRiverPolicy.RiverDaySummary>,
    )

    private data class RawStreams(
        val usageRecords: List<UsageGuardRecord>,
        val attemptEvents: List<SelfControlAttemptEvent>,
        val focusLogs: List<FocusSessionLog>,
        val activeFocus: FocusSession?,
        val positiveEvents: List<PositiveReinforcementEvent>,
        val blockerLogs: List<AppBlockerUsageLog>,
        val lifecycleEvents: List<RuleLifecycleEvent>,
    )

    private fun <T> Flow<T>.orDefault(default: T): Flow<T> = catch { emit(default) }

    private fun observeRawStreams(
        startAt: Long,
        endAt: Long,
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<RawStreams> {
        val partA = combine(
            DbSet.usageGuardRecordDao.queryOverlappingRange(startAt, endAt),
            DbSet.selfControlAttemptDao.queryByOccurredAtRange(startAt, endAt),
            DbSet.focusSessionLogDao.queryOverlappingRange(startAt, endAt),
            DbSet.focusSessionDao.getSession(),
        ) { usage, attempts, focusLogs, activeFocus ->
            Quad(usage, attempts, focusLogs, activeFocus)
        }
        val partB = combine(
            DbSet.positiveReinforcementDao.queryByOccurredAtRange(startAt, endAt),
            DbSet.appBlockerUsageLogDao.queryByDateRange(startDate.toString(), endDate.toString()),
            DbSet.ruleLifecycleEventDao.queryAllFlow(),
        ) { positive, blocker, lifecycle ->
            Triple(positive, blocker, lifecycle)
        }
        return combine(partA, partB) { a, b ->
            RawStreams(
                usageRecords = a.first,
                attemptEvents = a.second,
                focusLogs = a.third,
                activeFocus = a.fourth,
                positiveEvents = b.first,
                blockerLogs = b.second,
                lifecycleEvents = RuleLifecycleEvent.observedTransitions(b.third),
            )
        }
    }

    private fun sleepForYearsFlow(years: Set<Int>): Flow<List<SleepEstimateDay>> = flow {
        val repo = SleepEstimateRepository(app)
        val combined = years.sorted().flatMap { year ->
            repo.loadYear(year)
        }.distinctBy { it.wakeDate }
        emit(combined)
    }.flowOn(Dispatchers.IO)

    // 7.1 Attention River (multi-day strip + full 24h continuous stream for selected date)
    fun observeAttentionRiver(
        selectedDate: LocalDate,
        today: LocalDate,
        zoneId: ZoneId,
    ): Flow<AttentionRiverBundle> {
        val safeDate = if (selectedDate.isAfter(today)) today else selectedDate
        val stripEnd = maxOf(safeDate, today).coerceAtMost(today)
        val windowStartDate = minOf(safeDate.minusDays(1L), stripEnd.minusDays(13L))
        val windowEndDate = maxOf(safeDate.plusDays(1L), stripEnd)
        val startAt = windowStartDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endAt = windowEndDate.plusDays(1L).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val years = setOf(windowStartDate.year, windowEndDate.year)

        return combine(
            observeRawStreams(startAt, endAt, windowStartDate, windowEndDate),
            sleepForYearsFlow(years),
            appInfoMapFlow.map { it }.orDefault(emptyMap()),
        ) { streams, sleepDays, appInfoMap ->
            val nowMs = System.currentTimeMillis()
            val resolver: (String) -> String? = { id -> appInfoMap[id]?.name }
            val defaultFocusLabel = app.getString(R.string.analytics_timeline_focus_label)
            val sleepLabel = app.getString(R.string.viz2_river_kind_sleep)
            val wakeLabel = app.getString(R.string.viz2_river_kind_wake)
            val preSleepLabel = app.getString(R.string.viz2_river_kind_pre_sleep)

            val riverEvents = buildRiverInputEvents(
                startAt = startAt,
                endAt = endAt,
                nowEpochMs = nowMs,
                streams = streams,
                sleepDays = sleepDays,
                appNameResolver = resolver,
                defaultFocusLabel = defaultFocusLabel,
                sleepLabel = sleepLabel,
                wakeLabel = wakeLabel,
                preSleepLabel = preSleepLabel,
            )

            val dayRiver = AttentionRiverPolicy.buildDayRiver(
                date = safeDate,
                zoneId = zoneId,
                events = riverEvents,
            )
            val recent = AttentionRiverPolicy.buildMultiDaySummaries(
                endDate = today,
                days = 14,
                zoneId = zoneId,
                events = riverEvents,
            )
            AttentionRiverBundle(
                date = safeDate,
                river = dayRiver,
                recentDays = recent,
            )
        }.flowOn(Dispatchers.Default)
    }

    // 7.2 Behavior Flow Sankey
    fun observeBehaviorFlow(
        days: Long,
        today: LocalDate,
        zoneId: ZoneId,
    ): Flow<BehaviorFlowPolicy.BehaviorFlowSnapshot> {
        val safeDays = days.coerceIn(7L, 365L)
        val startDate = today.minusDays(safeDays - 1L)
        val startAt = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endAt = today.plusDays(1L).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val years = setOf(startDate.year, today.year)

        return combine(
            observeRawStreams(startAt, endAt, startDate, today),
            sleepForYearsFlow(years),
            appInfoMapFlow.map { it }.orDefault(emptyMap()),
        ) { streams, sleepDays, appInfoMap ->
            val nowMs = System.currentTimeMillis()
            val resolver: (String) -> String? = { id -> appInfoMap[id]?.name }
            val defaultFocusLabel = app.getString(R.string.analytics_timeline_focus_label)
            val flowEvents = buildFlowEvents(
                startAt = startAt,
                endAt = endAt,
                nowEpochMs = nowMs,
                streams = streams,
                sleepDays = sleepDays,
                appNameResolver = resolver,
                defaultFocusLabel = defaultFocusLabel,
                sleepLabel = app.getString(R.string.viz2_flow_state_sleep),
            )
            BehaviorFlowPolicy.analyze(
                events = flowEvents,
                idleLabel = app.getString(R.string.viz2_flow_state_idle),
                earlyExitLabel = app.getString(R.string.viz2_flow_state_early_exit),
                focusStateLabel = app.getString(R.string.viz2_flow_state_focus),
                sleepStateLabel = app.getString(R.string.viz2_flow_state_sleep),
                consecutiveRequestLabel = app.getString(R.string.viz2_flow_state_consecutive),
            )
        }.flowOn(Dispatchers.Default)
    }

    // 7.3 Annual Digital Life Map
    fun observeAnnualLifeMap(
        year: Int,
        metric: AnnualLifeMapPolicy.LifeMapMetric,
        today: LocalDate,
        zoneId: ZoneId,
    ): Flow<AnnualLifeMapPolicy.AnnualLifeMapSnapshot> {
        val startDate = LocalDate.of(year, 1, 1)
        val endDate = LocalDate.of(year, 12, 31)
        val startAt = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endAt = endDate.plusDays(1L).atStartOfDay(zoneId).toInstant().toEpochMilli()

        return combine(
            observeRawStreams(startAt, endAt, startDate, endDate),
            sleepForYearsFlow(setOf(year)),
        ) { streams, sleepDays ->
            val daily = aggregateDailyLifeMetrics(
                year = year,
                zoneId = zoneId,
                nowEpochMs = System.currentTimeMillis(),
                streams = streams,
                sleepDays = sleepDays,
            )
            AnnualLifeMapPolicy.buildAnnualMap(
                year = year,
                metric = metric,
                dailyMetrics = daily,
                today = today,
            )
        }.flowOn(Dispatchers.Default)
    }

    // 7.5 Annual Report (Digital Life Yearbook)
    fun observeAnnualReport(
        year: Int,
        zoneId: ZoneId,
    ): Flow<AnnualReportPolicy.AnnualReportSnapshot> {
        val startDate = LocalDate.of(year, 1, 1)
        val endDate = LocalDate.of(year, 12, 31)
        val startAt = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endAt = endDate.plusDays(1L).atStartOfDay(zoneId).toInstant().toEpochMilli()

        return combine(
            observeRawStreams(startAt, endAt, startDate, endDate),
            DbSet.positiveReinforcementDao.queryAllFlow(),
            sleepForYearsFlow(setOf(year)),
            appInfoMapFlow.map { it }.orDefault(emptyMap()),
        ) { streams, allPositive, sleepDays, appInfoMap ->
            val nowMs = System.currentTimeMillis()
            val resolver: (String) -> String? = { id -> appInfoMap[id]?.name }
            val defaultFocusLabel = app.getString(R.string.analytics_timeline_focus_label)

            val focusSpans = AttentionTimelinePolicy.collectFocusSpans(
                dayStart = startAt,
                dayEnd = endAt,
                effectiveNow = min(nowMs, endAt),
                focusSessionLogs = streams.focusLogs,
                activeFocusSession = streams.activeFocus,
                positiveEvents = streams.positiveEvents,
                defaultFocusLabel = defaultFocusLabel,
            )
            val logsById = streams.focusLogs.associateBy { "focus_log_${it.id}" }
            val focusInputs = focusSpans.filterNot { it.id.startsWith("focus_pos_ent_") }.map { span ->
                val cat = GardenEvent.classifyFocusCategory(span.title, span.durationMs)
                val species = DigitalGardenEngine.resolveSpecies(
                    focusCategory = cat,
                    isDeepFocus = span.durationMs >= AttentionRiverPolicy.DEEP_FOCUS_THRESHOLD_MS,
                )
                AnnualReportPolicy.FocusSessionInput(
                    id = span.id,
                    startedAt = span.startAt,
                    endedAt = span.endAt,
                    label = span.title,
                    species = species,
                    completed = logsById[span.id]?.let { log ->
                        log.endedAt in startAt until endAt &&
                            (log.endReason == FocusSessionLog.END_COMPLETED ||
                                (log.endReason == FocusSessionLog.END_RULE_ENDED && log.endedAt >= log.plannedEndAt))
                    } ?: span.id.startsWith("focus_pos_comp_"),
                )
            }

            val requestInputs = streams.usageRecords
                .filter { it.requestedAt in startAt until endAt }
                .map { rec ->
                    val label = rec.appName.ifBlank { resolver(rec.appId) ?: rec.appId }
                    AnnualReportPolicy.UsageRequestInput(
                        id = rec.id,
                        targetKey = rec.effectiveTargetKey,
                        appLabel = label,
                        requestedAt = rec.requestedAt,
                        grantedDurationMs = rec.requestedDurationMinutes * 60_000L,
                        requestGapMs = rec.requestGapMs,
                        // Early exits are aggregated independently at their actual end timestamp.
                        endedEarly = false,
                        savedDurationMs = 0L,
                    )
                }

            val usageEarlyExits = streams.usageRecords
                .filter { rec -> rec.endReason == UsageGuardRecord.END_REASON_USER_TERMINATED &&
                    rec.endedAt in rec.grantedAt until rec.expiresAt && rec.endedAt in startAt until endAt }
                .map { rec ->
                    AnnualReportPolicy.EarlyExitInput(
                        targetKey = rec.effectiveTargetKey,
                        appLabel = rec.appName.ifBlank { resolver(rec.appId) ?: rec.appId },
                        occurredAt = rec.endedAt,
                        savedDurationMs = rec.expiresAt - rec.endedAt,
                    )
                }
            val extraEarlyExits = streams.positiveEvents
                .filter {
                    it.eventType == PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END &&
                        it.occurredAt in startAt until endAt
                }
                .map { ev ->
                    AnnualReportPolicy.EarlyExitInput(
                        targetKey = ev.targetKey,
                        appLabel = ev.targetLabel.ifBlank { resolver(ev.targetKey) ?: ev.targetKey },
                        occurredAt = ev.occurredAt,
                        savedDurationMs = ev.savedDurationMs,
                    )
                }

            val interceptTs = streams.attemptEvents
                .filter { SelfControlAttempt.isInterceptKind(it.eventKind) && it.occurredAt in startAt until endAt }
                .map { it.occurredAt }

            val ruleChanges = streams.lifecycleEvents
                .filter { it.occurredAt in startAt until endAt }
                .map { ev ->
                    AnnualReportPolicy.RuleChangeInput(
                        ruleKey = ev.ruleKey,
                        ruleLabel = ev.ruleLabel,
                        action = ev.action,
                        occurredAt = ev.occurredAt,
                    )
                }

            val sleepInputs = sleepDays
                .filter { it.source != SleepEstimateSource.MISSING && (it.durationMinutes ?: 0L) > 0L }
                .map { day ->
                    AnnualReportPolicy.SleepNightInput(
                        wakeDate = day.wakeDate,
                        durationMinutes = day.durationMinutes ?: 0L,
                        bedtimeMinutesOfDay = day.bedtime?.let { normalizedBedtimeMinutes(it, day.zoneId) },
                        wakeMinutesOfDay = day.wakeTime?.let {
                            val z = it.atZone(day.zoneId)
                            z.hour * 60 + z.minute
                        },
                    )
                }

            AnnualReportPolicy.buildReport(
                year = year,
                zoneId = zoneId,
                focusSessions = focusInputs,
                usageRequests = requestInputs,
                extraEarlyExits = usageEarlyExits + extraEarlyExits,
                interceptionTimestamps = interceptTs,
                ruleChanges = ruleChanges,
                sleepNights = sleepInputs,
                gardenEvents = allPositive,
            )
        }.flowOn(Dispatchers.Default)
    }

    private fun buildRiverInputEvents(
        startAt: Long,
        endAt: Long,
        nowEpochMs: Long,
        streams: RawStreams,
        sleepDays: List<SleepEstimateDay>,
        appNameResolver: (String) -> String?,
        defaultFocusLabel: String,
        sleepLabel: String,
        wakeLabel: String,
        preSleepLabel: String,
    ): List<AttentionRiverPolicy.RiverInputEvent> {
        val out = mutableListOf<AttentionRiverPolicy.RiverInputEvent>()

        // 1. Sleep spans & wake estimates (honest: only when source != MISSING)
        sleepDays.filter { it.source != SleepEstimateSource.MISSING }.forEach { sleep ->
            val bed = sleep.bedtime?.toEpochMilli()
            val wake = sleep.wakeTime?.toEpochMilli()
            if (bed != null && wake != null && wake > bed) {
                out.add(
                    AttentionRiverPolicy.RiverInputEvent(
                        id = "sleep_${sleep.wakeDate}",
                        kind = AttentionRiverPolicy.RiverKind.SLEEP,
                        startAt = bed,
                        endAt = wake,
                        label = sleepLabel,
                    ),
                )
            }
            if (wake != null) {
                out.add(
                    AttentionRiverPolicy.RiverInputEvent(
                        id = "wake_${sleep.wakeDate}",
                        kind = AttentionRiverPolicy.RiverKind.WAKE_ESTIMATE,
                        startAt = wake,
                        endAt = wake,
                        label = wakeLabel,
                    ),
                )
            }
        }

        // Entering Sleep Mode is an observed marker, not evidence of actual sleep duration.
        streams.positiveEvents
            .filter { it.eventType == PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED && it.occurredAt in startAt until endAt }
            .forEach { ev ->
                out.add(
                    AttentionRiverPolicy.RiverInputEvent(
                        id = "presleep_${ev.id}",
                        kind = AttentionRiverPolicy.RiverKind.PRE_SLEEP,
                        startAt = ev.occurredAt,
                        endAt = ev.occurredAt,
                        label = preSleepLabel,
                    ),
                )
            }

        // 2. Focus spans
        val focusSpans = AttentionTimelinePolicy.collectFocusSpans(
            dayStart = startAt,
            dayEnd = endAt,
            effectiveNow = min(nowEpochMs, endAt),
            focusSessionLogs = streams.focusLogs,
            activeFocusSession = streams.activeFocus,
            positiveEvents = streams.positiveEvents,
            defaultFocusLabel = defaultFocusLabel,
        )
        focusSpans.filterNot { it.id.startsWith("focus_pos_ent_") }.forEach { span ->
            out.add(
                AttentionRiverPolicy.RiverInputEvent(
                    id = span.id,
                    kind = AttentionRiverPolicy.RiverKind.FOCUS,
                    startAt = span.startAt,
                    endAt = span.endAt,
                    label = span.title,
                    targetKey = span.targetKey,
                    isActiveNow = span.isActiveNow,
                ),
            )
        }

        // 3. Usage Guard grants + request markers
        val coveredAppSpans = mutableMapOf<String, MutableList<Pair<Long, Long>>>()
        streams.usageRecords.forEach { rec ->
            val label = rec.appName.ifBlank { appNameResolver(rec.appId) ?: rec.appId }
            val kind = AttentionRiverPolicy.classifyUsageKind(label, rec.appId, rec.tagNames)
            val s = rec.grantedAt.takeIf { it > 0L } ?: rec.requestedAt
            val e = when {
                rec.endedAt > 0L -> rec.endedAt
                rec.endReason == UsageGuardRecord.END_REASON_ACTIVE -> min(rec.expiresAt, nowEpochMs)
                else -> max(s, min(rec.expiresAt, s + rec.requestedDurationMinutes * 60_000L))
            }.coerceAtLeast(s)
            val endedEarly = rec.endReason == UsageGuardRecord.END_REASON_USER_TERMINATED &&
                rec.endedAt in s until rec.expiresAt
            val savedMs = if (endedEarly) (rec.expiresAt - rec.endedAt).coerceAtLeast(0L) else 0L

            // Instant marker for request decision
            out.add(
                AttentionRiverPolicy.RiverInputEvent(
                    id = "req_mark_${rec.id}",
                    kind = AttentionRiverPolicy.RiverKind.USAGE_REQUEST,
                    startAt = rec.requestedAt,
                    endAt = rec.requestedAt,
                    label = label,
                    targetKey = rec.effectiveTargetKey,
                ),
            )
            if (endedEarly) {
                out.add(
                    AttentionRiverPolicy.RiverInputEvent(
                        id = "usage_early_${rec.id}",
                        kind = AttentionRiverPolicy.RiverKind.VOLUNTARY_WIN,
                        startAt = rec.endedAt,
                        endAt = rec.endedAt,
                        label = label,
                        targetKey = rec.effectiveTargetKey,
                        savedDurationMs = savedMs,
                        endedEarly = true,
                    ),
                )
            }
            if (e > s) {
                coveredAppSpans.getOrPut(rec.appId) { mutableListOf() }.add(s to e)
                out.add(
                    AttentionRiverPolicy.RiverInputEvent(
                        id = "usage_${rec.id}",
                        kind = kind,
                        startAt = s,
                        endAt = e,
                        label = label,
                        targetKey = rec.effectiveTargetKey,
                        endedEarly = endedEarly,
                        isActiveNow = rec.endReason == UsageGuardRecord.END_REASON_ACTIVE && rec.expiresAt > nowEpochMs,
                    ),
                )
            }
        }

        // 4. App Blocker allowed-window usage (deduped against usage guard spans)
        streams.blockerLogs.sortedBy { it.startedAt }.forEach { log ->
            if (log.endedAt <= log.startedAt || log.durationMs < 15_000L) return@forEach
            val existing = coveredAppSpans.getOrPut(log.packageName) { mutableListOf() }
            val label = log.targetLabel.ifBlank { appNameResolver(log.packageName) ?: log.packageName }
            val kind = AttentionRiverPolicy.classifyUsageKind(label, log.packageName)
            RecordedIntervalBuckets.uncovered(log.startedAt, log.endedAt, existing).forEachIndexed { index, (start, end) ->
                existing.add(start to end)
                out.add(
                    AttentionRiverPolicy.RiverInputEvent(
                        id = "blocker_${log.id}_$index",
                        kind = kind,
                        startAt = start,
                        endAt = end,
                        label = label,
                        targetKey = log.packageName,
                    ),
                )
            }
        }

        // 5. Interceptions & voluntary resists
        streams.attemptEvents.forEach { ev ->
            val label = if (ev.eventKind == SelfControlAttempt.KIND_URL_INTERCEPT) app.getString(R.string.film_web)
            else ev.subjectLabel.ifBlank { appNameResolver(ev.subjectId) ?: ev.subjectId }
            when {
                SelfControlAttempt.isInterceptKind(ev.eventKind) -> out.add(
                    AttentionRiverPolicy.RiverInputEvent(
                        id = "int_${ev.id}",
                        kind = AttentionRiverPolicy.RiverKind.INTERCEPTION,
                        startAt = ev.occurredAt,
                        endAt = ev.occurredAt,
                        label = label,
                        targetKey = ev.subjectId,
                    ),
                )

                ev.eventKind == SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED -> out.add(
                    AttentionRiverPolicy.RiverInputEvent(
                        id = "res_${ev.id}",
                        kind = AttentionRiverPolicy.RiverKind.VOLUNTARY_WIN,
                        startAt = ev.occurredAt,
                        endAt = ev.occurredAt,
                        label = label,
                        targetKey = ev.subjectId,
                    ),
                )
            }
        }

        streams.positiveEvents
            .filter { it.eventType == PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END && it.occurredAt in startAt until endAt }
            .forEach { ev ->
                out.add(
                    AttentionRiverPolicy.RiverInputEvent(
                        id = "early_${ev.id}",
                        kind = AttentionRiverPolicy.RiverKind.VOLUNTARY_WIN,
                        startAt = ev.occurredAt,
                        endAt = ev.occurredAt,
                        label = ev.targetLabel.ifBlank { appNameResolver(ev.targetKey) ?: ev.targetKey },
                        targetKey = ev.targetKey,
                        savedDurationMs = ev.savedDurationMs,
                        endedEarly = true,
                    ),
                )
            }

        return out
    }

    private fun buildFlowEvents(
        startAt: Long,
        endAt: Long,
        nowEpochMs: Long,
        streams: RawStreams,
        sleepDays: List<SleepEstimateDay>,
        appNameResolver: (String) -> String?,
        defaultFocusLabel: String,
        sleepLabel: String,
    ): List<BehaviorFlowPolicy.FlowEvent> {
        val events = mutableListOf<BehaviorFlowPolicy.FlowEvent>()

        val focusSpans = AttentionTimelinePolicy.collectFocusSpans(
            dayStart = startAt,
            dayEnd = endAt,
            effectiveNow = min(nowEpochMs, endAt),
            focusSessionLogs = streams.focusLogs,
            activeFocusSession = streams.activeFocus,
            positiveEvents = streams.positiveEvents,
            defaultFocusLabel = defaultFocusLabel,
        )
        focusSpans.filterNot { it.id.startsWith("focus_pos_ent_") }.forEach { span ->
            events.add(
                BehaviorFlowPolicy.FlowEvent(
                    id = span.id,
                    startAt = span.startAt,
                    endAt = span.endAt,
                    nodeKey = "focus:${span.title.ifBlank { defaultFocusLabel }}",
                    label = span.title.ifBlank { defaultFocusLabel },
                    category = BehaviorFlowPolicy.NodeCategory.FOCUS,
                ),
            )
        }

        val flowAppSpans = mutableMapOf<String, MutableList<Pair<Long, Long>>>()
        streams.usageRecords
            .filter { it.requestedAt in startAt until endAt }
            .forEach { rec ->
                val label = rec.appName.ifBlank { appNameResolver(rec.appId) ?: rec.appId }
                val riverKind = AttentionRiverPolicy.classifyUsageKind(label, rec.appId, rec.tagNames)
                val cat = when (riverKind) {
                    AttentionRiverPolicy.RiverKind.ENTERTAINMENT -> BehaviorFlowPolicy.NodeCategory.ENTERTAINMENT
                    AttentionRiverPolicy.RiverKind.SOCIAL -> BehaviorFlowPolicy.NodeCategory.SOCIAL
                    else -> BehaviorFlowPolicy.NodeCategory.MANAGED_APP
                }
                val s = rec.grantedAt.takeIf { it > 0L } ?: rec.requestedAt
                val e = when {
                    rec.endedAt > 0L -> rec.endedAt
                    rec.endReason == UsageGuardRecord.END_REASON_ACTIVE -> min(rec.expiresAt, nowEpochMs)
                    else -> min(rec.expiresAt, s + rec.requestedDurationMinutes * 60_000L)
                }.coerceAtLeast(s)
                val endedEarly = rec.endReason == UsageGuardRecord.END_REASON_USER_TERMINATED &&
                    rec.endedAt in s until rec.expiresAt
                if (e > s) flowAppSpans.getOrPut(rec.appId) { mutableListOf() }.add(s to e)
                events.add(
                    BehaviorFlowPolicy.FlowEvent(
                        id = "u_${rec.id}",
                        startAt = s,
                        endAt = e,
                        nodeKey = "app:${rec.appId.ifBlank { rec.effectiveTargetKey }}",
                        label = label,
                        category = cat,
                        isEntertainment = cat == BehaviorFlowPolicy.NodeCategory.ENTERTAINMENT,
                        isUsageRequest = true,
                        endedEarly = endedEarly,
                    ),
                )
            }

        streams.blockerLogs
            .filter { it.startedAt in startAt until endAt && it.durationMs >= 30_000L }
            .sortedBy { it.startedAt }
            .forEach { log ->
                val label = log.targetLabel.ifBlank { appNameResolver(log.packageName) ?: log.packageName }
                val riverKind = AttentionRiverPolicy.classifyUsageKind(label, log.packageName)
                val cat = when (riverKind) {
                    AttentionRiverPolicy.RiverKind.ENTERTAINMENT -> BehaviorFlowPolicy.NodeCategory.ENTERTAINMENT
                    AttentionRiverPolicy.RiverKind.SOCIAL -> BehaviorFlowPolicy.NodeCategory.SOCIAL
                    else -> BehaviorFlowPolicy.NodeCategory.MANAGED_APP
                }
                val existing = flowAppSpans.getOrPut(log.packageName) { mutableListOf() }
                RecordedIntervalBuckets.uncovered(log.startedAt, log.endedAt, existing).forEachIndexed { index, (start, end) ->
                    existing.add(start to end)
                    events.add(
                        BehaviorFlowPolicy.FlowEvent(
                            id = "b_${log.id}_$index",
                            startAt = start,
                            endAt = end,
                            nodeKey = "app:${log.packageName}",
                            label = label,
                            category = cat,
                            isEntertainment = cat == BehaviorFlowPolicy.NodeCategory.ENTERTAINMENT,
                        ),
                    )
                }
            }

        streams.attemptEvents
            .filter { it.occurredAt in startAt until endAt }
            .forEach { ev ->
                val label = if (ev.eventKind == SelfControlAttempt.KIND_URL_INTERCEPT) app.getString(R.string.film_web)
            else ev.subjectLabel.ifBlank { appNameResolver(ev.subjectId) ?: ev.subjectId }
                when {
                    SelfControlAttempt.isInterceptKind(ev.eventKind) -> events.add(
                        BehaviorFlowPolicy.FlowEvent(
                            id = "i_${ev.id}",
                            startAt = ev.occurredAt,
                            endAt = ev.occurredAt,
                            nodeKey = "int:${ev.subjectId}",
                            label = label,
                            category = BehaviorFlowPolicy.NodeCategory.INTERCEPTION,
                        ),
                    )
                    ev.eventKind == SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED -> events.add(
                        BehaviorFlowPolicy.FlowEvent(
                            id = "c_${ev.id}",
                            startAt = ev.occurredAt,
                            endAt = ev.occurredAt,
                            nodeKey = "exit:resist",
                            label = app.getString(R.string.viz2_flow_state_early_exit),
                            category = BehaviorFlowPolicy.NodeCategory.VOLUNTARY_EXIT,
                        ),
                    )
                }
            }

        sleepDays
            .filter { it.source != SleepEstimateSource.MISSING && it.bedtime != null }
            .forEach { day ->
                val bedMs = day.bedtime!!.toEpochMilli()
                if (bedMs in startAt until endAt) {
                    events.add(
                        BehaviorFlowPolicy.FlowEvent(
                            id = "bed_${day.wakeDate}",
                            startAt = bedMs,
                            endAt = bedMs,
                            nodeKey = "state:sleep",
                            label = sleepLabel,
                            category = BehaviorFlowPolicy.NodeCategory.SLEEP_OR_BEDTIME,
                        ),
                    )
                }
            }

        return events
    }

    private fun aggregateDailyLifeMetrics(
        year: Int,
        zoneId: ZoneId,
        nowEpochMs: Long,
        streams: RawStreams,
        sleepDays: List<SleepEstimateDay>,
    ): Map<LocalDate, AnnualLifeMapPolicy.DailyLifeMetrics> {
        val yearStart = LocalDate.of(year, 1, 1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val yearEnd = LocalDate.of(year + 1, 1, 1).atStartOfDay(zoneId).toInstant().toEpochMilli()

        val requestByDate = mutableMapOf<LocalDate, Int>()
        val earlyByDate = mutableMapOf<LocalDate, Int>()
        val consecutiveByDate = mutableMapOf<LocalDate, Int>()
        val ruleDisableByDate = mutableMapOf<LocalDate, Int>()
        val entertainmentIntervals = mutableListOf<Pair<Long, Long>>()

        val focusSpans = AttentionTimelinePolicy.collectFocusSpans(
            dayStart = yearStart,
            dayEnd = yearEnd,
            effectiveNow = min(nowEpochMs, yearEnd),
            focusSessionLogs = streams.focusLogs,
            activeFocusSession = streams.activeFocus,
            positiveEvents = streams.positiveEvents,
            defaultFocusLabel = "",
        )
        val focusMinByDate = RecordedIntervalBuckets.byDay(
            focusSpans.filterNot { it.id.startsWith("focus_pos_ent_") }.map { it.startAt to it.endAt },
            year, zoneId,
        ).mapValues { (_, duration) -> (duration / 60_000L).toInt() }

        streams.usageRecords
            .filter { it.requestedAt in yearStart until yearEnd }
            .forEach { rec ->
                val date = Instant.ofEpochMilli(rec.requestedAt).atZone(zoneId).toLocalDate()
                requestByDate[date] = (requestByDate[date] ?: 0) + 1
                val gap = rec.requestGapMs
                if (gap != null && gap in 0L..ReopenHabitPolicy.DEFAULT_RAPID_THRESHOLD_MS) {
                    consecutiveByDate[date] = (consecutiveByDate[date] ?: 0) + 1
                }
            }

        // End timestamps (not request dates) define early-exit days; include overlapping records.
        streams.usageRecords.forEach { rec ->
            if (rec.endReason == UsageGuardRecord.END_REASON_USER_TERMINATED &&
                rec.endedAt in rec.grantedAt until rec.expiresAt && rec.endedAt in yearStart until yearEnd
            ) {
                val endDate = Instant.ofEpochMilli(rec.endedAt).atZone(zoneId).toLocalDate()
                earlyByDate[endDate] = (earlyByDate[endDate] ?: 0) + 1
            }
            val kind = AttentionRiverPolicy.classifyUsageKind(rec.appName, rec.appId, rec.tagNames)
            if (kind == AttentionRiverPolicy.RiverKind.ENTERTAINMENT) {
                val end = if (rec.endedAt > 0L) rec.endedAt else min(rec.expiresAt, nowEpochMs)
                entertainmentIntervals.add((rec.grantedAt.takeIf { it > 0L } ?: rec.requestedAt) to end)
            }
        }

        streams.positiveEvents
            .filter { it.eventType == PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END && it.occurredAt in yearStart until yearEnd }
            .forEach { ev ->
                val date = Instant.ofEpochMilli(ev.occurredAt).atZone(zoneId).toLocalDate()
                earlyByDate[date] = (earlyByDate[date] ?: 0) + 1
            }

        streams.lifecycleEvents
            .filter { it.action == RuleLifecycleEvent.ACTION_DISABLED && it.occurredAt in yearStart until yearEnd }
            .forEach { ev ->
                val date = Instant.ofEpochMilli(ev.occurredAt).atZone(zoneId).toLocalDate()
                ruleDisableByDate[date] = (ruleDisableByDate[date] ?: 0) + 1
            }

        streams.blockerLogs
            .filter { it.durationMs > 0L &&
                AttentionRiverPolicy.classifyUsageKind(it.targetLabel, it.packageName) == AttentionRiverPolicy.RiverKind.ENTERTAINMENT }
            .forEach { log -> entertainmentIntervals.add(log.startedAt to log.endedAt) }
        val entertainmentMinByDate = RecordedIntervalBuckets.byDay(entertainmentIntervals, year, zoneId)
            .mapValues { (_, duration) -> (duration / 60_000L).toInt() }

        // Sleep regularity relative to user's median bedtime & wake time across recorded nights
        val validSleep = sleepDays.filter { it.source != SleepEstimateSource.MISSING && (it.durationMinutes ?: 0L) > 0L }
        val bedList = validSleep.mapNotNull { d -> d.bedtime?.let { normalizedBedtimeMinutes(it, d.zoneId) } }.sorted()
        val wakeList = validSleep.mapNotNull { d -> d.wakeTime?.let { val z = it.atZone(d.zoneId); z.hour * 60 + z.minute } }.sorted()
        val bedMedian = bedList.takeIf { it.size >= 3 }?.let { it[it.size / 2] }
        val wakeMedian = wakeList.takeIf { it.size >= 3 }?.let { it[it.size / 2] }
        val sleepScoreByDate = mutableMapOf<LocalDate, Pair<Int, Int>>()
        validSleep.forEach { d ->
            val bedDev = d.bedtime?.let { bt -> bedMedian?.let { abs(normalizedBedtimeMinutes(bt, d.zoneId) - it).toLong() } }
            val wakeDev = d.wakeTime?.let { wt ->
                val z = wt.atZone(d.zoneId)
                wakeMedian?.let { abs((z.hour * 60 + z.minute) - it).toLong() }
            }
            val score = AnnualLifeMapPolicy.computeSleepRegularityScore(bedDev, wakeDev) ?: return@forEach
            sleepScoreByDate[d.wakeDate] = score to (d.durationMinutes?.toInt() ?: 0)
        }

        val allDates = buildSet {
            addAll(focusMinByDate.keys)
            addAll(requestByDate.keys)
            addAll(earlyByDate.keys)
            addAll(consecutiveByDate.keys)
            addAll(ruleDisableByDate.keys)
            addAll(entertainmentMinByDate.keys)
            addAll(sleepScoreByDate.keys)
        }

        return allDates.associateWith { date ->
            val sleepPair = sleepScoreByDate[date]
            AnnualLifeMapPolicy.DailyLifeMetrics(
                date = date,
                focusMinutes = focusMinByDate[date] ?: 0,
                requestCount = requestByDate[date] ?: 0,
                earlyExitCount = earlyByDate[date] ?: 0,
                consecutiveUsageCount = consecutiveByDate[date] ?: 0,
                sleepRegularityScore = sleepPair?.first,
                sleepDurationMinutes = sleepPair?.second,
                ruleTempDisableCount = ruleDisableByDate[date] ?: 0,
                entertainmentMinutes = entertainmentMinByDate[date] ?: 0,
                // Current rule configuration cannot establish a historical daily budget.
                entertainmentBudgetMinutes = null,
            )
        }
    }

    /** Normalizes bedtime around midnight so 23:30 = -30 and 00:30 = +30 (avoids 00:00 wrap discontinuity). */
    private fun normalizedBedtimeMinutes(instant: Instant, zoneId: ZoneId): Int {
        val z = instant.atZone(zoneId)
        val raw = z.hour * 60 + z.minute
        return if (raw >= 12 * 60) raw - 24 * 60 else raw
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
