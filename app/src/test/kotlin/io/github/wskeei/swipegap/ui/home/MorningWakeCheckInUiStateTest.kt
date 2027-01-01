package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.MorningWakeAnswerClaim
import io.github.wskeei.swipegap.data.MorningCheckIn
import io.github.wskeei.swipegap.data.MorningWakePrompt
import io.github.wskeei.swipegap.data.WakeOffset
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class MorningWakeCheckInUiStateTest {
    @Test
    fun answerIsClaimedBeforeAnimationAndBackCannotReplaceIt() {
        for (reduced in listOf(false, true)) {
            for (first in MorningWakeExitAction.entries - MorningWakeExitAction.NONE) {
                val latch = MorningWakeExitLatch()
                val writes = mutableListOf<Pair<MorningWakeExitAction, Long>>()
                assertEquals(true, latch.submit(first, reduced) { writes += latch.action to it })
                // Even if no animation completes, the business decision is already delivered.
                assertEquals(listOf(first to if (reduced) 0L else first.visualDurationMs), writes)
                assertEquals(false, latch.submit(MorningWakeExitAction.DISMISS, reduced) { error("second answer") })
            }
        }
    }

    private val state = MorningWakeCheckInUiState(
        greeting = "",
        estimatedBedtimeAt = Instant.parse("2026-12-29T23:30:00Z"),
        selectedWakeTimeAt = Instant.parse("2026-12-30T07:30:00Z"),
        zone = ZoneOffset.UTC,
        selectedOffset = WakeOffset.JustNow,
        valid = true,
        autoEstimateEnabled = false,
    )

    @Test
    fun timeoutAndTapShareOneClaimAndOldSurfaceCannotAnswerReopenedCheck() {
        val check = MorningCheckIn(
            state.selectedWakeTimeAt.atZone(state.zone).toLocalDate(), state.zone,
            state.estimatedBedtimeAt, state.selectedWakeTimeAt,
        )
        val first = MorningWakePrompt(check, true)
        val reopened = MorningWakePrompt(check.copy(), true)
        val claim = MorningWakeAnswerClaim()
        assertEquals(true, claim.tryClaim(first, first))
        assertEquals(false, claim.tryClaim(first, first))
        claim.clear()
        assertEquals(false, claim.tryClaim(null, first))
        assertEquals(false, claim.tryClaim(reopened, first))
        assertEquals(true, claim.tryClaim(reopened, reopened))
    }

    @Test
    fun morningAsksAgainRegardlessOfTrackingAndNapKeepsItsOwnLabels() {
        for (preview in listOf(true, false)) {
            for (auto in listOf(true, false)) {
                val ui = state.copy(isPreview = preview, autoEstimateEnabled = auto)
                assertEquals(R.string.morning_skip_once, ui.skipLabelRes)
                val napLabel = if (preview || auto) R.string.morning_skip else R.string.morning_skip_today
                assertEquals(napLabel, ui.copy(nap = true).skipLabelRes)
            }
        }
    }

    @Test
    fun previewOnlyDismissesForEveryExitAction() {
        for (action in MorningWakeExitAction.entries - MorningWakeExitAction.NONE) {
            var closed = 0
            MorningWakeExitLatch().submit(action, false) {
                dispatchWakeAnswer({ closed++ }, { it() }, { error("Preview saved an answer") })
            }
            assertEquals(1, closed)
        }
    }
}
