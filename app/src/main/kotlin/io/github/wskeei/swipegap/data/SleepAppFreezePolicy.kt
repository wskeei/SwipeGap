package io.github.wskeei.swipegap.data

import kotlinx.serialization.Serializable

@Serializable
internal data class SleepFreezeIdentity(val uid: Int, val firstInstallTime: Long)

internal object SleepAppFreezePolicy {
    private val critical = setOf(
        "android", "com.android.shell", "com.android.systemui", "com.android.settings",
        "moe.shizuku.privileged.api", "rikka.shizuku", "rikka.sui", "com.topjohnwu.magisk",
        "com.android.deskclock", "com.google.android.deskclock", "com.google.android.apps.safetyhub",
    )
    private val packagePattern = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")

    // Only apps explicitly covered by an enabled app-blocking rule. Page-only rules
    // must never suspend an entire host app, and unconfigured apps are untouched.
    fun configuredApps(rules: List<BlockTimeRule>, groups: List<AppGroup>): Set<String> {
        val members = groups.filter { it.enabled }.associate { it.id.toString() to it.getAppList() }
        return rules.filter { it.enabled }.flatMap { rule ->
            when (rule.targetType) {
                BlockTimeRule.TARGET_TYPE_APP -> listOf(rule.targetId)
                BlockTimeRule.TARGET_TYPE_GROUP -> members[rule.targetId].orEmpty()
                else -> emptyList()
            }
        }.filter(::validName).toSet()
    }

    fun validName(name: String) = packagePattern.matches(name)

    fun eligible(
        name: String,
        self: String,
        system: Boolean,
        updatedSystem: Boolean,
        exempt: Set<String>,
    ) = !system && !updatedSystem && name != self && name !in critical && name !in exempt &&
        !SleepModePolicy.isPhoneCallPackage(name) && validName(name) &&
        listOf("alarm", "clock", "dialer", "incall", "emergency", "shizuku").none {
            name.contains(it, ignoreCase = true)
        }
}

@Serializable
internal data class SleepFreezeLedger(
    val suspendedPackages: Set<String> = emptySet(),
    val suspendedAtEpochMs: Long = 0,
    val expectedExitEpochMs: Long = 0,
    // A crash between pm and readback must still leave a recovery path.
    val inFlight: Set<String> = emptySet(),
    val identities: Map<String, SleepFreezeIdentity> = emptyMap(),
    val marker: String = "",
    val ownerUid: Int = -1,
    val userId: Int = -1,
    val lastAttemptAtEpochMs: Long = 0,
) {
    val outstanding get() = suspendedPackages + inFlight

    fun matchesOwner(uid: Int, user: Int): Boolean =
        ownerUid == uid && userId == user && marker.matches(Regex("[a-f0-9-]{36}"))

    fun owns(name: String, identity: SleepFreezeIdentity, observedMarker: String?): Boolean =
        identity == identities[name] && marker.isNotEmpty() && marker == observedMarker

    fun prepare(
        batch: Map<String, SleepFreezeIdentity>,
        now: Long,
        end: Long,
        sessionMarker: String,
        uid: Int,
        user: Int,
    ) = copy(
        inFlight = inFlight + (batch.keys - suspendedPackages),
        identities = identities + batch,
        marker = sessionMarker,
        ownerUid = uid,
        userId = user,
        lastAttemptAtEpochMs = now,
        suspendedAtEpochMs = if (outstanding.isEmpty()) now else suspendedAtEpochMs,
        expectedExitEpochMs = end,
    )

    fun verified(suspended: Set<String>, released: Set<String>): SleepFreezeLedger {
        val next = copy(
            suspendedPackages = (suspendedPackages + suspended.intersect(outstanding)) - released,
            inFlight = inFlight - suspended - released,
            identities = identities - released,
        )
        return if (next.outstanding.isEmpty()) SleepFreezeLedger() else next
    }
}
