package io.github.wskeei.swipegap.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "positive_reinforcement_event",
    indices = [
        Index(value = ["occurred_at"]),
        Index(value = ["local_date"]),
        Index(value = ["event_type", "occurred_at"]),
    ],
)
data class PositiveReinforcementEvent(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id") override val id: Long = 0L,
    @ColumnInfo(name = "event_type") override val eventType: Int,
    @ColumnInfo(name = "target_key") val targetKey: String,
    @ColumnInfo(name = "target_label") val targetLabel: String,
    @ColumnInfo(name = "used_duration_ms") override val usedDurationMs: Long = 0L,
    @ColumnInfo(name = "saved_duration_ms") override val savedDurationMs: Long = 0L,
    @ColumnInfo(name = "planned_duration_ms") val plannedDurationMs: Long = 0L,
    @ColumnInfo(name = "local_date") override val localDate: String,
    @ColumnInfo(name = "occurred_at") override val occurredAt: Long,
) : GardenEvent {
    override val focusCategory: Int
        get() = if (eventType == TYPE_FOCUS_SESSION_COMPLETED || eventType == TYPE_FOCUS_MODE_ENTERED) {
            GardenEvent.classifyFocusCategory(targetLabel, usedDurationMs.takeIf { it > 0L } ?: plannedDurationMs)
        } else {
            GardenEvent.FOCUS_CATEGORY_GENERAL
        }

    companion object {
        const val TYPE_APP_BLOCKER_EARLY_END = GardenEvent.TYPE_APP_BLOCKER_EARLY_END
        const val TYPE_USAGE_GUARD_APP_EARLY_EXIT = GardenEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT
        const val TYPE_USAGE_GUARD_RULE_EARLY_EXIT = GardenEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT
        const val TYPE_USAGE_GUARD_REQUEST_RESISTED = GardenEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED
        const val TYPE_RULE_REQUEST_RESISTED = GardenEvent.TYPE_RULE_REQUEST_RESISTED
        const val TYPE_FOCUS_SESSION_COMPLETED = GardenEvent.TYPE_FOCUS_SESSION_COMPLETED
        const val TYPE_FOCUS_MODE_ENTERED = GardenEvent.TYPE_FOCUS_MODE_ENTERED
        const val TYPE_SLEEP_MODE_ENTERED = GardenEvent.TYPE_SLEEP_MODE_ENTERED
        const val RETENTION_DAYS = 365L
        const val RETENTION_MS = RETENTION_DAYS * 24L * 60L * 60L * 1_000L
        const val MAX_EVENT_ROWS = 20_000
    }
}

data class RewardDay(
    @ColumnInfo(name = "local_date") val date: String,
    val wins: Int,
    val saved: Long,
)

@Dao
interface PositiveReinforcementDao {
    // Only a committed grant for this exact target breaks a run of resisted requests.
    // Bound both sides by event time because the dispatcher can persist events asynchronously.
    @Query("""
        SELECT local_date, COUNT(*) AS wins, SUM(saved_duration_ms) AS saved
        FROM positive_reinforcement_event
        WHERE event_type = :eventType AND target_key = :targetKey AND occurred_at <= :atMs
          AND (:resetOnGrant = 0 OR occurred_at > COALESCE((
              SELECT MAX(granted_at) FROM usage_guard_record
              WHERE (target_key = :targetKey OR (target_key = '' AND app_id = :targetKey))
                AND granted_at < :atMs
          ), -1))
        GROUP BY local_date
    """)
    suspend fun rewardDays(eventType: Int, targetKey: String, atMs: Long, resetOnGrant: Boolean): List<RewardDay>


    @Insert
    suspend fun insert(event: PositiveReinforcementEvent): Long

    @Query("SELECT COUNT(*) FROM positive_reinforcement_event")
    suspend fun countAll(): Int

    @Query("SELECT COUNT(*) FROM positive_reinforcement_event WHERE event_type = :eventType")
    suspend fun countByType(eventType: Int): Int

    @Query("SELECT COUNT(*) FROM positive_reinforcement_event WHERE local_date = :localDate")
    suspend fun countForLocalDate(localDate: String): Int

    @Query("SELECT COALESCE(SUM(saved_duration_ms), 0) FROM positive_reinforcement_event")
    suspend fun sumSavedDurationMs(): Long

    @Query("SELECT DISTINCT local_date FROM positive_reinforcement_event ORDER BY local_date DESC")
    suspend fun queryDistinctLocalDates(): List<String>

    @Query("SELECT * FROM positive_reinforcement_event ORDER BY occurred_at DESC, id DESC")
    fun queryAllFlow(): Flow<List<PositiveReinforcementEvent>>

    @Query(
        """
        SELECT * FROM positive_reinforcement_event
        WHERE occurred_at >= :startAt AND occurred_at < :endAt
        ORDER BY occurred_at ASC, id ASC
        """
    )
    fun queryByOccurredAtRange(startAt: Long, endAt: Long): Flow<List<PositiveReinforcementEvent>>

    @Query("SELECT * FROM positive_reinforcement_event WHERE local_date >= :fromDate AND local_date < :untilDate ORDER BY occurred_at, id")
    suspend fun queryDateRange(fromDate: String, untilDate: String): List<PositiveReinforcementEvent>

    @Query("DELETE FROM positive_reinforcement_event WHERE occurred_at < :cutoffEpochMs")
    suspend fun deleteOlderThan(cutoffEpochMs: Long): Int

    @Query("""
        DELETE FROM positive_reinforcement_event WHERE id IN (
            SELECT id FROM positive_reinforcement_event ORDER BY occurred_at, id LIMIT :limit
        )
    """)
    suspend fun deleteOldest(limit: Int): Int

    @Transaction
    suspend fun prune(nowEpochMs: Long) {
        val retention = PositiveReinforcementEvent.RETENTION_MS
        if (nowEpochMs >= Long.MIN_VALUE + retention) deleteOlderThan(nowEpochMs - retention)
        val excess = countAll() - PositiveReinforcementEvent.MAX_EVENT_ROWS
        if (excess > 0) deleteOldest(excess)
    }
}
