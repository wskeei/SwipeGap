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
import io.github.wskeei.swipegap.data.forSleep
import io.github.wskeei.swipegap.data.restoreVerified
import io.github.wskeei.swipegap.store.SleepRecoveryFile

internal object SleepNativeZenController {
    private val manager get() = checkNotNull(app.getSystemService(NotificationManager::class.java))
    private val backup by lazy { SleepRecoveryFile("sleep-zen.json", SleepZenBackup.serializer()) }
    val granted get() = runCatching { manager.isNotificationPolicyAccessGranted }.getOrDefault(false)

    fun sync(enabled: Boolean, calls: Boolean) {
        val original = backup.read()
        if (!granted) {
            check(original == null && !enabled)
            return
        }
        val plan = SleepNativeZenPolicy(Build.VERSION.SDK_INT, calls)
        if (Build.VERSION.SDK_INT >= 35) {
            syncRule(manager, enabled, plan)
        } else if (enabled) {
            val previous = original ?: snapshot(manager).also(backup::save)
            try {
                manager.notificationPolicy = policy(previous.forSleep(plan))
                manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                check(manager.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            } catch (failure: Exception) {
                restore(previous)
                throw failure
            }
        } else if (original != null) {
            restore(original)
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

    private fun restore(previous: SleepZenBackup) {
        previous.restoreVerified(
            writePolicy = { manager.notificationPolicy = policy(it) },
            writeFilter = { manager.setInterruptionFilter(it) },
            readBack = { snapshot(manager) },
            clear = backup::clear,
        )
    }

    @RequiresApi(35)
    private fun syncRule(nm: NotificationManager, enabled: Boolean, plan: SleepNativeZenPolicy) {
        val uri = Condition.newId(app).appendPath("sleep-guard").build()
        val existing = nm.automaticZenRules.filterValues { it.conditionId == uri }
        val label = app.getString(R.string.sleep_guard_title)
        fun state(active: Boolean) = Condition(
            uri, label, if (active) Condition.STATE_TRUE else Condition.STATE_FALSE, Condition.SOURCE_SCHEDULE,
        )
        if (!enabled) {
            for (id in existing.keys) {
                if (nm.getAutomaticZenRuleState(id) != Condition.STATE_FALSE) {
                    nm.setAutomaticZenRuleState(id, state(false))
                    check(nm.getAutomaticZenRuleState(id) == Condition.STATE_FALSE)
                }
            }
            return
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
        val id = existing.keys.firstOrNull()?.also {
            check(existing.getValue(it).isEnabled)
            check(nm.updateAutomaticZenRule(it, rule))
        } ?: checkNotNull(nm.addAutomaticZenRule(rule))
        nm.setAutomaticZenRuleState(id, state(true))
        check(nm.getAutomaticZenRuleState(id) == Condition.STATE_TRUE)
    }
}
