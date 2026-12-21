package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy
import io.github.wskeei.swipegap.util.UsageRequestRhythmPolicy
import io.github.wskeei.swipegap.data.UsageGuardRecord.UsageGuardRecordDao
import java.time.ZoneId

/**
 * Keeps multi-step usage-record writes atomic without making Room process default DAO methods.
 * The DAO remains a thin SQL contract; this repository owns the domain transaction semantics.
 */
object UsageGuardRecordRepository {
    suspend fun closeRecordFromActiveUse(
        id: Long,
        endedAt: Long,
        endReason: Int,
    ): Int = DbSet.withTransaction {
        DbSet.usageGuardRecordDao.closeRecordFromActiveUse(id, endedAt, endReason)
    }

    sealed interface SubmitRequestResult {
        data class Accepted(val recordId: Long) : SubmitRequestResult
        data class QuotaExceeded(val status: UsageGuardQuotaPolicy.QuotaStatus) : SubmitRequestResult
        data class OutsideAllowedWindow(val status: UsageGuardRequestWindowPolicy.WindowStatus) : SubmitRequestResult
    }

    suspend fun loadWindowStatus(
        appId: String,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): UsageGuardRequestWindowPolicy.WindowStatus = DbSet.withTransaction {
        evaluateWindow(DbSet.usageGuardAppProfileDao.getByAppId(appId), nowEpochMs, zoneId)
    }

    private fun evaluateWindow(profile: UsageGuardAppProfile?, nowEpochMs: Long, zoneId: ZoneId) =
        UsageGuardRequestWindowPolicy.evaluate(
            profile?.requestWindowMode ?: UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT,
            profile?.allowedRequestWindows.orEmpty(),
            storeFlow.value.usageGuardDefaultAllowedRequestWindows,
            nowEpochMs,
            zoneId,
        )

    suspend fun loadQuotaStatus(
        targetKey: String,
        quotaLimit: UsageGuardQuotaPolicy.QuotaLimit,
        nowEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ) = DbSet.withTransaction {
        readQuota(DbSet.usageGuardRecordDao, targetKey, quotaLimit, nowEpochMs, zoneId)
    }

    private suspend fun readQuota(
        dao: UsageGuardRecordDao,
        targetKey: String,
        quotaLimit: UsageGuardQuotaPolicy.QuotaLimit,
        nowEpochMs: Long,
        zoneId: ZoneId,
    ): UsageGuardQuotaPolicy.QuotaStatus {
        val (start, end) = UsageGuardQuotaPolicy.localDayRange(nowEpochMs, zoneId)
        val usage = UsageGuardQuotaPolicy.QuotaUsage(
            dao.countRequestsForTarget(targetKey, start, end),
            dao.sumRequestedMinutesForTarget(targetKey, start, end),
        )
        return UsageGuardQuotaPolicy.evaluate(quotaLimit, usage, nowEpochMs, zoneId)
    }

    // Intent limits are presentation hints. Re-read policy in the same transaction as the grant.
    suspend fun submitConfiguredRequest(
        record: UsageGuardRecord,
        replacedAt: Long,
        ruleKey: Triple<Long, String, Int>?,
    ) = DbSet.withTransaction {
        val settings = storeFlow.value
        val rule = ruleKey
        val defaultMode = settings.usageGuardDefaultGrantMode
        val zoneId = ZoneId.systemDefault()
        val mode: Int
        val windowStatus: UsageGuardRequestWindowPolicy.WindowStatus?
        val limit = if (rule != null) {
            windowStatus = null
            val config = DbSet.ruleUsageRequestConfigDao.get(rule.first, rule.second, rule.third)
            check(config?.enabled == true)
            check(record.effectiveTargetKey == UsageGuardPolicy.ruleTargetKey(rule.first, rule.second, rule.third))
            check(rule.second.isEmpty() || rule.second == record.appId)
            mode = UsageGuardPolicy.resolveGrantMode(config.grantMode, defaultMode)
            UsageGuardQuotaPolicy.effectiveLimit(config.dailyMaxRequests, config.dailyMaxMinutes, null, null)
        } else {
            check(record.effectiveTargetKey == record.appId)
            val profile = DbSet.usageGuardAppProfileDao.getByAppId(record.appId)
            windowStatus = evaluateWindow(profile, System.currentTimeMillis(), zoneId)
            mode = profile?.grantMode ?: defaultMode
            UsageGuardQuotaPolicy.effectiveLimit(
                profile?.dailyMaxRequests, profile?.dailyMaxMinutes,
                settings.usageGuardDefaultDailyMaxRequests, settings.usageGuardDefaultDailyMaxMinutes,
            )
        }
        check(record.reasonText.length >= settings.usageGuardMinReasonLength)
        submitInTransaction(DbSet.usageGuardRecordDao, record.copy(grantMode = mode), replacedAt, limit,
            record.requestedAt, zoneId, windowStatus)
    }

    suspend fun submitRequestWithinQuota(
        record: UsageGuardRecord,
        replacedAt: Long,
        quotaLimit: UsageGuardQuotaPolicy.QuotaLimit,
        nowEpochMs: Long = record.requestedAt,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): SubmitRequestResult = DbSet.withTransaction {
        submitInTransaction(DbSet.usageGuardRecordDao, record, replacedAt, quotaLimit, nowEpochMs, zoneId)
    }

    internal suspend fun submitInTransaction(
        dao: UsageGuardRecordDao,
        record: UsageGuardRecord,
        replacedAt: Long,
        quotaLimit: UsageGuardQuotaPolicy.QuotaLimit,
        nowEpochMs: Long,
        zoneId: ZoneId,
        windowStatus: UsageGuardRequestWindowPolicy.WindowStatus? = null,
    ): SubmitRequestResult {
        if (windowStatus != null && !windowStatus.isAllowed) {
            return SubmitRequestResult.OutsideAllowedWindow(windowStatus)
        }
        require(record.requestedDurationMinutes > 0)
        val status = readQuota(dao, record.effectiveTargetKey, quotaLimit, nowEpochMs, zoneId)
        val check = UsageGuardQuotaPolicy.checkRequestedDuration(record.requestedDurationMinutes, status)
        if (check != UsageGuardQuotaPolicy.DurationQuotaCheck.Allowed) {
            return SubmitRequestResult.QuotaExceeded(status)
        }
        return SubmitRequestResult.Accepted(insertInTransaction(dao, record, replacedAt))
    }

    suspend fun insertRequestWithGap(
        record: UsageGuardRecord,
        replacedAt: Long,
    ): Long = DbSet.withTransaction {
        insertInTransaction(DbSet.usageGuardRecordDao, record, replacedAt)
    }

    private suspend fun insertInTransaction(
        dao: UsageGuardRecordDao,
        record: UsageGuardRecord,
        replacedAt: Long,
    ): Long {
        val key = record.effectiveTargetKey
        val active = dao.getActiveRecord(key)
        val gap = if (active != null) {
            dao.closeRecord(
                id = active.id,
                endedAt = replacedAt,
                endReason = UsageGuardRecord.END_REASON_REPLACED,
            )
            null
        } else {
            val previous = dao.getLatestRecord(key)
            UsageRequestRhythmPolicy.gapMs(
                lastUsageEndedAt = previous?.lastUsageEndedAt,
                requestedAt = record.requestedAt,
            )
        }
        return dao.insert(
            record.copy(
                targetKey = key,
                lastUsageEndedAt = null,
                requestGapMs = gap,
            )
        )
    }
}
