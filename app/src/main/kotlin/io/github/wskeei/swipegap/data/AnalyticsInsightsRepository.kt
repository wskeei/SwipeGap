package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.util.AttentionTimelinePolicy
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.ReopenHabitPolicy
import io.github.wskeei.swipegap.util.RuleEffectivenessPolicy
import io.github.wskeei.swipegap.util.WeeklyReportPolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId

data class AnalyticsInsightsBundle(
    val range: DigitalSelfDisciplineReviewPolicy.Range,
    val selectedDate: LocalDate,
    val dayStrip: List<AttentionTimelinePolicy.DayStripSummary>,
    val dailyTimeline: AttentionTimelinePolicy.DailyTimelineSnapshot,
    val reopenHabit: ReopenHabitPolicy.ReopenHabitSnapshot,
    val ruleCatalog: RuleEffectivenessPolicy.RuleReviewCatalog,
    val weeklyReportPreview: WeeklyReportPolicy.WeeklyReportSnapshot,
)

private data class BehaviorStreams(
    val usageRecords: List<UsageGuardRecord>,
    val attemptEvents: List<SelfControlAttemptEvent>,
    val focusLogs: List<FocusSessionLog>,
    val activeFocus: FocusSession?,
    val positiveEvents: List<PositiveReinforcementEvent>,
    val blockerUsageLogs: List<AppBlockerUsageLog>,
    val lifecycleEvents: List<RuleLifecycleEvent>,
)

private data class ConfiguredRuleInventory(
    val usageProfiles: List<UsageGuardAppProfile>,
    val ruleUsageConfigs: List<RuleUsageRequestConfig>,
    val blockTimeRules: List<BlockTimeRule>,
    val appGroups: List<AppGroup>,
    val urlRules: List<UrlBlockRule>,
    val focusRules: List<FocusRule>,
)

object AnalyticsInsightsRepository {

    private fun <T> Flow<T>.orEmpty(default: T): Flow<T> = catch { emit(default) }

    private fun sleepDaysFlow(days: Int = 90): Flow<List<SleepEstimateDay>> = flow {
        val loaded = runCatching {
            SleepEstimateRepository(app).loadRecent(days.coerceIn(1, 90))
        }.getOrDefault(emptyList())
        emit(loaded)
    }.flowOn(Dispatchers.IO)

    private fun observeBehaviorStreams(
        startAt: Long,
        endAt: Long,
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<BehaviorStreams> {
        val primary = combine(
            DbSet.usageGuardRecordDao.queryOverlappingRange(startAt, endAt),
            DbSet.selfControlAttemptDao.queryByOccurredAtRange(startAt, endAt),
            DbSet.focusSessionLogDao.queryOverlappingRange(startAt, endAt),
            DbSet.focusSessionDao.getSession(),
        ) { usage, attempts, focusLogs, activeFocus ->
            Quad(usage, attempts, focusLogs, activeFocus)
        }
        val secondary = combine(
            DbSet.positiveReinforcementDao.queryByOccurredAtRange(startAt, endAt),
            DbSet.appBlockerUsageLogDao.queryByDateRange(startDate.toString(), endDate.toString()),
            DbSet.ruleLifecycleEventDao.queryAllFlow(),
        ) { positive, blockerLogs, lifecycle ->
            Triple(positive, blockerLogs, lifecycle)
        }
        return combine(primary, secondary) { p, s ->
            BehaviorStreams(
                usageRecords = p.first,
                attemptEvents = p.second,
                focusLogs = p.third,
                activeFocus = p.fourth,
                positiveEvents = s.first,
                blockerUsageLogs = s.second,
                lifecycleEvents = RuleLifecycleEvent.observedTransitions(s.third),
            )
        }
    }

    private fun observeConfiguredRules(): Flow<ConfiguredRuleInventory> {
        val partA = combine(
            DbSet.usageGuardAppProfileDao.queryAll(),
            DbSet.ruleUsageRequestConfigDao.queryAll(),
            DbSet.blockTimeRuleDao.queryAll(),
        ) { profiles, ruleUsage, blockRules ->
            Triple(profiles, ruleUsage, blockRules)
        }
        val partB = combine(
            DbSet.appGroupDao.queryAll(),
            DbSet.urlBlockRuleDao.queryAll(),
            DbSet.focusRuleDao.queryAll(),
        ) { groups, urlRules, focusRules ->
            Triple(groups, urlRules, focusRules)
        }
        return combine(partA, partB) { a, b ->
            ConfiguredRuleInventory(
                usageProfiles = a.first,
                ruleUsageConfigs = a.second,
                blockTimeRules = a.third,
                appGroups = b.first,
                urlRules = b.second,
                focusRules = b.third,
            )
        }
    }

    fun observeDashboardInsights(
        range: DigitalSelfDisciplineReviewPolicy.Range,
        today: LocalDate,
        selectedTimelineDate: LocalDate,
        zoneId: ZoneId,
    ): Flow<AnalyticsInsightsBundle> {
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(range, today, zoneId)
        val historyStartDate = minOf(bounds.previousStartDate, today.minusDays(45L))
        val historyStartAt = historyStartDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endAt = bounds.endAt
        val safeDate = if (selectedTimelineDate.isAfter(today)) today else selectedTimelineDate

        return combine(
            observeBehaviorStreams(historyStartAt, endAt, historyStartDate, today),
            observeConfiguredRules(),
            sleepDaysFlow(90),
            appInfoMapFlow.map { it }.orEmpty(emptyMap()),
        ) { behavior, rules, sleepDays, appInfoMap ->
            val nowEpochMs = System.currentTimeMillis()
            val resolver: (String) -> String? = { id -> appInfoMap[id]?.name }
            val defaultFocusLabel = app.getString(R.string.analytics_timeline_focus_label)
            val sleepByDate = sleepDays.associateBy { it.wakeDate }

            val dayStrip = AttentionTimelinePolicy.buildDayStrip(
                endDate = today,
                days = 7,
                zoneId = zoneId,
                nowEpochMs = nowEpochMs,
                usageRecords = behavior.usageRecords,
                attemptEvents = behavior.attemptEvents,
                focusSessionLogs = behavior.focusLogs,
                activeFocusSession = behavior.activeFocus,
                positiveEvents = behavior.positiveEvents,
            )

            val dailyTimeline = AttentionTimelinePolicy.buildDailyTimeline(
                date = safeDate,
                zoneId = zoneId,
                nowEpochMs = nowEpochMs,
                usageRecords = behavior.usageRecords,
                attemptEvents = behavior.attemptEvents,
                focusSessionLogs = behavior.focusLogs,
                activeFocusSession = behavior.activeFocus,
                positiveEvents = behavior.positiveEvents,
                appBlockerUsageLogs = behavior.blockerUsageLogs,
                sleepDay = sleepByDate[safeDate],
                nextSleepDay = sleepByDate[safeDate.plusDays(1L)],
                appNameResolver = resolver,
                defaultFocusLabel = defaultFocusLabel,
            )

            val curUsageRows = behavior.usageRecords
                .filter { bounds.contains(it.requestedAt) }
                .map { it.toReviewRow() }
            val prevUsageRows = behavior.usageRecords
                .filter { it.requestedAt in bounds.previousStartAt until bounds.previousEndAt }
                .map { it.toReviewRow() }
            val curAttempts = behavior.attemptEvents.filter { bounds.contains(it.occurredAt) }

            val reopenHabit = ReopenHabitPolicy.analyze(
                rangeDays = range.days,
                currentUsageRows = curUsageRows,
                currentAttemptEvents = curAttempts,
                previousUsageRows = prevUsageRows,
                zoneId = zoneId,
                appNameResolver = resolver,
            )

            val ruleCatalog = RuleEffectivenessPolicy.buildCatalog(
                rangeStartAt = bounds.startAt,
                rangeEndAt = bounds.endAt,
                usageRecordsAll = behavior.usageRecords,
                attemptEventsAll = behavior.attemptEvents,
                positiveEventsAll = behavior.positiveEvents,
                lifecycleEventsAll = behavior.lifecycleEvents,
                usageGuardProfiles = rules.usageProfiles,
                ruleUsageConfigs = rules.ruleUsageConfigs,
                blockTimeRules = rules.blockTimeRules,
                appGroups = rules.appGroups,
                urlBlockRules = rules.urlRules,
                focusRules = rules.focusRules,
                focusSessionLogs = behavior.focusLogs,
                appNameResolver = resolver,
            )

            val weekStartAt = today.minusDays(6).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val weeklyCatalog = if (bounds.startAt == weekStartAt) ruleCatalog else RuleEffectivenessPolicy.buildCatalog(
                rangeStartAt = weekStartAt,
                rangeEndAt = endAt,
                usageRecordsAll = behavior.usageRecords,
                attemptEventsAll = behavior.attemptEvents,
                positiveEventsAll = behavior.positiveEvents,
                lifecycleEventsAll = behavior.lifecycleEvents,
                usageGuardProfiles = rules.usageProfiles,
                ruleUsageConfigs = rules.ruleUsageConfigs,
                blockTimeRules = rules.blockTimeRules,
                appGroups = rules.appGroups,
                urlBlockRules = rules.urlRules,
                focusRules = rules.focusRules,
                focusSessionLogs = behavior.focusLogs,
                appNameResolver = resolver,
            )
            val weeklyReportPreview = WeeklyReportPolicy.buildReport(
                today = today,
                weekOffset = 0,
                zoneId = zoneId,
                nowEpochMs = nowEpochMs,
                usageRecords = behavior.usageRecords,
                attemptEvents = behavior.attemptEvents,
                focusSessionLogs = behavior.focusLogs,
                activeFocusSession = behavior.activeFocus,
                positiveEvents = behavior.positiveEvents,
                lifecycleEvents = behavior.lifecycleEvents,
                sleepDays = sleepDays,
                ruleCatalog = weeklyCatalog,
                appNameResolver = resolver,
                defaultFocusLabel = defaultFocusLabel,
            )

            AnalyticsInsightsBundle(
                range = range,
                selectedDate = safeDate,
                dayStrip = dayStrip,
                dailyTimeline = dailyTimeline,
                reopenHabit = reopenHabit,
                ruleCatalog = ruleCatalog,
                weeklyReportPreview = weeklyReportPreview,
            )
        }.flowOn(Dispatchers.Default)
    }

    fun observeRuleReview(
        ruleKey: String,
        range: DigitalSelfDisciplineReviewPolicy.Range,
        today: LocalDate,
        zoneId: ZoneId,
    ): Flow<RuleEffectivenessPolicy.RuleReviewSummary?> {
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(range, today, zoneId)
        val historyStartDate = minOf(bounds.previousStartDate, today.minusDays(60L))
        val historyStartAt = historyStartDate.atStartOfDay(zoneId).toInstant().toEpochMilli()

        return combine(
            observeBehaviorStreams(historyStartAt, bounds.endAt, historyStartDate, today),
            observeConfiguredRules(),
            appInfoMapFlow.map { it }.orEmpty(emptyMap()),
        ) { behavior, rules, appInfoMap ->
            val catalog = RuleEffectivenessPolicy.buildCatalog(
                rangeStartAt = bounds.startAt,
                rangeEndAt = bounds.endAt,
                usageRecordsAll = behavior.usageRecords,
                attemptEventsAll = behavior.attemptEvents,
                positiveEventsAll = behavior.positiveEvents,
                lifecycleEventsAll = behavior.lifecycleEvents,
                usageGuardProfiles = rules.usageProfiles,
                ruleUsageConfigs = rules.ruleUsageConfigs,
                blockTimeRules = rules.blockTimeRules,
                appGroups = rules.appGroups,
                urlBlockRules = rules.urlRules,
                focusRules = rules.focusRules,
                focusSessionLogs = behavior.focusLogs,
                appNameResolver = { id -> appInfoMap[id]?.name },
            )
            catalog.rules.firstOrNull { it.ruleKey == ruleKey }
        }.flowOn(Dispatchers.Default)
    }

    fun observeWeeklyReport(
        weekOffset: Int,
        today: LocalDate,
        zoneId: ZoneId,
    ): Flow<WeeklyReportPolicy.WeeklyReportSnapshot> {
        val normalizedOffset = weekOffset.coerceAtLeast(0)
        val endDate = today.minusDays(normalizedOffset * 7L)
        val startDate = endDate.minusDays(6L)
        val historyStartDate = startDate.minusDays(21L)
        val startAt = historyStartDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endAt = endDate.plusDays(1L).atStartOfDay(zoneId).toInstant().toEpochMilli()

        return combine(
            observeBehaviorStreams(startAt, endAt, historyStartDate, endDate),
            observeConfiguredRules(),
            sleepDaysFlow(90),
            appInfoMapFlow.map { it }.orEmpty(emptyMap()),
        ) { behavior, rules, sleepDays, appInfoMap ->
            val nowEpochMs = System.currentTimeMillis()
            val resolver: (String) -> String? = { id -> appInfoMap[id]?.name }
            val weekStartAt = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val ruleCatalog = RuleEffectivenessPolicy.buildCatalog(
                rangeStartAt = weekStartAt,
                rangeEndAt = endAt,
                usageRecordsAll = behavior.usageRecords,
                attemptEventsAll = behavior.attemptEvents,
                positiveEventsAll = behavior.positiveEvents,
                lifecycleEventsAll = behavior.lifecycleEvents,
                usageGuardProfiles = rules.usageProfiles,
                ruleUsageConfigs = rules.ruleUsageConfigs,
                blockTimeRules = rules.blockTimeRules,
                appGroups = rules.appGroups,
                urlBlockRules = rules.urlRules,
                focusRules = rules.focusRules,
                focusSessionLogs = behavior.focusLogs,
                appNameResolver = resolver,
            )
            WeeklyReportPolicy.buildReport(
                today = today,
                weekOffset = normalizedOffset,
                zoneId = zoneId,
                nowEpochMs = nowEpochMs,
                usageRecords = behavior.usageRecords,
                attemptEvents = behavior.attemptEvents,
                focusSessionLogs = behavior.focusLogs,
                activeFocusSession = behavior.activeFocus,
                positiveEvents = behavior.positiveEvents,
                lifecycleEvents = behavior.lifecycleEvents,
                sleepDays = sleepDays,
                ruleCatalog = ruleCatalog,
                appNameResolver = resolver,
                defaultFocusLabel = app.getString(R.string.analytics_timeline_focus_label),
            )
        }.flowOn(Dispatchers.Default)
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

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
