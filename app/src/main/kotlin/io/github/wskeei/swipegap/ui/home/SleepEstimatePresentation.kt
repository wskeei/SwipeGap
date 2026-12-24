package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.SleepEstimateDay
import io.github.wskeei.swipegap.data.SleepEstimateRange
import io.github.wskeei.swipegap.data.SleepEstimateSource
import io.github.wskeei.swipegap.data.SleepEstimateSummary
import io.github.wskeei.swipegap.data.SleepGoalConfig
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private val dayFormat get() = DateTimeFormatter.ofPattern(HomePhrase.MMM_D.text(), Locale.getDefault())
private val clockFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
private val stampFormat get() = DateTimeFormatter.ofPattern(HomePhrase.MMM_D_HH_MM.text(), Locale.getDefault())

internal fun sleepDayLabel(date: LocalDate): String = dayFormat.format(date)
internal fun sleepTimeLabel(time: LocalTime): String = clockFormat.format(time)
internal fun sleepMinuteOfDayLabel(minuteOfDay: Int): String {
    val wrapped = Math.floorMod(minuteOfDay, 1440)
    return sleepTimeLabel(LocalTime.of(wrapped / 60, wrapped % 60))
}

internal fun sleepWeekdayLabel(date: LocalDate): String = when (date.dayOfWeek) {
    DayOfWeek.MONDAY -> HomePhrase.MON.text()
    DayOfWeek.TUESDAY -> HomePhrase.TUE.text()
    DayOfWeek.WEDNESDAY -> HomePhrase.WED.text()
    DayOfWeek.THURSDAY -> HomePhrase.THU.text()
    DayOfWeek.FRIDAY -> HomePhrase.FRI.text()
    DayOfWeek.SATURDAY -> HomePhrase.SAT.text()
    DayOfWeek.SUNDAY -> HomePhrase.SUN.text()
}

internal fun sleepRangeLabel(range: SleepEstimateRange): String = when (range) {
    SleepEstimateRange.WEEK -> HomePhrase.SLEEP_RANGE_7D.text()
    SleepEstimateRange.TWO_WEEKS -> HomePhrase.SLEEP_RANGE_14D.text()
    SleepEstimateRange.MONTH -> HomePhrase.SLEEP_RANGE_30D.text()
    SleepEstimateRange.QUARTER -> HomePhrase.SLEEP_RANGE_90D.text()
}

internal fun sleepDurationLabel(minutes: Long): String = when {
    minutes == 0L -> HomePhrase.UNDER_1_MIN.text()
    minutes < 60L -> HomePhrase.MIN.text(minutes)
    minutes % 60L == 0L -> HomePhrase.HR.text(minutes / 60)
    else -> HomePhrase.HR_MIN.text(minutes / 60, minutes % 60)
}

internal fun sleepCompactDurationLabel(minutes: Long): String {
    val isZh = Locale.getDefault().language == "zh"
    return when {
        minutes == 0L -> if (isZh) "<1分" else "<1m"
        minutes < 60L -> if (isZh) "${minutes}分" else "${minutes}m"
        minutes % 60L == 0L -> if (isZh) "${minutes / 60}小时" else "${minutes / 60}h"
        else -> if (isZh) "${minutes / 60}小时${minutes % 60}分" else "${minutes / 60}h ${minutes % 60}m"
    }
}

internal enum class SleepChartMode { SCHEDULE, DURATION }

internal data class SleepDayPresentation(
    val day: SleepEstimateDay,
    val dateLabel: String,
    val weekdayLabel: String,
    val bedtimeLabel: String?,
    val wakeTimeLabel: String?,
    val bedtimeClockLabel: String?,
    val wakeClockLabel: String?,
    val minutes: Long?,
    val meetsGoal: Boolean?,
) {
    companion object {
        fun from(
            day: SleepEstimateDay,
            goal: SleepGoalConfig = SleepGoalConfig(),
        ): SleepDayPresentation {
            val bedtime = day.bedtime
            val wakeTime = day.wakeTime
            val minutes = day.durationMinutes
            val bedZoned = bedtime?.atZone(day.zoneId)
            val wakeZoned = wakeTime?.atZone(day.zoneId)
            val meetsGoal = if (goal.enabled && goal.isValid() && minutes != null) {
                minutes >= goal.targetDurationMinutes - 15L
            } else {
                null
            }
            return SleepDayPresentation(
                day = day,
                dateLabel = sleepDayLabel(day.wakeDate),
                weekdayLabel = sleepWeekdayLabel(day.wakeDate),
                bedtimeLabel = bedZoned?.let(stampFormat::format),
                wakeTimeLabel = wakeZoned?.let(stampFormat::format),
                bedtimeClockLabel = bedZoned?.let { sleepTimeLabel(it.toLocalTime()) },
                wakeClockLabel = wakeZoned?.let { sleepTimeLabel(it.toLocalTime()) },
                minutes = minutes,
                meetsGoal = meetsGoal,
            )
        }
    }
}

internal data class SleepTrendPresentation(
    val oldestFirst: List<SleepDayPresentation>,
    val completeCount: Int,
    val meanMinutes: Long?,
) {
    companion object {
        fun from(recentNewestFirst: List<SleepDayPresentation>): SleepTrendPresentation {
            val days = recentNewestFirst.take(7).asReversed()
            val complete = days.mapNotNull { it.minutes }
            return SleepTrendPresentation(
                oldestFirst = days,
                completeCount = complete.size,
                meanMinutes = complete.takeIf { it.isNotEmpty() }?.let { it.sum() / it.size },
            )
        }
    }
}

internal data class SleepScheduleBar(
    val row: SleepDayPresentation,
    val shortAxisLabel: String,
    val bedtimeOffsetMinutes: Float?,
    val wakeOffsetMinutes: Float?,
) {
    val hasRecord: Boolean
        get() = row.minutes != null && bedtimeOffsetMinutes != null && wakeOffsetMinutes != null
}

internal data class SleepChartPresentation(
    val range: SleepEstimateRange,
    val bars: List<SleepScheduleBar>,
    val scheduleMinMinute: Int,
    val scheduleMaxMinute: Int,
    val scheduleTickMinutes: List<Int>,
    val durationMaxMinutes: Int,
    val durationTickHours: List<Int>,
    val targetBedtimeOffset: Float?,
    val targetWakeOffset: Float?,
    val targetDurationMinutes: Int?,
    val avgDurationMinutes: Long?,
    val scheduleSemanticSummary: String,
    val durationSemanticSummary: String,
) {
    val hasAnyRecord: Boolean get() = bars.any { it.hasRecord }

    companion object {
        fun from(
            summary: SleepEstimateSummary,
            goal: SleepGoalConfig,
        ): SleepChartPresentation {
            val activeGoal = goal.takeIf { it.enabled && it.isValid() }
            val bars = summary.daysOldestFirst.map { day ->
                val row = SleepDayPresentation.from(day, goal)
                val offsets = computeScheduleOffsets(day)
                val shortLabel = when (summary.range) {
                    SleepEstimateRange.WEEK -> sleepWeekdayLabel(day.wakeDate)
                    else -> "${day.wakeDate.monthValue}/${day.wakeDate.dayOfMonth}"
                }
                SleepScheduleBar(
                    row = row,
                    shortAxisLabel = shortLabel,
                    bedtimeOffsetMinutes = offsets?.first,
                    wakeOffsetMinutes = offsets?.second,
                )
            }

            val targetBedOffset = activeGoal?.let { cfg ->
                if (cfg.targetBedtimeMinutes > cfg.targetWakeMinutes) {
                    (cfg.targetBedtimeMinutes - 1440).toFloat()
                } else {
                    cfg.targetBedtimeMinutes.toFloat()
                }
            }
            val targetWakeOffset = activeGoal?.targetWakeMinutes?.toFloat()

            val allSchedulePoints = buildList {
                bars.forEach { bar ->
                    bar.bedtimeOffsetMinutes?.let(::add)
                    bar.wakeOffsetMinutes?.let(::add)
                }
                targetBedOffset?.let(::add)
                targetWakeOffset?.let(::add)
            }

            val (scheduleMin, scheduleMax) = if (allSchedulePoints.isEmpty()) {
                -120 to 540 // 22:00 .. 09:00
            } else {
                val rawMin = allSchedulePoints.min().toInt() - 30
                val rawMax = allSchedulePoints.max().toInt() + 30
                var snappedMin = Math.floorDiv(rawMin, 60) * 60
                var snappedMax = Math.floorDiv(rawMax + 59, 60) * 60
                if (snappedMax - snappedMin < 360) {
                    val pad = (360 - (snappedMax - snappedMin)) / 2
                    snappedMin -= Math.floorDiv(pad + 59, 60) * 60
                    snappedMax += Math.floorDiv(pad + 59, 60) * 60
                }
                snappedMin to snappedMax
            }

            val span = scheduleMax - scheduleMin
            val tickStep = when {
                span <= 720 -> 120
                span <= 1080 -> 180
                else -> 240
            }
            val firstTick = Math.floorDiv(scheduleMin + tickStep - 1, tickStep) * tickStep
            val scheduleTicks = buildList {
                var t = firstTick
                while (t <= scheduleMax) {
                    add(t)
                    t += tickStep
                }
                if (isEmpty()) {
                    add(scheduleMin)
                    add(scheduleMax)
                }
            }

            val maxMinutesObserved = buildList {
                bars.mapNotNullTo(this) { it.row.minutes }
                activeGoal?.targetDurationMinutes?.toLong()?.let(::add)
            }.maxOrNull() ?: 480L
            val maxHours = max(8, (((maxMinutesObserved + 59) / 120).toInt() + 1) * 2)
                .coerceAtMost(24)
            val durationMaxMinutes = maxHours * 60
            val hourStep = when {
                maxHours <= 8 -> 2
                maxHours <= 12 -> 3
                else -> 4
            }
            val durationTicks = buildList {
                var h = 0
                while (h <= maxHours) {
                    add(h)
                    h += hourStep
                }
                if (last() != maxHours) add(maxHours)
            }

            val rangeLabel = sleepRangeLabel(summary.range)
            val scheduleSemantics = if (summary.completeCount == 0 || summary.avgDurationMinutes == null) {
                HomePhrase.SLEEP_CHART_EMPTY_SEMANTICS.text(rangeLabel)
            } else {
                HomePhrase.SLEEP_CHART_SCHEDULE_SEMANTICS.text(
                    rangeLabel,
                    summary.completeCount,
                    summary.totalDays,
                    sleepDurationLabel(summary.avgDurationMinutes),
                    summary.avgBedtimeMinuteOfDay?.let(::sleepMinuteOfDayLabel) ?: "—",
                    summary.avgWakeMinuteOfDay?.let(::sleepMinuteOfDayLabel) ?: "—",
                )
            }
            val durationSemantics = if (summary.completeCount == 0 || summary.avgDurationMinutes == null) {
                HomePhrase.SLEEP_CHART_EMPTY_SEMANTICS.text(rangeLabel)
            } else {
                HomePhrase.SLEEP_CHART_DURATION_SEMANTICS.text(
                    rangeLabel,
                    summary.completeCount,
                    summary.totalDays,
                    sleepDurationLabel(summary.avgDurationMinutes),
                    summary.minDurationMinutes?.let(::sleepDurationLabel) ?: "—",
                    summary.maxDurationMinutes?.let(::sleepDurationLabel) ?: "—",
                )
            }

            return SleepChartPresentation(
                range = summary.range,
                bars = bars,
                scheduleMinMinute = scheduleMin,
                scheduleMaxMinute = scheduleMax,
                scheduleTickMinutes = scheduleTicks,
                durationMaxMinutes = durationMaxMinutes,
                durationTickHours = durationTicks,
                targetBedtimeOffset = targetBedOffset,
                targetWakeOffset = targetWakeOffset,
                targetDurationMinutes = activeGoal?.targetDurationMinutes,
                avgDurationMinutes = summary.avgDurationMinutes,
                scheduleSemanticSummary = scheduleSemantics,
                durationSemanticSummary = durationSemantics,
            )
        }

        private fun computeScheduleOffsets(day: SleepEstimateDay): Pair<Float, Float>? {
            val bed = day.bedtime ?: return null
            val wake = day.wakeTime ?: return null
            val durationMin = day.durationMinutes ?: return null
            val bedZoned = bed.atZone(day.zoneId)
            val wakeZoned = wake.atZone(day.zoneId)
            val wakeMin = wakeZoned.toLocalTime().toSecondOfDay() / 60f
            var bedMin = if (bedZoned.toLocalDate() == day.wakeDate.minusDays(1)) {
                bedZoned.toLocalTime().toSecondOfDay() / 60f - 1440f
            } else {
                bedZoned.toLocalTime().toSecondOfDay() / 60f
            }
            if (bedMin >= wakeMin) {
                bedMin = wakeMin - max(1f, durationMin.toFloat())
            }
            return bedMin to wakeMin
        }
    }
}

internal data class SleepSummaryPresentation(
    val summary: SleepEstimateSummary,
    val goal: SleepGoalConfig,
    val avgDurationText: String?,
    val minDurationText: String?,
    val maxDurationText: String?,
    val avgBedtimeText: String?,
    val avgWakeText: String?,
    val bedtimeSpreadText: String?,
    val wakeSpreadText: String?,
    val deltaText: String?,
    val deltaPositive: Boolean?,
    val weekdayAvgText: String?,
    val weekendAvgText: String?,
    val weekendDiffText: String?,
    val goalMetText: String?,
    val goalStreakText: String?,
    val goalTargetSummaryText: String,
    val nightWakeAvgText: String?,
) {
    companion object {
        fun from(
            summary: SleepEstimateSummary,
            goal: SleepGoalConfig,
        ): SleepSummaryPresentation {
            val delta = summary.durationDeltaMinutes
            val deltaText = when {
                delta == null -> null
                delta == 0L -> HomePhrase.SLEEP_DELTA_FLAT.text()
                delta > 0L -> HomePhrase.SLEEP_DELTA_LONGER.text(sleepCompactDurationLabel(delta))
                else -> HomePhrase.SLEEP_DELTA_SHORTER.text(sleepCompactDurationLabel(abs(delta)))
            }
            val deltaPositive = when {
                delta == null || delta == 0L -> null
                else -> delta > 0L
            }

            val weekday = summary.weekdayAvgDurationMinutes
            val weekend = summary.weekendAvgDurationMinutes
            val weekendDiff = if (weekday != null && weekend != null) {
                val diff = weekend - weekday
                when {
                    diff == 0L -> HomePhrase.NO_CHANGE.text()
                    diff > 0L -> HomePhrase.SLEEP_WEEKEND_DIFF_LONGER.text(sleepCompactDurationLabel(diff))
                    else -> HomePhrase.SLEEP_WEEKEND_DIFF_SHORTER.text(sleepCompactDurationLabel(abs(diff)))
                }
            } else {
                null
            }

            val goalEnabled = goal.enabled && goal.isValid()
            val goalTargetText = "${sleepMinuteOfDayLabel(goal.targetBedtimeMinutes)} – " +
                "${sleepMinuteOfDayLabel(goal.targetWakeMinutes)} · " +
                sleepCompactDurationLabel(goal.targetDurationMinutes.toLong())

            val nightWakeAvgText = summary.avgNightWakes?.takeIf { summary.totalNightWakes > 0 }?.let { avg ->
                HomePhrase.SLEEP_NIGHT_WAKE_AVG.text(String.format(Locale.getDefault(), "%.1f", avg))
            }

            return SleepSummaryPresentation(
                summary = summary,
                goal = goal,
                avgDurationText = summary.avgDurationMinutes?.let(::sleepDurationLabel),
                minDurationText = summary.minDurationMinutes?.let(::sleepCompactDurationLabel),
                maxDurationText = summary.maxDurationMinutes?.let(::sleepCompactDurationLabel),
                avgBedtimeText = summary.avgBedtimeMinuteOfDay?.let(::sleepMinuteOfDayLabel),
                avgWakeText = summary.avgWakeMinuteOfDay?.let(::sleepMinuteOfDayLabel),
                bedtimeSpreadText = summary.bedtimeSpreadMinutes?.let { HomePhrase.SLEEP_SPREAD_MINUTES.text(it) },
                wakeSpreadText = summary.wakeSpreadMinutes?.let { HomePhrase.SLEEP_SPREAD_MINUTES.text(it) },
                deltaText = deltaText,
                deltaPositive = deltaPositive,
                weekdayAvgText = weekday?.let(::sleepCompactDurationLabel),
                weekendAvgText = weekend?.let(::sleepCompactDurationLabel),
                weekendDiffText = weekendDiff,
                goalMetText = if (goalEnabled) {
                    HomePhrase.SLEEP_GOAL_MET_RATIO.text(summary.goalMetDays, summary.totalDays)
                } else {
                    null
                },
                goalStreakText = if (goalEnabled && summary.currentGoalStreak > 0) {
                    HomePhrase.SLEEP_GOAL_STREAK.text(summary.currentGoalStreak)
                } else {
                    null
                },
                goalTargetSummaryText = goalTargetText,
                nightWakeAvgText = nightWakeAvgText,
            )
        }
    }
}

internal data class SleepGoalDraft(
    val enabled: Boolean,
    val targetBedtime: LocalTime,
    val targetWake: LocalTime,
) {
    val targetBedtimeMinutes: Int get() = targetBedtime.hour * 60 + targetBedtime.minute
    val targetWakeMinutes: Int get() = targetWake.hour * 60 + targetWake.minute
    val durationMinutes: Int get() = Math.floorMod(targetWakeMinutes - targetBedtimeMinutes, 1440)

    fun shiftBedtime(deltaMinutes: Long): SleepGoalDraft = copy(
        targetBedtime = targetBedtime.plusMinutes(deltaMinutes),
    )

    fun shiftWake(deltaMinutes: Long): SleepGoalDraft = copy(
        targetWake = targetWake.plusMinutes(deltaMinutes),
    )

    fun toConfig(): SleepGoalConfig = SleepGoalConfig(
        enabled = enabled,
        targetBedtimeMinutes = targetBedtimeMinutes,
        targetWakeMinutes = targetWakeMinutes,
    )

    fun validate(): String? = if (toConfig().isValid()) {
        null
    } else {
        HomePhrase.SLEEP_GOAL_DURATION_INVALID.text()
    }

    companion object {
        fun from(config: SleepGoalConfig): SleepGoalDraft = SleepGoalDraft(
            enabled = config.enabled,
            targetBedtime = LocalTime.of(config.targetBedtimeMinutes / 60, config.targetBedtimeMinutes % 60),
            targetWake = LocalTime.of(config.targetWakeMinutes / 60, config.targetWakeMinutes % 60),
        )
    }
}

internal data class SleepCorrectionDraft(
    val wakeDate: LocalDate,
    val zone: ZoneId,
    val bedtimeDate: LocalDate,
    val bedtime: LocalTime?,
    val wakeTime: LocalTime?,
    val source: SleepEstimateSource = SleepEstimateSource.MISSING,
    val hasAutomaticBackup: Boolean = false,
) {
    val hasBothTimes: Boolean get() = bedtime != null && wakeTime != null
    val hasExistingRecord: Boolean get() = source != SleepEstimateSource.MISSING

    val previewMinutes: Long?
        get() {
            val bed = bedtime ?: return null
            val wake = wakeTime ?: return null
            val start = resolveLocalTime(bedtimeDate, bed) ?: return null
            val end = resolveLocalTime(wakeDate, wake) ?: return null
            if (end <= start) return null
            val dur = Duration.between(start, end)
            return if (dur < Duration.ofDays(1)) dur.toMinutes() else null
        }

    fun shiftBedtime(deltaMinutes: Long): SleepCorrectionDraft {
        val baseTime = bedtime ?: LocalTime.of(23, 0)
        val shifted = LocalDateTime.of(bedtimeDate, baseTime).plusMinutes(deltaMinutes)
        val minDate = wakeDate.minusDays(1)
        val clampedDate = when {
            shifted.toLocalDate() < minDate -> minDate
            shifted.toLocalDate() > wakeDate -> wakeDate
            else -> shifted.toLocalDate()
        }
        val nextTime = if (shifted.toLocalDate() == clampedDate) {
            shifted.toLocalTime()
        } else if (clampedDate == minDate) {
            LocalTime.MIN
        } else {
            LocalTime.of(23, 45)
        }
        return copy(bedtimeDate = clampedDate, bedtime = nextTime)
    }

    fun shiftWakeTime(deltaMinutes: Long): SleepCorrectionDraft {
        val baseTime = wakeTime ?: LocalTime.of(7, 30)
        val currentMin = baseTime.hour * 60 + baseTime.minute
        val nextMin = (currentMin + deltaMinutes.toInt()).coerceIn(0, 1439)
        return copy(wakeTime = LocalTime.of(nextMin / 60, nextMin % 60))
    }

    fun resolve(now: Instant): SleepCorrectionResolution {
        if (bedtime == null || wakeTime == null) {
            return SleepCorrectionResolution.Invalid(HomePhrase.SELECT_A_BEDTIME_AND_WAKE_TIME.text())
        }
        if (bedtimeDate != wakeDate && bedtimeDate != wakeDate.minusDays(1)) {
            return SleepCorrectionResolution.Invalid(HomePhrase.BEDTIME_MUST_BE_ON_THE_WAKE_DATE.text())
        }
        val start = resolveLocalTime(bedtimeDate, bedtime)
            ?: return SleepCorrectionResolution.Invalid(HomePhrase.THAT_BEDTIME_DOES_NOT_EXIST_IN_THE.text())
        val end = resolveLocalTime(wakeDate, wakeTime)
            ?: return SleepCorrectionResolution.Invalid(HomePhrase.THAT_WAKE_TIME_DOES_NOT_EXIST_IN.text())
        if (end > now) return SleepCorrectionResolution.Invalid(HomePhrase.WAKE_TIME_CANNOT_BE_IN_THE_FUTURE.text())
        if (end <= start) return SleepCorrectionResolution.Invalid(HomePhrase.WAKE_TIME_MUST_BE_AFTER_BEDTIME.text())
        if (Duration.between(start, end) >= Duration.ofDays(1)) {
            return SleepCorrectionResolution.Invalid(HomePhrase.A_RECORD_MUST_BE_SHORTER_THAN_24.text())
        }
        return SleepCorrectionResolution.Valid(start, end)
    }

    private fun resolveLocalTime(date: LocalDate, time: LocalTime): Instant? {
        val local = LocalDateTime.of(date, time)
        // Zone rules omit nonexistent DST times and list the earlier offset first for overlaps.
        return zone.rules.getValidOffsets(local).firstOrNull()?.let(local::toInstant)
    }

    companion object {
        fun from(day: SleepEstimateDay): SleepCorrectionDraft {
            val bedtime = day.bedtime?.atZone(day.zoneId)
            return SleepCorrectionDraft(
                wakeDate = day.wakeDate,
                zone = day.zoneId,
                bedtimeDate = bedtime?.toLocalDate() ?: day.wakeDate.minusDays(1),
                bedtime = bedtime?.toLocalTime(),
                wakeTime = day.wakeTime?.atZone(day.zoneId)?.toLocalTime(),
                source = day.source,
                hasAutomaticBackup = day.hasAutomaticBackup,
            )
        }
    }
}

internal sealed interface SleepCorrectionResolution {
    data class Valid(val bedtime: Instant, val wakeTime: Instant) : SleepCorrectionResolution
    data class Invalid(val message: String) : SleepCorrectionResolution
}
