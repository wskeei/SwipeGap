package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.FocusSession
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UrlRuleGroup
import io.github.wskeei.swipegap.data.UrlTimeRule
import io.github.wskeei.swipegap.util.AppBlockerDecision
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime

// Coroutine timers use uptime. Re-read the persisted wall-clock deadline after wake or clock edits.
internal suspend fun StateFlow<LocalDateTime>.awaitDeadline(
    deadlineMs: Long,
    nowMs: () -> Long = System::currentTimeMillis,
) {
    while (true) {
        val observed = value
        val remaining = deadlineMs - nowMs()
        if (remaining <= 0) return
        withTimeoutOrNull(remaining) { first { it != observed } }
    }
}

// Compare the last observed time, even after sleep or a clock/time zone change.
internal suspend fun Flow<LocalDateTime>.collectScheduleChanges(
    onChange: (LocalDateTime, LocalDateTime) -> Unit,
) {
    var previous: LocalDateTime? = null
    collect { now ->
        val before = previous
        previous = now
        if (before != null && before != now) onChange(before, now)
    }
}

internal fun AppBlockerDecisionPolicy.Snapshot.blockingChanged(
    pkg: String,
    before: LocalDateTime,
    now: LocalDateTime,
): Boolean {
    fun blocks(at: LocalDateTime) =
        AppBlockerDecisionPolicy.decide(pkg, this, at) is AppBlockerDecision.Block
    return blocks(before) != blocks(now)
}

internal data class EffectiveFocus(val session: FocusSession? = null, val rule: FocusRule? = null) {
    val active get() = session != null || rule != null
    val whitelist by lazy { session?.getWhitelistPackages() ?: rule?.getWhitelistPackages().orEmpty() }
    val whitelistSet by lazy { whitelist.toSet() }
    val message get() = session?.interceptMessage ?: rule?.interceptMessage
}

internal fun effectiveFocus(
    session: FocusSession?,
    rules: List<FocusRule>,
    localTime: LocalDateTime,
    epochMs: Long,
): EffectiveFocus = if (session?.isValidAt(epochMs) == true) {
    EffectiveFocus(session = session)
} else {
    EffectiveFocus(rule = rules.firstOrNull { it.isActiveAt(localTime) })
}

/** Only schedule rules have minute precision. Check manual deadlines on every dispatch. */
internal class FocusIndex {
    private class Entry(val rules: List<FocusRule>, val minute: LocalDateTime, val focus: EffectiveFocus)
    @Volatile private var cached: Entry? = null

    fun resolve(session: FocusSession?, rules: List<FocusRule>, local: LocalDateTime, epoch: Long): EffectiveFocus {
        val active = session?.takeIf { it.isValidAt(epoch) }
        val minute = local.withSecond(0).withNano(0)
        val previous = cached
        if (previous != null && previous.rules === rules && previous.minute == minute &&
            previous.focus.session === active
        ) return previous.focus

        val focus = effectiveFocus(active, rules, local, epoch)
        cached = Entry(rules, minute, focus)
        return focus
    }
}

internal class UrlSchedule(groups: List<UrlRuleGroup>, times: List<UrlTimeRule>) {
    private val enabledGroups = groups.filter { it.enabled }.mapTo(mutableSetOf()) { it.id }
    private val schedules = times.filter { it.enabled }.groupBy { it.targetType to it.targetId }

    fun active(rule: UrlBlockRule, now: LocalDateTime): Boolean {
        if (!rule.enabled || (rule.groupId > 0 && rule.groupId !in enabledGroups)) return false
        val own = schedules[UrlTimeRule.TARGET_TYPE_RULE to rule.id].orEmpty()
        val group = if (rule.groupId > 0) {
            schedules[UrlTimeRule.TARGET_TYPE_GROUP to rule.groupId].orEmpty()
        } else emptyList()
        return (own.isEmpty() && group.isEmpty()) ||
            own.any { it.isActiveAt(now) } || group.any { it.isActiveAt(now) }
    }

    fun match(rules: List<UrlBlockRule>, url: String, now: LocalDateTime) =
        rules.firstOrNull { it.matches(url) && active(it, now) }
}

/** Owned by exactly one immutable rules/schedule snapshot. Never caches addresses or nodes. */
internal class BrowserRuleIndex(private val rules: List<UrlBlockRule>, private val schedule: UrlSchedule) {
    // Bound the substring work even for long addresses. Check full patterns after bucket lookup.
    private class Index(private val domain: Boolean) {
        private data class Entry(val rank: Int, val pattern: String)
        private val buckets = mutableMapOf<String, MutableList<Entry>>()
        private val lengths = mutableSetOf<Int>()

        private fun key(value: String, length: Int) =
            if (domain) value.takeLast(length) else value.take(length)

        fun add(rank: Int, pattern: String) {
            val length = minOf(pattern.length, 24)
            lengths.add(length)
            buckets.getOrPut(key(pattern, length)) { mutableListOf() }.add(Entry(rank, pattern))
        }

        fun first(value: String, active: BooleanArray, limit: Int): Int {
            var best = limit
            for (length in lengths) {
                if (length > value.length) continue
                val entries = buckets[key(value, length)] ?: continue
                for ((rank, pattern) in entries) {
                    if (rank >= best) break
                    if (!active[rank]) continue
                    val matches = if (domain) {
                        value == pattern || value.endsWith(".$pattern")
                    } else value.startsWith(pattern)
                    if (matches) {
                        best = rank
                        break
                    }
                }
            }
            return best
        }
    }

    private val domains = Index(domain = true)
    private val prefixes = Index(domain = false)

    init {
        rules.forEachIndexed { rank, rule ->
            when (rule.matchType) {
                UrlBlockRule.MATCH_TYPE_DOMAIN -> domains.add(rank, UrlBlockRule.normalize(rule.pattern))
                UrlBlockRule.MATCH_TYPE_PREFIX -> prefixes.add(rank, UrlBlockRule.normalize(rule.pattern))
            }
        }
    }

    private inner class Minute(val start: LocalDateTime) {
        val active = BooleanArray(rules.size) { schedule.active(rules[it], start) }
        val empty = active.none { it }
    }

    @Volatile private var cached: Minute? = null

    fun match(now: LocalDateTime, readAddress: () -> String?): UrlBlockRule? {
        val minute = now.withSecond(0).withNano(0)
        val candidates = cached?.takeIf { it.start == minute } ?: Minute(minute).also { cached = it }
        if (candidates.empty) return null
        val address = UrlBlockRule.normalize(readAddress() ?: return null)
        val host = address.substringBefore("/").substringBefore("?")
        val domainRank = domains.first(host, candidates.active, rules.size)
        val rank = prefixes.first(address, candidates.active, domainRank)
        return rules.getOrNull(rank)
    }
}
