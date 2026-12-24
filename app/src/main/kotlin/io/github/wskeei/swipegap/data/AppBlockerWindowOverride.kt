package io.github.wskeei.swipegap.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "app_blocker_window_override",
    primaryKeys = ["target_type", "target_id", "rule_id"],
    indices = [
        Index(value = ["suppressed_until"]),
    ],
)
data class AppBlockerWindowOverride(
    @ColumnInfo(name = "target_type") val targetType: Int,
    @ColumnInfo(name = "target_id") val targetId: String,
    @ColumnInfo(name = "rule_id") val ruleId: Long,
    @ColumnInfo(name = "window_key") val windowKey: String,
    @ColumnInfo(name = "ended_at") val endedAt: Long,
    @ColumnInfo(name = "suppressed_until") val suppressedUntil: Long,
)

@Dao
interface AppBlockerWindowOverrideDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(override: AppBlockerWindowOverride)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(overrides: List<AppBlockerWindowOverride>)

    @Query("SELECT * FROM app_blocker_window_override WHERE suppressed_until > :nowEpochMs")
    fun queryActive(nowEpochMs: Long): Flow<List<AppBlockerWindowOverride>>

    @Query("SELECT * FROM app_blocker_window_override")
    fun queryAll(): Flow<List<AppBlockerWindowOverride>>

    @Query("DELETE FROM app_blocker_window_override WHERE suppressed_until <= :nowEpochMs")
    suspend fun deleteExpired(nowEpochMs: Long): Int

    @Query("DELETE FROM app_blocker_window_override WHERE rule_id = :ruleId")
    suspend fun deleteByRuleId(ruleId: Long)

    @Query("DELETE FROM app_blocker_window_override WHERE target_type = :targetType AND target_id = :targetId")
    suspend fun deleteByTarget(targetType: Int, targetId: String)
}
