package io.github.wskeei.swipegap.policy

/** Rule matching and Room reads have completed. Deadlines use the same wall clock as nowMs. */
data class RuntimeSnapshot(
    val packageName: String,
    val activity: String?,
    val nowMs: Long,
    val minuteOfDay: Int,
    val interactive: Boolean,
    val sleepUntilMs: Long = 0,
    val inCall: Boolean = false,
    val scheduleLocked: Boolean = false,
    val focusActive: Boolean = false,
    val whitelisted: Boolean = false,
    val appBlocked: Boolean = false,
    val urlMatched: Boolean = false,
    val protected: Boolean = false,
    val grantUntilMs: Long = 0,
    val coolingDown: Boolean = false,
    val homeRequested: Boolean = false,
)

enum class InterventionVerdict { Allow, Suppress, Request, BlockApp, BlockUrl, Focus, Sleep, Home }

// Locks guard configuration edits. A lock alone must never create or extend an intervention.
fun decide(s: RuntimeSnapshot): InterventionVerdict = with(s) {
    when {
        homeRequested -> InterventionVerdict.Home
        packageName.isBlank() -> InterventionVerdict.Suppress
        sleepUntilMs > nowMs && !inCall -> InterventionVerdict.Sleep
        !interactive || coolingDown -> InterventionVerdict.Suppress
        focusActive && !whitelisted -> InterventionVerdict.Focus
        appBlocked -> InterventionVerdict.BlockApp
        urlMatched -> InterventionVerdict.BlockUrl
        protected && grantUntilMs <= nowMs -> InterventionVerdict.Request
        else -> InterventionVerdict.Allow
    }
}

/** Only relative clocks, local minute and bounded flags leave the device. No user strings. */
object DecisionReplay {
    fun encode(s: RuntimeSnapshot, originMs: Long, result: InterventionVerdict): String = with(s) {
        val flags = listOf(
            packageName.isNotBlank(), activity != null, interactive, inCall, scheduleLocked,
            focusActive, whitelisted, appBlocked, urlMatched, protected, coolingDown, homeRequested,
        ).joinToString("") { if (it) "1" else "0" }
        fun remaining(deadline: Long) = if (deadline <= 0) 0 else (deadline - nowMs).coerceAtLeast(0)
        "v1,$minuteOfDay,${nowMs - originMs},${remaining(sleepUntilMs)},${remaining(grantUntilMs)},$flags,${result.name}"
    }

    fun replay(line: String): InterventionVerdict {
        require(line.length <= 160)
        val parts = line.split(',')
        require(parts.size == 7 && parts[0] == "v1")
        val bits = parts[5]
        require(bits.length == 12 && bits.all { it == '0' || it == '1' })
        fun flag(i: Int) = bits[i] == '1'
        val time = parts[2].toLong()
        val snapshot = RuntimeSnapshot(
            packageName = if (flag(0)) "app" else "",
            activity = if (flag(1)) "screen" else null,
            nowMs = time,
            minuteOfDay = parts[1].toInt().also { require(it in 0..1439) },
            sleepUntilMs = time + parts[3].toLong(),
            grantUntilMs = time + parts[4].toLong(),
            interactive = flag(2), inCall = flag(3), scheduleLocked = flag(4),
            focusActive = flag(5), whitelisted = flag(6), appBlocked = flag(7),
            urlMatched = flag(8), protected = flag(9), coolingDown = flag(10), homeRequested = flag(11),
        )
        return decide(snapshot).also { check(it.name == parts[6]) { "Decision changed to $it" } }
    }
}
