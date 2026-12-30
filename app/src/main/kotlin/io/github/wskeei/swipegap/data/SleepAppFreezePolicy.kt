package io.github.wskeei.swipegap.data

import kotlinx.serialization.Serializable

internal object SleepAppFreezePolicy {
    private val critical = setOf(
        "android", "com.android.shell", "com.android.systemui", "com.android.settings",
        "moe.shizuku.privileged.api", "rikka.shizuku", "rikka.sui", "com.topjohnwu.magisk",
        "com.android.deskclock", "com.google.android.deskclock", "com.google.android.apps.safetyhub",
    )
    private val packagePattern = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")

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
) {
    val outstanding get() = suspendedPackages + inFlight

    fun prepare(batch: Set<String>, now: Long, end: Long) = copy(
        inFlight = inFlight + (batch - suspendedPackages),
        suspendedAtEpochMs = if (outstanding.isEmpty()) now else suspendedAtEpochMs,
        expectedExitEpochMs = end,
    )

    fun verified(suspended: Set<String>, released: Set<String>): SleepFreezeLedger {
        val next = copy(
            suspendedPackages = (suspendedPackages + suspended.intersect(outstanding)) - released,
            inFlight = inFlight - suspended - released,
        )
        return if (next.outstanding.isEmpty()) SleepFreezeLedger() else next
    }
}
