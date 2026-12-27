package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId

object PositiveReinforcementRepository {
    suspend fun recordAndBuildSnapshot(
        eventType: Int,
        targetKey: String,
        targetLabel: String,
        isGroupTarget: Boolean = false,
        usedDurationMs: Long = 0L,
        savedDurationMs: Long = 0L,
        plannedDurationMs: Long = 0L,
        occurredAt: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): PositiveReinforcementPolicy.Snapshot = DbSet.withTransaction {
        val dao = DbSet.positiveReinforcementDao
        val date = PositiveReinforcementPolicy.localDateString(occurredAt, zoneId)
        dao.insert(
            PositiveReinforcementEvent(
                eventType = eventType,
                targetKey = targetKey,
                targetLabel = targetLabel,
                usedDurationMs = usedDurationMs,
                savedDurationMs = savedDurationMs,
                plannedDurationMs = plannedDurationMs,
                localDate = date,
                occurredAt = occurredAt,
            ),
        )
        dao.prune(occurredAt)
        val days = dao.rewardDays(
            eventType, targetKey, occurredAt, PositiveReinforcementPolicy.isResistedRequest(eventType),
        )
        val total = days.sumOf { it.wins }
        val today = days.first { it.date == date }.wins
        val streak = PositiveReinforcementPolicy.computeStreakDays(
            days.map { it.date }, LocalDate.parse(date),
        )
        val milestone = PositiveReinforcementPolicy.isMilestone(total, streak, today)
        PositiveReinforcementPolicy.Snapshot(
            eventType = eventType,
            targetKey = targetKey,
            targetLabel = targetLabel,
            isGroupTarget = isGroupTarget,
            usedDurationMs = usedDurationMs,
            savedDurationMs = savedDurationMs,
            plannedDurationMs = plannedDurationMs,
            totalSuccessCount = total,
            todaySuccessCount = today,
            typeSuccessCount = dao.countByType(eventType),
            streakDays = streak,
            totalSavedDurationMs = days.sumOf { it.saved },
            isMilestone = milestone,
            hapticTier = PositiveReinforcementPolicy.resolveHapticTier(eventType, milestone),
            occurredAt = occurredAt,
        )
    }

    fun observeSummaryFlow(
        todayProvider: () -> LocalDate = LocalDate::now,
    ): Flow<PositiveReinforcementPolicy.Summary> =
        DbSet.positiveReinforcementDao.queryAllFlow().map {
            PositiveReinforcementPolicy.summarize(it, todayProvider())
        }
}
