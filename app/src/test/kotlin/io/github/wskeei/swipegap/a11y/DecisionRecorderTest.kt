package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.policy.DecisionReplay
import io.github.wskeei.swipegap.policy.DecisionSource
import io.github.wskeei.swipegap.policy.ExecutionOutcome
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
                DecisionRecorder.record(
                    snapshot = sample.copy(minuteOfDay = minute),
                    result = InterventionVerdict.Allow,
                    source = DecisionSource.Foreground,
                    visitSeq = minute.toLong(),
                    outcome = ExecutionOutcome.NotApplicable,
                )
            }
            val text = DecisionRecorder.finish()
            assertFalse(text.contains("private", ignoreCase = true))
            val rows = text.lines()
            assertEquals(256, rows.size)
            assertTrue(rows.first().startsWith("v2,2,1,Foreground,1,"))
            assertTrue(rows.last().startsWith("v2,257,256,Foreground,256,"))
            val report = DecisionReplay.replayStream(rows.asSequence())
            assertTrue(report.ok)
            assertEquals(256, report.processed)
            assertTrue(report.verdicts.all { it == InterventionVerdict.Allow })
            assertFalse(DecisionRecorder.active.value)
            assertEquals("", DecisionRecorder.finish())
        } finally {
            DecisionRecorder.finish()
        }
    }
}
