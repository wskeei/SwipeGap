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
 * Append-only local audit of rule enable, temporary disable, and auto-reenable transitions.
 *
 * Enables per-rule analytics: identifying rules that are frequently disabled temporarily, and
 * observing interval changes before vs. after a rule was enabled without claiming causality.
 * Labels are sanitized to avoid storing raw URL paths, query strings, or accessibility node text.
 */
@Entity(
    tableName = "rule_lifecycle_event",
    indices = [
        Index(value = ["rule_key", "occurred_at"]),
        Index(value = ["action", "occurred_at"]),
        Index(value = ["occurred_at"]),
    ],
)
data class RuleLifecycleEvent(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id") val id: Long = 0L,
    @ColumnInfo(name = "rule_key") val ruleKey: String,
    @ColumnInfo(name = "rule_kind") val ruleKind: Int,
    @ColumnInfo(name = "rule_label") val ruleLabel: String,
    @ColumnInfo(name = "target_id") val targetId: String,
    @ColumnInfo(name = "action") val action: Int,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
) {
    companion object {
        const val KIND_APP_BLOCKER_RULE = 1
        const val KIND_APP_GROUP = 2
        const val KIND_USAGE_GUARD_APP = 3
        const val KIND_USAGE_GUARD_RULE = 4
        const val KIND_USAGE_GUARD_GLOBAL = 5
        const val KIND_URL_RULE = 6
        const val KIND_URL_GROUP = 7
        const val KIND_FOCUS_RULE = 8
        const val KIND_SELECTOR_INTERCEPT = 9
        const val KIND_SUBSCRIPTION = 10

        const val ACTION_ENABLED = 1
        const val ACTION_DISABLED = 2
        const val ACTION_AUTO_REENABLED = 3

        const val RETENTION_DAYS = 180L
        const val RETENTION_MS = RETENTION_DAYS * 24L * 60L * 60L * 1_000L
        const val MAX_ROWS = 10_000

        fun appBlockerRuleKey(ruleId: Long): String = "app_blocker_rule:$ruleId"
        fun appGroupKey(groupId: Long): String = "app_group:$groupId"
        fun usageGuardAppKey(appId: String): String = "usage_guard_app:$appId"
        fun usageGuardGlobalKey(): String = "usage_guard:global"
        fun urlRuleKey(ruleId: Long): String = "url_rule:$ruleId"
        fun urlGroupKey(groupId: Long): String = "url_group:$groupId"
        fun focusRuleKey(ruleId: Long): String = "focus_rule:$ruleId"
        fun selectorInterceptKey(subsId: Long, appId: String, groupKey: Int): String =
            "selector_intercept:$subsId:$appId:$groupKey"
        fun subscriptionKey(subsId: Long): String = "subs:$subsId"

        /**
         * A recorded state transition must alternate enabled/disabled. Repeated writes of
         * the same state (for example stale UI snapshots or overlapping auto scans) do
         * not establish another observed transition. Never delete the source audit rows.
         */
        fun observedTransitions(events: List<RuleLifecycleEvent>): List<RuleLifecycleEvent> {
            val previous = mutableMapOf<String, Boolean>()
            return events.sortedWith(compareBy<RuleLifecycleEvent> { it.occurredAt }.thenBy { it.id })
                .filter { event ->
                    val enabled = when (event.action) {
                        ACTION_DISABLED -> false
                        ACTION_ENABLED, ACTION_AUTO_REENABLED -> true
                        else -> return@filter false
                    }
                    previous.put(event.ruleKey, enabled) != enabled
                }
        }

        fun sanitizeLabel(rawLabel: String, fallback: String): String {
            val trimmed = rawLabel.trim()
            if (trimmed.isEmpty()) return fallback.take(48)
            if (trimmed.contains("://")) {
                // URL labels may include userinfo, path, credentials or query parameters.
                val host = runCatching { java.net.URI(trimmed).host }.getOrNull()
                return host?.takeIf { it.isNotBlank() }?.take(48) ?: fallback.take(48)
            }
            val withoutScheme = trimmed
                .substringBefore("?")
                .substringBefore("#")
            val hostOrText = if (withoutScheme.contains("/") && !withoutScheme.contains(" ")) {
                withoutScheme.substringBefore("/")
            } else {
                withoutScheme
            }
            return hostOrText.trim().ifEmpty { fallback }.take(48)
        }
    }
}

@Dao
interface RuleLifecycleEventDao {
    @Insert
    suspend fun insert(event: RuleLifecycleEvent): Long

    @Insert
    suspend fun insertAll(events: List<RuleLifecycleEvent>)

    @Query(
        """
        SELECT * FROM rule_lifecycle_event
        WHERE occurred_at >= :startAt AND occurred_at < :endAt
        ORDER BY occurred_at ASC, id ASC
        """
    )
    fun queryByOccurredAtRange(startAt: Long, endAt: Long): Flow<List<RuleLifecycleEvent>>

    @Query("SELECT * FROM rule_lifecycle_event ORDER BY occurred_at ASC, id ASC")
    fun queryAllFlow(): Flow<List<RuleLifecycleEvent>>

    @Query("SELECT * FROM rule_lifecycle_event WHERE rule_key = :ruleKey ORDER BY occurred_at ASC, id ASC")
    fun queryByRuleKey(ruleKey: String): Flow<List<RuleLifecycleEvent>>

    @Query("SELECT COUNT(*) FROM rule_lifecycle_event")
    suspend fun countAll(): Int

    @Query("DELETE FROM rule_lifecycle_event WHERE occurred_at < :cutoffEpochMs")
    suspend fun deleteOlderThan(cutoffEpochMs: Long): Int

    @Query(
        """
        DELETE FROM rule_lifecycle_event WHERE id IN (
            SELECT id FROM rule_lifecycle_event ORDER BY occurred_at ASC, id ASC LIMIT :limit
        )
        """
    )
    suspend fun deleteOldest(limit: Int): Int

    @Transaction
    suspend fun prune(nowEpochMs: Long) {
        val retention = RuleLifecycleEvent.RETENTION_MS
        if (nowEpochMs >= Long.MIN_VALUE + retention) deleteOlderThan(nowEpochMs - retention)
        val excess = countAll() - RuleLifecycleEvent.MAX_ROWS
        if (excess > 0) deleteOldest(excess)
    }
}

object RuleLifecycleRepository {
    suspend fun record(
        ruleKey: String,
        ruleKind: Int,
        ruleLabel: String,
        targetId: String = "",
        action: Int,
        occurredAt: Long = System.currentTimeMillis(),
    ) {
        if (ruleKey.isBlank()) return
        runCatching {
            DbSet.withTransaction {
                val dao = DbSet.ruleLifecycleEventDao
                dao.insert(
                    RuleLifecycleEvent(
                        ruleKey = ruleKey,
                        ruleKind = ruleKind,
                        ruleLabel = RuleLifecycleEvent.sanitizeLabel(ruleLabel, ruleKey),
                        targetId = targetId.take(128),
                        action = action,
                        occurredAt = occurredAt,
                    ),
                )
                dao.prune(occurredAt)
            }
        }
    }

    suspend fun recordBatch(
        events: List<RuleLifecycleEvent>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        if (events.isEmpty()) return
        runCatching {
            DbSet.withTransaction {
                val dao = DbSet.ruleLifecycleEventDao
                dao.insertAll(
                    events.map {
                        it.copy(
                            ruleLabel = RuleLifecycleEvent.sanitizeLabel(it.ruleLabel, it.ruleKey),
                            targetId = it.targetId.take(128),
                        )
                    },
                )
                dao.prune(nowEpochMs)
            }
        }
    }
}
