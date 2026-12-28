package io.github.wskeei.swipegap.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import io.github.wskeei.swipegap.util.UsageGuardPolicy

// A read-only projection. No request reason, rule pattern, or raw URL enters the film.
data class FilmRecord(
    val id: Long,
    val atMillis: Long,
    val appId: String,
    val kind: Int,
    val minutes: Int,
    val targetKey: String = "",
    val label: String = "",
) {
    companion object {
        const val GRANTED = 0
    }
}

data class UsageReviewRow(
    @ColumnInfo(name = "id") val id: Long,
    @ColumnInfo(name = "app_id") val appId: String,
    @ColumnInfo(name = "app_name") val appName: String,
    @ColumnInfo(name = "tag_names") val tagNames: List<String>,
    @ColumnInfo(name = "requested_duration_minutes") val requestedDurationMinutes: Int,
    @ColumnInfo(name = "requested_at") val requestedAt: Long,
    @ColumnInfo(name = "end_reason") val endReason: Int,
    @ColumnInfo(name = "request_gap_ms") val requestGapMs: Long?,
    @ColumnInfo(name = "target_key") val targetKey: String = "",
) {
    val effectiveTargetKey: String get() = targetKey.ifBlank { appId }
}

@Entity(
    tableName = "usage_guard_record",
    indices = [
        Index(value = ["target_key", "ended_at"]),
        Index(value = ["target_key", "requested_at"]),
        Index(value = ["app_id", "ended_at"]),
        Index(value = ["app_id", "requested_at"]),
    ],
)
data class UsageGuardRecord(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id") val id: Long = 0,
    @ColumnInfo(name = "app_id") val appId: String,
    @ColumnInfo(name = "app_name") val appName: String,
    @ColumnInfo(name = "tag_names") val tagNames: List<String>,
    @ColumnInfo(name = "reason_text") val reasonText: String,
    @ColumnInfo(name = "grant_mode") val grantMode: Int = UsageGuardPolicy.GRANT_MODE_RESUMABLE,
    @ColumnInfo(name = "requested_duration_minutes") val requestedDurationMinutes: Int,
    @ColumnInfo(name = "requested_at") val requestedAt: Long,
    @ColumnInfo(name = "granted_at") val grantedAt: Long,
    @ColumnInfo(name = "expires_at") val expiresAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long = 0L,
    @ColumnInfo(name = "end_reason") val endReason: Int = END_REASON_ACTIVE,
    @ColumnInfo(name = "last_usage_ended_at", defaultValue = "NULL") val lastUsageEndedAt: Long? = null,
    @ColumnInfo(name = "request_gap_ms", defaultValue = "NULL") val requestGapMs: Long? = null,
    @ColumnInfo(name = "target_key", defaultValue = "''") val targetKey: String = "",
) {
    val effectiveTargetKey: String get() = targetKey.ifBlank { appId }
    val isRuleTarget: Boolean get() = UsageGuardPolicy.isRuleTargetKey(effectiveTargetKey)

    data class TargetDailyUsage(
        @ColumnInfo(name = "target_key") val targetKey: String,
        @ColumnInfo(name = "request_count") val requestCount: Int,
        @ColumnInfo(name = "total_minutes") val totalMinutes: Int,
    )

    companion object {
        const val END_REASON_ACTIVE = 0
        const val END_REASON_EXPIRED = 1
        const val END_REASON_LEFT_APP = 2
        const val END_REASON_REPLACED = 3
        const val END_REASON_HOME_BUTTON = 4
        const val END_REASON_USER_TERMINATED = 5
    }

    @Dao
    interface UsageGuardRecordDao {
        @Query("""
            SELECT MAX(MAX(requested_at, ended_at, COALESCE(last_usage_ended_at, 0)))
            FROM usage_guard_record WHERE app_id IN (:packages)
        """)
        suspend fun latestActivityForPackages(packages: List<String>): Long?

        @Query("""
            SELECT request_gap_ms FROM usage_guard_record
            WHERE app_id IN (:packages) AND requested_at BETWEEN :startAt AND :now
              AND request_gap_ms > 0
        """)
        suspend fun requestGapsForPackages(packages: List<String>, startAt: Long, now: Long): List<Long>

        companion object {
            const val REVIEW_ROWS_QUERY_SQL = """
                SELECT id, app_id, app_name, tag_names, requested_duration_minutes,
                       requested_at, end_reason, request_gap_ms, target_key
                FROM usage_guard_record
                WHERE requested_at >= :startAt AND requested_at < :endAt
                ORDER BY requested_at ASC, id ASC
            """
        }

        @Insert(onConflict = OnConflictStrategy.REPLACE)
        suspend fun insert(record: UsageGuardRecord): Long

        @Query("SELECT * FROM usage_guard_record WHERE (target_key = :appId OR (target_key = '' AND app_id = :appId)) AND ended_at = 0 ORDER BY id DESC LIMIT 1")
        suspend fun getActiveRecord(appId: String): UsageGuardRecord?

        @Query(
            """
            SELECT * FROM usage_guard_record
            WHERE (target_key = :appId OR (target_key = '' AND app_id = :appId))
            ORDER BY requested_at DESC, id DESC
            LIMIT 1
            """
        )
        suspend fun getLatestRecord(appId: String): UsageGuardRecord?

        @Query(
            """
            SELECT * FROM usage_guard_record
            WHERE (target_key = :appId OR (target_key = '' AND app_id = :appId))
            ORDER BY requested_at DESC, id DESC
            LIMIT :limit
            """
        )
        suspend fun queryRecentRecords(appId: String, limit: Int): List<UsageGuardRecord>

        @Query(
            """
            SELECT * FROM usage_guard_record
            WHERE (target_key = :appId OR (target_key = '' AND app_id = :appId))
              AND (
                requested_at < :requestedAt
                OR (requested_at = :requestedAt AND id < :id)
              )
            ORDER BY requested_at DESC, id DESC
            LIMIT 1
            """
        )
        suspend fun getPreviousRecord(
            appId: String,
            requestedAt: Long,
            id: Long,
        ): UsageGuardRecord?

        @Query(
            """
            SELECT id, requested_at, requested_duration_minutes, last_usage_ended_at, request_gap_ms
            FROM usage_guard_record
            WHERE (target_key = :appId OR (target_key = '' AND app_id = :appId))
              AND requested_at >= :startAt
              AND requested_at <= :endAt
            ORDER BY requested_at ASC, id ASC
            """
        )
        suspend fun queryInsightRowsByAppAndRequestedAtRange(
            appId: String,
            startAt: Long,
            endAt: Long,
        ): List<UsageRequestInsightRow>

        @Query(
            """
            SELECT id, requested_at, requested_duration_minutes, last_usage_ended_at, request_gap_ms
            FROM usage_guard_record
            WHERE (target_key = :appId OR (target_key = '' AND app_id = :appId))
            ORDER BY requested_at DESC, id DESC
            LIMIT 1
            """
        )
        suspend fun getLatestInsightRow(appId: String): UsageRequestInsightRow?

        @Query("SELECT * FROM usage_guard_record WHERE app_id = :appId AND ended_at = 0 ORDER BY expires_at ASC, id DESC")
        suspend fun getActiveRecordsForApp(appId: String): List<UsageGuardRecord>

        @Query("SELECT COUNT(*) FROM usage_guard_record " +
            "WHERE (target_key = :targetKey OR (target_key = '' AND app_id = :targetKey)) " +
            "AND requested_at >= :startAt AND requested_at < :endAt")
        suspend fun countRequestsForTarget(targetKey: String, startAt: Long, endAt: Long): Int

        @Query("SELECT MIN(2147483647, COALESCE(SUM(requested_duration_minutes), 0)) FROM usage_guard_record " +
            "WHERE (target_key = :targetKey OR (target_key = '' AND app_id = :targetKey)) " +
            "AND requested_at >= :startAt AND requested_at < :endAt")
        suspend fun sumRequestedMinutesForTarget(targetKey: String, startAt: Long, endAt: Long): Int

        @Query("""
            SELECT CASE WHEN target_key != '' THEN target_key ELSE app_id END AS target_key,
                   COUNT(*) AS request_count, MIN(2147483647, SUM(requested_duration_minutes)) AS total_minutes
            FROM usage_guard_record WHERE requested_at >= :startAt AND requested_at < :endAt
            GROUP BY CASE WHEN target_key != '' THEN target_key ELSE app_id END
        """)
        fun queryDailyUsageByTarget(startAt: Long, endAt: Long): Flow<List<TargetDailyUsage>>

        @Query(REVIEW_ROWS_QUERY_SQL)
        fun queryReviewRowsByRequestedAtRange(
            startAt: Long,
            endAt: Long,
        ): Flow<List<UsageReviewRow>>

        @Query("SELECT * FROM usage_guard_record ORDER BY id DESC LIMIT :limit")
        fun queryLatest(limit: Int = 100): Flow<List<UsageGuardRecord>>

        @Query(
            """
            SELECT * FROM usage_guard_record
            WHERE requested_at >= :startAt AND requested_at < :endAt
            ORDER BY requested_at DESC
            """
        )
        fun queryByRequestedAtRange(startAt: Long, endAt: Long): Flow<List<UsageGuardRecord>>

        @Query(
            """
            SELECT * FROM usage_guard_record
            WHERE requested_at < :endAt
              AND (
                  (ended_at = 0 AND expires_at > :startAt)
                  OR (ended_at > :startAt)
                  OR (requested_at >= :startAt)
              )
            ORDER BY requested_at ASC, id ASC
            """
        )
        fun queryOverlappingRange(startAt: Long, endAt: Long): Flow<List<UsageGuardRecord>>

        @Query(
            """
            SELECT id, requested_at AS atMillis, app_id AS appId, 0 AS kind,
                   requested_duration_minutes AS minutes,
                   target_key AS targetKey,
                   app_name AS label
            FROM usage_guard_record
            WHERE requested_at >= :startAt AND requested_at < :endAt
            UNION ALL
            SELECT id, occurred_at AS atMillis,
                   CASE WHEN event_kind = ${SelfControlAttempt.KIND_URL_INTERCEPT}
                        THEN '' ELSE subject_id END AS appId,
                   event_kind AS kind, 0 AS minutes,
                   CASE WHEN event_kind IN (${SelfControlAttempt.KIND_SELECTOR_INTERCEPT}, ${SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED})
                        THEN event_key ELSE '' END AS targetKey,
                   CASE WHEN event_kind = ${SelfControlAttempt.KIND_URL_INTERCEPT}
                        THEN '' ELSE subject_label END AS label
            FROM self_control_attempt_event
            WHERE occurred_at >= :startAt AND occurred_at < :endAt
              AND event_kind IN (${SelfControlAttempt.KIND_APP_BLOCKER},
                  ${SelfControlAttempt.KIND_SELECTOR_INTERCEPT}, ${SelfControlAttempt.KIND_URL_INTERCEPT},
                  ${SelfControlAttempt.KIND_FOCUS_INTERCEPT}, ${SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED})
            ORDER BY atMillis, kind, id
            """
        )
        fun filmRecords(startAt: Long, endAt: Long): Flow<List<FilmRecord>>

        @Query("SELECT COUNT(*) FROM usage_guard_record WHERE requested_at >= :startAt AND requested_at < :endAt")
        fun countRequests(startAt: Long, endAt: Long): Flow<Int>

        @Query(
            "UPDATE usage_guard_record SET ended_at = :endedAt, end_reason = :endReason " +
                "WHERE id = :id AND ended_at = 0 AND :endedAt >= 0"
        )
        suspend fun closeRecord(id: Long, endedAt: Long, endReason: Int): Int

        @Query(
            """
            UPDATE usage_guard_record
            SET ended_at = :endedAt,
                end_reason = :endReason,
                last_usage_ended_at = CASE
                    WHEN last_usage_ended_at IS NULL OR last_usage_ended_at <= :endedAt
                    THEN :endedAt
                    ELSE last_usage_ended_at
                END
            WHERE id = :id AND ended_at = 0 AND :endedAt >= 0
            """
        )
        suspend fun closeRecordFromActiveUse(
            id: Long,
            endedAt: Long,
            endReason: Int,
        ): Int

        @Query(
            """
            UPDATE usage_guard_record
            SET last_usage_ended_at = :endedAt
            WHERE id = :id
              AND ended_at = 0
              AND :endedAt >= 0
              AND (
                    last_usage_ended_at IS NULL
                    OR last_usage_ended_at <= :endedAt
              )
            """
        )
        suspend fun markUsageEnded(id: Long, endedAt: Long): Int

        @Query(
            """
            UPDATE usage_guard_record
            SET last_usage_ended_at = NULL
            WHERE id = :id AND ended_at = 0
            """
        )
        suspend fun markUsageStarted(id: Long): Int

        @Query("UPDATE usage_guard_record SET app_id = :appId, last_usage_ended_at = NULL WHERE id = :id AND ended_at = 0")
        suspend fun resumeGlobalRule(id: Long, appId: String): Int

        @Query("UPDATE usage_guard_record SET end_reason = :endReason WHERE id = :id")
        suspend fun updateEndReason(id: Long, endReason: Int): Int
    }
}

/** The overlap query uses a strict end bound. Include exits exactly at local midnight. */
internal fun usageHistoryStart(startAt: Long): Long = if (startAt == Long.MIN_VALUE) startAt else startAt - 1L

internal fun UsageGuardRecord.earlyExitIn(startAt: Long, endAt: Long): Boolean =
    endReason == UsageGuardRecord.END_REASON_USER_TERMINATED &&
        endedAt in grantedAt until expiresAt && endedAt in startAt until endAt
