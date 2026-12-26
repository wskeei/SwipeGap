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
        assertThrows(IllegalArgumentException::class.java) { DecisionReplay.replay("v2") }
    }
}

fun main() {
    System.`in`.bufferedReader().useLines { lines ->
        var count = 0
        lines.forEach {
            count++
            try { println("$count ${DecisionReplay.replay(it)}") }
            catch (e: Exception) { error("Replay failed at row $count") }
        }
        require(count > 0)
    }
}
