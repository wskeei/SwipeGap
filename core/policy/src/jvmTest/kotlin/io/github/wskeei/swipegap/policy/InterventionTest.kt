package io.github.wskeei.swipegap.policy

import org.junit.Assert.*
import org.junit.Test

class InterventionTest {
    private val input = RuntimeSnapshot("private.pkg", "PrivateActivity", 1000, 1439, true)

    @Test fun overlappingRulesHaveOneWinner() {
        val all = input.copy(sleepUntilMs = 1001, focusActive = true, appBlocked = true, urlMatched = true, protected = true)
        assertEquals(InterventionVerdict.Sleep, decide(all))
        assertEquals(InterventionVerdict.Focus, decide(all.copy(inCall = true)))
        val midnight = all.copy(nowMs = 1001, minuteOfDay = 0, whitelisted = true)
        assertEquals(InterventionVerdict.BlockApp, decide(midnight))
        assertEquals(InterventionVerdict.BlockUrl, decide(midnight.copy(appBlocked = false)))
        assertEquals(InterventionVerdict.Suppress, decide(midnight.copy(interactive = false)))
        assertEquals(InterventionVerdict.Suppress, decide(midnight.copy(coolingDown = true)))
        assertEquals(InterventionVerdict.Home, decide(all.copy(homeRequested = true)))
        assertEquals(InterventionVerdict.Allow, decide(input.copy(scheduleLocked = true)))
        assertTrue(InterventionVerdict.Sleep.blockingPriority() > InterventionVerdict.Focus.blockingPriority())
        assertTrue(InterventionVerdict.Focus.blockingPriority() > InterventionVerdict.BlockApp.blockingPriority())
        assertTrue(InterventionVerdict.BlockApp.blockingPriority() > InterventionVerdict.BlockUrl.blockingPriority())
        assertTrue(InterventionVerdict.BlockUrl.blockingPriority() > InterventionVerdict.Request.blockingPriority())
        assertEquals(0, InterventionVerdict.Allow.blockingPriority())
    }

    @Test fun replayAcrossMidnightAndRollback() {
        val before = input.copy(protected = true, grantUntilMs = 1001)
        val after = before.copy(nowMs = 1001, minuteOfDay = 0)
        val rows = listOf(before, after, before.copy(nowMs = 950)).map {
            DecisionReplay.encode(it, before.nowMs, decide(it))
        }
        assertFalse(rows.any { "private" in it.lowercase() })
        assertEquals(listOf(InterventionVerdict.Allow, InterventionVerdict.Request, InterventionVerdict.Allow),
            rows.map(DecisionReplay::replay))
        assertThrows(IllegalStateException::class.java) { DecisionReplay.replay(rows.first().replace("Allow", "Home")) }
        assertThrows(IllegalArgumentException::class.java) { DecisionReplay.replay("v3,0,0") }
    }

    @Test fun replayV2PreservesRedactionMetadataAndDiagnostics() {
        val origin = 10_000L
        val s1 = RuntimeSnapshot("secret.social", "SecretFeed", origin, 1439, true, protected = true)
        val s2 = s1.copy(nowMs = origin + 500, minuteOfDay = 0, urlMatched = true)
        val s3 = s2.copy(nowMs = origin + 900, sleepUntilMs = origin + 3_600_000)
        val rows = listOf(
            DecisionReplay.encodeV2(1, 1, DecisionSource.Foreground, s1, origin, decide(s1), ExecutionOutcome.Accepted),
            DecisionReplay.encodeV2(2, 1, DecisionSource.Browser, s2, origin, decide(s2), ExecutionOutcome.Preempted),
            DecisionReplay.encodeV2(3, 2, DecisionSource.Schedule, s3, origin, decide(s3), ExecutionOutcome.Preempted),
        )
        assertFalse(rows.any { "secret" in it.lowercase() })
        val report = DecisionReplay.replayStream(rows.asSequence())
        assertTrue(report.ok)
        assertEquals(3, report.processed)
        assertEquals(
            listOf(InterventionVerdict.Request, InterventionVerdict.BlockUrl, InterventionVerdict.Sleep),
            report.verdicts,
        )

        val broken = listOf(rows[0], rows[1].replace("BlockUrl", "Allow"), rows[2])
        val failed = DecisionReplay.replayStream(broken.asSequence())
        assertFalse(failed.ok)
        assertEquals(2, failed.failure?.rowNumber)
        assertEquals(2, failed.failure?.context?.size)

        val outOfOrder = listOf(rows[1], rows[0])
        val orderFailed = DecisionReplay.replayStream(outOfOrder.asSequence())
        assertFalse(orderFailed.ok)
        assertEquals(2, orderFailed.failure?.rowNumber)

        assertFalse(DecisionReplay.replayStream(emptySequence()).ok)
    }
}

fun main() {
    val report = System.`in`.bufferedReader().useLines { lines ->
        DecisionReplay.replayStream(lines)
    }
    report.verdicts.forEachIndexed { index, verdict ->
        println("${index + 1} $verdict")
    }
    report.failure?.let { failure ->
        val details = buildString {
            append("Replay failed at row ${failure.rowNumber}: ${failure.reason}")
            if (failure.context.isNotEmpty()) {
                append("\nContext:\n")
                append(failure.context.joinToString("\n"))
            }
        }
        error(details)
    }
}
