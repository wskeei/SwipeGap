package io.github.wskeei.swipegap.util

fun usageGap(lastEndMs: Long?, requestedMs: Long): Long? {
    if (lastEndMs == null || lastEndMs < 0 || requestedMs < lastEndMs) return null
    return requestedMs - lastEndMs
}

/** Divide elapsed time by the requested interval. JVM supplies exact decimal rounding. */
internal inline fun usageRatio(
    gapMs: Long?,
    durationMinutes: Int,
    divide: (Long, Long) -> Double,
): Double? {
    if (gapMs == null || gapMs < 0 || durationMinutes <= 0) return null
    return divide(gapMs, durationMinutes * 60_000L).takeIf { it.isFinite() }
}
