package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.data.BrowserConfig
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UrlRuleGroup
import io.github.wskeei.swipegap.data.UrlTimeRule
import io.github.wskeei.swipegap.data.parseTimeOrNull

internal fun canWriteBlocker(creating: Boolean, globallyLocked: Boolean) = creating || !globallyLocked

internal fun validUrlDays(days: List<Int>) = days.isNotEmpty() && days.all { it in 1..7 }

/** Validate the original row and both sides of a move against one transaction snapshot. */
internal class UrlEditPolicy(
    private val globallyLocked: Boolean,
    groups: List<UrlRuleGroup>,
    rules: List<UrlBlockRule>,
    times: List<UrlTimeRule>,
    private val now: Long,
) {
    private val rulesByGroup = rules.groupBy { it.groupId }
    private val schedules = times.groupBy { it.targetType to it.targetId }

    fun children(id: Long) = rulesByGroup[id].orEmpty()

    fun timesFor(type: Int, id: Long) = schedules[type to id].orEmpty()

    private val groupsById = groups.associateBy { it.id }
    private val rulesById = rules.associateBy { it.id }
    private val timesById = times.associateBy { it.id }
    private val lockedTimes = times.filter { it.isLocked && it.lockEndTime > now }
        .mapTo(mutableSetOf()) { it.targetType to it.targetId }

    private fun groupOpen(id: Long): Boolean {
        if (id == 0L) return true
        val group = groupsById[id] ?: return false
        return !(group.isLocked && group.lockEndTime > now) &&
            (UrlTimeRule.TARGET_TYPE_GROUP to id) !in lockedTimes
    }

    private fun ruleOpen(rule: UrlBlockRule) =
        !(rule.isLocked && rule.lockEndTime > now) &&
            (UrlTimeRule.TARGET_TYPE_RULE to rule.id) !in lockedTimes && groupOpen(rule.groupId)

    private val groupsWithLockedChildren = rules.filterNot(::ruleOpen).mapTo(mutableSetOf()) { it.groupId }

    fun groupError(original: UrlRuleGroup?): UrlEditError? = when {
        original == null -> null
        groupsById[original.id] != original -> UrlEditError.STALE
        globallyLocked || !groupOpen(original.id) || original.id in groupsWithLockedChildren -> UrlEditError.LOCKED
        else -> null
    }

    fun canSaveGroup(original: UrlRuleGroup?) = groupError(original) == null

    fun ruleError(original: UrlBlockRule?, groupId: Long): UrlEditError? = when {
        original != null && rulesById[original.id] != original -> UrlEditError.STALE
        original != null && (globallyLocked || !ruleOpen(original)) -> UrlEditError.LOCKED
        groupId != 0L && groupId !in groupsById -> UrlEditError.STALE
        !groupOpen(groupId) -> UrlEditError.DESTINATION_LOCKED
        else -> null
    }

    fun canSaveRule(original: UrlBlockRule?, groupId: Long) = ruleError(original, groupId) == null

    fun timeError(original: UrlTimeRule?, type: Int, id: Long): UrlEditError? {
        if (original != null) {
            if (timesById[original.id] != original) return UrlEditError.STALE
            if (original.targetType != type || original.targetId != id) return UrlEditError.STALE
        }
        val open = when (type) {
            UrlTimeRule.TARGET_TYPE_RULE -> rulesById[id]?.let(::ruleOpen)
            UrlTimeRule.TARGET_TYPE_GROUP -> groupsById[id]?.let { groupOpen(id) && id !in groupsWithLockedChildren }
            else -> null
        } ?: return UrlEditError.STALE
        return if (open && canWriteBlocker(original == null, globallyLocked)) null else UrlEditError.LOCKED
    }

    fun canSaveTime(original: UrlTimeRule?, type: Int, id: Long) = timeError(original, type, id) == null

    // An existing lock may only be extended. Setting a new lock also enables the row.
    fun canLock(group: UrlRuleGroup) = !globallyLocked && groupsById[group.id] == group &&
        ((group.isLocked && group.lockEndTime > now && group.enabled) || canSaveGroup(group))

    fun canLock(rule: UrlBlockRule) = !globallyLocked && rulesById[rule.id] == rule &&
        ((rule.isLocked && rule.lockEndTime > now && rule.enabled) || canSaveRule(rule, rule.groupId))

    fun canLock(time: UrlTimeRule) = !globallyLocked && timesById[time.id] == time &&
        ((time.isLocked && time.lockEndTime > now && time.enabled) ||
            canSaveTime(time, time.targetType, time.targetId))
}

internal fun UrlTimeRule.withSchedule(
    start: String,
    end: String,
    days: List<Int>,
    allow: Boolean,
) = copy(startTime = start, endTime = end, daysOfWeek = days.joinToString(","), isAllowMode = allow)

internal enum class UrlEditError {
    LOCKED, DESTINATION_LOCKED, STALE, DUPLICATE_PACKAGE, INVALID_PATTERN, DOMAIN_PATH,
    INVALID_TIME, INVALID_DAYS, MISSING_GROUP_NAME, MISSING_BROWSER_FIELDS, SAVE_FAILED,
}

internal fun browserSaveError(
    original: BrowserConfig?,
    current: BrowserConfig?,
    destination: BrowserConfig?,
    globallyLocked: Boolean,
): UrlEditError? = when {
    original != current -> UrlEditError.STALE
    original != null && globallyLocked -> UrlEditError.LOCKED
    destination != null && destination.packageName != original?.packageName -> UrlEditError.DUPLICATE_PACKAGE
    else -> null
}

internal data class UrlScheduleDraft(
    val start: String,
    val end: String,
    val days: List<Int>,
    val allow: Boolean,
) {
    fun error() = when {
        !validUrlDays(days) -> UrlEditError.INVALID_DAYS
        parseTimeOrNull(start) == null || parseTimeOrNull(end) == null -> UrlEditError.INVALID_TIME
        else -> null
    }
}

/** Null means no own row. An explicit all-day window must survive later group moves. */
internal data class UrlRuleDraft(val rule: UrlBlockRule, val schedule: UrlScheduleDraft? = null) {
    fun ownRow(ruleId: Long, now: Long) = schedule?.let {
        UrlTimeRule(
            targetType = UrlTimeRule.TARGET_TYPE_RULE,
            targetId = ruleId,
            startTime = it.start,
            endTime = it.end,
            daysOfWeek = it.days.joinToString(","),
            isAllowMode = it.allow,
            interceptMessage = rule.interceptMessage,
            createdAt = now,
        )
    }
}

private val hostLabel = Regex("""[\p{L}\p{N}](?:[\p{L}\p{N}-]{0,61}[\p{L}\p{N}])?""")

internal fun urlPatternError(input: String, type: Int): UrlEditError? {
    val raw = input.trim()
    val pattern = UrlBlockRule.normalize(raw)
    val authority = UrlBlockRule.authorityOf(pattern)
    val host = authority.substringBefore(':')
    if (':' in authority) {
        val port = authority.substringAfter(':')
        if (port.any { it !in '0'..'9' } || port.toIntOrNull() !in 1..65535) return UrlEditError.INVALID_PATTERN
    }
    if (raw.any { it.isWhitespace() || it.isISOControl() || it == '\\' } ||
        host.length !in 1..253 || host.split('.').any { !hostLabel.matches(it) } ||
        raw.startsWith("http://https://", ignoreCase = true)
    ) return UrlEditError.INVALID_PATTERN
    return when (type) {
        UrlBlockRule.MATCH_TYPE_DOMAIN -> if (authority == pattern) null else UrlEditError.DOMAIN_PATH
        UrlBlockRule.MATCH_TYPE_PREFIX -> null
        else -> UrlEditError.INVALID_PATTERN
    }
}

internal class UrlBatchDraft(input: String) {
    private val lines = input.lines().map { it.trim() }
    val errors = lines.mapIndexedNotNull { index, line ->
        if (line.isBlank()) null else urlPatternError(line, UrlBlockRule.MATCH_TYPE_DOMAIN)?.let { index + 1 to it }
    }

    fun rules(groupId: Long, interceptMessage: String): List<UrlRuleDraft> {
        require(errors.isEmpty())
        return lines.filter { it.isNotBlank() }.map {
            UrlRuleDraft(UrlBlockRule(pattern = it, name = it, groupId = groupId, interceptMessage = interceptMessage))
        }
    }
}
