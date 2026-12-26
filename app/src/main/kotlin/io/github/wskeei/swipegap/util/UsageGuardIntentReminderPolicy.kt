package io.github.wskeei.swipegap.util

object UsageGuardIntentReminderPolicy {
    const val MODE_OFF = 0
    const val MODE_SMART = 1
    const val MODE_INTERVAL = 2
    const val STYLE_BANNER = 0
    const val STYLE_FOCUSED_CARD = 1
    val intervals = listOf(3, 5, 10, 15)
    val dismissTimes = listOf(5, 8, 12)
    private const val MINUTE = 60_000L
    private const val QUIET = 45_000L

    enum class TriggerKind { HALFWAY, NEAR_END, PROGRESS_CHECK, INTERVAL, RETURN_TO_APP }

    data class ReminderConfig(
        val mode: Int = MODE_SMART,
        val intervalMinutes: Int = 5,
        val style: Int = STYLE_BANNER,
        val remindOnReturn: Boolean = true,
        val autoDismissSeconds: Int = 8,
    ) {
        fun normalized() = ReminderConfig(
            mode.takeIf { it in MODE_OFF..MODE_INTERVAL } ?: MODE_SMART,
            intervalMinutes.takeIf { it in intervals } ?: 5,
            style.takeIf { it == STYLE_FOCUSED_CARD } ?: STYLE_BANNER,
            remindOnReturn,
            autoDismissSeconds.takeIf { it in dismissTimes } ?: 8,
        )
    }

    data class Milestone(val key: String, val triggerAtMs: Long, val kind: TriggerKind)

    fun computeMilestones(grantedAt: Long, expiresAt: Long, config: ReminderConfig): List<Milestone> {
        if (grantedAt < 0 || expiresAt <= grantedAt || config.mode == MODE_OFF) return emptyList()
        val duration = expiresAt - grantedAt
        fun node(offset: Long, kind: TriggerKind) = Milestone(offset.toString(), grantedAt + offset, kind)
        if (config.mode == MODE_INTERVAL) {
            // Custom durations are not bounded by the quick presets.
            val step = config.normalized().intervalMinutes * MINUTE
            return object : AbstractList<Milestone>() {
                override val size = ((duration - QUIET - 1) / step).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                override fun get(index: Int): Milestone {
                    if (index !in indices) throw IndexOutOfBoundsException()
                    return node((index + 1L) * step, TriggerKind.INTERVAL)
                }
            }
        }
        if (duration <= 3 * MINUTE) return emptyList()
        val longGrant = duration >= 30 * MINUTE
        val candidates = buildList {
            if (longGrant) {
                add(node(duration / 100 * 35, TriggerKind.PROGRESS_CHECK))
                add(node(duration / 100 * 70, TriggerKind.PROGRESS_CHECK))
                add(node(duration - 3 * MINUTE, TriggerKind.NEAR_END))
            } else {
                add(node(duration / 2, TriggerKind.HALFWAY))
                if (duration >= 10 * MINUTE) add(node(duration - 2 * MINUTE, TriggerKind.NEAR_END))
            }
        }
        return mergeNearby(candidates.filter { it.triggerAtMs < expiresAt - QUIET }, if (longGrant) 180_000 else 90_000)
    }

    internal fun mergeNearby(sorted: List<Milestone>, gap: Long): List<Milestone> {
        val result = mutableListOf<Milestone>()
        for (node in sorted.asReversed()) {
            if (result.isEmpty() || result.last().triggerAtMs - node.triggerAtMs >= gap) result.add(node)
        }
        return result.asReversed()
    }

    fun nextDueMilestone(
        milestones: List<Milestone>, firedKeys: Set<String>, now: Long, expiresAt: Long,
    ): Milestone? {
        if (now < 0 || expiresAt <= QUIET || now >= expiresAt - QUIET) return null
        val index = milestones.binarySearchBy(now) { it.triggerAtMs }
        // Never backfill an older node after the most recent one was acknowledged.
        return milestones.getOrNull(if (index < 0) -index - 2 else index)?.takeUnless { it.key in firedKeys }
    }

    fun shouldTriggerOnReturn(
        grantMode: Int, lastUsageEndedAt: Long?, now: Long, lastReminderAt: Long?,
        expiresAt: Long, config: ReminderConfig,
    ) = config.mode != MODE_OFF && config.remindOnReturn &&
        grantMode == UsageGuardPolicy.GRANT_MODE_RESUMABLE &&
        lastUsageEndedAt != null && lastUsageEndedAt >= 0 && now >= 0 && now - lastUsageEndedAt >= 30_000 &&
        (lastReminderAt == null || lastReminderAt in 0..(now - MINUTE)) &&
        expiresAt > QUIET && now < expiresAt - QUIET

    fun isConfigRelaxation(old: ReminderConfig, next: ReminderConfig): Boolean {
        if (old.mode == MODE_OFF) return false
        // Neither active schedule dominates the other across all grant lengths.
        return old.mode != next.mode || (old.remindOnReturn && !next.remindOnReturn) ||
            (old.mode == MODE_INTERVAL && next.intervalMinutes > old.intervalMinutes) ||
            next.style < old.style ||
            (next.style == STYLE_BANNER && next.autoDismissSeconds < old.autoDismissSeconds)
    }
}
