package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.util.AttentionTimelinePolicy.TimelineEntry
import io.github.wskeei.swipegap.util.AttentionTimelinePolicy.TimelineKind

internal fun TimelineEntry.toFilmRecord(): FilmRecord {
    val filmKind = when (kind) {
        TimelineKind.NAP -> FilmRecord.NAP
        TimelineKind.WAKE_UP -> FilmRecord.WAKE
        TimelineKind.BEDTIME -> FilmRecord.BED
        TimelineKind.FOCUS -> FilmRecord.FOCUS
        TimelineKind.USAGE_SESSION -> if (blockerUsage) FilmRecord.MANAGED_USE else FilmRecord.GRANTED
        TimelineKind.INTERCEPTION, TimelineKind.VOLUNTARY_RESIST -> requireNotNull(eventKind)
        TimelineKind.EARLY_EXIT -> FilmRecord.EARLY_EXIT
    }
    val web = filmKind == SelfControlAttempt.KIND_URL_INTERCEPT
    return FilmRecord(
        id = id,
        atMillis = startAt,
        appId = if (web) "" else appId,
        kind = filmKind,
        minutes = requestedMinutes,
        targetKey = when (filmKind) {
            FilmRecord.GRANTED -> targetKey.orEmpty()
            SelfControlAttempt.KIND_SELECTOR_INTERCEPT -> selectorKey
            else -> ""
        },
        label = if (web) "" else title,
        count = count,
        durationMs = durationMs,
        savedDurationMs = savedDurationMs,
        active = isActiveNow,
        entryOnly = focusEvidence == io.github.wskeei.swipegap.util.AttentionTimelinePolicy.FocusEvidence.ENTRY_ONLY,
    )
}
