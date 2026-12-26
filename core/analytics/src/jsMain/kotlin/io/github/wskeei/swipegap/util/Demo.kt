package io.github.wskeei.swipegap.util

@OptIn(ExperimentalJsExport::class)
@JsExport
fun demoRatio(gapMinutes: Int, durationMinutes: Int): Double? =
    usageRatio(usageGap(0L, gapMinutes * 60_000L), durationMinutes) { gap, duration ->
        gap.toDouble() / duration.toDouble()
    }
