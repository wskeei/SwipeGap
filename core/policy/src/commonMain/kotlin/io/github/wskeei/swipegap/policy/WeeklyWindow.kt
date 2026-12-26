package io.github.wskeei.swipegap.policy

/** ISO weekday 1..7. After midnight an overnight window belongs to its start day. */
fun matchesWeeklyWindow(
    weekday: Int,
    minute: Int,
    start: Int,
    end: Int,
    days: List<Int>,
    allowMode: Boolean,
): Boolean {
    if (weekday !in 1..7 || minute !in 0..1439 || start !in 0..1439 || end !in 0..1439) return false
    val inside = when {
        start == end -> weekday in days
        // The 23:59 template includes the full final minute.
        start < end -> weekday in days && minute >= start && (end == 1439 || minute < end)
        else -> (weekday in days && minute >= start) ||
            ((if (weekday == 1) 7 else weekday - 1) in days && minute < end)
    }
    return inside != allowMode
}
