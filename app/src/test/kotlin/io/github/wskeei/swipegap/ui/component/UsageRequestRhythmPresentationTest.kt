package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.data.SelfControlIntervalRepository
import io.github.wskeei.swipegap.util.SelfControlInsightWindowPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageRequestRhythmPresentationTest {
    private val now = 12L * 60L * 60L * 1_000L

    private fun data(
        anchor: Long? = 10L * 60L * 60L * 1_000L,
        samples: List<SelfControlInsightWindowPolicy.IntervalSample> = listOf(
            SelfControlInsightWindowPolicy.IntervalSample(
                id = 1L,
                occurredAtEpochMs = now - 30L * 60_000L,
                gapMs = 120L * 60_000L,
                requestedDurationMinutes = 30,
            ),
        ),
    ) = SelfControlIntervalRepository.UsageRequestOverlayData(
        insightAnchorAt = now,
        latestRequestedAt = now - 30L * 60_000L,
        anchorStatus = if (anchor == null) {
            SelfControlIntervalRepository.UsageGapAnchorStatus.MissingActualEnd
        } else {
            SelfControlIntervalRepository.UsageGapAnchorStatus.Available
        },
        previousLastUsageEndedAt = anchor,
        samples = samples,
    )

    @Test
    fun currentRatioUsesGapFromActualEndAndSelectedDuration() {
        val presentation = UsageRequestRhythmPresentation.from(data(), now, 30)

        assertEquals(2L * 60L * 60L * 1_000L, presentation.currentGapMs)
        assertEquals(4.0, presentation.currentRatio!!, 0.0001)
        assertTrue(presentation.averageRatioByWindow.values.any { it == 4.0 })
    }

    @Test
    fun changingDurationChangesOnlyCurrentRatio() {
        val thirty = UsageRequestRhythmPresentation.from(data(), now, 30)
        val sixty = UsageRequestRhythmPresentation.from(data(), now, 60)

        assertEquals(4.0, thirty.currentRatio!!, 0.0001)
        assertEquals(2.0, sixty.currentRatio!!, 0.0001)
        assertEquals(thirty.averageRatioByWindow, sixty.averageRatioByWindow)
    }

    @Test
    fun missingDurationOrClockRollbackDoesNotInventRatio() {
        assertNull(UsageRequestRhythmPresentation.from(data(), now, 0).currentRatio)
        val rollback = UsageRequestRhythmPresentation.from(data(), 9L * 60L * 60L * 1_000L, 30)
        assertNull(rollback.currentRatio)
        assertNull(rollback.currentGapMs)
        assertEquals(UsageRequestRhythmPresentation.Status.UNAVAILABLE, rollback.status)
        assertEquals(
            UsageRequestRhythmPresentation.Status.MISSING_ACTUAL_END,
            UsageRequestRhythmPresentation.from(data(anchor = null), now, 30).status,
        )
    }

    @Test
    fun firstAndUnavailableStatesHaveDistinctCopy() {
        val first = UsageRequestRhythmPresentation.from(
            SelfControlIntervalRepository.UsageRequestOverlayData(
                insightAnchorAt = now,
                latestRequestedAt = null,
                anchorStatus = SelfControlIntervalRepository.UsageGapAnchorStatus.NoPreviousRequest,
                previousLastUsageEndedAt = null,
                samples = emptyList(),
            ),
            now,
            30,
        )
        val unavailable = UsageRequestRhythmPresentation.from(null, now, 30)

        assertEquals(UsageRequestRhythmPresentation.Status.FIRST, first.status)
        assertTrue(first.statusText.orEmpty().contains("此前没有"))
        assertEquals(UsageRequestRhythmPresentation.Status.UNAVAILABLE, unavailable.status)
        assertTrue(unavailable.statusText.orEmpty().contains("暂时无法"))
    }

    @Test
    fun feedbackStaysStillAcrossTicksAndRespondsToDurationAndMinuteChanges() {
        val data = data(anchor = now - 151_000L, samples = emptyList())
        fun preview(tick: Long, duration: Int) = UsageRequestRhythmPresentation.from(
            data, UsageRequestRhythmPresentation.previewTime(data.insightAnchorAt, tick), duration,
        )
        val first = preview(now, 10)
        assertEquals("约 3 分钟 ÷ 10 分钟", first.equationText)
        assertEquals("0.25×", first.currentRatioText)
        assertEquals(151_000L, first.currentGapMs)
        assertEquals(151.0 / 600, first.currentRatio!!, 0.000000001)
        assertNull(first.statusText)
        for (second in 1L..59L) {
            assertEquals(first, preview(now + second * 1_000L, 10))
        }
        assertEquals("约 3 分钟 ÷ 5 分钟", preview(now + 10_000L, 5).equationText)
        assertEquals("0.5×", preview(now + 10_000L, 5).currentRatioText)
        val next = preview(now + 60_000L, 10)
        assertEquals("约 4 分钟 ÷ 10 分钟", next.equationText)
        assertEquals("0.35×", next.currentRatioText)
    }

    @Test
    fun distinguishesSubMinuteFromZeroAndUnavailable() {
        fun at(gap: Long, minutes: Int = 2) =
            UsageRequestRhythmPresentation.from(data(anchor = now - gap), now, minutes)
        assertEquals("不足 1 分钟 ÷ 2 分钟", at(3_000L).equationText)
        assertEquals("0.03×", at(3_000L).currentRatioText)
        assertEquals("0 分钟 ÷ 2 分钟", at(0L).equationText)
        assertEquals("1 分钟 ÷ 2 分钟", at(60_000L).equationText)
        assertNull(at(60_000L, 0).equationText)
        assertNull(at(-1_000L).equationText)
        assertEquals(now - 1, UsageRequestRhythmPresentation.previewTime(now, now - 1))
    }
}
