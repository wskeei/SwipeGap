package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.data.AppBlockerUsageLog
import io.github.wskeei.swipegap.data.AppBlockerWindowOverride
import io.github.wskeei.swipegap.util.ActiveAllowedTarget
import io.github.wskeei.swipegap.util.AppBlockerAllowedWindowPolicy
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy.Snapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.ZoneId

data class ActiveUsageSessionSnapshot(
    val sessionToken: Long,
    val runtimeGeneration: Long,
    val packageName: String,
    val targets: List<ActiveAllowedTarget>,
    val segmentStartedElapsedMs: Long,
    val startedAtEpochMs: Long,
    val zoneId: ZoneId,
) {
    val primary = requireNotNull(AppBlockerDecisionPolicy.selectPrimaryAllowedTarget(targets))
    val baseUsedMs get() = primary.usedDurationMs
    val nextLimitDeadlineEpochMs = targets.mapNotNull { it.remainingDurationMs }.minOrNull()
        ?.let { startedAtEpochMs + it }
    val windowEndEpochMs = targets.minOf { it.window.windowEndEpochMs }
    val deadlineEpochMs = minOf(nextLimitDeadlineEpochMs ?: Long.MAX_VALUE, windowEndEpochMs)

    // Quota advances with elapsed time. The local schedule advances with wall time.
    fun remainingUntilDeadlineMs(epochMs: Long, elapsedMs: Long): Long {
        val quota = nextLimitDeadlineEpochMs?.let {
            it - startedAtEpochMs - (elapsedMs - segmentStartedElapsedMs).coerceAtLeast(0)
        } ?: Long.MAX_VALUE
        return minOf(windowEndEpochMs - epochMs, quota).coerceAtLeast(0)
    }

    fun durationMs(elapsedMs: Long) = (elapsedMs - segmentStartedElapsedMs)
        .coerceIn(0, (deadlineEpochMs - startedAtEpochMs).coerceAtLeast(0))

    fun logsAt(elapsedMs: Long): List<AppBlockerUsageLog> {
        val end = startedAtEpochMs + durationMs(elapsedMs)
        return targets.flatMap {
            AppBlockerAllowedWindowPolicy.splitUsageByLocalDay(
                it.targetType, it.targetId, it.targetLabel, packageName, it.rule.id,
                it.window.windowKey, startedAtEpochMs, end, zoneId,
            )
        }
    }
}

/** Single writer, serialized by AppBlockerEngine. A Room emission may lag several visits. */
internal class AppBlockerUsageSessionTracker(
    private val elapsedMs: () -> Long,
    private val epochMs: () -> Long,
    private val zoneId: () -> ZoneId,
    private val persist: (List<AppBlockerUsageLog>, List<AppBlockerWindowOverride>) -> Unit,
) {
    private var token = 0L
    private val active = MutableStateFlow<ActiveUsageSessionSnapshot?>(null)
    val activeSessionFlow = active.asStateFlow()
    private val pendingTotals = mutableMapOf<String, Long>()
    private val pendingOverrides = mutableMapOf<Long, AppBlockerWindowOverride>()
    var snapshot = Snapshot()
        private set

    fun acceptRoom(value: Snapshot) {
        pendingTotals.entries.removeAll { (key, total) -> (value.usageByWindowKey[key] ?: 0) >= total }
        pendingOverrides.entries.removeAll { (id, row) ->
            row in value.windowOverrides || row.suppressedUntil <= epochMs() || value.rules.none { it.id == id }
        }
        snapshot = withPending(value)
    }

    private fun withPending(value: Snapshot) = if (pendingTotals.isEmpty() && pendingOverrides.isEmpty()) {
        value
    } else value.copy(
        usageByWindowKey = value.usageByWindowKey + pendingTotals,
        windowOverrides = value.windowOverrides.filterNot { it.ruleId in pendingOverrides } + pendingOverrides.values,
    )

    fun liveSnapshot(): Snapshot {
        val session = active.value ?: return snapshot
        val duration = session.durationMs(elapsedMs())
        return snapshot.copy(usageByWindowKey = snapshot.usageByWindowKey +
            session.targets.associate {
                it.usageKey to ((snapshot.usageByWindowKey[it.usageKey] ?: it.usedDurationMs) + duration)
            })
    }

    fun reconcile(
        packageName: String,
        runtimeGeneration: Long,
        resolver: (String) -> String? = { null },
    ): ActiveUsageSessionSnapshot? {
        val epoch = epochMs()
        val elapsed = elapsedMs()
        val zone = zoneId()
        val now = Instant.ofEpochMilli(epoch).atZone(zone).toLocalDateTime()
        fun targets() = AppBlockerDecisionPolicy.resolveActiveAllowedTargets(packageName, snapshot, now, zone, resolver)
        val previous = active.value
        if (previous != null) {
            val projected = previous.startedAtEpochMs + previous.durationMs(elapsed)
            if (previous.packageName == packageName && previous.runtimeGeneration == runtimeGeneration &&
                previous.zoneId == zone && previous.remainingUntilDeadlineMs(epoch, elapsed) > 0 &&
                kotlin.math.abs(projected - epoch) < 1_000 && previous.targets == targets()
            ) return previous
            flush(previous, elapsed, emptyList())
        }
        val targets = targets()
        if (targets.isEmpty() || targets.any { it.window.windowEndEpochMs <= epoch }) return null
        return ActiveUsageSessionSnapshot(++token, runtimeGeneration, packageName, targets, elapsed, epoch, zone)
            .also { active.value = it }
    }

    fun stop() {
        active.value?.let { flush(it, elapsedMs(), emptyList()) }
    }

    fun endCurrentAllowedWindowEarly(sessionToken: Long): Boolean {
        val session = active.value?.takeIf { it.sessionToken == sessionToken } ?: return false
        val now = epochMs()
        val elapsed = elapsedMs()
        if (session.remainingUntilDeadlineMs(now, elapsed) == 0L ||
            session.targets.any { now < it.window.windowStartEpochMs }
        ) return false
        val overrides = session.targets.map {
            AppBlockerWindowOverride(
                it.targetType, it.targetId, it.rule.id, it.window.windowKey, now, it.window.windowEndEpochMs,
            )
        }
        flush(session, elapsed, overrides)
        return true
    }

    private fun flush(
        session: ActiveUsageSessionSnapshot,
        elapsed: Long,
        overrides: List<AppBlockerWindowOverride>,
    ) {
        val logs = session.logsAt(elapsed)
        val duration = session.durationMs(elapsed)
        if (duration > 0) {
            for (target in session.targets) {
                val base = snapshot.usageByWindowKey[target.usageKey] ?: target.usedDurationMs
                pendingTotals[target.usageKey] = base + duration
            }
        }
        for (row in overrides) pendingOverrides[row.ruleId] = row
        snapshot = withPending(snapshot)
        active.value = null
        if (logs.isNotEmpty() || overrides.isNotEmpty()) persist(logs, overrides)
    }
}
