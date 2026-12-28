package io.github.wskeei.swipegap.widget

import io.github.wskeei.swipegap.a11y.FocusModeEngine
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.FocusSession
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.setLastUsedQuickFocusRuleId
import io.github.wskeei.swipegap.store.widgetConfigFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

sealed interface FocusActionResult {
    data class Started(
        val ruleId: Long,
        val ruleName: String,
        val durationMinutes: Int,
        val isLocked: Boolean,
    ) : FocusActionResult

    data object Stopped : FocusActionResult
    data object BlockedByLock : FocusActionResult
    data object ScheduledRuleCannotStop : FocusActionResult
    data object RuleNotFoundOrInvalid : FocusActionResult
    data object NoPresetAvailable : FocusActionResult
    data object NotActive : FocusActionResult
    data object AlreadyActive : FocusActionResult
}

internal fun quickPresets(rules: List<FocusRule>) = rules
    .filter { it.enabled && it.isQuickStart && it.durationMinutes >= 5 }
    .sortedWith(compareBy(FocusRule::orderIndex, FocusRule::id))

internal fun tilePreset(rules: List<FocusRule>, recent: Long?): FocusRule? =
    quickPresets(rules).let { presets -> presets.find { it.id == recent } ?: presets.firstOrNull() }

internal data class FocusAccess(val manual: Boolean, val scheduled: Boolean, val lockEnd: Long) {
    fun rejection(stopping: Boolean): FocusActionResult? = when {
        lockEnd != 0L -> FocusActionResult.BlockedByLock
        !stopping && (manual || scheduled) -> FocusActionResult.AlreadyActive
        !stopping || manual -> null
        scheduled -> FocusActionResult.ScheduledRuleCannotStop
        else -> FocusActionResult.NotActive
    }
}

internal fun focusAccess(
    session: FocusSession?,
    rules: List<FocusRule>,
    now: Long,
    zone: ZoneId,
): FocusAccess {
    val local = Instant.ofEpochMilli(now).atZone(zone).toLocalDateTime()
    val scheduled = rules.filter { it.isActiveAt(local) }
    // Check every overlapping lock, even if a manual session masks the scheduled summary.
    val scheduledLock = scheduled.filter { it.isLocked && it.lockEndTime > now }.maxOfOrNull { it.lockEndTime }
    val manualLock = session?.takeIf {
        it.isActive && it.endTime > now && it.isLocked && it.lockEndTime > now
    }?.lockEndTime
    return FocusAccess(
        session?.isValidAt(now) == true && session.isManual,
        scheduled.isNotEmpty(),
        maxOf(manualLock ?: 0, scheduledLock ?: 0),
    )
}

object WidgetActionCoordinator {
    suspend fun startQuickFocusFromTile(): FocusActionResult = withContext(Dispatchers.IO) {
        val rule = tilePreset(DbSet.focusRuleDao.getEnabledList(), widgetConfigFlow.value.lastUsedQuickFocusRuleId)
            ?: return@withContext FocusActionResult.NoPresetAvailable
        startQuickFocusRule(rule.id)
    }

    suspend fun startQuickFocusRule(ruleId: Long): FocusActionResult = withContext(Dispatchers.IO) {
        val result = DbSet.withTransaction {
            val rules = DbSet.focusRuleDao.getEnabledList()
            val rule = quickPresets(rules).find { it.id == ruleId }
                ?: return@withTransaction FocusActionResult.RuleNotFoundOrInvalid
            access(rules).rejection(stopping = false)?.let { return@withTransaction it }
            val started = FocusModeEngine.startManualSession(
                durationMinutes = rule.durationMinutes,
                whitelistApps = rule.getWhitelistPackages(),
                interceptMessage = rule.interceptMessage,
                isLocked = rule.isLocked,
                sessionName = rule.name,
                ruleId = rule.id,
            )
            if (!started) return@withTransaction FocusActionResult.BlockedByLock
            FocusActionResult.Started(rule.id, widgetLabel(rule.name), rule.durationMinutes, rule.isLocked)
        }
        if (result is FocusActionResult.Started) {
            setLastUsedQuickFocusRuleId(ruleId)
        }
        WidgetRefreshCoordinator.requestRefresh(RefreshScope.FOCUS, RefreshScope.DAILY_RHYTHM, RefreshScope.TILES)
        result
    }

    suspend fun stopManualFocus(expectedStartedAt: Long?): FocusActionResult = withContext(Dispatchers.IO) {
        val result = DbSet.withTransaction {
            access(DbSet.focusRuleDao.getEnabledList()).rejection(stopping = true)?.let { return@withTransaction it }
            val active = DbSet.focusSessionDao.getSessionNow()
            if (expectedStartedAt == null || active?.startTime != expectedStartedAt) {
                return@withTransaction FocusActionResult.NotActive
            }
            FocusModeEngine.stopManualSession()
            FocusActionResult.Stopped
        }
        WidgetRefreshCoordinator.requestRefresh(RefreshScope.FOCUS, RefreshScope.DAILY_RHYTHM, RefreshScope.TILES)
        result
    }

    private suspend fun access(rules: List<FocusRule>) = focusAccess(
        DbSet.focusSessionDao.getSessionNow(), rules, System.currentTimeMillis(), ZoneId.systemDefault(),
    )
}
