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

fun InterventionVerdict.blockingPriority(): Int = when (this) {
    InterventionVerdict.Sleep -> 5
    InterventionVerdict.Focus -> 4
    InterventionVerdict.BlockApp -> 3
    InterventionVerdict.BlockUrl -> 2
    InterventionVerdict.Request -> 1
    else -> 0
}

enum class DecisionSource {
    Foreground,
    Schedule,
    Browser,
    UsageGrant,
    UsageTimeout,
    RuleRequest,
    SleepCall,
    Manual,
    Home,
}

enum class ExecutionOutcome {
    NotApplicable,
    Accepted,
    RejectedPermission,
    RejectedUnavailable,
    RejectedError,
    SuppressedOccupied,
    Preempted,
    Released,
    MountFailed,
}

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

data class ReplayFailure(
    val rowNumber: Int,
    val reason: String,
    val context: List<String>,
)

data class ReplayReport(
    val processed: Int,
    val verdicts: List<InterventionVerdict>,
    val failure: ReplayFailure? = null,
) {
    val ok: Boolean get() = failure == null
}

/** Only relative clocks, local minute and bounded enums/flags leave the device. No user strings. */
object DecisionReplay {
    private fun encodeFlags(s: RuntimeSnapshot): String = with(s) {
        listOf(
            packageName.isNotBlank(), activity != null, interactive, inCall, scheduleLocked,
            focusActive, whitelisted, appBlocked, urlMatched, protected, coolingDown, homeRequested,
        ).joinToString("") { if (it) "1" else "0" }
    }

    private fun remaining(nowMs: Long, deadline: Long): Long =
        if (deadline <= 0) 0 else (deadline - nowMs).coerceAtLeast(0)

    fun encode(s: RuntimeSnapshot, originMs: Long, result: InterventionVerdict): String = with(s) {
        val flags = encodeFlags(this)
        "v1,$minuteOfDay,${nowMs - originMs},${remaining(nowMs, sleepUntilMs)},${remaining(nowMs, grantUntilMs)},$flags,${result.name}"
    }

    fun encodeV2(
        seq: Long,
        visitSeq: Long,
        source: DecisionSource,
        s: RuntimeSnapshot,
        originMs: Long,
        result: InterventionVerdict,
        outcome: ExecutionOutcome = ExecutionOutcome.NotApplicable,
    ): String = with(s) {
        require(seq >= 1L)
        require(visitSeq >= 0L)
        val flags = encodeFlags(this)
        "v2,$seq,$visitSeq,${source.name},$minuteOfDay,${nowMs - originMs}," +
            "${remaining(nowMs, sleepUntilMs)},${remaining(nowMs, grantUntilMs)}," +
            "$flags,${result.name},${outcome.name}"
    }

    private fun decodeSnapshot(
        minutePart: String,
        timePart: String,
        sleepRemPart: String,
        grantRemPart: String,
        bits: String,
    ): RuntimeSnapshot {
        require(bits.length == 12 && bits.all { it == '0' || it == '1' })
        fun flag(i: Int) = bits[i] == '1'
        val time = timePart.toLong()
        val sleepRem = sleepRemPart.toLong().also { require(it >= 0L) }
        val grantRem = grantRemPart.toLong().also { require(it >= 0L) }
        return RuntimeSnapshot(
            packageName = if (flag(0)) "app" else "",
            activity = if (flag(1)) "screen" else null,
            nowMs = time,
            minuteOfDay = minutePart.toInt().also { require(it in 0..1439) },
            sleepUntilMs = time + sleepRem,
            grantUntilMs = time + grantRem,
            interactive = flag(2), inCall = flag(3), scheduleLocked = flag(4),
            focusActive = flag(5), whitelisted = flag(6), appBlocked = flag(7),
            urlMatched = flag(8), protected = flag(9), coolingDown = flag(10), homeRequested = flag(11),
        )
    }

    fun replay(line: String): InterventionVerdict {
        val parts = line.split(',')
        return when (parts.firstOrNull()) {
            "v1" -> {
                require(line.length <= 160)
                require(parts.size == 7)
                val snapshot = decodeSnapshot(parts[1], parts[2], parts[3], parts[4], parts[5])
                val expected = InterventionVerdict.valueOf(parts[6])
                decide(snapshot).also { check(it == expected) { "Decision changed from $expected to $it" } }
            }
            "v2" -> {
                require(line.length <= 220)
                require(parts.size == 11)
                require(parts[1].toLong() >= 1L)
                require(parts[2].toLong() >= 0L)
                DecisionSource.valueOf(parts[3])
                val snapshot = decodeSnapshot(parts[4], parts[5], parts[6], parts[7], parts[8])
                val expected = InterventionVerdict.valueOf(parts[9])
                ExecutionOutcome.valueOf(parts[10])
                decide(snapshot).also { check(it == expected) { "Decision changed from $expected to $it" } }
            }
            else -> throw IllegalArgumentException("Unsupported replay row version")
        }
    }

    fun replayStream(lines: Sequence<String>, contextRadius: Int = 3): ReplayReport {
        val history = ArrayDeque<String>()
        val verdicts = mutableListOf<InterventionVerdict>()
        var rowNumber = 0
        var lastSeq: Long? = null
        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            rowNumber++
            if (history.size > contextRadius) history.removeFirst()
            history.addLast("$rowNumber: $line")
            try {
                val parts = line.split(',')
                if (parts.firstOrNull() == "v2" && parts.size == 11) {
                    val seq = parts[1].toLong()
                    val previous = lastSeq
                    check(previous == null || seq > previous) {
                        "Sequence number $seq is not greater than previous $previous"
                    }
                    lastSeq = seq
                }
                verdicts += replay(line)
            } catch (error: Exception) {
                return ReplayReport(
                    processed = rowNumber - 1,
                    verdicts = verdicts,
                    failure = ReplayFailure(
                        rowNumber = rowNumber,
                        reason = error.message ?: error::class.simpleName.orEmpty(),
                        context = history.toList(),
                    ),
                )
            }
        }
        if (rowNumber == 0) {
            return ReplayReport(
                processed = 0,
                verdicts = emptyList(),
                failure = ReplayFailure(0, "Empty decision trace", emptyList()),
            )
        }
        return ReplayReport(processed = rowNumber, verdicts = verdicts)
    }
}
