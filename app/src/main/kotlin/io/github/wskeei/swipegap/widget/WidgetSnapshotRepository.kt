package io.github.wskeei.swipegap.widget

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.usageHistoryStart
import io.github.wskeei.swipegap.a11y.SleepModeEngine
import io.github.wskeei.swipegap.a11y.sdpRuntimeFeatureCoordinator
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.SleepEstimateRepository
import io.github.wskeei.swipegap.data.SleepModePolicy
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.permission.appOpsRestrictedFlow
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.shizuku.shizukuContextFlow
import io.github.wskeei.swipegap.store.PauseAnchorTarget
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.store.widgetConfigFlow
import io.github.wskeei.swipegap.ui.home.HomeFocusSummaryPolicy
import io.github.wskeei.swipegap.util.AppBlockerAllowedWindowPolicy
import io.github.wskeei.swipegap.util.AttentionTimelinePolicy
import io.github.wskeei.swipegap.util.PauseAnchorPolicy
import io.github.wskeei.swipegap.util.PauseAnchorPolicy.AnchorQuotaSnapshot
import io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness
import io.github.wskeei.swipegap.util.SleepGuardWidgetPolicy
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy.QuotaLimit
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy.QuotaUsage
import io.github.wskeei.swipegap.util.UsageRequestRhythmPolicy
import io.github.wskeei.swipegap.util.WidgetRhythmPolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class WidgetRuntimeHealth { HEALTHY, PAUSED, NEEDS_REPAIR }

enum class WidgetRuntimeIssue {
    NONE, APP_OPS_RESTRICTED, SHIZUKU_DISCONNECTED, OVERLAY_PERMISSION_MISSING, SERVICE_STOPPED, MATCH_PAUSED
}

data class WidgetRuntimeStatus(
    val health: WidgetRuntimeHealth,
    val issue: WidgetRuntimeIssue,
    val repairRouteUri: String,
)

data class DailyRhythmWidgetSnapshot(
    val runtime: WidgetRuntimeStatus,
    val metrics: WidgetRhythmPolicy.DailyRhythmMetrics,
    val date: LocalDate,
    val reduceTransparency: Boolean,
    val enableDynamicColor: Boolean,
    val enableDarkTheme: Boolean?,
)

data class FocusPresetItem(
    val ruleId: Long,
    val name: String,
    val durationMinutes: Int,
    val isLocked: Boolean,
    val lockDurationMinutes: Int,
)

data class ActiveFocusWidgetState(
    val label: String,
    val endEpochMs: Long?,
    val remainingMs: Long,
    val isManual: Boolean,
    val isLocked: Boolean,
    val lockEndEpochMs: Long,
    val manualStartedAt: Long?,
)

data class FocusCompanionWidgetSnapshot(
    val active: ActiveFocusWidgetState?,
    val presets: List<FocusPresetItem>,
    val reduceTransparency: Boolean,
    val enableDynamicColor: Boolean,
    val enableDarkTheme: Boolean?,
)

data class PauseAnchorCandidate(val target: PauseAnchorTarget, val displayLabel: String, val memberAppCount: Int)

data class PauseAnchorWidgetSnapshot(
    val configured: Boolean,
    val target: PauseAnchorTarget?,
    val displayLabel: String,
    val memberAppCount: Int,
    val evaluation: PauseAnchorPolicy.PauseAnchorEvaluation?,
    val reduceTransparency: Boolean,
    val enableDynamicColor: Boolean,
    val enableDarkTheme: Boolean?,
)

data class SleepGuardWidgetSnapshot(
    val evaluation: SleepGuardWidgetPolicy.SleepGuardEvaluation,
    val reminderEnabled: Boolean,
    val reminderMinuteOfDay: Int,
    val reduceTransparency: Boolean,
    val enableDynamicColor: Boolean,
    val enableDarkTheme: Boolean?,
)

// Labels can be edited independently of their target. Keep web addresses off the lock screen.
internal fun widgetLabel(value: String): String =
    value.takeUnless { "://" in it || it.contains("www.", ignoreCase = true) }.orEmpty()

private val packageId = Regex("[a-zA-Z0-9_]+(?:\\.[a-zA-Z0-9_]+)*")

object WidgetSnapshotRepository {
    fun loadRuntimeStatus(): WidgetRuntimeStatus {
        val store = storeFlow.value
        val runtime = sdpRuntimeFeatureCoordinator.statusFlow.value
        val ready = SelfControlRuntimeReadiness.evaluate(
            runtime.mode, runtime.connected, runtime.switching, canDrawOverlaysState.stateFlow.value,
        )
        val issue = when {
            appOpsRestrictedFlow.value -> WidgetRuntimeIssue.APP_OPS_RESTRICTED
            store.useAutomation && !shizukuContextFlow.value.ok -> WidgetRuntimeIssue.SHIZUKU_DISCONNECTED
            ready.issue == SelfControlRuntimeReadiness.Issue.OverlayPermissionMissing ->
                WidgetRuntimeIssue.OVERLAY_PERMISSION_MISSING
            !ready.ready -> WidgetRuntimeIssue.SERVICE_STOPPED
            !store.enableMatch -> WidgetRuntimeIssue.MATCH_PAUSED
            else -> WidgetRuntimeIssue.NONE
        }
        val health = when (issue) {
            WidgetRuntimeIssue.NONE -> WidgetRuntimeHealth.HEALTHY
            WidgetRuntimeIssue.MATCH_PAUSED -> WidgetRuntimeHealth.PAUSED
            else -> WidgetRuntimeHealth.NEEDS_REPAIR
        }
        val route = when (issue) {
            WidgetRuntimeIssue.APP_OPS_RESTRICTED -> "swipegap://page/3"
            WidgetRuntimeIssue.SHIZUKU_DISCONNECTED -> "swipegap://page/1"
            WidgetRuntimeIssue.MATCH_PAUSED -> "swipegap://page?tab=1"
            else -> "swipegap://page?tab=0"
        }
        return WidgetRuntimeStatus(health, issue, route)
    }

    suspend fun loadDailyRhythm(
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): DailyRhythmWidgetSnapshot = withContext(Dispatchers.IO) {
        val date = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        val (start, end) = UsageGuardQuotaPolicy.localDayRange(nowEpochMs, zoneId)
        val records = DbSet.usageGuardRecordDao.queryOverlappingRange(usageHistoryStart(start), end).first()
        val timeline = AttentionTimelinePolicy.buildDailyTimeline(
            date, zoneId, nowEpochMs, records,
            DbSet.selfControlAttemptDao.queryByOccurredAtRange(start, end).first(),
            DbSet.focusSessionLogDao.queryOverlappingRange(start, end).first(),
            DbSet.focusSessionDao.getSessionNow(),
            DbSet.positiveReinforcementDao.queryByOccurredAtRange(start, end).first(),
            DbSet.appBlockerUsageLogDao.getByDateRange(date.toString(), date.toString()),
        )
        val metrics = WidgetRhythmPolicy.summarize(
            timeline.hourlyProfile.map {
                WidgetRhythmPolicy.HourlyRhythmInput(
                    it.hour, it.focusMinutes, it.usageMinutes, it.interruptionCount, it.resistCount,
                )
            },
            records.filter { it.requestedAt in start until end }.map {
                UsageRequestRhythmPolicy.Sample(it.requestGapMs, it.requestedDurationMinutes)
            },
            timeline.totalVoluntaryWins, timeline.entries.sumOf { it.savedDurationMs },
            timeline.totalFocusMs, timeline.totalUsageMs, timeline.totalInterruptions,
        )
        val store = storeFlow.value
        DailyRhythmWidgetSnapshot(
            loadRuntimeStatus(), metrics, date, store.reduceTransparency, store.enableDynamicColor, store.enableDarkTheme,
        )
    }

    suspend fun loadFocusCompanion(
        widgetId: Int? = null,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): FocusCompanionWidgetSnapshot = withContext(Dispatchers.IO) {
        val session = DbSet.focusSessionDao.getSessionNow()
        val rules = DbSet.focusRuleDao.queryEnabled().first()
        val local = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDateTime()
        val active = HomeFocusSummaryPolicy.resolve(session, rules, local, nowEpochMs, zoneId)?.let { summary ->
            val lock = focusAccess(session, rules, nowEpochMs, zoneId).lockEnd
            val name = summary.ruleName ?: rules.find { it.id == session?.ruleId }?.name
            ActiveFocusWidgetState(
                name?.let(::widgetLabel)?.takeIf { it.isNotBlank() } ?: app.getString(R.string.i18n_overlay_focus_mode),
                summary.endEpochMs, HomeFocusSummaryPolicy.remainingMillis(summary.endEpochMs, nowEpochMs),
                summary.isManual, lock != 0L, lock,
                session?.takeIf { summary.isManual && it.isManual }?.startTime,
            )
        }
        val pins = widgetId?.let { widgetConfigFlow.value.focusPinnedRuleIds[it] }.orEmpty()
        val all = quickPresets(rules).associateBy { it.id }
        val presets = pins.mapNotNull(all::get).ifEmpty { all.values.toList() }.map {
            FocusPresetItem(it.id, widgetLabel(it.name), it.durationMinutes, it.isLocked, it.lockDurationMinutes)
        }
        val store = storeFlow.value
        FocusCompanionWidgetSnapshot(active, presets, store.reduceTransparency, store.enableDynamicColor, store.enableDarkTheme)
    }

    suspend fun loadSleepGuard(
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): SleepGuardWidgetSnapshot = withContext(Dispatchers.IO) {
        val repo = SleepEstimateRepository(app)
        val goal = repo.getGoalConfig()
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        val duration = repo.loadRecent(1).find { it.wakeDate == today }?.durationMinutes
        val config = SleepModeEngine.configFlow.value
        val evaluation = SleepGuardWidgetPolicy.evaluate(
            nowEpochMs, zoneId, SleepModePolicy.isSessionActiveAt(config, nowEpochMs),
            config.activeEndEpochMs, SleepModePolicy.isLockedAt(config, nowEpochMs),
            config.reminderEnabled, config.reminderMinuteOfDay, config.autoExitMinuteOfDay,
            goal.enabled, goal.targetBedtimeMinutes, duration,
        )
        val store = storeFlow.value
        SleepGuardWidgetSnapshot(
            evaluation, config.reminderEnabled, config.reminderMinuteOfDay,
            store.reduceTransparency, store.enableDynamicColor, store.enableDarkTheme,
        )
    }

    suspend fun loadAvailablePauseAnchorTargets(): List<PauseAnchorCandidate> = withContext(Dispatchers.IO) {
        val global = storeFlow.value.usageGuardScopeMode == UsageGuardPolicy.SCOPE_GLOBAL_EXCEPT_WHITELIST
        val packages = DbSet.usageGuardAppProfileDao.getAllNow().filter {
            if (global) !it.globalWhitelist else it.selectedTarget
        }.map { it.appId } +
            DbSet.blockTimeRuleDao.queryAll().first().filter { it.targetType == BlockTimeRule.TARGET_TYPE_APP }
                .map { it.targetId }
        val apps = packages.distinct().filter(packageId::matches).map { id ->
            val label = widgetLabel(appInfoMapFlow.value[id]?.name.orEmpty()).ifBlank { id }
            PauseAnchorCandidate(PauseAnchorTarget(BlockTimeRule.TARGET_TYPE_APP, id, label), label, 1)
        }
        val groups = DbSet.appGroupDao.queryAll().first().map {
            val label = widgetLabel(it.name)
            val target = PauseAnchorTarget(BlockTimeRule.TARGET_TYPE_GROUP, it.id.toString(), label)
            PauseAnchorCandidate(target, label, it.getAppList().distinct().size)
        }
        (apps + groups).sortedBy { it.displayLabel }
    }

    suspend fun loadPauseAnchor(
        widgetId: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): PauseAnchorWidgetSnapshot = withContext(Dispatchers.IO) {
        val store = storeFlow.value
        val target = widgetConfigFlow.value.pauseAnchorTargets[widgetId]?.let {
            it.copy(fallbackLabel = widgetLabel(it.fallbackLabel))
        }
        val group = target?.takeIf { it.targetType == BlockTimeRule.TARGET_TYPE_GROUP }
            ?.targetId?.toLongOrNull()?.let { DbSet.appGroupDao.getById(it) }
        val members = when {
            group != null -> group.getAppList().distinct()
            target?.targetType == BlockTimeRule.TARGET_TYPE_APP && packageId.matches(target.targetId) -> listOf(target.targetId)
            else -> emptyList()
        }
        if (target == null || members.isEmpty()) return@withContext PauseAnchorWidgetSnapshot(
            false, null, "", 0, null, store.reduceTransparency, store.enableDynamicColor, store.enableDarkTheme,
        )
        val label = widgetLabel(group?.name ?: appInfoMapFlow.value[target.targetId]?.name.orEmpty())
            .ifBlank { target.fallbackLabel.ifBlank { target.targetId } }
        val since = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).minusDays(7).toInstant().toEpochMilli()
        val gaps = mutableListOf<Long>()
        var latest: Long? = null
        // Stay under SQLite's bind-parameter limit even for large groups.
        for (chunk in members.chunked(900)) {
            latest = listOfNotNull(
                latest, DbSet.usageGuardRecordDao.latestActivityForPackages(chunk),
                DbSet.selfControlAttemptDao.latestAttemptForPackages(chunk),
                DbSet.appBlockerUsageLogDao.latestEndForPackages(chunk),
            ).maxOrNull()
            gaps += DbSet.usageGuardRecordDao.requestGapsForPackages(chunk, since, nowEpochMs)
        }
        val quota = loadQuota(target, members, nowEpochMs, zoneId)
        PauseAnchorWidgetSnapshot(
            true, target, label, members.size, PauseAnchorPolicy.evaluate(nowEpochMs, latest, gaps, quota),
            store.reduceTransparency, store.enableDynamicColor, store.enableDarkTheme,
        )
    }

    private suspend fun loadQuota(
        target: PauseAnchorTarget,
        members: List<String>,
        now: Long,
        zone: ZoneId,
    ): AnchorQuotaSnapshot? {
        val settings = storeFlow.value
        val profiles = DbSet.usageGuardAppProfileDao.getAllNow().associateBy { it.appId }
        val (start, end) = UsageGuardQuotaPolicy.localDayRange(now, zone)
        val usage = DbSet.usageGuardRecordDao.queryDailyUsageByTarget(start, end).first().associateBy { it.targetKey }
        val quotas = members.mapNotNull { id ->
            val profile = profiles[id]
            if (!settings.usageGuardEnabled) return@mapNotNull null
            val covered = if (settings.usageGuardScopeMode == UsageGuardPolicy.SCOPE_GLOBAL_EXCEPT_WHITELIST) {
                profile?.globalWhitelist != true
            } else profile?.selectedTarget == true
            if (!covered) return@mapNotNull null
            val limit = UsageGuardQuotaPolicy.effectiveLimit(
                profile?.dailyMaxRequests, profile?.dailyMaxMinutes,
                settings.usageGuardDefaultDailyMaxRequests,
                settings.usageGuardDefaultDailyMaxMinutes,
            )
            if (!limit.hasAnyLimit) return@mapNotNull null
            val row = usage[id]
            UsageGuardQuotaPolicy.evaluate(limit, QuotaUsage(row?.requestCount ?: 0, row?.totalMinutes ?: 0), now, zone)
        }
        val guard = aggregateQuota(quotas)
        if (target.targetType != BlockTimeRule.TARGET_TYPE_GROUP) return guard
        val local = Instant.ofEpochMilli(now).atZone(zone).toLocalDateTime()
        val windows = DbSet.blockTimeRuleDao.queryByTarget(target.targetType, target.targetId).first().mapNotNull { rule ->
            if (rule.allowedDurationMinutes <= 0) return@mapNotNull null
            val window = AppBlockerAllowedWindowPolicy.resolveAllowedWindow(rule, local, zone) ?: return@mapNotNull null
            val used = DbSet.appBlockerUsageLogDao.sumDurationForWindow(target.targetType, target.targetId, window.windowKey)
            val minutes = (used / 60_000L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
            aggregateQuota(listOf(UsageGuardQuotaPolicy.evaluate(
                QuotaLimit(maxMinutes = rule.allowedDurationMinutes), QuotaUsage(usedMinutes = minutes), now, zone,
            )))
        }
        // Window usage and requested minutes are independent budgets. Display the tighter one.
        return (windows + listOfNotNull(guard)).minByOrNull { it.remainingFraction ?: 1f }
    }
}

// Cap each member's consumption independently so overuse cannot consume a sibling's allowance.
internal fun aggregateQuota(statuses: List<UsageGuardQuotaPolicy.QuotaStatus>): AnchorQuotaSnapshot? {
    if (statuses.isEmpty()) return null
    fun sum(field: (UsageGuardQuotaPolicy.QuotaStatus) -> Int?): Int? =
        statuses.mapNotNull(field).takeIf { it.isNotEmpty() }?.sumOf { it.toLong() }
            ?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt()
    val requests = sum { it.limit.maxRequests }
    val minutes = sum { it.limit.maxMinutes }
    val leftRequests = sum { it.remainingRequests }
    val leftMinutes = sum { it.remainingMinutes }
    return AnchorQuotaSnapshot(
        sum { it.usage.usedRequests } ?: 0, requests, sum { it.usage.usedMinutes } ?: 0, minutes,
        leftRequests, leftMinutes, PauseAnchorPolicy.computeRemainingFraction(leftRequests, requests, leftMinutes, minutes),
        statuses.all { it.isExhausted },
    )
}
