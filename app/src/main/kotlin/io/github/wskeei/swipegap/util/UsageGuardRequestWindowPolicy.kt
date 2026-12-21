package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.matchesSchedule
import io.github.wskeei.swipegap.data.parseTimeOrNull
import io.github.wskeei.swipegap.data.parseWeekdays
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.BitSet

object UsageGuardRequestWindowPolicy {
    const val WINDOW_MODE_FOLLOW_DEFAULT = 0
    const val WINDOW_MODE_CUSTOM = 1
    const val WINDOW_MODE_ALWAYS_ALLOW = 2
    const val WINDOW_MODE_ALWAYS_BLOCK = 3

    @Serializable
    data class AllowedRequestWindow(
        val startTime: String,
        val endTime: String,
        val daysOfWeek: String = "1,2,3,4,5,6,7",
    )

    data class EffectiveWindowConfig(val mode: Int, val windows: List<AllowedRequestWindow>)

    data class WindowStatus(
        val isAllowed: Boolean,
        val isRestricted: Boolean,
        val isAlwaysBlocked: Boolean,
        val effectiveMode: Int,
        val activeWindow: AllowedRequestWindow?,
        val configuredWindows: List<AllowedRequestWindow>,
        val nextAllowedAtEpochMs: Long?,
    )

    fun isValidWindow(window: AllowedRequestWindow): Boolean =
        parseTimeOrNull(window.startTime) != null && parseTimeOrNull(window.endTime) != null &&
            parseWeekdays(window.daysOfWeek).any { it in 1..7 }

    fun normalizeWindows(windows: List<AllowedRequestWindow>): List<AllowedRequestWindow> =
        windows.filter(::isValidWindow).map { window ->
            val days = parseWeekdays(window.daysOfWeek).filter { it in 1..7 }.toSortedSet()
            window.copy(daysOfWeek = days.joinToString(","))
        }.distinct().sortedWith(compareBy({ it.startTime }, { it.endTime }, { it.daysOfWeek }))

    fun encodeWindows(windows: List<AllowedRequestWindow>): String {
        val normalized = normalizeWindows(windows)
        return if (normalized.isEmpty()) "" else Json.encodeToString(normalized)
    }

    fun decodeWindows(raw: String): List<AllowedRequestWindow> {
        if (raw.isBlank()) return emptyList()
        return try {
            normalizeWindows(Json.decodeFromString(raw))
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    fun matchesWindow(window: AllowedRequestWindow, now: LocalDateTime): Boolean =
        matchesSchedule(now, window.startTime, window.endTime, window.daysOfWeek)

    fun resolveEffectiveConfig(
        appMode: Int,
        appWindows: List<AllowedRequestWindow>,
        defaultWindows: List<AllowedRequestWindow>,
    ): EffectiveWindowConfig = when (appMode) {
        WINDOW_MODE_ALWAYS_ALLOW, WINDOW_MODE_ALWAYS_BLOCK -> EffectiveWindowConfig(appMode, emptyList())
        WINDOW_MODE_CUSTOM -> EffectiveWindowConfig(appMode, normalizeWindows(appWindows))
        else -> {
            val windows = normalizeWindows(defaultWindows)
            EffectiveWindowConfig(if (windows.isEmpty()) WINDOW_MODE_ALWAYS_ALLOW else WINDOW_MODE_CUSTOM, windows)
        }
    }

    fun evaluate(
        appMode: Int,
        appWindows: List<AllowedRequestWindow>,
        defaultWindows: List<AllowedRequestWindow>,
        nowEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): WindowStatus {
        val (mode, windows) = resolveEffectiveConfig(appMode, appWindows, defaultWindows)
        val now = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val active = windows.firstOrNull { matchesWindow(it, now.toLocalDateTime()) }
        val restricted = mode != WINDOW_MODE_ALWAYS_ALLOW
        return WindowStatus(
            isAllowed = !restricted || active != null,
            isRestricted = restricted,
            isAlwaysBlocked = restricted && windows.isEmpty(),
            effectiveMode = mode,
            activeWindow = active,
            configuredWindows = windows,
            nextAllowedAtEpochMs = if (active == null && windows.isNotEmpty()) nextStart(now, windows) else null,
        )
    }

    private fun nextStart(now: ZonedDateTime, windows: List<AllowedRequestWindow>): Long? {
        val rules = now.zone.rules
        val instant = now.toInstant()
        // A spring clock change may skip an entire weekly window.
        val limit = now.plusWeeks(2).toInstant()
        var earliest: Instant? = null
        fun consider(candidate: Instant) {
            if (candidate > instant && candidate <= limit && candidate < (earliest ?: Instant.MAX)) {
                earliest = candidate
            }
        }
        for (window in windows) {
            val start = if (window.startTime == window.endTime) LocalTime.MIDNIGHT else LocalTime.parse(window.startTime)
            for (day in parseWeekdays(window.daysOfWeek)) {
                val offset = Math.floorMod(day - now.dayOfWeek.value, 7)
                val local = now.toLocalDate().plusDays(offset.toLong()).atTime(start)
                // An overlap has two starts. A nonexistent local start has none.
                rules.getValidOffsets(local).forEach { consider(local.toInstant(it)) }
                val nextWeek = local.plusWeeks(1)
                rules.getValidOffsets(nextWeek).forEach { consider(nextWeek.toInstant(it)) }
            }
        }
        // A clock jump can enter a window partway through it, in either direction.
        var transition = rules.nextTransition(instant)
        while (transition != null && transition.instant <= limit) {
            val after = transition.dateTimeAfter
            if (windows.any { matchesWindow(it, after) }) consider(transition.instant)
            transition = rules.nextTransition(transition.instant)
        }
        return earliest?.takeIf { it <= Instant.ofEpochMilli(Long.MAX_VALUE) }?.toEpochMilli()
    }

    fun isWindowRelaxation(oldConfig: EffectiveWindowConfig, newConfig: EffectiveWindowConfig): Boolean {
        val added = allowedMinutes(newConfig)
        added.andNot(allowedMinutes(oldConfig))
        return !added.isEmpty
    }

    private const val DAY = 1440
    private const val WEEK = 7 * DAY

    private fun allowedMinutes(config: EffectiveWindowConfig): BitSet {
        val minutes = BitSet(WEEK)
        if (config.mode == WINDOW_MODE_ALWAYS_ALLOW) minutes.set(0, WEEK)
        if (config.mode != WINDOW_MODE_CUSTOM) return minutes
        for (window in normalizeWindows(config.windows)) {
            val start = LocalTime.parse(window.startTime).toSecondOfDay() / 60
            val end = LocalTime.parse(window.endTime).toSecondOfDay() / 60
            for (day in parseWeekdays(window.daysOfWeek)) {
                val base = (day - 1) * DAY
                when {
                    start == end -> minutes.set(base, base + DAY)
                    start < end -> minutes.set(base + start, base + if (end == DAY - 1) DAY else end)
                    else -> {
                        minutes.set(base + start, base + DAY)
                        val tomorrow = (base + DAY) % WEEK
                        minutes.set(tomorrow, tomorrow + end)
                    }
                }
            }
        }
        return minutes
    }
}
