package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.policy.DecisionReplay
import io.github.wskeei.swipegap.policy.InterventionVerdict
import io.github.wskeei.swipegap.policy.RuntimeSnapshot
import org.junit.Assert.*
import org.junit.Test

class DecisionRecorderTest {
    @Test fun recordingIsOptInBoundedAndClearedAfterExport() {
        val sample = RuntimeSnapshot("private.example", "PrivateScreen", 5_000L, 0, true)
        assertFalse(DecisionRecorder.active.value)
        DecisionRecorder.record(sample, InterventionVerdict.Allow)
        assertEquals("", DecisionRecorder.finish())
        DecisionRecorder.start()
        try {
            repeat(257) { minute ->
                DecisionRecorder.record(sample.copy(minuteOfDay = minute), InterventionVerdict.Allow)
            }
            val text = DecisionRecorder.finish()
            assertFalse(text.contains("private", ignoreCase = true))
            val rows = text.lines()
            assertEquals(256, rows.size)
            assertTrue(rows.first().startsWith("v1,1,"))
            assertTrue(rows.last().startsWith("v1,256,"))
            assertTrue(rows.all { DecisionReplay.replay(it) == InterventionVerdict.Allow })
            assertFalse(DecisionRecorder.active.value)
            assertEquals("", DecisionRecorder.finish())
        } finally {
            DecisionRecorder.finish()
        }
    }
}
