package io.github.wskeei.swipegap.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import io.github.wskeei.swipegap.util.SelfControlInsightWindowPolicy
import java.math.BigDecimal
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy
import java.time.ZoneId

@Entity(tableName = "self_control_attempt")
data class SelfControlAttempt(
    @PrimaryKey
    @ColumnInfo(name = "event_key") val eventKey: String,
    @ColumnInfo(name = "event_kind") val eventKind: Int,
    @ColumnInfo(name = "last_occurred_at") val lastOccurredAt: Long,
    @ColumnInfo(name = "daily_open_count") val dailyOpenCount: Long? = null,
) {
    companion object {
        const val KIND_APP_BLOCKER = 1
        const val KIND_SELECTOR_INTERCEPT = 2
        const val KIND_URL_INTERCEPT = 3
        const val KIND_FOCUS_INTERCEPT = 4
        const val KIND_USAGE_GUARD_CANCELLED = 5

        fun isInterceptKind(kind: Int): Boolean =
            kind == KIND_APP_BLOCKER ||
                kind == KIND_SELECTOR_INTERCEPT ||
                kind == KIND_URL_INTERCEPT ||
                kind == KIND_FOCUS_INTERCEPT

        const val RETENTION_DAYS = 90L
        const val MAX_EVENT_ROWS = 10_000
        const val OVERLAY_HISTORY_LIMIT = 5
        const val RETENTION_MS = RETENTION_DAYS * 24L * 60L * 60L * 1_000L

        internal fun dayStart(at: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
            UsageGuardQuotaPolicy.localDayRange(at, zone).first

        internal fun monotonicAnchor(previousAt: Long?, currentAt: Long): Long {
            return maxOf(previousAt ?: currentAt, currentAt)
        }
    }

    data class DailyCounts(val blocks: Long, val opens: Long? = null)

    data class RecordedAttemptInsight(
        val previousOccurredAt: Long?,
        val recentCompletedIntervalsMs: List<Long> = emptyList(),
        val samples: List<SelfControlInsightWindowPolicy.IntervalSample> = emptyList(),
        val currentEventId: Long? = null,
        val dailyCounts: DailyCounts? = null,
    )

    @Dao
    interface SelfControlAttemptDao {
        @Query("SELECT MAX(occurred_at) FROM self_control_attempt_event WHERE subject_id IN (:packages)")
        suspend fun latestAttemptForPackages(packages: List<String>): Long?

        @Query("SELECT * FROM self_control_attempt WHERE event_key = :eventKey LIMIT 1")
        suspend fun getByKey(eventKey: String): SelfControlAttempt?

        @Insert(onConflict = OnConflictStrategy.REPLACE)
        suspend fun insert(attempt: SelfControlAttempt)

        @Insert(onConflict = OnConflictStrategy.REPLACE)
        suspend fun insertEvent(event: SelfControlAttemptEvent): Long

        @Query(
            """
            SELECT interval_ms FROM self_control_attempt_event
            WHERE event_key = :eventKey
              AND interval_ms IS NOT NULL
              AND interval_ms >= 0
            ORDER BY occurred_at DESC, id DESC
            LIMIT :limit
            """
        )
        suspend fun queryRecentCompletedIntervals(eventKey: String, limit: Int): List<Long>

        @Query(
            """
            SELECT * FROM self_control_attempt_event
            WHERE event_key = :eventKey
              AND occurred_at >= :startAt
              AND occurred_at <= :endAt
              AND interval_ms IS NOT NULL
              AND interval_ms >= 0
            ORDER BY occurred_at ASC, id ASC
            """
        )
        suspend fun queryByEventKeyAndOccurredAtRange(
            eventKey: String,
            startAt: Long,
            endAt: Long,
        ): List<SelfControlAttemptEvent>

        @Query(
            """
            SELECT * FROM self_control_attempt_event
            WHERE occurred_at >= :startAt AND occurred_at < :endAt
            ORDER BY occurred_at ASC, id ASC
            """
        )
        fun queryByOccurredAtRange(startAt: Long, endAt: Long): Flow<List<SelfControlAttemptEvent>>

        // Keep the opaque rule ID only for clustering. URL names and event keys never enter Home.
        @Query(
            """
            SELECT id, occurred_at, event_kind, subject_id, interval_ms,
                   CASE WHEN event_kind = ${SelfControlAttempt.KIND_URL_INTERCEPT} THEN '' ELSE subject_label END AS subject_label,
                   CASE WHEN event_kind = ${SelfControlAttempt.KIND_SELECTOR_INTERCEPT} THEN event_key ELSE '' END AS event_key
            FROM self_control_attempt_event
            WHERE occurred_at >= :startAt AND occurred_at < :endAt
              AND event_kind IN (${SelfControlAttempt.KIND_APP_BLOCKER}, ${SelfControlAttempt.KIND_SELECTOR_INTERCEPT},
                  ${SelfControlAttempt.KIND_URL_INTERCEPT}, ${SelfControlAttempt.KIND_FOCUS_INTERCEPT},
                  ${SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED})
            ORDER BY occurred_at, event_kind, id
            """
        )
        fun filmAttempts(startAt: Long, endAt: Long): Flow<List<SelfControlAttemptEvent>>

        @Query("SELECT event_kind FROM self_control_attempt_event WHERE occurred_at >= :startAt AND occurred_at < :endAt")
        fun eventKinds(startAt: Long, endAt: Long): Flow<List<Int>>

        // Include first-ever blocks, which have no interval and are absent from chart samples.
        @Query(
            """
            SELECT COUNT(*) FROM self_control_attempt_event
            WHERE event_key = :key AND occurred_at BETWEEN :start AND :now
            """
        )
        suspend fun countBlocks(key: String, start: Long, now: Long): Long

        @Query("SELECT COUNT(*) FROM self_control_attempt_event")
        suspend fun countEvents(): Int

        @Query("DELETE FROM self_control_attempt_event WHERE occurred_at < :cutoffAt")
        suspend fun deleteEventsBefore(cutoffAt: Long): Int

        @Query(
            """
            DELETE FROM self_control_attempt_event
            WHERE id IN (
                SELECT id FROM self_control_attempt_event
                ORDER BY occurred_at ASC, id ASC
                LIMIT :limit
            )
            """
        )
        suspend fun deleteOldestEvents(limit: Int): Int

        @Query("DELETE FROM self_control_attempt WHERE last_occurred_at < :cutoffAt")
        suspend fun deleteAttemptsBefore(cutoffAt: Long): Int

        @Query("SELECT COUNT(*) FROM self_control_attempt")
        suspend fun countAttempts(): Int

        @Query(
            """
            DELETE FROM self_control_attempt
            WHERE event_key IN (
                SELECT event_key FROM self_control_attempt
                ORDER BY last_occurred_at ASC, event_key ASC
                LIMIT :limit
            )
            """
        )
        suspend fun deleteOldestAttempts(limit: Int): Int

        private suspend fun trimAttempts(cutoffAt: Long) {
            deleteAttemptsBefore(cutoffAt)
            val attemptTotal = countAttempts()
            if (attemptTotal > MAX_EVENT_ROWS) {
                deleteOldestAttempts(attemptTotal - MAX_EVENT_ROWS)
            }
        }

        @Transaction
        suspend fun recordAndGetPrevious(attempt: SelfControlAttempt): Long? {
            val previous = getByKey(attempt.eventKey)
            if (previous == null || attempt.lastOccurredAt >= previous.lastOccurredAt) {
                val start = dayStart(attempt.lastOccurredAt)
                val opens = if (attempt.eventKind == KIND_APP_BLOCKER) {
                    val prior = previous?.takeIf { it.lastOccurredAt >= start }?.dailyOpenCount
                        ?: countBlocks(attempt.eventKey, start, attempt.lastOccurredAt)
                    prior + 1
                } else null
                insert(attempt.copy(dailyOpenCount = opens))
                trimAttempts((attempt.lastOccurredAt - RETENTION_MS).coerceAtLeast(0L))
            }
            return previous?.lastOccurredAt
        }

        @Transaction
        suspend fun recordEventAndGetInsight(
            event: SelfControlAttemptEvent,
            continuingVisit: Boolean = false,
        ): RecordedAttemptInsight {
            val previous = getByKey(event.eventKey)
            val rollback = previous != null && previous.lastOccurredAt > event.occurredAt
            val counts = if (!rollback && isInterceptKind(event.eventKind)) {
                val start = dayStart(event.occurredAt)
                val priorBlocks = countBlocks(event.eventKey, start, event.occurredAt)
                val opens = if (event.eventKind == KIND_APP_BLOCKER) {
                    // Upgrades can recover today's blocks but have no history of allowed entries.
                    val prior = previous?.takeIf { it.lastOccurredAt >= start }?.dailyOpenCount ?: priorBlocks
                    // A schedule boundary can mount a blocker without another foreground entry.
                    if (continuingVisit) prior else prior + 1
                } else null
                DailyCounts(blocks = priorBlocks + 1, opens = opens)
            } else null
            val intervalMs = previous?.lastOccurredAt?.let { previousAt ->
                event.occurredAt.takeIf { it >= previousAt }?.minus(previousAt)
            }
            val currentEventId = insertEvent(event.copy(intervalMs = intervalMs))
            insert(
                SelfControlAttempt(
                    eventKey = event.eventKey,
                    eventKind = event.eventKind,
                    // A clock rollback must not move the per-key anchor backwards. The
                    // rollback event is still retained for audit/history, but the next
                    // valid event must be measured from the last monotonic anchor.
                    dailyOpenCount = if (rollback) previous.dailyOpenCount else counts?.opens,
                    lastOccurredAt = monotonicAnchor(previous?.lastOccurredAt, event.occurredAt),
                ),
            )

            val cutoffAt = BigDecimal.valueOf(event.occurredAt)
                .subtract(BigDecimal.valueOf(RETENTION_MS))
                .max(BigDecimal.ZERO)
                .toLong()
            deleteEventsBefore(cutoffAt)
            val total = countEvents()
            if (total > MAX_EVENT_ROWS) {
                deleteOldestEvents(total - MAX_EVENT_ROWS)
            }

            trimAttempts(cutoffAt)

            val samples = queryByEventKeyAndOccurredAtRange(
                eventKey = event.eventKey,
                startAt = cutoffAt,
                endAt = event.occurredAt,
            ).map { row ->
                SelfControlInsightWindowPolicy.IntervalSample(
                    id = row.id,
                    occurredAtEpochMs = row.occurredAt,
                    gapMs = row.intervalMs,
                    requestedDurationMinutes = null,
                )
            }

            return RecordedAttemptInsight(
                previousOccurredAt = previous?.lastOccurredAt,
                recentCompletedIntervalsMs = samples.mapNotNull { it.gapMs }
                    .takeLast(OVERLAY_HISTORY_LIMIT),
                samples = samples,
                currentEventId = currentEventId,
                dailyCounts = counts,
            )
        }
    }
}
