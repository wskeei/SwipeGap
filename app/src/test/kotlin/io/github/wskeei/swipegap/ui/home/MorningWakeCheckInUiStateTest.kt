package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.WakeOffset
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class MorningWakeCheckInUiStateTest {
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
    fun skipOnlyPromisesAnEstimateWhenEnabledOrPreviewing() {
        assertEquals(R.string.morning_skip_today, state.skipLabelRes)
        assertEquals(R.string.morning_skip, state.copy(autoEstimateEnabled = true).skipLabelRes)
        assertEquals(R.string.morning_skip, state.copy(isPreview = true).skipLabelRes)
        assertEquals(R.string.morning_skip, state.copy(isPreview = true, autoEstimateEnabled = true).skipLabelRes)
    }
}
