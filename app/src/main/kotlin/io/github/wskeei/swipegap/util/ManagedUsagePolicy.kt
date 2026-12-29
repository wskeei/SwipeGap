package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.AppBlockerUsageLog
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UsageGuardRecord

/** Split at attribution changes. A grant owns its interval even when several windows cover it. */
internal object ManagedUsagePolicy {
    data class Target(val type: Int, val id: String, val label: String) {
        val key get() = if (type == BlockTimeRule.TARGET_TYPE_GROUP) "group:$id" else "app:$id"
    }

    data class Segment(
        val start: Long,
        val end: Long,
        val appId: String,
        val targets: List<Target>,
        val grant: UsageGuardRecord?,
        val label: String,
        val kind: AttentionRiverPolicy.RiverKind,
    ) {
        val targetKey get() = grant?.effectiveTargetKey ?: targets.joinToString("|") { it.key }
        val id get() = "${appId}_$start"
    }

    fun grantEnd(record: UsageGuardRecord, now: Long): Long {
        val start = record.grantedAt.takeIf { it > 0 } ?: record.requestedAt
        return when {
            record.endedAt > 0 -> record.endedAt
            record.endReason == UsageGuardRecord.END_REASON_ACTIVE -> minOf(record.expiresAt, now)
            else -> minOf(record.expiresAt, start + record.requestedDurationMinutes * 60_000L)
        }.coerceAtLeast(start)
    }

    private class Boundary {
        val grants = mutableListOf<UsageGuardRecord>()
        val logs = mutableListOf<AppBlockerUsageLog>()
    }

    fun segments(
        records: List<UsageGuardRecord>,
        logs: List<AppBlockerUsageLog>,
        from: Long,
        until: Long,
        now: Long,
        resolve: (String) -> String? = { null },
    ): List<Segment> = buildList<Segment> {
        val byApp = records.groupBy { it.appId }
        val windows = logs.groupBy { it.packageName }
        for (pkg in byApp.keys + windows.keys) {
            val edges = sortedMapOf<Long, Boundary>()
            fun edge(at: Long) = edges.getOrPut(at) { Boundary() }
            byApp[pkg].orEmpty().forEach { grant ->
                val start = maxOf(from, grant.grantedAt.takeIf { it > 0 } ?: grant.requestedAt)
                val end = minOf(until, grantEnd(grant, now))
                if (end > start) {
                    edge(start).grants.add(grant)
                    edge(end)
                }
            }
            windows[pkg].orEmpty().forEach { log ->
                val start = maxOf(from, log.startedAt)
                val end = minOf(until, log.endedAt)
                if (end > start && log.durationMs > 0L) {
                    edge(start).logs.add(log)
                    edge(end)
                }
            }
            val grants = mutableListOf<UsageGuardRecord>()
            val active = mutableListOf<AppBlockerUsageLog>()
            edges.keys.zipWithNext().forEach { (start, end) ->
                grants.removeAll { grantEnd(it, now) <= start }
                active.removeAll { it.endedAt <= start }
                val changes = edges.getValue(start)
                grants.addAll(changes.grants)
                active.addAll(changes.logs)
                val grant = grants.lastOrNull()
                if (grant == null && active.isEmpty()) return@forEach
                val targets = active.sortedWith(compareByDescending<AppBlockerUsageLog> { it.targetType }
                    .thenBy { it.targetId }.thenBy { it.id })
                    .distinctBy { it.targetType to it.targetId }
                    .map { Target(it.targetType, it.targetId, it.targetLabel.displayName() ?: resolve(pkg) ?: pkg) }
                val groups = targets.filter { it.type == BlockTimeRule.TARGET_TYPE_GROUP }.map { it.label }
                val label = grant?.let { it.appName.ifBlank { resolve(pkg) ?: pkg } }
                    ?: targets.map { it.label }.distinct().joinToString(" · ")
                val kind = AttentionRiverPolicy.classifyUsageKind(
                    label, pkg, grant?.tagNames.orEmpty(), if (grant == null) groups else emptyList(),
                )
                val previous = lastOrNull()
                if (previous != null && previous.appId == pkg && previous.end == start &&
                    previous.grant == grant && previous.targets == targets
                ) {
                    this[lastIndex] = previous.copy(end = end)
                } else add(Segment(start, end, pkg, targets, grant, label, kind))
            }
        }
    }.sortedWith(compareBy<Segment> { it.start }.thenBy { it.appId })
}

internal fun String.displayName(): String? = trim().takeUnless {
    it.isEmpty() || it.removePrefix("group:").toLongOrNull() != null
}

internal fun SelfControlAttemptEvent.analyticsLabel(resolve: (String) -> String?): String =
    subjectLabel.displayName()?.takeUnless { it == subjectId }
        ?: resolve(subjectId)?.displayName() ?: subjectId.displayName() ?: "—"
