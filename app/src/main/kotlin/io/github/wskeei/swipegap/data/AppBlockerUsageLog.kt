package io.github.wskeei.swipegap.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "app_blocker_usage_log",
    indices = [
        Index(value = ["local_date", "target_type", "target_id"]),
        Index(value = ["target_type", "target_id", "window_key"]),
        Index(value = ["started_at"]),
    ],
)
data class AppBlockerUsageLog(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id") val id: Long = 0L,
    @ColumnInfo(name = "target_type") val targetType: Int,
    @ColumnInfo(name = "target_id") val targetId: String,
    @ColumnInfo(name = "target_label") val targetLabel: String,
    @ColumnInfo(name = "package_name") val packageName: String,
    @ColumnInfo(name = "rule_id") val ruleId: Long = 0L,
    @ColumnInfo(name = "local_date") val localDate: String,
    @ColumnInfo(name = "window_key") val windowKey: String,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long,
    @ColumnInfo(name = "duration_ms") val durationMs: Long,
)

data class WindowUsageTotal(
    @ColumnInfo(name = "target_type") val targetType: Int,
    @ColumnInfo(name = "target_id") val targetId: String,
    @ColumnInfo(name = "window_key") val windowKey: String,
    @ColumnInfo(name = "total_ms") val totalMs: Long,
)

@Dao
interface AppBlockerUsageLogDao {
    @Query("SELECT MAX(ended_at) FROM app_blocker_usage_log WHERE package_name IN (:packages)")
    suspend fun latestEndForPackages(packages: List<String>): Long?

    @Insert
    suspend fun insert(log: AppBlockerUsageLog): Long

    @Insert
    suspend fun insertAll(logs: List<AppBlockerUsageLog>)

    @Query("SELECT * FROM app_blocker_usage_log WHERE local_date BETWEEN :startDate AND :endDate ORDER BY started_at, id")
    fun queryByDateRange(startDate: String, endDate: String): Flow<List<AppBlockerUsageLog>>

    @Query("SELECT * FROM app_blocker_usage_log WHERE local_date BETWEEN :startDate AND :endDate ORDER BY started_at, id")
    suspend fun getByDateRange(startDate: String, endDate: String): List<AppBlockerUsageLog>

    @Query("SELECT * FROM app_blocker_usage_log WHERE window_key IN (:windowKeys) ORDER BY started_at, id")
    suspend fun queryByWindowKeys(windowKeys: List<String>): List<AppBlockerUsageLog>

    @Query("""SELECT COALESCE(SUM(duration_ms), 0) FROM app_blocker_usage_log
        WHERE target_type = :targetType AND target_id = :targetId AND window_key = :windowKey""")
    suspend fun sumDurationForWindow(targetType: Int, targetId: String, windowKey: String): Long

    @Query("""SELECT target_type, target_id, window_key, SUM(duration_ms) AS total_ms
        FROM app_blocker_usage_log WHERE started_at >= :sinceEpochMs
        GROUP BY target_type, target_id, window_key""")
    fun queryWindowTotalsSince(sinceEpochMs: Long): Flow<List<WindowUsageTotal>>

    @Query("DELETE FROM app_blocker_usage_log WHERE started_at < :cutoffEpochMs")
    suspend fun deleteOlderThan(cutoffEpochMs: Long): Int

    @Query("SELECT COUNT(*) FROM app_blocker_usage_log")
    suspend fun countAll(): Int

    @Query("""DELETE FROM app_blocker_usage_log WHERE id IN
        (SELECT id FROM app_blocker_usage_log ORDER BY started_at, id LIMIT :limit)""")
    suspend fun deleteOldest(limit: Int): Int

    @Transaction
    suspend fun prune(nowEpochMs: Long) {
        deleteOlderThan(nowEpochMs - 180L * 86_400_000)
        val excess = countAll() - 20_000
        if (excess > 0) deleteOldest(excess)
    }
}
