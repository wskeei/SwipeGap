package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UrlRuleGroup
import io.github.wskeei.swipegap.data.UrlTimeRule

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

    fun canSaveGroup(original: UrlRuleGroup?): Boolean {
        if (original == null) return true
        return !globallyLocked && groupsById[original.id] == original && groupOpen(original.id) &&
            rulesById.values.none { it.groupId == original.id && !ruleOpen(it) }
    }

    fun canSaveRule(original: UrlBlockRule?, groupId: Long): Boolean =
        canWriteBlocker(original == null, globallyLocked) && groupOpen(groupId) &&
            (original == null || (rulesById[original.id] == original && ruleOpen(original)))

    private fun targetOpen(type: Int, id: Long): Boolean = id > 0 && when (type) {
        UrlTimeRule.TARGET_TYPE_RULE -> rulesById[id]?.let(::ruleOpen) == true
        UrlTimeRule.TARGET_TYPE_GROUP -> groupOpen(id) && children(id).all(::ruleOpen)
        else -> false
    }

    fun canSaveTime(original: UrlTimeRule?, type: Int, id: Long): Boolean =
        canWriteBlocker(original == null, globallyLocked) && targetOpen(type, id) &&
            (original == null || (timesById[original.id] == original &&
                targetOpen(original.targetType, original.targetId)))

    // An existing lock may only be extended. Setting a new lock also enables the row.
    fun canLock(group: UrlRuleGroup) = !globallyLocked && groupsById[group.id] == group &&
        ((group.isLocked && group.lockEndTime > now && group.enabled) || canSaveGroup(group))

    fun canLock(rule: UrlBlockRule) = !globallyLocked && rulesById[rule.id] == rule &&
        ((rule.isLocked && rule.lockEndTime > now && rule.enabled) || canSaveRule(rule, rule.groupId))

    fun canLock(time: UrlTimeRule) = !globallyLocked && timesById[time.id] == time &&
        ((time.isLocked && time.lockEndTime > now && time.enabled) ||
            canSaveTime(time, time.targetType, time.targetId))

    fun children(id: Long) = rulesById.values.filter { it.groupId == id }

    fun latestSchedule(ruleId: Long) = timesById.values.firstOrNull {
        it.targetType == UrlTimeRule.TARGET_TYPE_RULE && it.targetId == ruleId
    }
}

internal fun UrlTimeRule.withSchedule(
    start: String,
    end: String,
    days: List<Int>,
    allow: Boolean,
) = copy(startTime = start, endTime = end, daysOfWeek = days.joinToString(","), isAllowMode = allow)

internal fun UrlTimeRule.isDefaultSchedule() = startTime == "00:00" && endTime == "23:59" &&
    daysOfWeek == "1,2,3,4,5,6,7" && !isAllowMode
