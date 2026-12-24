package io.github.wskeei.swipegap.util

import android.view.WindowManager
import io.github.wskeei.swipegap.service.APP_BLOCKER_USAGE_OVERLAY_FLAGS
import io.github.wskeei.swipegap.ui.component.OverlayDesignPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppBlockerUsageOverlayPolicyTest {
    @Test
    fun ascendingElapsedFormatsMinutesAndHours() {
        assertEquals("00:00", AppBlockerUsageOverlayPolicy.formatElapsedText(0L))
        assertEquals("00:05", AppBlockerUsageOverlayPolicy.formatElapsedText(5_999L))
        assertEquals("12:34", AppBlockerUsageOverlayPolicy.formatElapsedText((12 * 60 + 34) * 1_000L))
        assertEquals("1:05:09", AppBlockerUsageOverlayPolicy.formatElapsedText((3600 + 5 * 60 + 9) * 1_000L))
    }

    @Test
    fun elapsedAtClampsNegativeDeltaAndCap() {
        assertEquals(
            10_000L,
            AppBlockerUsageOverlayPolicy.elapsedAt(
                baseUsedMs = 10_000L,
                segmentStartedElapsedMs = 5_000L,
                nowElapsedMs = 2_000L,
                allowedDurationMs = 60_000L,
            ),
        )
        assertEquals(
            60_000L,
            AppBlockerUsageOverlayPolicy.elapsedAt(
                baseUsedMs = 50_000L,
                segmentStartedElapsedMs = 1_000L,
                nowElapsedMs = 30_000L,
                allowedDurationMs = 60_000L,
            ),
        )
        // Uncapped legacy rule grows freely without clamping
        assertEquals(
            79_000L,
            AppBlockerUsageOverlayPolicy.elapsedAt(
                baseUsedMs = 50_000L,
                segmentStartedElapsedMs = 1_000L,
                nowElapsedMs = 30_000L,
                allowedDurationMs = 0L,
            ),
        )
    }

    @Test
    fun capFormattingAndUrgencyThresholds() {
        assertNull(AppBlockerUsageOverlayPolicy.formatCapText(0L))
        assertEquals("30:00", AppBlockerUsageOverlayPolicy.formatCapText(30 * 60_000L))
        assertEquals("2:00:00", AppBlockerUsageOverlayPolicy.formatCapText(120 * 60_000L))

        val oneHour = 60 * 60_000L
        assertEquals(
            OverlayDesignPolicy.CountdownUrgency.Normal,
            AppBlockerUsageOverlayPolicy.urgency(30 * 60_000L, oneHour),
        )
        assertEquals(
            OverlayDesignPolicy.CountdownUrgency.Warning,
            AppBlockerUsageOverlayPolicy.urgency(46 * 60_000L, oneHour),
        )
        assertEquals(
            OverlayDesignPolicy.CountdownUrgency.Critical,
            AppBlockerUsageOverlayPolicy.urgency(55 * 60_000L, oneHour),
        )
        // Uncapped legacy rule stays Normal
        assertEquals(
            OverlayDesignPolicy.CountdownUrgency.Normal,
            AppBlockerUsageOverlayPolicy.urgency(999 * 60_000L, 0L),
        )
    }

    @Test
    fun overlayFlagsKeepFlagSecureAndNonFocusable() {
        assertTrue((APP_BLOCKER_USAGE_OVERLAY_FLAGS and WindowManager.LayoutParams.FLAG_SECURE) != 0)
        assertTrue((APP_BLOCKER_USAGE_OVERLAY_FLAGS and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0)
    }

    @Test
    fun initialPositionAndMaxWidthHandleEdgeValues() {
        val pos = AppBlockerUsageOverlayPolicy.initialPosition(marginPx = 24, statusBarHeightPx = 80)
        assertEquals(24, pos.x)
        assertEquals(80, pos.y)

        assertEquals(1032, AppBlockerUsageOverlayPolicy.maxPillWidthPx(screenWidthPx = 1080, horizontalMarginPx = 24))
        assertEquals(0, AppBlockerUsageOverlayPolicy.maxPillWidthPx(screenWidthPx = 20, horizontalMarginPx = 24))
    }
}
