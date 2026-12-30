package io.github.wskeei.swipegap.ui.home

import android.view.HapticFeedbackConstants as Feedback
import io.github.wskeei.swipegap.ui.home.MorningWakeHapticPolicy.Cue
import io.github.wskeei.swipegap.ui.home.MorningWakeHapticPolicy.Primitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MorningWakeHapticPolicyTest {
    private val policy = MorningWakeHapticPolicy

    @Test
    fun touchSettingGivesWayToMasterSwitchAtApi33() {
        for (sdk in 26..37) {
            for (master in listOf(null, 0, 1)) {
                for (touch in listOf(null, 0, 1)) {
                    assertEquals(
                        "sdk=$sdk master=$master touch=$touch",
                        if (sdk <= 32) touch != 0 else master != 0,
                        policy.shouldAllowHaptics(sdk, master, touch),
                    )
                }
            }
        }
    }

    @Test
    fun viewFallbackUsesOnlyAvailableFeedbackForEachCue() {
        val tick = Feedback.CLOCK_TICK
        val legacy = mapOf(
            Cue.DAWN_ENTRANCE to tick,
            Cue.OFFSET_CHIP to tick,
            Cue.TIME_STEP to tick,
            Cue.TIME_BOUNDARY to Feedback.LONG_PRESS,
            Cue.SUNRISE_CONFIRM to Feedback.VIRTUAL_KEY,
            Cue.SLEEPY_LULLABY to tick,
            Cue.DISMISS_SOFT to tick,
        )
        val api30 = legacy + mapOf(
            Cue.TIME_BOUNDARY to Feedback.REJECT,
            Cue.SUNRISE_CONFIRM to Feedback.CONFIRM,
            Cue.SLEEPY_LULLABY to Feedback.GESTURE_END,
        )
        val api34 = api30 + mapOf(
            Cue.OFFSET_CHIP to Feedback.SEGMENT_TICK,
            Cue.TIME_STEP to Feedback.SEGMENT_FREQUENT_TICK,
        )
        for (sdk in 26..37) {
            val expected = when (sdk) {
                in 26..29 -> legacy
                in 30..33 -> api30
                else -> api34
            }
            for (cue in Cue.entries) {
                assertEquals("$sdk $cue", expected.getValue(cue), policy.viewFallback(cue, sdk))
            }
        }
    }

    @Test
    fun olderMotorsKeepSingleAndDoublePulsePatterns() {
        val patterns = mapOf(
            Cue.DAWN_ENTRANCE to listOf(0L, 14L),
            Cue.OFFSET_CHIP to listOf(0L, 12L),
            Cue.TIME_STEP to listOf(0L, 10L),
            Cue.TIME_BOUNDARY to listOf(0L, 16L, 38L, 12L),
            Cue.SUNRISE_CONFIRM to listOf(0L, 12L, 65L, 22L),
            Cue.SLEEPY_LULLABY to listOf(0L, 16L, 86L, 14L),
            Cue.DISMISS_SOFT to listOf(0L, 10L),
        )
        for (cue in Cue.entries) {
            val spec = policy.waveformSpec(cue)
            assertEquals(patterns.getValue(cue), spec.fallbackTimings.toList())
            if (spec.fallbackTimings.size == 2) {
                assertEquals(spec.fallbackTimings.last(), spec.oneShotDurationMs)
            }
            assertEquals(spec.timings.size, spec.amplitudes.size)
            assertTrue(spec.timings.all { it >= 0 } && spec.timings.sum() > 0)
            assertTrue(spec.amplitudes.all { it in 0..255 } && spec.amplitudes.any { it > 0 })
        }
    }

    @Test
    fun primitiveSubstitutionPreservesRhythmOrFallsBackAsAWhole() {
        for (cue in Cue.entries) {
            val ideal = policy.idealSteps(cue)
            assertEquals(ideal, policy.resolvePrimitiveSteps(cue, Primitive.entries.toSet()))
            assertNull(policy.resolvePrimitiveSteps(cue, emptySet()))
            for (only in listOf(Primitive.CLICK, Primitive.TICK)) {
                val steps = requireNotNull(policy.resolvePrimitiveSteps(cue, setOf(only)))
                assertEquals(ideal.map { it.delayMs }, steps.map { it.delayMs })
                assertTrue(steps.all { it.primitive == only && it.scale in 0.15f..1f })
            }
        }
        assertNull(policy.resolvePrimitiveSteps(Cue.SUNRISE_CONFIRM, setOf(Primitive.LOW_TICK)))
        val supported = setOf(Primitive.QUICK_FALL, Primitive.TICK, Primitive.CLICK)
        val sleepy = requireNotNull(policy.resolvePrimitiveSteps(Cue.SLEEPY_LULLABY, supported))
        assertEquals(listOf(Primitive.QUICK_FALL, Primitive.TICK), sleepy.map { it.primitive })
        assertTrue(sleepy.first().scale > sleepy.last().scale)
        val confirm = requireNotNull(policy.resolvePrimitiveSteps(Cue.SUNRISE_CONFIRM, supported))
        assertTrue(confirm.first().scale < confirm.last().scale)
    }
}
