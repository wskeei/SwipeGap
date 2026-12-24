package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.ui.component.OverlayDesignPolicy
import java.util.Locale

/**
 * Pure presentation and layout policy for the top-left cumulative elapsed timer pill
 * shown during allowed windows in App Blocker.
 */
object AppBlockerUsageOverlayPolicy {
    const val WARNING_RATIO = 0.75f
    const val CRITICAL_RATIO = 0.90f
    const val CRITICAL_REMAINING_MS = 2L * 60L * 1_000L

    data class Position(
        val x: Int,
        val y: Int,
    )

    fun elapsedAt(
        baseUsedMs: Long,
        segmentStartedElapsedMs: Long,
        nowElapsedMs: Long,
        allowedDurationMs: Long = 0L,
    ): Long {
        val safeBase = baseUsedMs.coerceAtLeast(0L)
        val delta = (nowElapsedMs - segmentStartedElapsedMs).coerceAtLeast(0L)
        val raw = safeBase + delta
        return if (allowedDurationMs > 0L) raw.coerceAtMost(allowedDurationMs) else raw
    }

    /** Formats cumulative elapsed time as ascending `MM:SS` or `H:MM:SS`. */
    fun formatElapsedText(usedMs: Long): String {
        val totalSeconds = (usedMs.coerceAtLeast(0L)) / 1_000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    /** Formats the allowance cap in matching compact form, or null when uncapped (legacy rule). */
    fun formatCapText(allowedDurationMs: Long): String? {
        if (allowedDurationMs <= 0L) return null
        val totalMinutes = (allowedDurationMs / 60_000L).coerceAtLeast(1L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:00", hours, minutes)
        } else {
            String.format(Locale.US, "%02d:00", minutes)
        }
    }

    /** Returns `[0f, 1f]` progress toward the cap, or null when uncapped. */
    fun progressFraction(usedMs: Long, allowedDurationMs: Long): Float? {
        if (allowedDurationMs <= 0L) return null
        return (usedMs.coerceAtLeast(0L).toFloat() / allowedDurationMs.toFloat()).coerceIn(0f, 1f)
    }

    fun urgency(usedMs: Long, allowedDurationMs: Long): OverlayDesignPolicy.CountdownUrgency {
        if (allowedDurationMs <= 0L) return OverlayDesignPolicy.CountdownUrgency.Normal
        val safeUsed = usedMs.coerceAtLeast(0L)
        val remaining = (allowedDurationMs - safeUsed).coerceAtLeast(0L)
        val ratio = safeUsed.toFloat() / allowedDurationMs.toFloat()
        return when {
            ratio >= CRITICAL_RATIO || remaining <= CRITICAL_REMAINING_MS ->
                OverlayDesignPolicy.CountdownUrgency.Critical
            ratio >= WARNING_RATIO ->
                OverlayDesignPolicy.CountdownUrgency.Warning
            else -> OverlayDesignPolicy.CountdownUrgency.Normal
        }
    }

    fun initialPosition(
        marginPx: Int,
        statusBarHeightPx: Int,
        extraTopOffsetPx: Int = 0,
    ): Position {
        val safeMargin = marginPx.coerceAtLeast(0)
        val baseY = maxOf(safeMargin, statusBarHeightPx.coerceAtLeast(0))
        return Position(
            x = safeMargin,
            y = baseY + extraTopOffsetPx.coerceAtLeast(0),
        )
    }

    fun maxPillWidthPx(
        screenWidthPx: Int,
        horizontalMarginPx: Int,
    ): Int {
        val safeScreenWidth = screenWidthPx.coerceAtLeast(0)
        val safeMargin = horizontalMarginPx.coerceAtLeast(0)
        return (screenWidthPx.coerceAtLeast(0) - safeMargin * 2).coerceAtLeast(0)
            .coerceAtMost(safeScreenWidth)
    }
}
