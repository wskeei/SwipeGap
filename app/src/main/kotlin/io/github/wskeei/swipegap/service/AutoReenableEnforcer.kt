package io.github.wskeei.swipegap.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.RuleLifecycleEvent
import io.github.wskeei.swipegap.data.RuleLifecycleRepository
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.storeFlow
import kotlinx.coroutines.flow.update
import io.github.wskeei.swipegap.util.AutoReenablePolicy
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.appInfoMapFlow

object AutoReenableEnforcer {
    private var loopJob: Job? = null

    @Synchronized
    fun start() {
        if (loopJob?.isActive == true) return
        loopJob = appScope.launch(Dispatchers.IO) {
            while (isActive) {
                try {
                    enforceAll()
                } catch (e: Throwable) {
                    LogUtils.d(e)
                }
                awaitNextCheck(
                    intervals = storeFlow.map { it.autoReenableIntervalMinutes },
                    schedule = { delayMs ->
                        persistNextEnforceAt(computeNextEnforceAt(System.currentTimeMillis(), delayMs))
                    },
                )
            }
        }
    }

    internal suspend fun awaitNextCheck(
        intervals: Flow<Int>,
        schedule: (Long) -> Unit,
        waitForChange: suspend (Long, suspend () -> Unit) -> Boolean = { timeout, changed ->
            withTimeoutOrNull(timeout) {
                changed()
                true
            } ?: false
        },
    ) {
        while (true) {
            val interval = intervals.first()
            val delayMs = computeDelayMs(interval)
            schedule(delayMs)
            if (!waitForChange(delayMs) { intervals.first { it != interval } }) return
        }
    }

    internal fun computeDelayMs(intervalMinutes: Int): Long {
        return AutoReenablePolicy.nextEnforceDelayMs(intervalMinutes)
    }

    internal fun computeNextEnforceAt(now: Long, delayMs: Long): Long {
        return now + delayMs
    }

    suspend fun enforceAll(): Int {
        return runEnableOperations(defaultEnableOperationEntries().map { it.second })
    }

    internal suspend fun runEnableOperations(operations: List<suspend () -> Int>): Int {
        var updatedCount = 0
        operations.forEach { operation ->
            updatedCount += operation()
        }
        return updatedCount
    }

    internal fun defaultOperationNames(): List<String> {
        return defaultEnableOperationEntries().map { it.first }
    }

    private fun defaultEnableOperationEntries(): List<Pair<String, suspend () -> Int>> {
        return listOf(
            "subs_item" to { DbSet.subsItemDao.enableAllDisabled() },
            "app_config" to { DbSet.appConfigDao.enableAllDisabled() },
            "app_group" to {
                val disabled = runCatching {
                    DbSet.appGroupDao.queryAll().firstOrNull().orEmpty().filter { !it.enabled }
                }.getOrDefault(emptyList())
                val count = DbSet.appGroupDao.enableAllDisabled()
                if (count > 0 && disabled.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    RuleLifecycleRepository.recordBatch(
                        disabled.map { group ->
                            RuleLifecycleEvent(
                                ruleKey = RuleLifecycleEvent.appGroupKey(group.id),
                                ruleKind = RuleLifecycleEvent.KIND_APP_GROUP,
                                ruleLabel = group.name,
                                targetId = group.id.toString(),
                                action = RuleLifecycleEvent.ACTION_AUTO_REENABLED,
                                occurredAt = now,
                            )
                        },
                        now,
                    )
                }
                count
            },
            "block_time_rule" to {
                val disabled = runCatching {
                    DbSet.blockTimeRuleDao.queryAll().firstOrNull().orEmpty().filter { !it.enabled }
                }.getOrDefault(emptyList())
                val count = DbSet.blockTimeRuleDao.enableAllDisabled()
                if (count > 0 && disabled.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    val groupsById = runCatching {
                        DbSet.appGroupDao.queryAll().firstOrNull().orEmpty().associateBy { it.id }
                    }.getOrDefault(emptyMap())
                    RuleLifecycleRepository.recordBatch(
                        disabled.map { rule ->
                            val label = if (rule.targetType == BlockTimeRule.TARGET_TYPE_GROUP) {
                                rule.targetId.toLongOrNull()?.let { groupsById[it]?.name } ?: rule.targetId
                            } else {
                                appInfoMapFlow.value[rule.targetId]?.name ?: rule.targetId
                            }
                            RuleLifecycleEvent(
                                ruleKey = RuleLifecycleEvent.appBlockerRuleKey(rule.id),
                                ruleKind = RuleLifecycleEvent.KIND_APP_BLOCKER_RULE,
                                ruleLabel = label,
                                targetId = rule.targetId,
                                action = RuleLifecycleEvent.ACTION_AUTO_REENABLED,
                                occurredAt = now,
                            )
                        },
                        now,
                    )
                }
                count
            },
            "url_rule_group" to {
                val disabled = runCatching {
                    DbSet.urlRuleGroupDao.queryAll().firstOrNull().orEmpty().filter { !it.enabled }
                }.getOrDefault(emptyList())
                val count = DbSet.urlRuleGroupDao.enableAllDisabled()
                if (count > 0 && disabled.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    RuleLifecycleRepository.recordBatch(
                        disabled.map { group ->
                            RuleLifecycleEvent(
                                ruleKey = RuleLifecycleEvent.urlGroupKey(group.id),
                                ruleKind = RuleLifecycleEvent.KIND_URL_GROUP,
                                ruleLabel = group.name,
                                targetId = group.id.toString(),
                                action = RuleLifecycleEvent.ACTION_AUTO_REENABLED,
                                occurredAt = now,
                            )
                        },
                        now,
                    )
                }
                count
            },
            "url_block_rule" to {
                val disabled = runCatching {
                    DbSet.urlBlockRuleDao.queryAll().firstOrNull().orEmpty().filter { !it.enabled }
                }.getOrDefault(emptyList())
                val count = DbSet.urlBlockRuleDao.enableAllDisabled()
                if (count > 0 && disabled.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    RuleLifecycleRepository.recordBatch(
                        disabled.map { rule ->
                            RuleLifecycleEvent(
                                ruleKey = RuleLifecycleEvent.urlRuleKey(rule.id),
                                ruleKind = RuleLifecycleEvent.KIND_URL_RULE,
                                ruleLabel = rule.name.ifBlank { "URL #${rule.id}" },
                                targetId = rule.id.toString(),
                                action = RuleLifecycleEvent.ACTION_AUTO_REENABLED,
                                occurredAt = now,
                            )
                        },
                        now,
                    )
                }
                count
            },
            "url_time_rule" to { DbSet.urlTimeRuleDao.enableAllDisabled() },
            "usage_guard_switch" to {
                val settings = storeFlow.value
                if (settings.usageGuardEnabled) {
                    0
                } else {
                    storeFlow.update { it.copy(usageGuardEnabled = true) }
                    RuleLifecycleRepository.record(
                        ruleKey = RuleLifecycleEvent.usageGuardGlobalKey(),
                        ruleKind = RuleLifecycleEvent.KIND_USAGE_GUARD_GLOBAL,
                        ruleLabel = "Usage Guard",
                        targetId = "global",
                        action = RuleLifecycleEvent.ACTION_AUTO_REENABLED,
                    )
                    1
                }
            },
            "accessibility_guard_switch" to {
                AccessibilityGuardController.autoReenableIfEligible()
            },
        )
    }

    private fun persistNextEnforceAt(nextEnforceAt: Long) {
        if (storeFlow.value.autoReenableNextEnforceAt == nextEnforceAt) return
        storeFlow.update { settings ->
            if (settings.autoReenableNextEnforceAt == nextEnforceAt) {
                settings
            } else {
                settings.copy(autoReenableNextEnforceAt = nextEnforceAt)
            }
        }
    }
}
