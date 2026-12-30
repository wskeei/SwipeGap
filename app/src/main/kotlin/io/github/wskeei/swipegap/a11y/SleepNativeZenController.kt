package io.github.wskeei.swipegap.a11y

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.app.NotificationManager.Policy
import android.content.ComponentName
import android.os.Build
import android.service.notification.Condition
import android.service.notification.ZenDeviceEffects
import android.service.notification.ZenPolicy
import androidx.annotation.RequiresApi
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.data.SleepNativeZenPolicy
import io.github.wskeei.swipegap.data.SleepZenBackup
import io.github.wskeei.swipegap.data.SleepZenRecovery
import io.github.wskeei.swipegap.data.SleepRuleRecovery
import io.github.wskeei.swipegap.data.forSleep
import io.github.wskeei.swipegap.store.SleepRecoveryFile

internal object SleepNativeZenController {
    private val manager get() = checkNotNull(app.getSystemService(NotificationManager::class.java))
    private val backup by lazy { SleepRecoveryFile("sleep-zen.json", SleepZenRecovery.serializer()) }
    private val ruleBackup by lazy { SleepRecoveryFile("sleep-zen-rule.json", SleepRuleRecovery.serializer()) }
    val granted get() = runCatching { manager.isNotificationPolicyAccessGranted }.getOrDefault(false)
    fun hasRecovery(): Boolean = backup.read() != null || ruleBackup.read() != null

    // Returns false if the requested shield could not be verified or was deliberately
    // skipped because the user already has Do Not Disturb enabled.
    fun sync(enabled: Boolean, calls: Boolean): Boolean {
        val original = backup.read()
        val rule = ruleBackup.read()
        if (!granted) return original == null && rule == null && !enabled
        val plan = SleepNativeZenPolicy(Build.VERSION.SDK_INT, calls)
        if (Build.VERSION.SDK_INT >= 35) {
            // A device updated from a pre-35 version may still have a global-policy
            // journal. New target SDKs cannot reliably restore it; do not overwrite
            // global settings via the new app rule. Ask the user to check settings.
            if (original != null) return false
            return syncRule(manager, enabled, plan, rule)
        }
        if (rule != null) return false
        if (!enabled) return original == null || restore(original)

        val current = snapshot(manager)
        val transaction = if (original == null) {
            // Never relax or replace pre-existing DND, including total silence.
            if (current.filter != NotificationManager.INTERRUPTION_FILTER_ALL) return false
            SleepZenRecovery(current, current.forSleep(plan))
        } else {
            // The user or another mode changed the policy/filter. Do not fight it.
            if (!original.canUpdate(current)) return false
            val next = original.original.forSleep(plan)
            if (current == next) return true
            original.copy(intended = next, priorIntended = original.intended)
        }
        backup.save(transaction)
        // Detect the intervening concurrent edit before touching global settings.
        if (snapshot(manager) != current) return false
        return try {
            manager.notificationPolicy = policy(transaction.intended)
            manager.setInterruptionFilter(transaction.intended.filter)
            check(snapshot(manager) == transaction.intended)
            true
        } catch (failure: Exception) {
            restore(transaction)
            throw failure
        }
    }

    private fun snapshot(nm: NotificationManager): SleepZenBackup {
        val p = nm.notificationPolicy
        val filter = nm.currentInterruptionFilter
        check(filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN)
        return SleepZenBackup(
            filter, p.priorityCategories, p.priorityCallSenders, p.priorityMessageSenders,
            p.suppressedVisualEffects, if (Build.VERSION.SDK_INT >= 30) p.priorityConversationSenders else null,
        )
    }

    private fun policy(p: SleepZenBackup) = if (Build.VERSION.SDK_INT >= 30 && p.conversations != null) {
        Policy(p.categories, p.calls, p.messages, p.visual, p.conversations)
    } else {
        Policy(p.categories, p.calls, p.messages, p.visual)
    }

    private fun restore(transaction: SleepZenRecovery): Boolean {
        val current = snapshot(manager)
        val target = transaction.restoreTarget(current) ?: return false
        if (snapshot(manager) != current) return false
        if (current.copy(filter = target.filter) != target) {
            manager.notificationPolicy = policy(target)
        }
        if (current.filter != target.filter) manager.setInterruptionFilter(target.filter)
        if (snapshot(manager) != target) return false
        backup.clear()
        return true
    }

    @RequiresApi(35)
    private fun syncRule(
        nm: NotificationManager,
        enabled: Boolean,
        plan: SleepNativeZenPolicy,
        recovery: SleepRuleRecovery?,
    ): Boolean {
        val uri = Condition.newId(app).appendPath("sleep-guard").build()
        val existing = nm.automaticZenRules.filterValues { it.conditionId == uri }
        val label = app.getString(R.string.sleep_guard_title)
        fun state(active: Boolean) = Condition(
            uri, label, if (active) Condition.STATE_TRUE else Condition.STATE_FALSE, Condition.SOURCE_SCHEDULE,
        )
        if (!enabled) {
            val id = recovery?.ruleId ?: return true
            if (id in existing && nm.getAutomaticZenRuleState(id) != Condition.STATE_FALSE) {
                nm.setAutomaticZenRuleState(id, state(false))
                if (nm.getAutomaticZenRuleState(id) != Condition.STATE_FALSE) return false
            }
            ruleBackup.clear()
            return true
        }
        // A previously active rule was switched off, edited or removed by the user.
        // Do not re-activate it on every resume or connection event.
        if (recovery != null) {
            if (recovery.ruleId !in existing || nm.getAutomaticZenRuleState(recovery.ruleId) != Condition.STATE_TRUE) return false
            if (recovery.allowCalls == plan.allowCalls) return true
        } else if (existing.keys.any { nm.getAutomaticZenRuleState(it) == Condition.STATE_TRUE }) {
            // A rule manually started outside our session belongs to the user.
            return false
        }
        val policy = ZenPolicy.Builder().disallowAllSounds()
            .allowAlarms(plan.allowAlarms)
            .allowCalls(if (plan.allowCalls) ZenPolicy.PEOPLE_TYPE_ANYONE else ZenPolicy.PEOPLE_TYPE_NONE)
            .allowRepeatCallers(plan.repeatCallers)
            .build()
        val effects = ZenDeviceEffects.Builder()
            .setShouldDisplayGrayscale(true)
            .setShouldUseNightMode(true)
            .setShouldDimWallpaper(true)
            .setShouldSuppressAmbientDisplay(true)
            .build()
        val rule = AutomaticZenRule.Builder(label, uri)
            .setConfigurationActivity(ComponentName(app, MainActivity::class.java))
            .setType(AutomaticZenRule.TYPE_BEDTIME)
            .setEnabled(true)
            .setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            .setZenPolicy(policy)
            .setDeviceEffects(effects)
            .build()
        val id = (recovery?.ruleId ?: existing.keys.firstOrNull())?.also {
            if (!existing.getValue(it).isEnabled || !nm.updateAutomaticZenRule(it, rule)) return false
        } ?: checkNotNull(nm.addAutomaticZenRule(rule))
        ruleBackup.save(SleepRuleRecovery(id, plan.allowCalls))
        if (recovery == null) nm.setAutomaticZenRuleState(id, state(true))
        return nm.getAutomaticZenRuleState(id) == Condition.STATE_TRUE
    }
}
