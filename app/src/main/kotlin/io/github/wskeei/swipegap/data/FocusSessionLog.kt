package io.github.wskeei.swipegap.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import io.github.wskeei.swipegap.db.DbSet
import kotlinx.coroutines.flow.Flow

/**
 * Append-only local history of Focus Mode sessions (both manual sessions and scheduled rules).
 *
 * The singleton [FocusSession] row only tracks the currently active manual session and overwrites
 * prior sessions; this table preserves completed and stopped sessions for daily timelines and
 * weekly reports.
 */
@Entity(
    tableName = "focus_session_log",
    indices = [
        Index(value = ["started_at"]),
        Index(value = ["ended_at"]),
        Index(value = ["rule_id", "started_at"]),
    ],
)
data class FocusSessionLog(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id") val id: Long = 0L,
    @ColumnInfo(name = "rule_id") val ruleId: Long? = null,
    @ColumnInfo(name = "session_label") val sessionLabel: String,
    @ColumnInfo(name = "is_manual") val isManual: Boolean,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "planned_end_at") val plannedEndAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long = 0L,
    @ColumnInfo(name = "end_reason") val endReason: Int = END_ACTIVE,
) {
    companion object {
        const val END_ACTIVE = 0
        const val END_COMPLETED = 1
        const val END_MANUAL_STOP = 2
        const val END_RULE_ENDED = 3
        const val END_REPLACED = 4

        const val RETENTION_DAYS = 180L
        const val RETENTION_MS = RETENTION_DAYS * 24L * 60L * 60L * 1_000L
        const val MAX_ROWS = 5_000
    }
}

@Dao
interface FocusSessionLogDao {
    @Insert
    suspend fun insert(log: FocusSessionLog): Long

    @Query(
        """
        SELECT * FROM focus_session_log
        WHERE started_at < :endAt
          AND (
              (ended_at = 0 AND planned_end_at > :startAt)
              OR (ended_at > :startAt)
          )
        ORDER BY started_at ASC, id ASC
        """
    )
    fun queryOverlappingRange(startAt: Long, endAt: Long): Flow<List<FocusSessionLog>>

    @Query(
        """
        UPDATE focus_session_log
        SET ended_at = CASE WHEN :endReason = 4 THEN MIN(:endedAt, planned_end_at) ELSE :endedAt END, end_reason = :endReason
        WHERE ended_at = 0 AND is_manual = :isManual AND started_at <= :endedAt
        """
    )
    suspend fun closeActiveByManualFlag(isManual: Boolean, endedAt: Long, endReason: Int): Int

    @Query(
        """
        UPDATE focus_session_log
        SET ended_at = CASE WHEN :endReason = 4 THEN MIN(:endedAt, planned_end_at) ELSE :endedAt END, end_reason = :endReason
        WHERE ended_at = 0 AND rule_id = :ruleId AND started_at <= :endedAt
        """
    )
    suspend fun closeActiveByRuleId(ruleId: Long, endedAt: Long, endReason: Int): Int

    @Query("SELECT COUNT(*) FROM focus_session_log")
    suspend fun countAll(): Int

    @Query("DELETE FROM focus_session_log WHERE started_at < :cutoffEpochMs")
    suspend fun deleteOlderThan(cutoffEpochMs: Long): Int

    @Query(
        """
        DELETE FROM focus_session_log WHERE id IN (
            SELECT id FROM focus_session_log ORDER BY started_at ASC, id ASC LIMIT :limit
        )
        """
    )
    suspend fun deleteOldest(limit: Int): Int

    @Transaction
    suspend fun prune(nowEpochMs: Long) {
        val retention = FocusSessionLog.RETENTION_MS
        if (nowEpochMs >= Long.MIN_VALUE + retention) deleteOlderThan(nowEpochMs - retention)
        val excess = countAll() - FocusSessionLog.MAX_ROWS
        if (excess > 0) deleteOldest(excess)
    }
}

object FocusSessionLogRepository {
    suspend fun recordSessionStarted(
        ruleId: Long?,
        sessionLabel: String,
        isManual: Boolean,
        startedAt: Long,
        plannedEndAt: Long,
    ) = DbSet.withTransaction {
        val dao = DbSet.focusSessionLogDao
        dao.closeActiveByManualFlag(
            isManual = isManual,
            endedAt = startedAt,
            endReason = FocusSessionLog.END_REPLACED,
        )
        dao.insert(
            FocusSessionLog(
                ruleId = ruleId,
                sessionLabel = sessionLabel.trim().take(64),
                isManual = isManual,
                startedAt = startedAt,
                plannedEndAt = plannedEndAt.coerceAtLeast(startedAt),
                endedAt = 0L,
                endReason = FocusSessionLog.END_ACTIVE,
            ),
        )
        dao.prune(startedAt)
    }

    suspend fun closeActiveManualSession(endedAt: Long, endReason: Int) = DbSet.withTransaction {
        DbSet.focusSessionLogDao.closeActiveByManualFlag(
            isManual = true,
            endedAt = endedAt,
            endReason = endReason,
        )
    }

    suspend fun closeActiveScheduledSession(ruleId: Long, endedAt: Long, endReason: Int) = DbSet.withTransaction {
        DbSet.focusSessionLogDao.closeActiveByRuleId(
            ruleId = ruleId,
            endedAt = endedAt,
            endReason = endReason,
        )
    }
}
