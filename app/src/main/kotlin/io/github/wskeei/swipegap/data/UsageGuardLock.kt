package io.github.wskeei.swipegap.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "usage_guard_lock")
data class UsageGuardLock(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: Long = 1,  // 单例

    @ColumnInfo(name = "is_locked") val isLocked: Boolean = false,

    @ColumnInfo(name = "lock_end_time") val lockEndTime: Long = 0,
) {
    /**
     * 检查是否已锁定
     */
    val isCurrentlyLocked: Boolean
        get() = isCurrentlyLocked(System.currentTimeMillis())

    fun isCurrentlyLocked(now: Long) = isLocked && lockEndTime > now

    companion object {
        val EMPTY = UsageGuardLock(
            id = 1,
            isLocked = false,
            lockEndTime = 0
        )
    }

    @Dao
    interface UsageGuardLockDao {
        @Query("SELECT * FROM usage_guard_lock WHERE id = 1")
        fun getLock(): Flow<UsageGuardLock?>

        @Query("SELECT * FROM usage_guard_lock WHERE id = 1")
        suspend fun getLockNow(): UsageGuardLock?

        @Insert(onConflict = OnConflictStrategy.REPLACE)
        suspend fun insert(lock: UsageGuardLock)

        @Query("UPDATE usage_guard_lock SET is_locked = 0 WHERE id = 1")
        suspend fun unlock()
    }
}
