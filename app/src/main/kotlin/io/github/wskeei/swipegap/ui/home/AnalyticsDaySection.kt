package io.github.wskeei.swipegap.ui.home

import android.content.res.Resources
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.NapRecord
import io.github.wskeei.swipegap.data.SleepEstimateDay
import io.github.wskeei.swipegap.data.SleepEstimateRepository
import io.github.wskeei.swipegap.data.SleepEstimateSource
import io.github.wskeei.swipegap.ui.ReviewMetric
import io.github.wskeei.swipegap.ui.ReviewKind
import io.github.wskeei.swipegap.ui.ReviewLens
import io.github.wskeei.swipegap.ui.ReviewTargetKind
import io.github.wskeei.swipegap.ui.attemptTargetKind
import io.github.wskeei.swipegap.ui.inferLegacyTargetKind
import io.github.wskeei.swipegap.ui.UsageGuardReviewRoute
import io.github.wskeei.swipegap.ui.attentionRiverReview
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy.TargetFilter
import io.github.wskeei.swipegap.util.AttentionRiverPolicy
import io.github.wskeei.swipegap.util.AttentionRiverPolicy.RiverKind
import io.github.wskeei.swipegap.util.AttentionRiverPolicy.RiverSegment
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.RuleEffectivenessPolicy
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.max
import kotlin.math.min

private const val MAX_DAY_HISTORY_OFFSET = 13
private const val ONE_HOUR_MS = 3_600_000L

private fun Resources.dayDuration(ms: Long): String =
    if (ms in 60_000L until ONE_HOUR_MS && ms % 60_000L == 0L) {
        getString(R.string.analytics_day_whole_minutes, ms / 60_000L)
    } else {
        formatCompactDuration(ms)
    }

internal data class DayOverviewSummary(
    val focusDurationMs: Long,
    val restraintCount: Int,
    val savedDurationMs: Long,
    val managedInteractionCount: Int,
)

internal data class DayDistractionSource(
    val key: String,
    val label: String,
    val interactionCount: Int,
    val durationMs: Long,
    val isAppBlocker: Boolean,
    val isInterceptionOnly: Boolean,
    val blockerTargetRaw: String? = null,
    val usageTargetKey: String? = null,
    val reviewTargetKey: String? = null,
    val reviewTargetKind: ReviewTargetKind? = null,
    val interceptKind: ReviewKind = ReviewKind.All,
)

internal data class DaySleepSpan(
    val id: String,
    val startFraction: Float,
    val endFraction: Float,
    val startClock: String,
    val endClock: String,
    val durationMs: Long,
)

internal data class DayHourEventGroup(
    val key: String,
    val label: String,
    val primaryKind: RiverKind,
    val count: Int,
    val durationMs: Long,
    val firstStartAt: Long,
    val lastStartAt: Long,
    val representative: RiverSegment,
)

internal data class DayHourlyBucket(
    val hour: Int,
    val startAt: Long,
    val endAt: Long,
    val startClock: String,
    val endClock: String,
    val rangeLabel: String?,
    val startFraction: Float,
    val endFraction: Float,
    val focusMs: Long,
    val managedMs: Long,
    val sleepMs: Long,
    val interceptionCount: Int,
    val restraintCount: Int,
    val requestCount: Int,
    val groupedEvents: List<DayHourEventGroup>,
    val segments: List<RiverSegment>,
) {
    val activeDurationMs: Long get() = (focusMs + managedMs).coerceAtMost(ONE_HOUR_MS)
    val hasBar: Boolean get() = focusMs > 0L || managedMs > 0L
    val hasEventMarkers: Boolean get() = interceptionCount > 0 || restraintCount > 0
    val hasAnyActivity: Boolean get() = hasBar || hasEventMarkers || requestCount > 0 || groupedEvents.isNotEmpty()
}

internal data class DayHourlyRhythmModel(
    val date: LocalDate,
    val zoneId: ZoneId,
    val sleepSpans: List<DaySleepSpan>,
    val totalSleepMs: Long,
    val emptyActivityHintRes: Int,
    val wakeClockLabel: String?,
    val bedtimeClockLabel: String?,
    val bedtimePreviousNight: Boolean,
    val hours: List<DayHourlyBucket>,
    val peakHour: Int?,
    val totalInterceptions: Int,
    val totalRestraints: Int,
    val napSpan: DaySleepSpan? = null,
) {
    val sleepCaptionRes: Int
        get() = if (bedtimePreviousNight) {
            R.string.analytics_day_sleep_band_previous_night
        } else {
            R.string.analytics_day_sleep_band_span
        }
    val hasAnyNonSleepActivity: Boolean get() = hours.any { it.hasAnyActivity }
    val hasAnyData: Boolean get() = napSpan != null || sleepSpans.isNotEmpty() || hasAnyNonSleepActivity
}

internal object DayHourlyRhythmPolicy {
    fun hourAtX(x: Float, width: Float, buckets: List<DayHourlyBucket>? = null): Int {
        val safeW = width.coerceAtLeast(1f)
        val frac = (x / safeW).coerceIn(0f, 0.9999f)
        if (buckets != null && buckets.isNotEmpty()) {
            return buckets.firstOrNull { frac < it.endFraction }?.hour ?: buckets.last().hour
        }
        return (frac * 24f).toInt().coerceIn(0, 23)
    }

    fun toggleHour(selected: Int?, tapped: Int): Int? = tapped.takeUnless { it == selected }

    fun build(
        snapshot: AttentionRiverPolicy.AttentionRiverSnapshot,
        sleepEstimate: SleepEstimateDay? = null,
        nap: NapRecord? = sleepEstimate?.nap,
    ): DayHourlyRhythmModel {
        val date = snapshot.date
        val zone = snapshot.zoneId
        val dayStart = snapshot.dayStartAt
        val dayEnd = snapshot.dayEndAt

        val napSpan = nap?.takeIf { it.date == date && !it.isDeleted && it.valid() }?.let {
            val length = (dayEnd - dayStart).coerceAtLeast(1L).toFloat()
            DaySleepSpan(
                "nap_$date", ((it.startAtEpochMs - dayStart) / length).coerceIn(0f, 1f),
                ((it.endAtEpochMs - dayStart) / length).coerceIn(0f, 1f),
                AttentionRiverPolicy.formatClockLabel(it.startAtEpochMs, it.zone),
                AttentionRiverPolicy.formatClockLabel(it.endAtEpochMs, it.zone),
                it.endAtEpochMs - it.startAtEpochMs,
            )
        }
        val sleepSpans = snapshot.segments
            .filter { it.kind == RiverKind.SLEEP && it.durationMs > 0L }
            .sortedBy { it.startAt }
            .map { seg ->
                DaySleepSpan(
                    id = seg.id,
                    startFraction = seg.startFraction.coerceIn(0f, 1f),
                    endFraction = seg.endFraction.coerceIn(0f, 1f),
                    startClock = AttentionRiverPolicy.formatClockLabel(seg.startAt, zone),
                    endClock = AttentionRiverPolicy.formatClockLabel(seg.endAt, zone),
                    durationMs = seg.durationMs,
                )
            }

        // The band uses clipped intervals, but the caption describes the whole night by wake date.
        val night = sleepEstimate?.takeIf {
            it.wakeDate == date && it.source != SleepEstimateSource.MISSING && it.durationMinutes != null
        }
        val wakeMarker = snapshot.segments.firstOrNull { it.kind == RiverKind.WAKE_ESTIMATE }
        val preSleepMarker = snapshot.segments.lastOrNull { it.kind == RiverKind.PRE_SLEEP }
        val wakeClockLabel = night?.wakeTime?.let {
            AttentionRiverPolicy.formatClockLabel(it.toEpochMilli(), night.zoneId)
        } ?: wakeMarker?.let { AttentionRiverPolicy.formatClockLabel(it.startAt, zone) }
            ?: sleepSpans.firstOrNull { it.endFraction in 0.12f..0.60f }?.endClock
            ?: sleepSpans.firstOrNull()?.endClock
        val bedtimeClockLabel = night?.bedtime?.let {
            AttentionRiverPolicy.formatClockLabel(it.toEpochMilli(), night.zoneId)
        } ?: preSleepMarker?.let { AttentionRiverPolicy.formatClockLabel(it.startAt, zone) }
            ?: sleepSpans.lastOrNull { it.startFraction >= 0.72f }?.startClock
            ?: sleepSpans.firstOrNull()?.startClock

        // Merge intervals per category so overlapping/rapid-fire sessions never exceed 60 min/hour
        val focusIntervals = mergeIntervals(
            snapshot.segments
                .filter { (it.kind == RiverKind.FOCUS || it.kind == RiverKind.DEEP_FOCUS) && it.durationMs > 0L }
                .map { it.startAt to it.endAt },
        )
        val managedIntervals = mergeIntervals(
            snapshot.segments
                .filter {
                    (it.kind == RiverKind.ENTERTAINMENT ||
                        it.kind == RiverKind.SOCIAL ||
                        it.kind == RiverKind.MANAGED_USAGE ||
                        it.kind == RiverKind.USAGE_REQUEST) && it.durationMs > 0L
                }
                .map { it.startAt to it.endAt },
        )
        val sleepIntervals = mergeIntervals(
            snapshot.segments
                .filter { it.kind == RiverKind.SLEEP && it.durationMs > 0L }
                .map { it.startAt to it.endAt } + listOfNotNull(napSpan?.let { nap.startAtEpochMs to nap.endAtEpochMs }),
        )

        // Follow elapsed time, not 24 imagined wall-clock hours. The sleep band
        // already uses elapsed day fractions. A repeated local hour gets two slots,
        // a skipped hour gets none, and fractional transitions keep the same axis.
        val dayLength = (dayEnd - dayStart).coerceAtLeast(1L)
        val ordinaryDay = dayLength == 24 * ONE_HOUR_MS
        val hourBounds = generateSequence(dayStart) { it + ONE_HOUR_MS }
            .takeWhile { it < dayEnd }
            .map { it to min(it + ONE_HOUR_MS, dayEnd) }
            .toList()

        val nonSleepSegments = snapshot.segments.filter {
            it.kind != RiverKind.SLEEP && it.kind != RiverKind.PRE_SLEEP && it.kind != RiverKind.WAKE_ESTIMATE
        }

        val buckets = hourBounds.mapIndexed { h, (hStart, hEnd) ->
            val spanLimit = (hEnd - hStart).coerceAtLeast(1L)
            val rawFocusMs = overlapMs(focusIntervals, hStart, hEnd).coerceAtMost(spanLimit)
            val rawManagedMs = overlapMs(managedIntervals, hStart, hEnd).coerceAtMost(spanLimit)
            val sleepMs = overlapMs(sleepIntervals, hStart, hEnd).coerceAtMost(spanLimit)

            // These are independently observed durations. Draw scaling belongs in
            // the chart, not the model: overlapping focus and managed time are real.
            val focusMs = rawFocusMs
            val managedMs = rawManagedMs

            val touchingSegments = nonSleepSegments.filter { seg ->
                if (seg.durationMs <= 0L) {
                    seg.startAt in hStart until hEnd
                } else {
                    seg.endAt > hStart && seg.startAt < hEnd
                }
            }.sortedBy { it.startAt }

            var interceptions = 0
            var restraints = 0
            var requests = 0
            touchingSegments.forEach { seg ->
                val startsHere = seg.startAt in hStart until hEnd
                if (startsHere) {
                    when (seg.kind) {
                        RiverKind.INTERCEPTION -> interceptions += seg.count.coerceAtLeast(1)
                        RiverKind.VOLUNTARY_WIN -> restraints += seg.count.coerceAtLeast(1)
                        RiverKind.USAGE_REQUEST -> requests += seg.count.coerceAtLeast(1)
                        else -> Unit
                    }
                }
            }

            val groupedEvents = groupHourSegments(touchingSegments, hStart, hEnd)

            val start = Instant.ofEpochMilli(hStart).atZone(zone)
            val end = Instant.ofEpochMilli(hEnd).atZone(zone)
            val startClock = AttentionRiverPolicy.formatClockLabel(hStart, zone)
            val endClock = if (hEnd == dayEnd) "24:00" else AttentionRiverPolicy.formatClockLabel(hEnd, zone)
            val rangeLabel = if (ordinaryDay) null else "$startClock (${start.offset}) – $endClock (${end.offset})"
            DayHourlyBucket(
                hour = h,
                startAt = hStart,
                endAt = hEnd,
                startClock = startClock,
                endClock = endClock,
                rangeLabel = rangeLabel,
                startFraction = (hStart - dayStart).toFloat() / dayLength,
                endFraction = (hEnd - dayStart).toFloat() / dayLength,
                focusMs = focusMs,
                managedMs = managedMs,
                sleepMs = sleepMs,
                interceptionCount = interceptions,
                restraintCount = restraints,
                requestCount = requests,
                groupedEvents = groupedEvents,
                segments = touchingSegments,
            )
        }

        val peakHour = buckets
            .filter { it.hasAnyActivity }
            .maxByOrNull { bucket ->
                bucket.focusMs +
                    bucket.managedMs +
                    (bucket.interceptionCount * 480_000L) +
                    (bucket.restraintCount * 420_000L) +
                    (bucket.requestCount * 180_000L)
            }
            ?.hour

        return DayHourlyRhythmModel(
            date = date,
            zoneId = zone,
            sleepSpans = sleepSpans,
            napSpan = napSpan,
            // A nap or the start of the following night does not establish a wake record for this date.
            emptyActivityHintRes = if (night != null) {
                R.string.analytics_day_rhythm_adjust_hint
            } else {
                R.string.analytics_day_rhythm_empty_hint
            },
            totalSleepMs = night?.let { Duration.between(it.bedtime, it.wakeTime).toMillis() }
                ?: snapshot.totalSleepMs,
            bedtimePreviousNight = night?.bedtime?.atZone(night.zoneId)?.toLocalDate()?.isBefore(date) == true,
            wakeClockLabel = wakeClockLabel,
            bedtimeClockLabel = bedtimeClockLabel,
            hours = buckets,
            peakHour = peakHour,
            totalInterceptions = buckets.sumOf { it.interceptionCount },
            totalRestraints = buckets.sumOf { it.restraintCount },
        )
    }

    private fun semanticBucketKey(kind: RiverKind): String = when (kind) {
        RiverKind.DEEP_FOCUS, RiverKind.FOCUS -> "focus"
        RiverKind.VOLUNTARY_WIN -> "restraint"
        RiverKind.INTERCEPTION -> "interception"
        RiverKind.USAGE_REQUEST,
        RiverKind.ENTERTAINMENT,
        RiverKind.SOCIAL,
        RiverKind.MANAGED_USAGE,
        -> "managed"

        else -> kind.name
    }

    private fun groupHourSegments(
        segments: List<RiverSegment>,
        hourStart: Long,
        hourEnd: Long,
    ): List<DayHourEventGroup> {
        data class GroupAcc(
            val key: String,
            val label: String,
            var primaryKind: RiverKind,
            var count: Int,
            val intervals: MutableList<Pair<Long, Long>>,
            var firstStartAt: Long,
            var lastStartAt: Long,
            var representative: RiverSegment,
        )

        // A grant can split into several spans when the overlapping allowed windows change.
        // Match the repository's request and usage IDs so rapid reopens count once per grant.
        val countedGrants = mutableSetOf<Pair<String, String>>()
        val map = LinkedHashMap<String, GroupAcc>()
        segments.forEach { seg ->
            val cleanLabel = seg.label.substringBefore(" · ").ifBlank { seg.label }
            val semantic = semanticBucketKey(seg.kind)
            val targetId = seg.targetKey?.takeIf { it.isNotBlank() } ?: cleanLabel.ifBlank { seg.id }
            val groupKey = "$semantic|$targetId"
            val interval = (max(seg.startAt, hourStart) to min(seg.endAt, hourEnd))
                .takeIf { seg.durationMs > 0L && it.second > it.first }
            val grantId = when {
                seg.id.startsWith("req_mark_") -> seg.id.removePrefix("req_mark_")
                seg.id.startsWith("usage_") && semantic == "managed" ->
                    seg.id.removePrefix("usage_").substringBefore('_')
                else -> null
            }
            val count = if (grantId == null || countedGrants.add(groupKey to grantId)) {
                seg.count.coerceAtLeast(1)
            } else {
                0
            }
            val existing = map[groupKey]
            if (existing == null) {
                map[groupKey] = GroupAcc(
                    key = groupKey,
                    label = cleanLabel,
                    primaryKind = seg.kind,
                    count = count,
                    intervals = listOfNotNull(interval).toMutableList(),
                    firstStartAt = seg.startAt,
                    lastStartAt = seg.startAt,
                    representative = seg,
                )
            } else {
                existing.count += count
                if (interval != null) existing.intervals.add(interval)
                existing.firstStartAt = min(existing.firstStartAt, seg.startAt)
                existing.lastStartAt = max(existing.lastStartAt, seg.startAt)
                if (seg.durationMs > existing.representative.durationMs) {
                    existing.representative = seg
                    existing.primaryKind = seg.kind
                }
            }
        }
        return map.values
            .sortedBy { it.firstStartAt }
            .map { acc ->
                DayHourEventGroup(
                    key = acc.key,
                    label = acc.label,
                    primaryKind = acc.primaryKind,
                    count = acc.count,
                    durationMs = mergeIntervals(acc.intervals).sumOf { it.second - it.first },
                    firstStartAt = acc.firstStartAt,
                    lastStartAt = acc.lastStartAt,
                    representative = acc.representative,
                )
            }
    }

    private fun mergeIntervals(intervals: List<Pair<Long, Long>>): List<Pair<Long, Long>> {
        val valid = intervals.filter { it.second > it.first }.sortedBy { it.first }
        if (valid.isEmpty()) return emptyList()
        val merged = mutableListOf(valid.first())
        for (i in 1 until valid.size) {
            val (s, e) = valid[i]
            val last = merged.last()
            if (s <= last.second) {
                merged[merged.lastIndex] = last.first to max(last.second, e)
            } else {
                merged.add(s to e)
            }
        }
        return merged
    }

    private fun overlapMs(intervals: List<Pair<Long, Long>>, start: Long, end: Long): Long {
        var total = 0L
        for ((s, e) in intervals) {
            if (e <= start) continue
            if (s >= end) break
            val os = max(s, start)
            val oe = min(e, end)
            if (oe > os) total += (oe - os)
        }
        return total
    }
}

internal object AnalyticsDaySummaryPolicy {
    fun summarizeOverview(snapshot: AttentionRiverPolicy.AttentionRiverSnapshot): DayOverviewSummary {
        var restraintCount = 0
        var savedDurationMs = 0L
        var managedCount = 0
        snapshot.segments.forEach { seg ->
            when (seg.kind) {
                RiverKind.VOLUNTARY_WIN -> {
                    restraintCount++
                    savedDurationMs += seg.savedDurationMs.coerceAtLeast(0L)
                }

                RiverKind.USAGE_REQUEST, RiverKind.INTERCEPTION -> {
                    managedCount++
                }

                RiverKind.ENTERTAINMENT, RiverKind.SOCIAL, RiverKind.MANAGED_USAGE -> {
                    if (seg.id.startsWith("blocker_")) {
                        managedCount++
                    }
                }

                else -> Unit
            }
        }
        return DayOverviewSummary(
            focusDurationMs = snapshot.totalFocusMs,
            restraintCount = restraintCount,
            savedDurationMs = savedDurationMs,
            managedInteractionCount = managedCount,
        )
    }

    fun topDistractions(
        snapshot: AttentionRiverPolicy.AttentionRiverSnapshot,
        limit: Int = 3,
    ): List<DayDistractionSource> {
        data class Acc(
            val key: String,
            var label: String,
            var count: Int = 0,
            var durationMs: Long = 0L,
            var isAppBlocker: Boolean = false,
            var hasUsageOrRequest: Boolean = false,
            var blockerTargetRaw: String? = null,
            var usageTargetKey: String? = null,
            var attemptKind: Int? = null,
            var reviewKey: String? = null,
        )

        val requestKeys = snapshot.segments.filter { it.kind == RiverKind.USAGE_REQUEST }
            .mapNotNull { it.targetKey }.toSet()
        val buckets = LinkedHashMap<String, Acc>()
        snapshot.segments.forEach { seg ->
            val relevant = when (seg.kind) {
                RiverKind.USAGE_REQUEST,
                RiverKind.INTERCEPTION,
                RiverKind.ENTERTAINMENT,
                RiverKind.SOCIAL,
                RiverKind.MANAGED_USAGE,
                -> true

                else -> false
            }
            if (!relevant) return@forEach

            val primaryBlockerTarget = seg.windowTargets.firstOrNull()
                ?: seg.targetKey?.takeIf { seg.id.startsWith("blocker_") }?.substringBefore('|')
            val key = when {
                !primaryBlockerTarget.isNullOrBlank() -> primaryBlockerTarget
                seg.reviewTargetKey != null && seg.attemptKind != null &&
                    !(seg.attemptKind in listOf(1, 4) && seg.targetKey in requestKeys) -> seg.reviewTargetKey!!
                !seg.targetKey.isNullOrBlank() -> seg.targetKey!!
                !seg.memberAppId.isNullOrBlank() -> seg.memberAppId!!
                else -> seg.label.ifBlank { seg.id }
            }
            val displayLabel = seg.label.substringBefore(" · ").ifBlank { seg.label.ifBlank { key } }
            val acc = buckets.getOrPut(key) { Acc(key = key, label = displayLabel) }
            if (acc.label.isBlank() && displayLabel.isNotBlank()) acc.label = displayLabel

            when (seg.kind) {
                RiverKind.USAGE_REQUEST -> {
                    acc.count++
                    acc.hasUsageOrRequest = true
                    if (acc.usageTargetKey == null) acc.usageTargetKey = seg.targetKey
                }

                RiverKind.INTERCEPTION -> {
                    acc.attemptKind = seg.attemptKind
                    acc.reviewKey = seg.reviewTargetKey
                    acc.count++
                    if (acc.usageTargetKey == null) acc.usageTargetKey = seg.targetKey
                }

                RiverKind.ENTERTAINMENT, RiverKind.SOCIAL, RiverKind.MANAGED_USAGE -> {
                    acc.durationMs += seg.durationMs.coerceAtLeast(0L)
                    acc.hasUsageOrRequest = true
                    if (seg.id.startsWith("blocker_")) {
                        acc.count++
                        acc.isAppBlocker = true
                        if (acc.blockerTargetRaw == null) acc.blockerTargetRaw = primaryBlockerTarget
                    } else if (acc.usageTargetKey == null) {
                        acc.usageTargetKey = seg.targetKey ?: seg.memberAppId
                    }
                }

                else -> Unit
            }
        }

        return buckets.values
            .filter { it.count > 0 || it.durationMs > 0L }
            .sortedWith(
                compareByDescending<Acc> { it.count }
                    .thenByDescending { it.durationMs }
                    .thenBy { it.label },
            )
            .take(limit)
            .map { acc ->
                DayDistractionSource(
                    key = acc.key,
                    label = acc.label,
                    interactionCount = acc.count.coerceAtLeast(1),
                    durationMs = acc.durationMs,
                    isAppBlocker = acc.isAppBlocker,
                    isInterceptionOnly = !acc.hasUsageOrRequest,
                    blockerTargetRaw = acc.blockerTargetRaw,
                    usageTargetKey = acc.usageTargetKey,
                    reviewTargetKey = if (acc.hasUsageOrRequest) acc.usageTargetKey else acc.reviewKey ?: acc.usageTargetKey,
                    reviewTargetKind = if (acc.hasUsageOrRequest) {
                        inferLegacyTargetKind(acc.usageTargetKey, false, ReviewLens.All)
                    } else attemptTargetKind(acc.attemptKind),
                    interceptKind = ReviewKind.entries.firstOrNull {
                        !acc.hasUsageOrRequest && it.eventKind == acc.attemptKind
                    } ?: ReviewKind.All,
                )
            }
    }
}

@Composable
internal fun AnalyticsDaySection(
    riverState: AttentionRiverUiState,
    ruleCatalog: RuleEffectivenessPolicy.RuleReviewCatalog?,
    selectedDate: LocalDate,
    today: LocalDate,
    palette: AnalyticsPalette,
    onSelectDate: (LocalDate) -> Unit,
    onRetry: () -> Unit,
) {
    val resources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val view = LocalView.current
    val isDark = LocalDarkTheme.current
    val cs = MaterialTheme.colorScheme
    val appContext = LocalContext.current.applicationContext
    val sleepVm = viewModel(key = "analytics_day_sleep") { SleepEstimateVm(SleepEstimateRepository(appContext)) }
    val sleepState by sleepVm.state.collectAsState()
    val sleepPalette = rememberSleepPalette()

    LaunchedEffect(Unit) {
        if (sleepState.data == null && !sleepState.loading) {
            sleepVm.refresh()
        }
    }

    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    var showDayPicker by remember { mutableStateOf(false) }
    var selectedHour by remember(selectedDate) { mutableStateOf<Int?>(null) }
    var inspectedSegment by remember(selectedDate) { mutableStateOf<RiverSegment?>(null) }

    val dayOffset = (today.toEpochDay() - selectedDate.toEpochDay()).toInt().coerceIn(0, MAX_DAY_HISTORY_OFFSET)
    val formattedDate = dateFormat.format(selectedDate)

    // Sleep correction bottom sheet directly triggered by tapping the sleep horizon track
    NapCorrectionBottomSheet(sleepState, sleepVm)
    sleepState.draft?.let { draft ->
        SleepCorrectionBottomSheet(
            draft = draft,
            saving = sleepState.saving,
            editError = sleepState.editError,
            palette = sleepPalette,
            onChange = sleepVm::changeDraft,
            onDismiss = sleepVm::closeEditor,
            onSave = sleepVm::save,
            onRestoreAutomatic = { sleepVm.reset(draft.wakeDate) },
            onDelete = { sleepVm.delete(draft.wakeDate) },
        )
    }

    // Centered HomeFilm-style date switcher (recent 14 days)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        IconButton(
            onClick = {
                LiquidGlassHaptics.selectionChip(view)
                onSelectDate(selectedDate.minusDays(1L))
            },
            enabled = dayOffset < MAX_DAY_HISTORY_OFFSET,
        ) {
            PerfIcon(
                PerfIcon.KeyboardArrowRight,
                Modifier.rotate(180f),
                contentDescription = stringResource(R.string.film_previous),
            )
        }
        Surface(
            shape = CircleShape,
            color = cs.surfaceContainerLow,
            border = liquidGlassContentBorder(),
            modifier = Modifier
                .weight(1f, fill = false)
                .heightIn(min = 44.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button) {
                    LiquidGlassHaptics.softTap(view)
                    showDayPicker = true
                },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (dayOffset == 0) {
                        stringResource(R.string.film_today, formattedDate)
                    } else {
                        formattedDate
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                PerfIcon(
                    PerfIcon.UnfoldMore,
                    modifier = Modifier.size(15.dp),
                    tint = cs.onSurfaceVariant,
                    contentDescription = null,
                )
            }
        }
        IconButton(
            onClick = {
                LiquidGlassHaptics.selectionChip(view)
                onSelectDate(selectedDate.plusDays(1L))
            },
            enabled = dayOffset > 0,
        ) {
            PerfIcon(
                PerfIcon.KeyboardArrowRight,
                contentDescription = stringResource(R.string.film_next),
            )
        }
    }

    when (riverState) {
        AttentionRiverUiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        AttentionRiverUiState.Error -> {
            LiquidGlassGroupedCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = resources.getString(R.string.analytics_insights_load_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                    TextButton(onClick = onRetry) {
                        Text(resources.getString(R.string.analytics_retry_insights))
                    }
                }
            }
        }

        is AttentionRiverUiState.Ready -> {
            val river = riverState.bundle.river
            val activeDate = riverState.bundle.date
            val overview = remember(river) { AnalyticsDaySummaryPolicy.summarizeOverview(river) }
            val topDistractions = remember(river) { AnalyticsDaySummaryPolicy.topDistractions(river, limit = 3) }
            val sleepEstimate = riverState.bundle.sleepEstimate
            val nap = riverState.bundle.nap
            val rhythmModel = remember(river, sleepEstimate, nap) {
                DayHourlyRhythmPolicy.build(river, sleepEstimate, nap)
            }

            // Flagship Dual-Layer Structured 24-Hour Circadian Rhythm Stage
            CircadianDayStageCard(
                model = rhythmModel,
                formattedDate = formattedDate,
                totalSegments = river.segments.size,
                readSelectedHour = { selectedHour },
                palette = palette,
                isDark = isDark,
                onSelectHour = { hour ->
                    selectedHour = hour
                },
                onEditNap = { sleepVm.editNap(activeDate) },
                onEditSleep = {
                    LiquidGlassHaptics.softTap(view)
                    sleepVm.editDate(activeDate)
                },
                onInspectSegment = { seg ->
                    LiquidGlassHaptics.softTap(view)
                    inspectedSegment = seg
                },
            )

            // Harmonized Day Overview (3 columns, crisp editorial rhythm + large tnum)
            Spacer(modifier = Modifier.height(2.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = resources.getString(R.string.analytics_day_overview_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() },
                )
                DayOverviewMetricsStrip(overview = overview, palette = palette)
            }

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.38f))

            // Harmonized Top 3 Distraction Sources
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = resources.getString(R.string.analytics_day_distractions_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() },
                )

                if (topDistractions.isEmpty()) {
                    Text(
                        text = resources.getString(R.string.analytics_day_distractions_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                } else {
                    topDistractions.forEachIndexed { idx, source ->
                        val destination = remember(source, activeDate, today, ruleCatalog) {
                            resolveDistractionDestination(
                                source = source,
                                activeDate = activeDate,
                                today = today,
                                ruleCatalog = ruleCatalog,
                            )
                        }
                        val accentColor = if (source.isInterceptionOnly) palette.intercept else palette.request
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(LiquidGlassShapes.SmallControl)
                                .clickable(role = Role.Button) {
                                    LiquidGlassHaptics.softTap(view)
                                    mainVm.navigatePage(destination)
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = if (isDark) 0.20f else 0.12f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = accentColor,
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = source.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (source.durationMs >= 60_000L) {
                                        resources.getString(
                                            R.string.analytics_day_count_and_dur,
                                            source.interactionCount,
                                            resources.dayDuration(source.durationMs),
                                        )
                                    } else {
                                        resources.getString(
                                            R.string.analytics_day_count_times,
                                            source.interactionCount,
                                        )
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                tint = cs.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(18.dp),
                                contentDescription = null,
                            )
                        }
                        if (idx < topDistractions.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 44.dp),
                                thickness = 0.5.dp,
                                color = cs.outlineVariant.copy(alpha = 0.35f),
                            )
                        }
                    }
                }
            }

            // Behavior Segment Detail Bottom Sheet
            inspectedSegment?.let { seg ->
                val reviewRoute = remember(activeDate, today, seg, ruleCatalog) {
                    resolveSegmentDestination(
                        segment = seg,
                        activeDate = activeDate,
                        today = today,
                        ruleCatalog = ruleCatalog,
                    )
                }
                BehaviorSegmentDetailSheet(
                    segment = seg,
                    zoneId = river.zoneId,
                    isDark = isDark,
                    onDismiss = { inspectedSegment = null },
                    onOpenReview = reviewRoute?.let { route ->
                        {
                            inspectedSegment = null
                            mainVm.navigatePage(route)
                        }
                    },
                )
            }
        }
    }

    if (showDayPicker) {
        LiquidGlassModalBottomSheet(onDismissRequest = { showDayPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = itemHorizontalPadding)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = resources.getString(R.string.analytics_day_picker_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .semantics { heading() },
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(MAX_DAY_HISTORY_OFFSET + 1, key = { it }, contentType = { "day" }) { offset ->
                        val date = today.minusDays(offset.toLong())
                        val isCurrent = date == selectedDate
                        val label = dateFormat.format(date)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(LiquidGlassShapes.SmallControl)
                                .background(
                                    if (isCurrent) cs.primaryContainer.copy(alpha = 0.55f) else Color.Transparent,
                                )
                                .clickable(role = Role.Button) {
                                    LiquidGlassHaptics.selectionChip(view)
                                    showDayPicker = false
                                    onSelectDate(date)
                                }
                                .semantics { selected = isCurrent }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (offset == 0) stringResource(R.string.film_today, label) else label,
                                style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isCurrent) cs.primary else cs.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (isCurrent) {
                                PerfIcon(
                                    PerfIcon.Check,
                                    modifier = Modifier.size(18.dp),
                                    tint = cs.primary,
                                    contentDescription = null,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CircadianDayStageCard(
    model: DayHourlyRhythmModel,
    formattedDate: String,
    totalSegments: Int,
    readSelectedHour: () -> Int?,
    palette: AnalyticsPalette,
    isDark: Boolean,
    onSelectHour: (Int?) -> Unit,
    onEditNap: () -> Unit,
    onEditSleep: () -> Unit,
    onInspectSegment: (RiverSegment) -> Unit,
) {
    // Subscribe here so crossing an hour does not recompose the date picker and day overview.
    val selectedHour = readSelectedHour()
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Stage Header + Contextual Hour Pill + Integrated 4-Color Legend
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = resources.getString(R.string.analytics_day_rhythm_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (selectedHour != null && selectedHour in model.hours.indices) {
                        val rangeText = model.hours[selectedHour].rangeLabel ?: resources.getString(
                            R.string.analytics_day_hour_range,
                            selectedHour,
                            selectedHour + 1,
                        )
                        Surface(
                            onClick = {
                                LiquidGlassHaptics.selectionChip(view)
                                onSelectHour(null)
                            },
                            shape = CircleShape,
                            color = cs.primary.copy(alpha = if (isDark) 0.22f else 0.12f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = rangeText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = cs.primary,
                                )
                                PerfIcon(
                                    imageVector = PerfIcon.Close,
                                    modifier = Modifier.size(12.dp),
                                    tint = cs.primary,
                                    contentDescription = resources.getString(R.string.analytics_day_clear_selection),
                                )
                            }
                        }
                    } else if (model.hasAnyNonSleepActivity) {
                        Text(
                            text = resources.getString(R.string.analytics_day_scrub_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }

                DayRhythmLegendRow(palette = palette)
            }

            // 2. Upper Layer: Ambient Sleep Horizon Track (00 .. 24)
            AmbientSleepHorizonTrack(
                model = model,
                palette = palette,
                isDark = isDark,
                onEditNap = onEditNap,
                onClick = onEditSleep,
            )

            // 3. Main Stage: Event Tick Rail + 24 Equal-Width Rounded Hour Capsules + Axis
            HourlyRhythmCapsulesCanvas(
                model = model,
                selectedHour = selectedHour,
                palette = palette,
                isDark = isDark,
                semanticDescription = resources.getString(
                    R.string.analytics_day_rhythm_semantics,
                    formattedDate,
                    totalSegments,
                ),
                onSelectHour = { hour ->
                    if (hour != selectedHour) {
                        LiquidGlassHaptics.scrubTick(view)
                    }
                    onSelectHour(hour)
                },
            )

            // 4. Lower Readout & Grouped Hourly Details (or Default Day Spotlight / Empty Guide)
            AnimatedContent(
                targetState = selectedHour,
                modifier = Modifier.animateContentSize(LiquidGlassMotion.gentleSpring(reduceMotion)),
                transitionSpec = {
                    fadeIn(LiquidGlassMotion.colorTween(reduceMotion, 150)) togetherWith
                        fadeOut(LiquidGlassMotion.colorTween(reduceMotion, 110))
                },
                label = "day_hour_readout",
            ) { activeHour ->
                if (activeHour != null && activeHour in model.hours.indices) {
                    val bucket = model.hours[activeHour]
                    SelectedHourReadoutPanel(
                        bucket = bucket,
                        zoneId = model.zoneId,
                        palette = palette,
                        isDark = isDark,
                        onInspectSegment = onInspectSegment,
                    )
                } else if (model.hasAnyNonSleepActivity && model.peakHour != null) {
                    val peakBucket = model.hours[model.peakHour]
                    DefaultDaySpotlightStrip(
                        peakBucket = peakBucket,
                        palette = palette,
                        isDark = isDark,
                        onSelectPeak = {
                            LiquidGlassHaptics.selectionChip(view)
                            onSelectHour(model.peakHour)
                        },
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = cs.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = resources.getString(model.emptyActivityHintRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AmbientSleepHorizonTrack(
    model: DayHourlyRhythmModel,
    palette: AnalyticsPalette,
    isDark: Boolean,
    onClick: () -> Unit,
    onEditNap: () -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    val hasSleep = model.totalSleepMs > 0L
    val napSpan = model.napSpan
    val trackShape = RoundedCornerShape(12.dp)
    val napAccent = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
    val napStartColor = if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706)
    val napEndColor = if (isDark) Color(0xFFFDE68A) else Color(0xFFF59E0B)

    val skyColors = if (isDark) {
        listOf(
            Color(0xFF1D2140),
            Color(0xFF28253A),
            Color(0xFF25242E),
            Color(0xFF262638),
            Color(0xFF1D2140),
        )
    } else {
        listOf(
            Color(0xFFE7E9FA),
            Color(0xFFF7ECE6),
            Color(0xFFF8F4EC),
            Color(0xFFF2ECF8),
            Color(0xFFE7E9FA),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        // Summary Header Row (cleanly routes nap-only days to nap editor, otherwise night sleep editor)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(role = Role.Button) {
                    LiquidGlassHaptics.softTap(view)
                    if (!hasSleep && napSpan != null) onEditNap() else onClick()
                }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f),
            ) {
                PerfIcon(
                    imageVector = if (!hasSleep && napSpan != null) PerfIcon.LightMode else PerfIcon.DarkMode,
                    modifier = Modifier.size(13.dp),
                    tint = when {
                        hasSleep -> palette.sleep
                        napSpan != null -> napAccent
                        else -> cs.onSurfaceVariant
                    },
                    contentDescription = null,
                )
                Text(
                    text = when {
                        napSpan != null && hasSleep -> resources.getString(
                            R.string.nap_summary,
                            resources.dayDuration(model.totalSleepMs),
                            resources.dayDuration(napSpan.durationMs),
                        )
                        napSpan != null -> resources.getString(
                            R.string.nap_duration,
                            resources.dayDuration(napSpan.durationMs),
                        )
                        hasSleep -> resources.getString(
                            R.string.analytics_day_sleep_band_label,
                            resources.dayDuration(model.totalSleepMs),
                        )
                        else -> resources.getString(R.string.analytics_day_sleep_band_empty)
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = if (hasSleep || napSpan != null) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = when {
                        hasSleep -> palette.sleep
                        napSpan != null -> napAccent
                        else -> cs.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (napSpan == null && hasSleep && model.bedtimeClockLabel != null && model.wakeClockLabel != null) {
                    Text(
                        text = resources.getString(
                            model.sleepCaptionRes,
                            model.bedtimeClockLabel,
                            model.wakeClockLabel,
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                if (napSpan == null) {
                    PerfIcon(
                        imageVector = PerfIcon.Edit,
                        modifier = Modifier.size(12.dp),
                        tint = cs.onSurfaceVariant.copy(alpha = 0.75f),
                        contentDescription = resources.getString(R.string.analytics_day_sheet_edit_sleep),
                    )
                }
            }
        }

        // Distinct interactive clock pills when a nap is present (zero accidental mistaps between night & nap)
        if (napSpan != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (hasSleep && model.bedtimeClockLabel != null && model.wakeClockLabel != null) {
                    Surface(
                        onClick = {
                            LiquidGlassHaptics.softTap(view)
                            onClick()
                        },
                        shape = CircleShape,
                        color = palette.sleep.copy(alpha = if (isDark) 0.16f else 0.10f),
                        border = BorderStroke(0.6.dp, palette.sleep.copy(alpha = if (isDark) 0.34f else 0.22f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.5.dp),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.DarkMode,
                                modifier = Modifier.size(11.dp),
                                tint = palette.sleep,
                                contentDescription = null,
                            )
                            Text(
                                text = resources.getString(
                                    model.sleepCaptionRes,
                                    model.bedtimeClockLabel,
                                    model.wakeClockLabel,
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = palette.sleep,
                                maxLines = 1,
                            )
                            PerfIcon(
                                imageVector = PerfIcon.Edit,
                                modifier = Modifier.size(10.5.dp),
                                tint = palette.sleep.copy(alpha = 0.75f),
                                contentDescription = resources.getString(R.string.analytics_day_sheet_edit_sleep),
                            )
                        }
                    }
                }

                Surface(
                    onClick = {
                        LiquidGlassHaptics.softTap(view)
                        onEditNap()
                    },
                    shape = CircleShape,
                    color = napAccent.copy(alpha = if (isDark) 0.16f else 0.10f),
                    border = BorderStroke(0.6.dp, napAccent.copy(alpha = if (isDark) 0.36f else 0.24f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.5.dp),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.LightMode,
                            modifier = Modifier.size(11.dp),
                            tint = napAccent,
                            contentDescription = null,
                        )
                        Text(
                            text = resources.getString(
                                R.string.nap_horizon_pill,
                                resources.getString(R.string.nap_label),
                                napSpan.startClock,
                                napSpan.endClock,
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = napAccent,
                            maxLines = 1,
                        )
                        PerfIcon(
                            imageVector = PerfIcon.Edit,
                            modifier = Modifier.size(10.5.dp),
                            tint = napAccent.copy(alpha = 0.78f),
                            contentDescription = resources.getString(R.string.nap_edit),
                        )
                    }
                }
            }
        }

        // Smooth 24h circadian horizon band with distinct night (indigo) and nap (sunlit amber) capsules
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(model.napSpan, model.sleepSpans, onClick, onEditNap) {
                    detectTapGestures { point ->
                        val widthPx = size.width.coerceAtLeast(1).toFloat()
                        val fraction = (point.x / widthPx).coerceIn(0f, 1f)
                        val nap = model.napSpan
                        val pad = (12.dp.toPx() / widthPx).coerceAtMost(0.05f)
                        val hitsNightExact = model.sleepSpans.any { fraction in it.startFraction..it.endFraction }
                        val hitsNap = nap != null && (
                            fraction in nap.startFraction..nap.endFraction ||
                                (!hitsNightExact && fraction in (nap.startFraction - pad)..(nap.endFraction + pad))
                            )
                        LiquidGlassHaptics.softTap(view)
                        if (hitsNap) onEditNap() else onClick()
                    }
                }
                .clip(trackShape)
                .border(
                    width = 0.55.dp,
                    color = (if (!hasSleep && napSpan != null) napAccent else palette.sleep)
                        .copy(alpha = if (isDark) 0.28f else 0.18f),
                    shape = trackShape,
                ),
        ) {
            Spacer(Modifier.matchParentSize().drawWithCache {
                val skyBrush = Brush.horizontalGradient(skyColors)
                val topBevel = Color.White.copy(alpha = if (isDark) 0.12f else 0.52f)
                val nightBrushes = model.sleepSpans.map { span ->
                    Brush.horizontalGradient(
                        listOf(palette.sleep.copy(alpha = 0.88f), palette.sleep, palette.sleep.copy(alpha = 0.85f)),
                        startX = span.startFraction * size.width,
                        endX = span.endFraction * size.width,
                    )
                }
                val napBrush = Brush.horizontalGradient(
                    listOf(napStartColor, napEndColor),
                    startX = (model.napSpan?.startFraction ?: 0f) * size.width,
                    endX = (model.napSpan?.endFraction ?: 1f) * size.width,
                )
                onDrawBehind {
                    val w = size.width
                    val h = size.height
                    drawRect(brush = skyBrush)
                    drawLine(
                        color = topBevel,
                        start = Offset(6.dp.toPx(), 0.75.dp.toPx()),
                        end = Offset((w - 6.dp.toPx()).coerceAtLeast(6.dp.toPx()), 0.75.dp.toPx()),
                        strokeWidth = 0.75.dp.toPx(),
                    )
                    val tickColor = cs.onSurfaceVariant.copy(alpha = if (isDark) 0.22f else 0.16f)
                    for (quarter in 1..3) {
                        val x = w * (quarter / 4f)
                        drawLine(
                            color = tickColor,
                            start = Offset(x, 4.dp.toPx()),
                            end = Offset(x, h - 4.dp.toPx()),
                            strokeWidth = 0.75.dp.toPx(),
                        )
                    }

                    val bandTop = 5.dp.toPx()
                    val bandH = (h - bandTop * 2f).coerceAtLeast(9.dp.toPx())
                    val radius = CornerRadius(bandH / 2f, bandH / 2f)

                    // Night sleep ribbons (deep indigo sanctuary)
                    model.sleepSpans.forEachIndexed { index, span ->
                        val x1 = (span.startFraction * w).coerceIn(0f, w)
                        val x2 = (span.endFraction * w).coerceIn(x1, w)
                        val segW = (x2 - x1).coerceAtLeast(bandH)
                        val clampedW = segW.coerceAtMost((w - x1).coerceAtLeast(0f))
                        if (clampedW > 0f) {
                            // Subtle indigo ambient glow
                            drawRoundRect(
                                color = palette.sleep.copy(alpha = if (isDark) 0.28f else 0.20f),
                                topLeft = Offset((x1 - 1.dp.toPx()).coerceAtLeast(0f), bandTop - 1.5.dp.toPx()),
                                size = Size((clampedW + 2.dp.toPx()).coerceAtMost(w - x1), bandH + 3.dp.toPx()),
                                cornerRadius = CornerRadius((bandH + 3.dp.toPx()) / 2f),
                            )
                            // Main luminous sleep ribbon
                            drawRoundRect(
                                brush = nightBrushes[index],
                                topLeft = Offset(x1, bandTop),
                                size = Size(clampedW, bandH),
                                cornerRadius = radius,
                            )
                            // Soft top inner highlight
                            drawRoundRect(
                                color = Color.White.copy(alpha = if (isDark) 0.22f else 0.30f),
                                topLeft = Offset(x1 + 2.dp.toPx(), bandTop + 1.5.dp.toPx()),
                                size = Size((clampedW - 4.dp.toPx()).coerceAtLeast(0f), 2.5.dp.toPx()),
                                cornerRadius = CornerRadius(1.5.dp.toPx()),
                            )
                        }
                    }

                    // Afternoon nap capsule (translucent sunlit amber-gold, distinct & unobstructed)
                    model.napSpan?.let { span ->
                        val rawX1 = (span.startFraction * w).coerceIn(0f, w)
                        val rawX2 = (span.endFraction * w).coerceIn(rawX1, w)
                        val segW = (rawX2 - rawX1).coerceAtLeast(bandH)
                        val x1 = rawX1.coerceAtMost((w - segW).coerceAtLeast(0f))
                        val clampedW = segW.coerceAtMost((w - x1).coerceAtLeast(0f))
                        if (clampedW > 0f) {
                            // Warm sunlit outer aura
                            drawRoundRect(
                                color = napAccent.copy(alpha = if (isDark) 0.32f else 0.24f),
                                topLeft = Offset((x1 - 1.5.dp.toPx()).coerceAtLeast(0f), bandTop - 1.5.dp.toPx()),
                                size = Size((clampedW + 3.dp.toPx()).coerceAtMost(w - x1), bandH + 3.dp.toPx()),
                                cornerRadius = CornerRadius((bandH + 3.dp.toPx()) / 2f),
                            )
                            // Main translucent sunlit amber capsule
                            drawRoundRect(
                                brush = napBrush,
                                topLeft = Offset(x1, bandTop),
                                size = Size(clampedW, bandH),
                                cornerRadius = radius,
                            )
                            // Crisp specular top catchlight
                            if (clampedW > 6.dp.toPx()) {
                                drawRoundRect(
                                    color = Color.White.copy(alpha = if (isDark) 0.34f else 0.42f),
                                    topLeft = Offset(x1 + 2.dp.toPx(), bandTop + 1.5.dp.toPx()),
                                    size = Size((clampedW - 4.dp.toPx()).coerceAtLeast(0f), 2.2.dp.toPx()),
                                    cornerRadius = CornerRadius(1.2.dp.toPx()),
                                )
                            }
                        }
                    }
                }
            })
        }
    }
}

@Composable
private fun HourlyRhythmCapsulesCanvas(
    model: DayHourlyRhythmModel,
    selectedHour: Int?,
    palette: AnalyticsPalette,
    isDark: Boolean,
    semanticDescription: String,
    onSelectHour: (Int?) -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion
    val textMeasurer = rememberTextMeasurer()
    val latestOnSelect by rememberUpdatedState(onSelectHour)
    val latestSelected by rememberUpdatedState(selectedHour)

    val beamPresence by animateFloatAsState(
        targetValue = if (selectedHour != null && selectedHour in model.hours.indices) 1f else 0f,
        animationSpec = LiquidGlassMotion.colorTween(reduceMotion, 140),
        label = "hourly_beam_presence",
    )
    val beamCenterFraction = remember { Animatable(0f) }
    var lastBeamHour by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(selectedHour, model, reduceMotion) {
        if (selectedHour != null && selectedHour in model.hours.indices) {
            val slot = model.hours[selectedHour]
            val target = (slot.startFraction + slot.endFraction) * 0.5f
            if (lastBeamHour == null || reduceMotion) {
                beamCenterFraction.snapTo(target)
            } else if (beamCenterFraction.value != target) {
                beamCenterFraction.animateTo(target, LiquidGlassMotion.wheelSpring(reduceMotion))
            }
            lastBeamHour = selectedHour
        } else {
            lastBeamHour = null
        }
    }

    val refLabelStyle = TextStyle(
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
        color = cs.onSurfaceVariant.copy(alpha = 0.72f),
    )
    val axisLabelStyle = TextStyle(
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
        color = cs.onSurfaceVariant,
    )
    val label60 = remember(textMeasurer, refLabelStyle) { textMeasurer.measure("60m", style = refLabelStyle) }
    val label30 = remember(textMeasurer, refLabelStyle) { textMeasurer.measure("30m", style = refLabelStyle) }
    val ticks = remember(model, textMeasurer, axisLabelStyle) {
        model.hours.mapNotNull { bucket ->
            val local = Instant.ofEpochMilli(bucket.startAt).atZone(model.zoneId)
            if (local.minute == 0 && local.hour % 3 == 0) {
                val measured = if (local.hour % 6 == 0) {
                    textMeasurer.measure(bucket.startClock.substringBefore(':'), style = axisLabelStyle)
                } else null
                bucket.startFraction to measured
            } else null
        } + (1f to textMeasurer.measure("24", style = axisLabelStyle))
    }
    val activeHours = remember(model) { model.hours.filter { it.hasAnyActivity }.map { it.hour } }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) }

    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(166.dp)
            .semantics {
                contentDescription = semanticDescription
                if (activeHours.isNotEmpty()) {
                    customActions = listOf(
                        CustomAccessibilityAction(resources.getString(R.string.analytics_day_hour_prev_action)) {
                            val cur = latestSelected
                            val prev = if (cur == null) {
                                activeHours.last()
                            } else {
                                activeHours.lastOrNull { it < cur } ?: activeHours.last()
                            }
                            latestOnSelect(prev)
                            true
                        },
                        CustomAccessibilityAction(resources.getString(R.string.analytics_day_hour_next_action)) {
                            val cur = latestSelected
                            val next = if (cur == null) {
                                activeHours.first()
                            } else {
                                activeHours.firstOrNull { it > cur } ?: activeHours.first()
                            }
                            latestOnSelect(next)
                            true
                        },
                    )
                }
            }
            .pointerInput(model) {
                detectTapGestures { offset ->
                    val tappedHour = DayHourlyRhythmPolicy.hourAtX(offset.x, size.width.toFloat(), model.hours)
                    latestOnSelect(DayHourlyRhythmPolicy.toggleHour(latestSelected, tappedHour))
                }
            }
            .pointerInput(model) {
                // Pointer samples can outpace composition. Compare with the previous
                // sample so crossing A → B → A within one frame still ends at A.
                var lastHour: Int? = null
                fun selectAt(x: Float) {
                    val hour = DayHourlyRhythmPolicy.hourAtX(x, size.width.toFloat(), model.hours)
                    if (hour != lastHour) {
                        lastHour = hour
                        latestOnSelect(hour)
                    }
                }
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        lastHour = latestSelected
                        selectAt(offset.x)
                    },
                    onHorizontalDrag = { change, _ -> selectAt(change.position.x) },
                )
            }
            .drawWithCache {
                val w = size.width
                val h = size.height
                val slotW = w / model.hours.size.coerceAtLeast(1)
                val barW = (slotW * 0.62f).coerceIn(5.5.dp.toPx(), 11.5.dp.toPx())
                val cornerR = CornerRadius(barW / 2f, barW / 2f)

                val eventRailTop = 2.dp.toPx()
                val eventRailBottom = 26.dp.toPx()
                val eventRailMidY = (eventRailTop + eventRailBottom) / 2f
                val plotTop = 34.dp.toPx()
                val axisTop = h - 22.dp.toPx()
                val plotBottom = axisTop - 6.dp.toPx()
                val plotH = (plotBottom - plotTop).coerceAtLeast(32.dp.toPx())
                val midY = plotTop + plotH * 0.5f

                val guideColor = cs.outlineVariant.copy(alpha = if (isDark) 0.34f else 0.45f)
                val restingSlotColor = cs.surfaceContainerHighest.copy(alpha = if (isDark) 0.42f else 0.68f)
                val beamBrush = Brush.verticalGradient(
                    0f to cs.primary.copy(alpha = if (isDark) 0.05f else 0.03f),
                    0.26f to cs.primary.copy(alpha = if (isDark) 0.20f else 0.12f),
                    0.84f to cs.primary.copy(alpha = if (isDark) 0.16f else 0.10f),
                    1f to cs.primary.copy(alpha = if (isDark) 0.04f else 0.02f),
                    startY = eventRailTop,
                    endY = plotBottom + 2.dp.toPx(),
                )
                val beamRadius = CornerRadius(7.dp.toPx())
                val beamHeight = plotBottom - eventRailTop + 2.dp.toPx()
                val glowPad = 2.dp.toPx()
                val glowRadius = CornerRadius((barW + glowPad * 2f) / 2f)
                val minSegH = max(barW, 7.dp.toPx())
                val stackGap = 2.dp.toPx()
                val restH = 4.dp.toPx()

                onDrawBehind {
                    // Subtle separator between dedicated event rail and hourly bar plot
                    drawLine(
                        color = guideColor.copy(alpha = 0.25f),
                        start = Offset(0f, eventRailBottom + 2.dp.toPx()),
                        end = Offset(w, eventRailBottom + 2.dp.toPx()),
                        strokeWidth = 0.6.dp.toPx(),
                    )

                    // Horizontal dashed reference lines (60m and 30m)
                    drawLine(
                        color = guideColor,
                        start = Offset(0f, plotTop),
                        end = Offset(w, plotTop),
                        strokeWidth = 0.75.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                    drawLine(
                        color = guideColor,
                        start = Offset(0f, midY),
                        end = Offset(w, midY),
                        strokeWidth = 0.75.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                    // Baseline
                    drawLine(
                        color = guideColor.copy(alpha = 0.65f),
                        start = Offset(0f, plotBottom),
                        end = Offset(w, plotBottom),
                        strokeWidth = 0.85.dp.toPx(),
                    )

                    // Subtle reference micro-labels (60m / 30m) tucked cleanly above the dashed guides
                    drawText(
                        textLayoutResult = label60,
                        topLeft = Offset(2.dp.toPx(), (plotTop - label60.size.height - 1.dp.toPx()).coerceAtLeast(eventRailBottom)),
                    )
                    drawText(
                        textLayoutResult = label30,
                        topLeft = Offset(2.dp.toPx(), midY - label30.size.height - 1.dp.toPx()),
                    )

                    // Gliding selected hour luminous glass highlight beam
                    val presence = beamPresence.coerceIn(0f, 1f)
                    if (presence > 0.01f) {
                        val beamCenterX = beamCenterFraction.value * w
                        val beamLeft = (beamCenterX - slotW * 0.5f).coerceIn(0f, (w - slotW).coerceAtLeast(0f))
                        translate(left = beamLeft) {
                            drawRoundRect(
                                brush = beamBrush,
                                topLeft = Offset(0f, eventRailTop),
                                size = Size(slotW, beamHeight),
                                cornerRadius = beamRadius,
                                alpha = presence,
                            )
                        }
                        drawLine(
                            color = cs.primary.copy(alpha = 0.52f * presence),
                            start = Offset(beamCenterX, eventRailTop),
                            end = Offset(beamCenterX, plotBottom),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashEffect,
                        )
                    }

                    val unselectedAlpha = if (isDark) 0.44f else 0.40f

                    // 24 geometric equal-width columns: Event Tick Rail + Stacked Capsule Bars
                    model.hours.forEach { bucket ->
                        val hIdx = bucket.hour
                        val cx = (bucket.startFraction + bucket.endFraction) * w / 2f
                        val barLeft = cx - barW / 2f
                        val isSelected = selectedHour == hIdx
                        val colAlpha = if (selectedHour == null || isSelected) 1f else unselectedAlpha

                        // A. Resting baseline capsule pill for every hour (quiet architectural rhythm)
                        drawRoundRect(
                            color = restingSlotColor.copy(alpha = restingSlotColor.alpha * colAlpha),
                            topLeft = Offset(barLeft, plotBottom - restH),
                            size = Size(barW, restH),
                            cornerRadius = CornerRadius(restH / 2f),
                        )

                        // B. Stacked Rounded Capsules (Focus bottom, Managed Usage top)
                        val hasFocus = bucket.focusMs > 0L
                        val hasManaged = bucket.managedMs > 0L
                        if (hasFocus || hasManaged) {
                            var focusH = if (hasFocus) {
                                max((bucket.focusMs.toFloat() / ONE_HOUR_MS.toFloat()) * plotH, minSegH)
                            } else {
                                0f
                            }
                            var managedH = if (hasManaged) {
                                max((bucket.managedMs.toFloat() / ONE_HOUR_MS.toFloat()) * plotH, minSegH)
                            } else {
                                0f
                            }
                            val gap = if (hasFocus && hasManaged) stackGap else 0f
                            val totalH = focusH + managedH + gap
                            if (totalH > plotH) {
                                val scale = (plotH - gap).coerceAtLeast(minSegH) / (focusH + managedH).coerceAtLeast(1f)
                                focusH *= scale
                                managedH *= scale
                            }

                            var cursorBottom = plotBottom
                            if (hasFocus && focusH > 0f) {
                                val topY = cursorBottom - focusH
                                if (isSelected && presence > 0.01f) {
                                    drawRoundRect(
                                        color = palette.focus.copy(alpha = (if (isDark) 0.28f else 0.20f) * presence),
                                        topLeft = Offset(barLeft - glowPad, topY - glowPad),
                                        size = Size(barW + glowPad * 2f, focusH + glowPad * 2f),
                                        cornerRadius = glowRadius,
                                    )
                                }
                                drawRoundRect(
                                    color = palette.focus.copy(alpha = colAlpha),
                                    topLeft = Offset(barLeft, topY),
                                    size = Size(barW, focusH),
                                    cornerRadius = cornerR,
                                )
                                if (isSelected && focusH >= 10.dp.toPx()) {
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.34f * presence),
                                        radius = (barW * 0.26f).coerceAtLeast(1.dp.toPx()),
                                        center = Offset(cx, topY + barW * 0.5f),
                                    )
                                }
                                cursorBottom = topY - gap
                            }
                            if (hasManaged && managedH > 0f) {
                                val topY = (cursorBottom - managedH).coerceAtLeast(plotTop)
                                val clampedH = (cursorBottom - topY).coerceAtLeast(min(barW, 4.dp.toPx()))
                                if (isSelected && presence > 0.01f) {
                                    drawRoundRect(
                                        color = palette.request.copy(alpha = (if (isDark) 0.28f else 0.20f) * presence),
                                        topLeft = Offset(barLeft - glowPad, topY - glowPad),
                                        size = Size(barW + glowPad * 2f, clampedH + glowPad * 2f),
                                        cornerRadius = glowRadius,
                                    )
                                }
                                drawRoundRect(
                                    color = palette.request.copy(alpha = colAlpha),
                                    topLeft = Offset(barLeft, topY),
                                    size = Size(barW, clampedH),
                                    cornerRadius = cornerR,
                                )
                                if (isSelected && clampedH >= 10.dp.toPx()) {
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.34f * presence),
                                        radius = (barW * 0.26f).coerceAtLeast(1.dp.toPx()),
                                        center = Offset(cx, topY + barW * 0.5f),
                                    )
                                }
                            }
                        }

                        // C. Dedicated Event Tick Rail (instant interceptions & voluntary restraints)
                        val hasInt = bucket.interceptionCount > 0
                        val hasRes = bucket.restraintCount > 0
                        if (hasInt || hasRes) {
                            fun drawEventMarker(centerY: Float, color: Color, count: Int) {
                                val coreR = when {
                                    count >= 4 -> 3.8.dp.toPx()
                                    count >= 2 -> 3.3.dp.toPx()
                                    else -> 2.7.dp.toPx()
                                }
                                if (count >= 2 || isSelected) {
                                    val haloR = if (count >= 4) coreR * 2.0f else coreR * 1.72f
                                    drawCircle(
                                        color = color.copy(alpha = (if (count >= 4) 0.30f else 0.22f) * colAlpha),
                                        radius = haloR,
                                        center = Offset(cx, centerY),
                                    )
                                }
                                drawCircle(
                                    color = color.copy(alpha = colAlpha),
                                    radius = coreR,
                                    center = Offset(cx, centerY),
                                )
                                if (count >= 4) {
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.85f * colAlpha),
                                        radius = 1.2.dp.toPx(),
                                        center = Offset(cx, centerY),
                                    )
                                }
                            }

                            if (hasRes && hasInt) {
                                drawEventMarker(eventRailMidY - 5.dp.toPx(), palette.resist, bucket.restraintCount)
                                drawEventMarker(eventRailMidY + 5.dp.toPx(), palette.intercept, bucket.interceptionCount)
                            } else if (hasRes) {
                                drawEventMarker(eventRailMidY, palette.resist, bucket.restraintCount)
                            } else {
                                drawEventMarker(eventRailMidY, palette.intercept, bucket.interceptionCount)
                            }
                        }

                        // D. Selected hour bottom indicator dot
                        if (isSelected) {
                            drawCircle(
                                color = cs.primary.copy(alpha = presence),
                                radius = 2.3.dp.toPx(),
                                center = Offset(cx, plotBottom + 4.dp.toPx()),
                            )
                        }
                    }

                    // Label real local-clock boundaries on the same elapsed-time axis.
                    for ((fraction, measured) in ticks) {
                        val major = measured != null
                        val tx = fraction * w
                        drawLine(
                            color = guideColor.copy(alpha = if (major) 0.75f else 0.38f),
                            start = Offset(tx, plotBottom),
                            end = Offset(tx, plotBottom + if (major) 4.dp.toPx() else 2.5.dp.toPx()),
                            strokeWidth = if (major) 1.dp.toPx() else 0.75.dp.toPx(),
                        )
                        if (measured != null) {
                            val leftX = (tx - measured.size.width / 2f).coerceIn(0f, (w - measured.size.width).coerceAtLeast(0f))
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(leftX, axisTop + 2.dp.toPx()),
                            )
                        }
                    }
                }
            },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedHourReadoutPanel(
    bucket: DayHourlyBucket,
    zoneId: ZoneId,
    palette: AnalyticsPalette,
    isDark: Boolean,
    onInspectSegment: (RiverSegment) -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val rangeLabel = bucket.rangeLabel ?: resources.getString(R.string.analytics_day_hour_range, bucket.hour, bucket.hour + 1)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(0.75.dp, cs.primary.copy(alpha = if (isDark) 0.28f else 0.18f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Glass readout header with tabular semantic tags
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = rangeLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold,
                    ),
                    color = cs.onSurface,
                )
                if (bucket.focusMs > 0L) {
                    HourMetricPill(
                        text = resources.getString(R.string.analytics_day_hour_focus, resources.dayDuration(bucket.focusMs)),
                        accent = palette.focus,
                        isDark = isDark,
                    )
                }
                if (bucket.managedMs > 0L) {
                    HourMetricPill(
                        text = resources.getString(R.string.analytics_day_hour_managed, resources.dayDuration(bucket.managedMs)),
                        accent = palette.request,
                        isDark = isDark,
                    )
                }
                if (bucket.interceptionCount > 0) {
                    HourMetricPill(
                        text = resources.getString(R.string.analytics_day_hour_intercept, bucket.interceptionCount),
                        accent = palette.intercept,
                        isDark = isDark,
                    )
                }
                if (bucket.restraintCount > 0) {
                    HourMetricPill(
                        text = resources.getString(R.string.analytics_day_hour_restraint, bucket.restraintCount),
                        accent = palette.resist,
                        isDark = isDark,
                    )
                }
                if (!bucket.hasAnyActivity) {
                    Text(
                        text = resources.getString(R.string.analytics_day_hour_quiet),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            // Grouped Hourly Event List (collapsed cleanly so repeated quick opens stay scannable)
            if (bucket.groupedEvents.isNotEmpty()) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = cs.outlineVariant.copy(alpha = 0.45f),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    bucket.groupedEvents.take(6).forEachIndexed { idx, group ->
                        val accent = riverKindColor(group.primaryKind, isDark)
                        val clock = AttentionRiverPolicy.formatClockLabel(group.firstStartAt, zoneId)
                        val kindLabel = riverKindLabel(group.primaryKind)
                        val title = group.label.ifBlank { kindLabel }
                        val meta = when {
                            group.count > 1 && group.durationMs >= 60_000L -> resources.getString(
                                R.string.analytics_day_event_burst,
                                group.count,
                                resources.dayDuration(group.durationMs),
                            )

                            group.count > 1 -> resources.getString(
                                R.string.analytics_day_event_count_only,
                                group.count,
                            )

                            group.durationMs >= 60_000L -> resources.dayDuration(group.durationMs)
                            else -> kindLabel
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button) { onInspectSegment(group.representative) }
                                .padding(horizontal = 4.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                            )
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "$clock · $meta",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                            )
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                modifier = Modifier.size(15.dp),
                                tint = cs.onSurfaceVariant.copy(alpha = 0.65f),
                                contentDescription = null,
                            )
                        }
                        if (idx < min(bucket.groupedEvents.size, 6) - 1) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 22.dp),
                                thickness = 0.5.dp,
                                color = cs.outlineVariant.copy(alpha = 0.28f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DefaultDaySpotlightStrip(
    peakBucket: DayHourlyBucket,
    palette: AnalyticsPalette,
    isDark: Boolean,
    onSelectPeak: () -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val rangeLabel = peakBucket.rangeLabel ?: resources.getString(R.string.analytics_day_hour_range, peakBucket.hour, peakBucket.hour + 1)

    Surface(
        onClick = onSelectPeak,
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerLow,
        border = liquidGlassContentBorder(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = resources.getString(R.string.analytics_day_spotlight_peak, rangeLabel),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = cs.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (peakBucket.focusMs > 0L) {
                        HourMetricPill(
                            text = resources.getString(R.string.analytics_day_hour_focus, resources.dayDuration(peakBucket.focusMs)),
                            accent = palette.focus,
                            isDark = isDark,
                        )
                    }
                    if (peakBucket.managedMs > 0L) {
                        HourMetricPill(
                            text = resources.getString(R.string.analytics_day_hour_managed, resources.dayDuration(peakBucket.managedMs)),
                            accent = palette.request,
                            isDark = isDark,
                        )
                    }
                    if (peakBucket.interceptionCount > 0) {
                        HourMetricPill(
                            text = resources.getString(R.string.analytics_day_hour_intercept, peakBucket.interceptionCount),
                            accent = palette.intercept,
                            isDark = isDark,
                        )
                    }
                    if (peakBucket.restraintCount > 0) {
                        HourMetricPill(
                            text = resources.getString(R.string.analytics_day_hour_restraint, peakBucket.restraintCount),
                            accent = palette.resist,
                            isDark = isDark,
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = resources.getString(R.string.analytics_day_spotlight_tap_inspect),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.primary,
                    fontWeight = FontWeight.Medium,
                )
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    modifier = Modifier.size(16.dp),
                    tint = cs.primary,
                    contentDescription = null,
                )
            }
        }
    }
}

@Composable
private fun HourMetricPill(
    text: String,
    accent: Color,
    isDark: Boolean,
) {
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.18f else 0.11f),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.SemiBold,
            ),
            color = accent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayRhythmLegendRow(palette: AnalyticsPalette) {
    val resources = LocalResources.current
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        DayLegendDot(palette.sleep, resources.getString(R.string.analytics_day_legend_sleep))
        DayLegendDot(palette.focus, resources.getString(R.string.analytics_day_legend_focus_win))
        DayLegendDot(palette.request, resources.getString(R.string.analytics_day_legend_managed))
        DayLegendDot(palette.intercept, resources.getString(R.string.analytics_day_legend_intercept))
    }
}

@Composable
private fun DayLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.5.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DayOverviewMetricsStrip(
    overview: DayOverviewSummary,
    palette: AnalyticsPalette,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale

    val focusValue = if (overview.focusDurationMs > 0L) resources.dayDuration(overview.focusDurationMs) else "0m"
    val restraintValue = resources.getString(R.string.analytics_day_count_times, overview.restraintCount)
    val restraintSub = if (overview.savedDurationMs >= 60_000L) {
        resources.getString(R.string.analytics_day_saved_sub, resources.dayDuration(overview.savedDurationMs))
    } else null
    val managedValue = resources.getString(R.string.analytics_day_count_times, overview.managedInteractionCount)

    val focusCol: @Composable (Modifier) -> Unit = { mod ->
        DayMetricColumn(
            label = resources.getString(R.string.analytics_day_metric_focus),
            value = focusValue,
            sub = null,
            accent = palette.focus,
            modifier = mod,
        )
    }
    val restraintCol: @Composable (Modifier) -> Unit = { mod ->
        DayMetricColumn(
            label = resources.getString(R.string.analytics_day_metric_restraint),
            value = restraintValue,
            sub = restraintSub,
            accent = palette.resist,
            modifier = mod,
        )
    }
    val managedCol: @Composable (Modifier) -> Unit = { mod ->
        DayMetricColumn(
            label = resources.getString(R.string.analytics_day_metric_managed),
            value = managedValue,
            sub = null,
            accent = cs.onSurface,
            modifier = mod,
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth < 300.dp || fontScale >= 1.45f) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                focusCol(Modifier.fillMaxWidth())
                restraintCol(Modifier.fillMaxWidth())
                managedCol(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                focusCol(Modifier.weight(1f))
                restraintCol(Modifier.weight(1f))
                managedCol(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DayMetricColumn(
    label: String,
    value: String,
    sub: String?,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!sub.isNullOrBlank()) {
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BehaviorSegmentDetailSheet(
    segment: RiverSegment,
    zoneId: ZoneId,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onOpenReview: (() -> Unit)?,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val accent = riverKindColor(segment.kind, isDark)
    val startClock = AttentionRiverPolicy.formatClockLabel(segment.startAt, zoneId)
    val endClock = AttentionRiverPolicy.formatClockLabel(segment.endAt, zoneId)
    val kindText = riverKindLabel(segment.kind)
    val detailTitle = if (segment.label.isBlank() || segment.label == kindText) {
        kindText
    } else {
        "$kindText · ${segment.label}"
    }

    LiquidGlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = detailTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                )
            }
            Text(
                text = if (segment.durationMs > 0L) {
                    resources.getString(
                        R.string.viz2_river_drill_span,
                        startClock,
                        endClock,
                        resources.dayDuration(segment.durationMs),
                    )
                } else {
                    startClock
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurfaceVariant,
            )
            if (segment.endedEarly && segment.savedDurationMs > 0L) {
                Text(
                    text = resources.getString(
                        R.string.viz2_river_drill_saved,
                        resources.dayDuration(segment.savedDurationMs),
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (onOpenReview != null) {
                LiquidGlassTonalButton(
                    onClick = onOpenReview,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(resources.getString(R.string.analytics_day_sheet_open_review))
                    PerfIcon(
                        imageVector = PerfIcon.KeyboardArrowRight,
                        modifier = Modifier.size(18.dp),
                        contentDescription = null,
                    )
                }
            }
        }
    }
}

private fun resolveSegmentDestination(
    segment: RiverSegment,
    activeDate: LocalDate,
    today: LocalDate,
    ruleCatalog: RuleEffectivenessPolicy.RuleReviewCatalog?,
): NavKey? {
    if (segment.id.startsWith("blocker_")) {
        return attentionRiverReview(activeDate, today, segment)
    }
    val targetKey = segment.targetKey
    if (segment.attemptKind == null && activeDate == today && !targetKey.isNullOrBlank() && ruleCatalog != null) {
        ruleCatalog.usageRule(targetKey)?.let {
            return RuleReviewRoute(it.ruleKey, DigitalSelfDisciplineReviewPolicy.Range.Today)
        }
    }
    return attentionRiverReview(activeDate, today, segment)
}

internal fun resolveDistractionDestination(
    source: DayDistractionSource,
    activeDate: LocalDate,
    today: LocalDate,
    ruleCatalog: RuleEffectivenessPolicy.RuleReviewCatalog?,
): NavKey {
    val range = when {
        activeDate == today -> DigitalSelfDisciplineReviewPolicy.Range.Today
        today.toEpochDay() - activeDate.toEpochDay() < 7L -> DigitalSelfDisciplineReviewPolicy.Range.SevenDays
        else -> DigitalSelfDisciplineReviewPolicy.Range.ThirtyDays
    }
    if (source.isAppBlocker) {
        val raw = source.blockerTargetRaw
        val isGroup = raw?.startsWith("group:") == true
        val id = raw?.substringAfter(':')?.takeIf { it.isNotBlank() }
        return if (id == null) {
            AppBlockerAnalyticsRoute(initialRange = range)
        } else {
            AppBlockerAnalyticsRoute(
                initialRange = range,
                initialFilter = if (isGroup) TargetFilter.Groups else TargetFilter.Apps,
                initialTargetType = if (isGroup) BlockTimeRule.TARGET_TYPE_GROUP else BlockTimeRule.TARGET_TYPE_APP,
                initialTargetId = id,
            )
        }
    }
    val targetKey = source.usageTargetKey ?: source.key
    val matchingRule = ruleCatalog?.usageRule(targetKey)
    if (matchingRule != null && !source.isInterceptionOnly && activeDate == today) {
        return RuleReviewRoute(matchingRule.ruleKey, range)
    }
    return UsageGuardReviewRoute(
        range = range,
        metric = if (source.isInterceptionOnly) ReviewMetric.INTERCEPT_INTERVAL else ReviewMetric.USAGE_GAP,
        anchorDateIso = activeDate.toString(),
        lens = if (source.isInterceptionOnly) ReviewLens.Blocks else ReviewLens.All,
        kind = source.interceptKind,
        targetKind = source.reviewTargetKind,
        target = source.reviewTargetKey ?: targetKey.takeIf { it.isNotBlank() && !it.startsWith("group:") },
    )
}
