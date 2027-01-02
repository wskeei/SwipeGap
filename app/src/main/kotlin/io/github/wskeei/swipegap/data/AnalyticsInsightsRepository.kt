package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.matchesReviewRuleKey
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
import kotlinx.coroutines.flow.flowOf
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
    val reportPreview: WeeklyReportPolicy.WeeklyReportSnapshot,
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
    private const val RULE_HISTORY_DAYS = 60L

    private fun <T> Flow<T>.orEmpty(default: T): Flow<T> = catch { emit(default) }

    private fun sleepDaysFlow(days: Int = 90): Flow<List<SleepEstimateDay>> = sleepHistoryChanges.map {
        SleepEstimateRepository(app).loadRecent(days.coerceIn(1, 90))
    }.orEmpty(emptyList()).flowOn(Dispatchers.IO)

    private fun observeBehaviorStreams(
        startAt: Long,
        endAt: Long,
        startDate: LocalDate,
        endDate: LocalDate,
        filmOnly: Boolean = false,
    ): Flow<BehaviorStreams> {
        val primary = combine(
            // A user termination exactly at midnight belongs to the new period.
            if (filmOnly) DbSet.usageGuardRecordDao.filmRecords(usageHistoryStart(startAt), endAt)
            else DbSet.usageGuardRecordDao.queryOverlappingRange(usageHistoryStart(startAt), endAt),
            if (filmOnly) DbSet.selfControlAttemptDao.filmAttempts(startAt, endAt)
            else DbSet.selfControlAttemptDao.queryByOccurredAtRange(startAt, endAt),
            DbSet.focusSessionLogDao.queryOverlappingRange(startAt, endAt),
            DbSet.focusSessionDao.getSession(),
        ) { usage, attempts, focusLogs, activeFocus ->
            Quad(usage, attempts, focusLogs, activeFocus)
        }
        val secondary = combine(
            DbSet.positiveReinforcementDao.queryByOccurredAtRange(startAt, endAt),
            DbSet.appBlockerUsageLogDao.queryByDateRange(startDate.toString(), endDate.toString()),
            if (filmOnly) flowOf(emptyList()) else DbSet.ruleLifecycleEventDao.queryAllFlow(),
        ) { positive, blockerLogs, lifecycle ->
            Triple(positive, blockerLogs, lifecycle)
        }
        return combine(primary, secondary, analyticsTargetNames(includeWeb = !filmOnly)) { p, s, names ->
            BehaviorStreams(
                usageRecords = p.first,
                attemptEvents = p.second.map(names::attempt),
                focusLogs = p.third,
                activeFocus = p.fourth,
                positiveEvents = s.first.map(names::positive),
                blockerUsageLogs = s.second.map(names::window),
                lifecycleEvents = RuleLifecycleEvent.observedTransitions(s.third),
            )
        }
    }

    private fun BehaviorStreams.timeline(
        date: LocalDate,
        zoneId: ZoneId,
        now: Long,
        sleep: List<SleepEstimateDay>,
        resolver: (String) -> String?,
    ) = AttentionTimelinePolicy.buildDailyTimeline(
        date = date,
        zoneId = zoneId,
        nowEpochMs = now,
        usageRecords = usageRecords,
        attemptEvents = attemptEvents,
        focusSessionLogs = focusLogs,
        activeFocusSession = activeFocus,
        positiveEvents = positiveEvents,
        appBlockerUsageLogs = blockerUsageLogs,
        sleepDay = sleep.firstOrNull { it.wakeDate == date },
        nextSleepDay = sleep.firstOrNull { it.wakeDate == date.plusDays(1) },
        appNameResolver = resolver,
        defaultFocusLabel = app.getString(R.string.analytics_timeline_focus_label),
    )

    internal fun observeFilm(
        date: LocalDate,
        today: LocalDate,
        zoneId: ZoneId,
        now: () -> Long = System::currentTimeMillis,
    ): Flow<List<FilmRecord>> {
        // Include adjacent days for legacy focus completions and overnight usage.
        val startDate = date.minusDays(1)
        val endDate = minOf(today, date.plusDays(1))
        val start = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = endDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return combine(
            observeBehaviorStreams(start, end, startDate, endDate, filmOnly = true),
            sleepDaysFlow(AttentionTimelinePolicy.STRIP_DAYS),
            appInfoMapFlow.map { it }.orEmpty(emptyMap()),
        ) { behavior, sleep, apps ->
            behavior.timeline(date, zoneId, now(), sleep) { apps[it]?.name }.entries.map { it.toFilmRecord() }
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
        val historyStartDate = minOf(bounds.previousStartDate, today.minusDays(RULE_HISTORY_DAYS))
        val historyStartAt = historyStartDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endAt = bounds.endAt
        val safeDate = AttentionTimelinePolicy.visibleDate(selectedTimelineDate, today)

        return combine(
            observeBehaviorStreams(historyStartAt, endAt, historyStartDate, today),
            observeConfiguredRules(),
            sleepDaysFlow(90),
            appInfoMapFlow.map { it }.orEmpty(emptyMap()),
        ) { behavior, rules, sleepDays, appInfoMap ->
            val nowEpochMs = System.currentTimeMillis()
            val resolver: (String) -> String? = { id -> appInfoMap[id]?.name }

            val dayStrip = AttentionTimelinePolicy.buildDayStrip(
                endDate = today,
                days = AttentionTimelinePolicy.STRIP_DAYS,
                zoneId = zoneId,
                nowEpochMs = nowEpochMs,
                usageRecords = behavior.usageRecords,
                attemptEvents = behavior.attemptEvents,
                focusSessionLogs = behavior.focusLogs,
                activeFocusSession = behavior.activeFocus,
                positiveEvents = behavior.positiveEvents,
            )

            val dailyTimeline = behavior.timeline(safeDate, zoneId, nowEpochMs, sleepDays, resolver)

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
                groupFallback = app.getString(R.string.i18n_overlay_app_group),
                urlBlockRules = rules.urlRules,
                focusRules = rules.focusRules,
                focusSessionLogs = behavior.focusLogs,
                appNameResolver = resolver,
            )

            val reportPreview = WeeklyReportPolicy.buildReport(
                today = today,
                range = range,
                zoneId = zoneId,
                nowEpochMs = nowEpochMs,
                usageRecords = behavior.usageRecords,
                attemptEvents = behavior.attemptEvents,
                focusSessionLogs = behavior.focusLogs,
                activeFocusSession = behavior.activeFocus,
                positiveEvents = behavior.positiveEvents,
                lifecycleEvents = behavior.lifecycleEvents,
                sleepDays = sleepDays,
                blockerUsageLogs = behavior.blockerUsageLogs,
                ruleCatalog = ruleCatalog,
                appNameResolver = resolver,
                defaultFocusLabel = app.getString(R.string.analytics_timeline_focus_label),
            )

            AnalyticsInsightsBundle(
                range = range,
                selectedDate = safeDate,
                dayStrip = dayStrip,
                dailyTimeline = dailyTimeline,
                reopenHabit = reopenHabit,
                ruleCatalog = ruleCatalog,
                reportPreview = reportPreview,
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
        val historyStartDate = minOf(bounds.previousStartDate, today.minusDays(RULE_HISTORY_DAYS))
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
                groupFallback = app.getString(R.string.i18n_overlay_app_group),
                urlBlockRules = rules.urlRules,
                focusRules = rules.focusRules,
                focusSessionLogs = behavior.focusLogs,
                appNameResolver = { id -> appInfoMap[id]?.name },
            )
            catalog.rules.firstOrNull { matchesReviewRuleKey(ruleKey, it.ruleKind, it.ruleKey) }
        }.flowOn(Dispatchers.Default)
    }

    fun observeReport(
        range: DigitalSelfDisciplineReviewPolicy.Range,
        periodOffset: Int,
        today: LocalDate,
        zoneId: ZoneId,
    ): Flow<WeeklyReportPolicy.WeeklyReportSnapshot> {
        val bounds = WeeklyReportPolicy.periodBounds(range, today, periodOffset, zoneId)
        val endDate = bounds.endDateExclusive.minusDays(1)
        val endAt = bounds.endAt

        return combine(
            observeBehaviorStreams(bounds.previousStartAt, endAt, bounds.previousStartDate, endDate),
            observeConfiguredRules(),
            if (periodOffset == 0) sleepDaysFlow(90) else sleepHistoryChanges.map {
                val repository = SleepEstimateRepository(app)
                (bounds.previousStartDate.year..endDate.year).flatMap { repository.loadYear(it) }
            }.orEmpty(emptyList()).flowOn(Dispatchers.IO),
            appInfoMapFlow.map { it }.orEmpty(emptyMap()),
        ) { behavior, rules, sleepDays, appInfoMap ->
            val nowEpochMs = System.currentTimeMillis()
            val resolver: (String) -> String? = { id -> appInfoMap[id]?.name }
            val ruleCatalog = RuleEffectivenessPolicy.buildCatalog(
                rangeStartAt = bounds.startAt,
                rangeEndAt = endAt,
                usageRecordsAll = behavior.usageRecords,
                attemptEventsAll = behavior.attemptEvents,
                positiveEventsAll = behavior.positiveEvents,
                lifecycleEventsAll = behavior.lifecycleEvents,
                usageGuardProfiles = rules.usageProfiles,
                ruleUsageConfigs = rules.ruleUsageConfigs,
                blockTimeRules = rules.blockTimeRules,
                appGroups = rules.appGroups,
                groupFallback = app.getString(R.string.i18n_overlay_app_group),
                urlBlockRules = rules.urlRules,
                focusRules = rules.focusRules,
                focusSessionLogs = behavior.focusLogs,
                appNameResolver = resolver,
            )
            WeeklyReportPolicy.buildReport(
                today = today,
                range = range,
                periodOffset = periodOffset,
                zoneId = zoneId,
                nowEpochMs = nowEpochMs,
                usageRecords = behavior.usageRecords,
                attemptEvents = behavior.attemptEvents,
                focusSessionLogs = behavior.focusLogs,
                activeFocusSession = behavior.activeFocus,
                positiveEvents = behavior.positiveEvents,
                lifecycleEvents = behavior.lifecycleEvents,
                sleepDays = sleepDays,
                blockerUsageLogs = behavior.blockerUsageLogs,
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
