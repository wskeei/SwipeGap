package io.github.wskeei.swipegap.a11y

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.core.net.toUri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Telephony
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.data.SleepAppFreezePolicy
import io.github.wskeei.swipegap.data.SleepFreezeLedger
import io.github.wskeei.swipegap.permission.canQueryPkgState
import io.github.wskeei.swipegap.shizuku.currentUserId
import io.github.wskeei.swipegap.shizuku.shizukuContextFlow
import io.github.wskeei.swipegap.shizuku.shizukuUsedFlow
import io.github.wskeei.swipegap.store.SleepRecoveryFile

internal object SleepAppSuspendController {
    private val file by lazy { SleepRecoveryFile("sleep-freeze.json", SleepFreezeLedger.serializer()) }
    private val pm get() = app.packageManager
    private val wrapper get() = shizukuContextFlow.value.serviceWrapper
    val ready get() = Build.VERSION.SDK_INT >= 29 && shizukuUsedFlow.value &&
        runCatching { wrapper?.userService?.asBinder()?.pingBinder() == true }.getOrDefault(false)

    fun ledger() = file.read() ?: SleepFreezeLedger()

    // Do not proceed if an exemption source throws or critical role discovery is incomplete.
    private fun exemptions() = buildSet {
        check(canQueryPkgState.check())
        val telecom = checkNotNull(app.getSystemService(TelecomManager::class.java))
        val dialer = telecom.defaultDialerPackage
        if (pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) check(!dialer.isNullOrBlank())
        dialer?.let(::add)
        Telephony.Sms.getDefaultSmsPackage(app)?.let(::add)
        val ime = checkNotNull(app.getSystemService(InputMethodManager::class.java))
        ime.enabledInputMethodList.also { check(it.isNotEmpty()) }.forEach { add(it.packageName) }
        val accessibility = checkNotNull(app.getSystemService(AccessibilityManager::class.java))
        accessibility.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .forEach { add(it.resolveInfo.serviceInfo.packageName) }
        app.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.showIntent?.creatorPackage?.let(::add)
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        add(checkNotNull(pm.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)).activityInfo.packageName)
        for (intent in listOf(
            home, Intent(Intent.ACTION_DIAL), Intent(Intent.ACTION_DIAL, "tel:".toUri()),
            Intent("android.intent.action.EMERGENCY_DIAL"), Intent(Intent.ACTION_SENDTO, "smsto:".toUri()),
            Intent(AlarmClock.ACTION_SET_ALARM), Intent(AlarmClock.ACTION_SHOW_ALARMS),
            Intent(AlarmClock.ACTION_SET_TIMER),
        )) {
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL).forEach { add(it.activityInfo.packageName) }
        }
        for (action in listOf(
            "android.telecom.InCallService", "android.telecom.ConnectionService",
            "android.telecom.CallScreeningService", "android.telecom.CallRedirectionService",
            "android.view.InputMethod", "android.accessibilityservice.AccessibilityService",
        )) {
            pm.queryIntentServices(Intent(action), PackageManager.MATCH_ALL).forEach { add(it.serviceInfo.packageName) }
        }
    }

    private fun candidates(exempt: Set<String>): Set<String> {
        return pm.getInstalledApplications(0).filter {
            it.enabled && it.flags and ApplicationInfo.FLAG_SUSPENDED == 0 &&
                SleepAppFreezePolicy.eligible(
                    it.packageName, app.packageName,
                    it.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                    it.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0,
                    exempt,
                )
        }.mapTo(mutableSetOf()) { it.packageName }
    }

    private fun suspended(name: String): Boolean? = try {
        pm.getApplicationInfo(name, 0).flags and ApplicationInfo.FLAG_SUSPENDED != 0
    } catch (_: Exception) {
        null
    }

    fun sync(end: Long, now: () -> Long = System::currentTimeMillis): Boolean {
        var state = ledger()
        if (end == 0L && state.outstanding.isEmpty()) return true
        if (!ready) return false
        val freeze = end > now()
        val exempt = if (freeze) exemptions() else emptySet()
        var complete = true

        fun applyBatch(names: List<String>, suspendApps: Boolean) {
            check(ready && names.all(SleepAppFreezePolicy::validName))
            val operation = if (suspendApps) "suspend" else "unsuspend"
            if (suspendApps) {
                state = state.prepare(names.toSet(), now(), end)
                file.save(state)
            }
            // Avoid pipe backpressure and disclosure of package names. Verify even on a partial shell failure.
            val command = "timeout 5 pm $operation --user $currentUserId " +
                names.joinToString(" ") + " >/dev/null 2>&1"
            // A lost Binder reply is ambiguous. Preserve the write-ahead batch for reconnection.
            val result = checkNotNull(wrapper).userService.execCommand(command)
            val observed = names.associateWith(::suspended)
            val frozen = observed.filterValues { it == true }.keys
            val released = observed.filterValues { it == false }.keys
            state = state.verified(frozen, released)
            if (state.outstanding.isEmpty()) file.clear() else file.save(state)
            if (observed.values.any { it != suspendApps }) complete = false
            if (!result.ok) complete = false
        }

        // Never carry a previous session's suspension into a new one without rechecking roles.
        if (state.outstanding.isNotEmpty()) {
            val observed = state.outstanding.associateWith(::suspended)
            val remaining = state.verified(
                observed.filterValues { it == true }.keys,
                observed.filterValues { it == false }.keys,
            )
            if (remaining != state) {
                state = remaining
                if (state.outstanding.isEmpty()) file.clear() else file.save(state)
            }
            if (!freeze || state.expectedExitEpochMs != end) {
                for (batch in state.outstanding.chunked(32)) applyBatch(batch, false)
                if (state.outstanding.isNotEmpty()) return false
            } else {
                for (batch in state.outstanding.intersect(exempt).chunked(32)) applyBatch(batch, false)
            }
        }
        if (!freeze) return state.outstanding.isEmpty()
        for (batch in candidates(exempt).chunked(32)) {
            if (now() >= end || !SleepModeEngine.isActiveNow()) return false
            val names = batch.filter { name ->
                val status = suspended(name)
                if (status == null) complete = false
                status == false
            }
            if (names.isNotEmpty()) applyBatch(names, true)
        }
        return complete && state.inFlight.isEmpty()
    }
}
