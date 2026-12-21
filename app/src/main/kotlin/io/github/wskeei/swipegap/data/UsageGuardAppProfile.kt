package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import io.github.wskeei.swipegap.util.UsageGuardPolicy

@Entity(tableName = "usage_guard_app_profile")
data class UsageGuardAppProfile(
    @PrimaryKey
    @ColumnInfo(name = "app_id") val appId: String,
    @ColumnInfo(name = "selected_target") val selectedTarget: Boolean = false,
    @ColumnInfo(name = "global_whitelist") val globalWhitelist: Boolean = false,
    @ColumnInfo(name = "grant_mode") val grantMode: Int = UsageGuardPolicy.GRANT_MODE_RESUMABLE,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "daily_max_requests", defaultValue = "NULL") val dailyMaxRequests: Int? = null,
    @ColumnInfo(name = "daily_max_minutes", defaultValue = "NULL") val dailyMaxMinutes: Int? = null,
    @ColumnInfo(name = "lock_end_time", defaultValue = "0") val lockEndTime: Long = 0L,
    @ColumnInfo(name = "request_window_mode", defaultValue = "0")
    val requestWindowMode: Int = UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT,
    @ColumnInfo(name = "allowed_request_windows", defaultValue = "''")
    val allowedRequestWindowsJson: String = "",
) {
    val allowedRequestWindows: List<UsageGuardRequestWindowPolicy.AllowedRequestWindow>
        get() = UsageGuardRequestWindowPolicy.decodeWindows(allowedRequestWindowsJson)

    fun isCurrentlyLocked(now: Long = System.currentTimeMillis()) = lockEndTime > now

    @Dao
    interface UsageGuardAppProfileDao {
        @Insert(onConflict = OnConflictStrategy.REPLACE)
        suspend fun insert(profile: UsageGuardAppProfile)

        @Query("SELECT * FROM usage_guard_app_profile ORDER BY updated_at DESC")
        fun queryAll(): Flow<List<UsageGuardAppProfile>>

        @Query("SELECT * FROM usage_guard_app_profile")
        suspend fun getAllNow(): List<UsageGuardAppProfile>

        @Query("SELECT * FROM usage_guard_app_profile WHERE app_id = :appId LIMIT 1")
        suspend fun getByAppId(appId: String): UsageGuardAppProfile?

        @Query(
            """
            DELETE FROM usage_guard_app_profile
            WHERE selected_target = 0
              AND global_whitelist = 0
              AND grant_mode = :defaultGrantMode
              AND daily_max_requests IS NULL AND daily_max_minutes IS NULL AND lock_end_time <= 0
              AND request_window_mode = 0 AND allowed_request_windows = ''
            """
        )
        suspend fun deleteUnusedProfiles(defaultGrantMode: Int): Int
    }
}
