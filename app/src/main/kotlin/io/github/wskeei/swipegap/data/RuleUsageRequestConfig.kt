package io.github.wskeei.swipegap.data

import androidx.room.*
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "rule_usage_request_config",
    indices = [Index(value = ["subs_id", "app_id", "group_key"], unique = true)],
)
data class RuleUsageRequestConfig(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id") val id: Long = 0,
    @ColumnInfo(name = "subs_id") val subsId: Long,
    @ColumnInfo(name = "app_id", defaultValue = "''") val appId: String = "",
    @ColumnInfo(name = "group_key") val groupKey: Int,
    @ColumnInfo(name = "enabled", defaultValue = "0") val enabled: Boolean = false,
    @ColumnInfo(name = "grant_mode", defaultValue = "-1") val grantMode: Int = UsageGuardPolicy.GRANT_MODE_FOLLOW_DEFAULT,
    @ColumnInfo(name = "daily_max_requests", defaultValue = "NULL") val dailyMaxRequests: Int? = null,
    @ColumnInfo(name = "daily_max_minutes", defaultValue = "NULL") val dailyMaxMinutes: Int? = null,
    @ColumnInfo(name = "updated_at", defaultValue = "0") val updatedAt: Long = 0L,
) {
    @Dao
    interface RuleUsageRequestConfigDao {
        @Insert(onConflict = OnConflictStrategy.REPLACE)
        suspend fun insert(config: RuleUsageRequestConfig): Long

        @Query("SELECT * FROM rule_usage_request_config WHERE subs_id = :subsId AND app_id = :appId AND group_key = :groupKey")
        suspend fun get(subsId: Long, appId: String, groupKey: Int): RuleUsageRequestConfig?

        @Query("SELECT * FROM rule_usage_request_config WHERE subs_id = :subsId AND app_id = :appId AND group_key = :groupKey")
        fun getFlow(subsId: Long, appId: String, groupKey: Int): Flow<RuleUsageRequestConfig?>

        @Query("SELECT * FROM rule_usage_request_config")
        fun queryAll(): Flow<List<RuleUsageRequestConfig>>

        @Query("SELECT * FROM rule_usage_request_config WHERE enabled = 1")
        fun queryEnabled(): Flow<List<RuleUsageRequestConfig>>

        @Query("SELECT * FROM rule_usage_request_config WHERE enabled = 1 AND grant_mode = -1")
        suspend fun followingDefaultNow(): List<RuleUsageRequestConfig>

        @Query("DELETE FROM rule_usage_request_config WHERE subs_id = :subsId AND app_id = :appId AND group_key = :groupKey")
        suspend fun delete(subsId: Long, appId: String, groupKey: Int)

        @Transaction
        suspend fun upsertByKey(config: RuleUsageRequestConfig) {
            val current = get(config.subsId, config.appId, config.groupKey)
            insert(config.copy(id = current?.id ?: 0L))
        }
    }
}
