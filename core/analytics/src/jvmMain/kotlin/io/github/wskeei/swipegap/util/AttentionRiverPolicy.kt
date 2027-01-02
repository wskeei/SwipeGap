package io.github.wskeei.swipegap.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin policy for 7.1 Attention River (一天的注意力河流).
 *
 * Represents a full day of managed behaviors as a continuous chronological stream:
 * Sleep, Wake Estimate, Focus, Deep Focus, Usage Requests, Entertainment/Social/Managed Usage,
 * Interceptions/Voluntary Restraint, and Pre-Sleep/Bedtime.
 *
 * Honesty invariant: intervals without reliable local records remain explicitly blank
 * (never interpolated or fabricated). Privacy-safe: never accepts or emits request reasons,
 * raw URLs, or accessibility node text.
 */
object AttentionRiverPolicy {

    enum class RiverKind {
        SLEEP,
        WAKE_ESTIMATE,
        FOCUS,
        DEEP_FOCUS,
        USAGE_REQUEST,
        ENTERTAINMENT,
        SOCIAL,
        MANAGED_USAGE,
        INTERCEPTION,
        VOLUNTARY_WIN,
        PRE_SLEEP,
    }

    /** Privacy-safe chronological input spanning a single day or multi-day buffer. */
    data class RiverInputEvent(
        val id: String,
        val kind: RiverKind,
        val startAt: Long,
        val endAt: Long,
        val label: String,
        val targetKey: String? = null,
        val memberAppId: String? = null,
        val windowTargets: List<String> = emptyList(),
        val count: Int = 1,
        val savedDurationMs: Long = 0L,
        val endedEarly: Boolean = false,
        val isActiveNow: Boolean = false,
        val reviewTargetKey: String? = null,
        val attemptKind: Int? = null,
    )

    /** A positioned segment along the 24-hour river axis ([0f..1f]). */
    data class RiverSegment(
        val id: String,
        val kind: RiverKind,
        val startAt: Long,
        val endAt: Long,
        val startFraction: Float,
        val endFraction: Float,
        val label: String,
        val targetKey: String? = null,
        val memberAppId: String? = null,
        val windowTargets: List<String> = emptyList(),
        val durationMs: Long,
        val count: Int = 1,
        val savedDurationMs: Long = 0L,
        val endedEarly: Boolean = false,
        val isActiveNow: Boolean = false,
        val lane: Int = 0, // 0 = primary stream, 1 = secondary/instant marker lane
        val reviewTargetKey: String? = null,
        val attemptKind: Int? = null,
    )

    /** Explicit unrecorded span where SwipeGap has no reliable signal. */
    data class BlankGap(
        val startAt: Long,
        val endAt: Long,
        val startFraction: Float,
        val endFraction: Float,
        val durationMs: Long,
    )

    data class RiverDaySummary(
        val date: LocalDate,
        val focusMs: Long,
        val deepFocusMs: Long,
        val entertainmentMs: Long,
        val socialMs: Long,
        val managedUsageMs: Long,
        val requestCount: Int,
        val interceptionCount: Int,
        val voluntaryWinCount: Int,
        val sleepMs: Long,
        val hasReliableRecords: Boolean,
    )

    data class AttentionRiverSnapshot(
        val date: LocalDate,
        val zoneId: ZoneId,
        val dayStartAt: Long,
        val dayEndAt: Long,
        val segments: List<RiverSegment>,
        val blankGaps: List<BlankGap>,
        val totalFocusMs: Long,
        val totalDeepFocusMs: Long,
        val totalEntertainmentMs: Long,
        val totalSocialMs: Long,
        val totalManagedUsageMs: Long,
        val totalSleepMs: Long,
        val totalRequestCount: Int,
        val totalInterceptionCount: Int,
        val totalVoluntaryWinCount: Int,
        val coveredMs: Long,
        val unrecordedMs: Long,
    ) {
        val isEmpty: Boolean get() = segments.isEmpty()
    }

    /** Normalized [0f..1f] viewport range for pinch-to-zoom & pan along the 24-hour stream. */
    data class RiverViewport(
        val zoom: Float = 1f,
        val offsetFraction: Float = 0f,
    ) {
        val visibleSpan: Float get() = (1f / zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)).coerceIn(1f / MAX_ZOOM, 1f)
        val startFraction: Float get() = offsetFraction.coerceIn(0f, (1f - visibleSpan).coerceAtLeast(0f))
        val endFraction: Float get() = (startFraction + visibleSpan).coerceAtMost(1f)
    }

    data class RiverPanResult(
        val viewport: RiverViewport,
        val consumedPx: Float,
        val unconsumedPx: Float,
    )

    const val MIN_ZOOM = 1f
    const val MAX_ZOOM = 6f
    const val ZOOM_ACTIVE_EPSILON = 0.005f
    const val EDGE_EPSILON = 0.0005f
    const val DEEP_FOCUS_THRESHOLD_MS = 45L * 60_000L
    private const val MIN_BLANK_GAP_MS = 10L * 60_000L

    /**
     * Classifies a managed app/group label or package identifier into Entertainment, Social,
     * or general Managed Usage for river ribbon coloring without ever inspecting user reasons.
     */
    fun classifyUsageKind(
        label: String,
        packageOrKey: String = "",
        tags: List<String> = emptyList(),
        groupNames: List<String> = emptyList(),
    ): RiverKind {
        for (name in groupNames) {
            val groupKind = classifyUsageKind(name)
            if (groupKind != RiverKind.MANAGED_USAGE) return groupKind
        }
        val haystack = buildString {
            append(label.lowercase())
            append(' ')
            append(packageOrKey.lowercase())
            if (tags.isNotEmpty()) {
                append(' ')
                tags.forEach { append(it.lowercase()).append(' ') }
            }
        }
        if (haystack.containsAny(
                "微信", "wechat", "tencent.mm", "qq", "telegram", "discord", "whatsapp",
                "小红书", "xhs", "xingin", "微博", "weibo", "twitter", "x.com", "instagram",
                "facebook", "messenger", "知乎", "zhihu", "豆瓣", "贴吧", "社交", "聊天", "social", "chat",
            )
        ) {
            return RiverKind.SOCIAL
        }
        if (haystack.containsAny(
                "抖音", "tiktok", "douyin", "aweme", "快手", "kuaishou", "smile.gifmaker",
                "bilibili", "b站", "哔哩", "youtube", "netflix", "爱奇艺", "iqiyi", "优酷", "腾讯视频",
                "游戏", "game", "mihoyo", "genshin", "honkai", "tmgp", "娱乐", "视频", "直播", "短剧",
                "entertainment", "video", "stream", "music", "spotify", "steam", "twitch", "reddit",
            )
        ) {
            return RiverKind.ENTERTAINMENT
        }
        return RiverKind.MANAGED_USAGE
    }

    /** Applies pinch zoom around [focalFraction] (0f..1f within viewport) and pan delta. */
    fun transformViewport(
        current: RiverViewport,
        zoomFactor: Float,
        panDeltaFraction: Float,
        focalFraction: Float = 0.5f,
    ): RiverViewport {
        val safeFocal = focalFraction.coerceIn(0f, 1f)
        val anchorWorld = current.startFraction + safeFocal * current.visibleSpan
        val newZoom = (current.zoom * zoomFactor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val newSpan = 1f / newZoom
        val rawStart = anchorWorld - safeFocal * newSpan - panDeltaFraction * newSpan
        val clampedStart = rawStart.coerceIn(0f, (1f - newSpan).coerceAtLeast(0f))
        return RiverViewport(zoom = newZoom, offsetFraction = clampedStart)
    }

    /** Returns true only if the river is zoomed in and still has travel room in the drag direction. */
    fun canPanVertically(viewport: RiverViewport, deltaY: Float): Boolean {
        if (viewport.zoom <= MIN_ZOOM + ZOOM_ACTIVE_EPSILON) return false
        return when {
            deltaY > 0f -> viewport.startFraction > EDGE_EPSILON
            deltaY < 0f -> viewport.endFraction < 1f - EDGE_EPSILON
            else -> false
        }
    }

    /**
     * Decides whether the Attention River canvas should claim a single-finger drag or yield it to
     * the outer page's verticalScroll. At 1× zoom, on horizontal drags, or when already pinned at
     * the top/bottom edge in the drag direction, the canvas yields so page scrolling never sticks.
     */
    fun shouldClaimSingleFingerDrag(
        viewport: RiverViewport,
        totalDx: Float,
        totalDy: Float,
    ): Boolean {
        if (viewport.zoom <= MIN_ZOOM + ZOOM_ACTIVE_EPSILON) return false
        if (abs(totalDy) < abs(totalDx)) return false
        return canPanVertically(viewport, totalDy)
    }

    /**
     * Pans a zoomed river viewport by [panDeltaPx] along the vertical axis and reports how many
     * pixels were consumed by the river vs left over to forward to the outer page scroll container.
     */
    fun panViewportByPixels(
        current: RiverViewport,
        panDeltaPx: Float,
        plotHeightPx: Float,
    ): RiverPanResult {
        if (plotHeightPx <= 0f || current.zoom <= MIN_ZOOM + ZOOM_ACTIVE_EPSILON || panDeltaPx == 0f) {
            return RiverPanResult(viewport = current, consumedPx = 0f, unconsumedPx = panDeltaPx)
        }
        val span = current.visibleSpan
        val maxStart = (1f - span).coerceAtLeast(0f)
        val currentStart = current.startFraction
        val panFraction = panDeltaPx / plotHeightPx
        val clampedStart = (currentStart - panFraction * span).coerceIn(0f, maxStart)
        val actualDeltaStart = clampedStart - currentStart
        val consumedPx = if (span > 0f) (-actualDeltaStart / span) * plotHeightPx else 0f
        val unconsumedPx = panDeltaPx - consumedPx
        return RiverPanResult(
            viewport = current.copy(offsetFraction = clampedStart),
            consumedPx = consumedPx,
            unconsumedPx = unconsumedPx,
        )
    }

    fun buildDayRiver(
        date: LocalDate,
        zoneId: ZoneId,
        events: List<RiverInputEvent>,
    ): AttentionRiverSnapshot {
        val dayStart = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val dayEnd = date.plusDays(1L).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val daySpanMs = (dayEnd - dayStart).coerceAtLeast(1L).toFloat()

        val clippedSegments = mutableListOf<RiverSegment>()
        val coveredIntervals = mutableListOf<Pair<Long, Long>>()
        val focusIntervals = mutableListOf<Pair<Long, Long>>()
        val deepFocusIntervals = mutableListOf<Pair<Long, Long>>()
        val entertainmentIntervals = mutableListOf<Pair<Long, Long>>()
        val socialIntervals = mutableListOf<Pair<Long, Long>>()
        val managedUsageIntervals = mutableListOf<Pair<Long, Long>>()
        val sleepIntervals = mutableListOf<Pair<Long, Long>>()

        var requestCount = 0
        var interceptionCount = 0
        var voluntaryWinCount = 0

        events
            .sortedWith(compareBy<RiverInputEvent> { it.startAt }.thenBy { kindOrder(it.kind) }.thenBy { it.id })
            .forEach { ev ->
                val isInstant = ev.endAt <= ev.startAt
                if (isInstant) {
                    if (ev.startAt !in dayStart until dayEnd) return@forEach
                    val frac = ((ev.startAt - dayStart) / daySpanMs).coerceIn(0f, 1f)
                    when (ev.kind) {
                        RiverKind.USAGE_REQUEST -> requestCount += ev.count
                        RiverKind.INTERCEPTION -> interceptionCount += ev.count
                        RiverKind.VOLUNTARY_WIN -> voluntaryWinCount += ev.count
                        else -> Unit
                    }
                    clippedSegments.add(
                        RiverSegment(
                            id = ev.id,
                            kind = ev.kind,
                            startAt = ev.startAt,
                            endAt = ev.startAt,
                            startFraction = frac,
                            endFraction = frac,
                            label = ev.label,
                            targetKey = ev.targetKey,
                            reviewTargetKey = ev.reviewTargetKey,
                            attemptKind = ev.attemptKind,
                            memberAppId = ev.memberAppId,
                            windowTargets = ev.windowTargets,
                            durationMs = 0L,
                            count = ev.count,
                            savedDurationMs = ev.savedDurationMs,
                            endedEarly = ev.endedEarly,
                            isActiveNow = ev.isActiveNow && ev.endAt < dayEnd,
                            lane = 1,
                        ),
                    )
                } else {
                    if (ev.endAt <= dayStart || ev.startAt >= dayEnd) return@forEach
                    val s = max(ev.startAt, dayStart)
                    val e = min(ev.endAt, dayEnd)
                    if (e <= s) return@forEach
                    val dur = e - s
                    val effectiveKind = if (ev.kind == RiverKind.FOCUS && (ev.endAt - ev.startAt) >= DEEP_FOCUS_THRESHOLD_MS) {
                        RiverKind.DEEP_FOCUS
                    } else {
                        ev.kind
                    }
                    coveredIntervals.add(s to e)
                    when (effectiveKind) {
                        RiverKind.SLEEP -> sleepIntervals.add(s to e)
                        RiverKind.PRE_SLEEP -> Unit
                        RiverKind.DEEP_FOCUS -> {
                            focusIntervals.add(s to e)
                            deepFocusIntervals.add(s to e)
                        }
                        RiverKind.FOCUS -> focusIntervals.add(s to e)
                        RiverKind.ENTERTAINMENT -> entertainmentIntervals.add(s to e)
                        RiverKind.SOCIAL -> socialIntervals.add(s to e)
                        RiverKind.MANAGED_USAGE -> managedUsageIntervals.add(s to e)
                        RiverKind.USAGE_REQUEST -> {
                            requestCount += ev.count
                            managedUsageIntervals.add(s to e)
                        }
                        RiverKind.INTERCEPTION -> interceptionCount += ev.count
                        RiverKind.VOLUNTARY_WIN -> voluntaryWinCount += ev.count
                        RiverKind.WAKE_ESTIMATE -> Unit
                    }
                    clippedSegments.add(
                        RiverSegment(
                            id = ev.id,
                            kind = effectiveKind,
                            startAt = s,
                            endAt = e,
                            startFraction = ((s - dayStart) / daySpanMs).coerceIn(0f, 1f),
                            endFraction = ((e - dayStart) / daySpanMs).coerceIn(0f, 1f),
                            label = ev.label,
                            targetKey = ev.targetKey,
                            reviewTargetKey = ev.reviewTargetKey,
                            attemptKind = ev.attemptKind,
                            memberAppId = ev.memberAppId,
                            windowTargets = ev.windowTargets,
                            durationMs = dur,
                            count = ev.count,
                            savedDurationMs = ev.savedDurationMs,
                            endedEarly = ev.endedEarly,
                            isActiveNow = ev.isActiveNow && ev.endAt < dayEnd,
                            lane = if (effectiveKind == RiverKind.INTERCEPTION || effectiveKind == RiverKind.VOLUNTARY_WIN) 1 else 0,
                        ),
                    )
                }
            }

        val mergedCovered = mergeIntervals(coveredIntervals)
        val blankGaps = computeBlankGaps(dayStart, dayEnd, mergedCovered)
        val coveredMs = mergedCovered.sumOf { (s, e) -> (e - s).coerceAtLeast(0L) }
        val unrecordedMs = ((dayEnd - dayStart) - coveredMs).coerceAtLeast(0L)

        return AttentionRiverSnapshot(
            date = date,
            zoneId = zoneId,
            dayStartAt = dayStart,
            dayEndAt = dayEnd,
            segments = clippedSegments,
            blankGaps = blankGaps,
            totalFocusMs = totalMs(focusIntervals),
            totalDeepFocusMs = totalMs(deepFocusIntervals),
            totalEntertainmentMs = totalMs(entertainmentIntervals),
            totalSocialMs = totalMs(socialIntervals),
            totalManagedUsageMs = totalMs(managedUsageIntervals),
            totalSleepMs = totalMs(sleepIntervals),
            totalRequestCount = requestCount,
            totalInterceptionCount = interceptionCount,
            totalVoluntaryWinCount = voluntaryWinCount,
            coveredMs = coveredMs,
            unrecordedMs = unrecordedMs,
        )
    }

    fun buildMultiDaySummaries(
        endDate: LocalDate,
        days: Int,
        zoneId: ZoneId,
        events: List<RiverInputEvent>,
    ): List<RiverDaySummary> {
        val count = days.coerceAtLeast(1)
        val startDate = endDate.minusDays((count - 1).toLong())
        return (0 until count).map { offset ->
            val date = startDate.plusDays(offset.toLong())
            val snap = buildDayRiver(date, zoneId, events)
            RiverDaySummary(
                date = date,
                focusMs = snap.totalFocusMs,
                deepFocusMs = snap.totalDeepFocusMs,
                entertainmentMs = snap.totalEntertainmentMs,
                socialMs = snap.totalSocialMs,
                managedUsageMs = snap.totalManagedUsageMs,
                requestCount = snap.totalRequestCount,
                interceptionCount = snap.totalInterceptionCount,
                voluntaryWinCount = snap.totalVoluntaryWinCount,
                sleepMs = snap.totalSleepMs,
                hasReliableRecords = !snap.isEmpty,
            )
        }
    }

    /** Finds the closest segment to a tapped normalized world fraction along the 24h axis. */
    fun hitTestSegment(
        snapshot: AttentionRiverSnapshot,
        worldFraction: Float,
        toleranceFraction: Float = 0.018f,
    ): RiverSegment? {
        val clamped = worldFraction.coerceIn(0f, 1f)
        // Prefer direct containment (preferring higher-priority primary segments, then shorter exact ones)
        val direct = snapshot.segments
            .filter { clamped >= it.startFraction && clamped <= it.endFraction }
            .minWithOrNull(compareBy<RiverSegment> { it.lane }.thenBy { it.durationMs })
        if (direct != null) return direct
        // Fallback to nearest instant marker or nearby ribbon within tolerance
        return snapshot.segments
            .map { seg ->
                val dist = when {
                    clamped < seg.startFraction -> seg.startFraction - clamped
                    clamped > seg.endFraction -> clamped - seg.endFraction
                    else -> 0f
                }
                seg to dist
            }
            .filter { it.second <= toleranceFraction }
            .minByOrNull { it.second }
            ?.first
    }

    data class ClockTick(val fraction: Float, val label: String)

    /** The renderer and gestures share the same inset plot coordinate system. */
    fun plotFraction(y: Float, height: Float, padding: Float): Float =
        ((y - padding) / (height - 2f * padding).coerceAtLeast(1f)).coerceIn(0f, 1f)

    /** Tick positions use the actual local-day duration, including 23/25-hour DST days. */
    fun clockTicks(dayStart: Long, dayEnd: Long, zoneId: ZoneId, stepHours: Int): List<ClockTick> {
        if (dayEnd <= dayStart) return emptyList()
        val span = (dayEnd - dayStart).toFloat()
        val step = stepHours.coerceAtLeast(1) * 3_600_000L
        val ticks = mutableListOf<ClockTick>()
        var at = dayStart
        while (at < dayEnd) {
            ticks.add(ClockTick((at - dayStart) / span, formatClockLabel(at, zoneId)))
            at += step
        }
        ticks.add(ClockTick(1f, formatClockLabel(dayEnd, zoneId)))
        return ticks
    }

    fun formatClockLabel(epochMs: Long, zoneId: ZoneId): String {
        val zdt = Instant.ofEpochMilli(epochMs).atZone(zoneId)
        return "%02d:%02d".format(zdt.hour, zdt.minute)
    }

    private fun computeBlankGaps(
        dayStart: Long,
        dayEnd: Long,
        mergedCovered: List<Pair<Long, Long>>,
    ): List<BlankGap> {
        val span = (dayEnd - dayStart).coerceAtLeast(1L).toFloat()
        val gaps = mutableListOf<BlankGap>()
        var cursor = dayStart
        for ((s, e) in mergedCovered) {
            if (s - cursor >= MIN_BLANK_GAP_MS) {
                gaps.add(
                    BlankGap(
                        startAt = cursor,
                        endAt = s,
                        startFraction = ((cursor - dayStart) / span).coerceIn(0f, 1f),
                        endFraction = ((s - dayStart) / span).coerceIn(0f, 1f),
                        durationMs = s - cursor,
                    ),
                )
            }
            cursor = max(cursor, e)
        }
        if (dayEnd - cursor >= MIN_BLANK_GAP_MS) {
            gaps.add(
                BlankGap(
                    startAt = cursor,
                    endAt = dayEnd,
                    startFraction = ((cursor - dayStart) / span).coerceIn(0f, 1f),
                    endFraction = 1f,
                    durationMs = dayEnd - cursor,
                ),
            )
        }
        return gaps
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

    private fun totalMs(intervals: List<Pair<Long, Long>>): Long =
        mergeIntervals(intervals).sumOf { (s, e) -> (e - s).coerceAtLeast(0L) }

    private fun kindOrder(kind: RiverKind): Int = when (kind) {
        RiverKind.SLEEP -> 0
        RiverKind.WAKE_ESTIMATE -> 1
        RiverKind.DEEP_FOCUS -> 2
        RiverKind.FOCUS -> 3
        RiverKind.USAGE_REQUEST -> 4
        RiverKind.ENTERTAINMENT -> 5
        RiverKind.SOCIAL -> 6
        RiverKind.MANAGED_USAGE -> 7
        RiverKind.INTERCEPTION -> 8
        RiverKind.VOLUNTARY_WIN -> 9
        RiverKind.PRE_SLEEP -> 10
    }

    private fun String.containsAny(vararg tokens: String): Boolean = tokens.any { this.contains(it) }
}
