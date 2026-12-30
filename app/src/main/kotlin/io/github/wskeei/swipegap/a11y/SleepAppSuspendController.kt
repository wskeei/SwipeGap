package io.github.wskeei.swipegap.a11y

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AlarmManager
import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import androidx.core.net.toUri
import androidx.annotation.RequiresApi
import android.os.Build
import android.os.Process
import android.provider.AlarmClock
import android.provider.Telephony
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.data.SleepAppFreezePolicy
import io.github.wskeei.swipegap.data.SleepFreezeLedger
import io.github.wskeei.swipegap.data.SleepFreezeIdentity
import io.github.wskeei.swipegap.db.DbSet
import kotlinx.coroutines.flow.first
import java.util.UUID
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
        val sms = Telephony.Sms.getDefaultSmsPackage(app)
        if (pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) check(!sms.isNullOrBlank())
        sms?.let(::add)
        checkNotNull(app.getSystemService(DevicePolicyManager::class.java)).activeAdmins
            ?.forEach { add(it.packageName) }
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
            "android.net.VpnService", "android.service.notification.NotificationListenerService",
        )) {
            pm.queryIntentServices(Intent(action), PackageManager.MATCH_ALL).forEach { add(it.serviceInfo.packageName) }
        }
    }

    private const val markerKey = "io.github.wskeei.swipegap.sleep_guard"
    private val launcher get() = checkNotNull(app.getSystemService(LauncherApps::class.java))
    private data class Observation(val identity: SleepFreezeIdentity, val suspended: Boolean, val marker: String?)

    // Reading launcher extras is a public API (28+). Reading our unique token back
    // distinguishes our shell suspension from another shell command or administrator.
    // A failed read is not equivalent to "uninstalled" or "unsuspended".
    @RequiresApi(28)
    private fun observe(name: String): Observation? {
        check(canQueryPkgState.check())
        val info = try {
            pm.getPackageInfo(name, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            return null
        }
        val ai = checkNotNull(info.applicationInfo)
        val suspended = ai.flags and ApplicationInfo.FLAG_SUSPENDED != 0
        val marker = launcher.getSuspendedPackageLauncherExtras(name, Process.myUserHandle())
            ?.getString(markerKey)
        return Observation(SleepFreezeIdentity(ai.uid, info.firstInstallTime), suspended, marker)
    }

    suspend fun sync(end: Long, now: () -> Long = System::currentTimeMillis): Boolean {
        var state = ledger()
        if (end == 0L && state.outstanding.isEmpty()) return true
        if (Build.VERSION.SDK_INT < 29 || !ready) return false
        val bridge = checkNotNull(wrapper)
        val uid = bridge.userService.execCommand("id -u").let {
            check(it.ok)
            it.result.trim().toInt().also { id -> check(id == 0 || id == 2000) }
        }
        val user = currentUserId
        if (state.outstanding.isNotEmpty() && !state.matchesOwner(uid, user)) return false
        check(canQueryPkgState.check())
        val freeze = end > now()
        val exempt = if (freeze) exemptions() else emptySet()
        val configured = if (freeze) SleepAppFreezePolicy.configuredApps(
            DbSet.blockTimeRuleDao.queryEnabled().first(), DbSet.appGroupDao.queryEnabled().first(),
        ) else emptySet()
        fun persist(updated: SleepFreezeLedger) {
            if (state == updated) return
            if (updated.outstanding.isEmpty()) file.clear() else file.save(updated)
            state = updated
        }

        // Re-read installation identity and ownership immediately before release.
        // Never send a command for a new install or a package suspended by another actor.
        val releaseNames = mutableListOf<String>()
        val verified = mutableSetOf<String>()
        val released = mutableSetOf<String>()
        for (name in state.outstanding) {
            val status = observe(name)
            when {
                status == null || status.identity != state.identities[name] -> {
                    // On an upgraded development build without identity data the entry is
                    // ambiguous, not proof of a new install. Leave it for manual recovery.
                    if (state.identities[name] != null) released.add(name)
                }
                !status.suspended -> {
                    // A timed-out Binder call can complete after its caller exits.
                    // Do not drop an ambiguous write-ahead entry on an immediate retry.
                    if (name !in state.inFlight || now() - state.lastAttemptAtEpochMs >= 15_000L) released.add(name)
                }
                state.owns(name, status.identity, status.marker) -> {
                    verified.add(name)
                    if (!freeze || state.expectedExitEpochMs != end || name in exempt || name !in configured) {
                        releaseNames.add(name)
                    }
                }
                // No matching token: do not claim or unsuspend this app.
            }
        }
        persist(state.verified(verified, released))

        var complete = true
        for (batch in releaseNames.chunked(32)) {
            val names = batch.filter { name ->
                val current = observe(name)
                current != null && current.suspended && state.owns(name, current.identity, current.marker)
            }
            if (names.isEmpty()) continue
            check(ready && wrapper === bridge && names.all(SleepAppFreezePolicy::validName))
            val result = bridge.userService.execCommand(
                "timeout 5 pm unsuspend --user $user " + names.joinToString(" ") + " >/dev/null 2>&1",
            )
            val releasedNow = names.filterTo(mutableSetOf()) { name ->
                val current = observe(name)
                current == null || current.identity != state.identities[name] ||
                    !current.suspended || (result.ok && current.marker != state.marker)
            }
            persist(state.verified(emptySet(), releasedNow))
            if (!result.ok || releasedNow.size != names.size) complete = false
        }
        if (!freeze) return complete && state.outstanding.isEmpty()
        if (state.outstanding.isNotEmpty() && (state.expectedExitEpochMs != end ||
                state.inFlight.isNotEmpty() || releaseNames.any { it in state.outstanding } ||
                state.outstanding.any { it !in verified })) return false
        // No new restrictions while recovery remains ambiguous.
        val candidates = pm.getInstalledApplications(0).filter {
            it.packageName in configured && it.enabled && it.flags and ApplicationInfo.FLAG_SUSPENDED == 0 &&
                SleepAppFreezePolicy.eligible(
                    it.packageName, app.packageName, it.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                    it.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0, exempt,
                )
        }.map { it.packageName }
        for (batch in candidates.chunked(32)) {
            if (now() >= end || !SleepModeEngine.isActiveNow() || !ready || wrapper !== bridge) return false
            val identities = batch.mapNotNull { name ->
                val current = observe(name)
                if (current != null && !current.suspended && current.marker == null) name to current.identity else null
            }.toMap()
            if (identities.isEmpty()) continue
            val token = state.marker.ifEmpty { UUID.randomUUID().toString() }
            persist(state.prepare(identities, now(), end, token, uid, user))
            val result = bridge.userService.execCommand(
                "timeout 5 pm suspend --user $user --les $markerKey $token " +
                    identities.keys.joinToString(" ") + " >/dev/null 2>&1",
            )
            val matched = mutableSetOf<String>()
            val notSuspended = mutableSetOf<String>()
            for (name in identities.keys) {
                val current = observe(name)
                if (current != null && current.suspended && state.owns(name, current.identity, current.marker)) {
                    matched.add(name)
                } else if (result.ok && current != null && !current.suspended) {
                    notSuspended.add(name)
                }
            }
            persist(state.verified(matched, notSuspended))
            if (!result.ok || matched.size != identities.size) {
                // Do not continue mutating other apps on an ambiguous or partial result.
                return false
            }
        }
        return complete && state.inFlight.isEmpty()
    }
}
