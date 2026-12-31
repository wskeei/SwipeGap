package io.github.wskeei.swipegap.data

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin

enum class SleepEstimateSource { AUTOMATIC, MANUAL, MISSING }

enum class SleepEstimateRange(val days: Int) { WEEK(7), TWO_WEEKS(14), MONTH(30), QUARTER(90) }

data class SleepGoalConfig(
    val enabled: Boolean = false,
    val targetBedtimeMinutes: Int = 23 * 60,
    val targetWakeMinutes: Int = 7 * 60,
) {
    val targetDurationMinutes: Int
        get() = Math.floorMod(targetWakeMinutes - targetBedtimeMinutes, 1440)

    fun isValid() = targetBedtimeMinutes in 0..1439 && targetWakeMinutes in 0..1439 &&
        targetDurationMinutes in 180..720
}

data class SleepEstimateDay(
    val wakeDate: LocalDate,
    val bedtime: Instant?,
    val wakeTime: Instant?,
    val source: SleepEstimateSource,
    val zoneId: ZoneId,
    val nightWakeCount: Int = 0,
    val hasAutomaticBackup: Boolean = false,
    // Presentation only. Night duration, goals, regularity and source never consult this field.
    val nap: NapRecord? = null,
) {
    val durationMinutes: Long?
        get() = if (bedtime != null && wakeTime != null && bedtime < wakeTime) {
            Duration.between(bedtime, wakeTime).toMinutes()
        } else {
            null
        }
}

data class SleepEstimateHistory(
    val trackingEnabled: Boolean,
    val automatic: Map<LocalDate, SleepEstimateDay>,
    val manual: Map<LocalDate, SleepEstimateDay>,
    val dismissed: Set<LocalDate> = emptySet(),
    val goal: SleepGoalConfig = SleepGoalConfig(),
    val morningEnabled: Boolean = true,
    val morning: MorningCheckIn? = null,
    val napSettings: NapSettings = NapSettings(),
    val naps: Map<LocalDate, NapRecord> = emptyMap(),
    val napCheck: MorningCheckIn? = null,
    val napOff: SleepSignalTime? = null,
) {
    fun day(date: LocalDate, zone: ZoneId): SleepEstimateDay {
        val row = night(date, zone)
        val nap = naps[date]?.takeUnless {
            it.isDeleted || it.source == NapSource.AUTOMATIC && (
                NapEstimatePolicy.overlapsNight(this, it) ||
                    napCheck?.date == date && napCheck.status != MorningStatus.SKIPPED
                )
        }
        return if (nap == null) row else row.copy(nap = nap)
    }

    private fun night(date: LocalDate, zone: ZoneId): SleepEstimateDay {
        manual[date]?.let { return it.copy(hasAutomaticBackup = date in automatic) }
        if (date !in dismissed) automatic[date]?.let { return it.copy(hasAutomaticBackup = false) }
        return SleepEstimateDay(date, null, null, SleepEstimateSource.MISSING, zone)
    }

    fun clearCorrection(date: LocalDate) = copy(manual = manual - date, dismissed = dismissed - date)

    fun deleteRecord(date: LocalDate) = copy(
        manual = manual - date,
        dismissed = if (date in automatic) dismissed + date else dismissed,
    )
}

data class SleepEstimateSummary(
    val range: SleepEstimateRange,
    val daysOldestFirst: List<SleepEstimateDay>,
    val completeCount: Int,
    val totalDays: Int,
    val avgDurationMinutes: Long?,
    val minDurationMinutes: Long?,
    val maxDurationMinutes: Long?,
    val avgBedtimeMinuteOfDay: Int?,
    val avgWakeMinuteOfDay: Int?,
    val bedtimeSpreadMinutes: Int?,
    val wakeSpreadMinutes: Int?,
    val previousAvgDurationMinutes: Long?,
    val durationDeltaMinutes: Long?,
    val goalMetDays: Int,
    val currentGoalStreak: Int,
    val weekdayAvgDurationMinutes: Long?,
    val weekendAvgDurationMinutes: Long?,
    val totalNightWakes: Int,
    val avgNightWakes: Double?,
)

private fun circularMean(minutes: List<Int>): Int? {
    if (minutes.isEmpty()) return null
    val scale = 2 * PI / 1440
    val x = minutes.sumOf { cos(it * scale) } / minutes.size
    val y = minutes.sumOf { sin(it * scale) } / minutes.size
    if (hypot(x, y) < 1e-6) return null
    return Math.floorMod((atan2(y, x) / scale).roundToInt(), 1440)
}

private fun spread(minutes: List<Int>, mean: Int?): Int? {
    if (minutes.size < 2 || mean == null) return null
    return minutes.map {
        val diff = abs(it - mean)
        minOf(diff, 1440 - diff)
    }.average().roundToInt()
}

/**
 * Spread is the mean absolute shortest-arc distance from the rounded circular mean,
 * in minutes. Goals allow 15 minutes of grace. The streak spans all supplied rows,
 * skipping only an unrecorded today. Period statistics use the selected range.
 */
fun summarizeSleepEstimates(
    recentNewestFirst: List<SleepEstimateDay>,
    range: SleepEstimateRange,
    goal: SleepGoalConfig = SleepGoalConfig(),
): SleepEstimateSummary {
    fun SleepEstimateDay.complete() = source != SleepEstimateSource.MISSING && durationMinutes != null
    fun List<Long>.mean() = if (isEmpty()) null else average().roundToLong()
    fun Instant.minute(zone: ZoneId) = atZone(zone).toLocalTime().toSecondOfDay() / 60

    val days = recentNewestFirst.take(range.days).asReversed()
    val complete = days.filter { it.complete() }
    val durations = complete.map { it.durationMinutes!! }
    val average = durations.mean()
    val previous = recentNewestFirst.drop(range.days).take(range.days)
        .filter { it.complete() }.mapNotNull { it.durationMinutes }.mean()
    val beds = complete.map { it.bedtime!!.minute(it.zoneId) }
    val wakes = complete.map { it.wakeTime!!.minute(it.zoneId) }
    val bedMean = circularMean(beds)
    val wakeMean = circularMean(wakes)
    val (weekdays, weekends) = complete.partition { it.wakeDate.dayOfWeek.value <= 5 }
    val counts = complete.filter { it.source == SleepEstimateSource.AUTOMATIC }.map { it.nightWakeCount }
    val enabled = goal.enabled && goal.isValid()
    fun meets(day: SleepEstimateDay) = enabled && day.complete() &&
        day.durationMinutes!! >= goal.targetDurationMinutes - 15L
    val skipToday = recentNewestFirst.firstOrNull()?.source == SleepEstimateSource.MISSING
    return SleepEstimateSummary(
        range = range,
        daysOldestFirst = days,
        completeCount = complete.size,
        totalDays = days.size,
        avgDurationMinutes = average,
        minDurationMinutes = durations.minOrNull(),
        maxDurationMinutes = durations.maxOrNull(),
        avgBedtimeMinuteOfDay = bedMean,
        avgWakeMinuteOfDay = wakeMean,
        bedtimeSpreadMinutes = spread(beds, bedMean),
        wakeSpreadMinutes = spread(wakes, wakeMean),
        previousAvgDurationMinutes = previous,
        durationDeltaMinutes = if (average != null && previous != null) average - previous else null,
        goalMetDays = complete.count(::meets),
        currentGoalStreak = recentNewestFirst.drop(if (skipToday) 1 else 0).takeWhile(::meets).size,
        weekdayAvgDurationMinutes = weekdays.mapNotNull { it.durationMinutes }.mean(),
        weekendAvgDurationMinutes = weekends.mapNotNull { it.durationMinutes }.mean(),
        totalNightWakes = counts.sum(),
        avgNightWakes = counts.takeIf { it.isNotEmpty() }?.average(),
    )
}

// No Android dependency: elapsed time guards clock changes while local time defines the overnight window.
data class SleepSignalTime(
    val time: Instant,
    val elapsedMillis: Long,
    val zone: ZoneId,
) {
    fun follows(other: SleepSignalTime): Boolean {
        val elapsed = elapsedMillis - other.elapsedMillis
        val wall = Duration.between(other.time, time).toMillis()
        return zone == other.zone && elapsed >= 0 && abs(elapsed - wall) <= 120_000L
    }
}

enum class SleepScreenSignal { SCREEN_OFF, USER_PRESENT, LOST_LOCK }

data class MorningCandidate(val start: SleepSignalTime, val end: SleepSignalTime) {
    val durationMillis = end.elapsedMillis - start.elapsedMillis
}

data class SleepDetectorCheckpoint(
    val lastSignal: SleepSignalTime?,
    val lastOff: SleepSignalTime?,
    val userPresent: SleepSignalTime?,
    val justEnabled: Boolean,
    val nightWakeCount: Int,
    val morningCandidates: List<MorningCandidate>,
)

/** Estimates overnight non-use from secure unlocks and screen-off transitions. */
class SleepEstimateDetector {
    private var lastSignal: SleepSignalTime? = null
    private var lastOff: SleepSignalTime? = null
    private var userPresent: SleepSignalTime? = null
    private var justEnabled = false
    private var nightWakeCount = 0
    private var candidates = emptyList<MorningCandidate>()

    fun reset(enabledFromUi: Boolean = false) {
        lastSignal = null
        userPresent = null
        justEnabled = enabledFromUi
        startNight(null)
    }

    private fun startNight(off: SleepSignalTime?) {
        lastOff = off
        nightWakeCount = 0
        candidates = emptyList()
    }

    fun exportCheckpoint(): SleepDetectorCheckpoint? {
        if (lastOff == null && !justEnabled) return null
        return SleepDetectorCheckpoint(lastSignal, lastOff, userPresent, justEnabled, nightWakeCount, candidates)
    }

    fun restoreCheckpoint(checkpoint: SleepDetectorCheckpoint) {
        lastSignal = checkpoint.lastSignal
        lastOff = checkpoint.lastOff
        userPresent = checkpoint.userPresent
        justEnabled = checkpoint.justEnabled
        nightWakeCount = checkpoint.nightWakeCount
        candidates = checkpoint.morningCandidates.takeLast(MAX_CANDIDATES)
    }

    private fun checkContinuity(at: SleepSignalTime) {
        if (lastSignal?.let { !at.follows(it) } == true || lastOff?.let { !at.follows(it) } == true) {
            reset()
        }
    }

    fun observe(signal: SleepScreenSignal, at: SleepSignalTime): SleepEstimateDay? {
        if (signal == SleepScreenSignal.LOST_LOCK) {
            reset()
            return null
        }
        checkContinuity(at)
        if (signal == SleepScreenSignal.USER_PRESENT) {
            if (userPresent == null) {
                userPresent = at
                lastSignal = at
            }
            return null
        }
        val use = userPresent
        if (use == null && !justEnabled) return null
        lastSignal = at
        userPresent = null
        justEnabled = false
        val off = lastOff
        val night = bedtimeNight(at)
        if (use == null || off == null) {
            startNight(at.takeIf { night != null })
            return null
        }
        val session = MorningCandidate(use, at)
        if (eligible(off, use)) return confirmMorning(session, finished = true)

        val gap = use.elapsedMillis - off.elapsedMillis
        when {
            night != null && night != bedtimeNight(off) -> startNight(at)
            gap > MAX_SLEEP_GAP || session.durationMillis >= SUSTAINED_USE ->
                startNight(at.takeIf { night != null })
            session.durationMillis >= MIN_WAKE_CANDIDATE && gap <= TENTATIVE_BEDTIME &&
                night != null -> startNight(at)
            session.durationMillis >= MIN_WAKE_CANDIDATE -> nightWakeCount++
        }
        return null
    }

    /** Probe without appending an unfinished session or counting repeated reads as unlocks. */
    fun evaluateActive(at: SleepSignalTime): SleepEstimateDay? {
        checkContinuity(at)
        val use = userPresent ?: return null
        val off = lastOff ?: return null
        if (!at.follows(use) || !eligible(off, use)) return null
        return confirmMorning(MorningCandidate(use, at), finished = false)
    }

    fun morningBedtime(at: SleepSignalTime): Instant? = lastOff?.takeIf {
        at.follows(it) && eligible(it, at) && lastSignal?.let(at::follows) != false
    }?.time

    fun snoozeMorning() {
        userPresent = null
        candidates = emptyList()
    }

    private fun eligible(off: SleepSignalTime, use: SleepSignalTime): Boolean {
        val wake = use.time.atZone(use.zone)
        return wake.hour in 4..15 && bedtimeNight(off) == wake.toLocalDate() &&
            use.elapsedMillis - off.elapsedMillis in MIN_SLEEP_GAP..MAX_SLEEP_GAP
    }

    private fun confirmMorning(session: MorningCandidate, finished: Boolean): SleepEstimateDay? {
        if (session.durationMillis < MIN_QUICK_USE) return null
        val off = lastOff ?: return null
        val previous = candidates.filter { it.durationMillis >= MIN_WAKE_CANDIDATE }
        val last = previous.lastOrNull()
        val limit = if (last != null && last.durationMillis >= MEANINGFUL_SESSION) {
            ROUTINE_CHAIN_GAP
        } else {
            SHORT_CHAIN_GAP
        }
        val expired = last != null && session.start.elapsedMillis - last.end.elapsedMillis > limit
        val interruptions = nightWakeCount + if (expired) previous.size else 0
        val chain = if (expired) emptyList() else previous
        // Glances cannot extend a routine or backdate sustained use. Only a dense
        // group of quick checks can qualify independently.
        val recent = candidates.filter {
            session.end.elapsedMillis - it.start.elapsedMillis <= QUICK_WINDOW
        }
        val regular = session.durationMillis >= MIN_WAKE_CANDIDATE
        val total = chain.sumOf { it.durationMillis } + session.durationMillis
        val confirmed = regular && (session.durationMillis >= SUSTAINED_USE ||
            chain.isNotEmpty() && total >= 3 * MINUTE || chain.size >= 2 && total >= 2 * MINUTE)
        val quick = (recent + session).filter { it.durationMillis < MEANINGFUL_SESSION }
        val dense = session.durationMillis < MEANINGFUL_SESSION && quick.size >= 3 &&
            quick.sumOf { it.durationMillis } >= 2 * MINUTE
        if (confirmed || dense) {
            val first = when {
                confirmed -> chain.firstOrNull()?.start ?: session.start
                else -> (chain + quick).minBy { it.start.elapsedMillis }.start
            }
            startNight(null)
            lastSignal = session.end
            return SleepEstimateDay(
                first.time.atZone(first.zone).toLocalDate(), off.time, first.time,
                SleepEstimateSource.AUTOMATIC, first.zone, interruptions,
            )
        }
        if (finished) {
            nightWakeCount = interruptions
            val glances = recent.filter { it.durationMillis < MIN_WAKE_CANDIDATE }
            candidates = (chain + glances + session).sortedBy { it.start.elapsedMillis }.takeLast(MAX_CANDIDATES)
        }
        return null
    }

    private fun bedtimeNight(at: SleepSignalTime): LocalDate? {
        val local = at.time.atZone(at.zone)
        return when {
            local.hour >= 18 -> local.toLocalDate().plusDays(1)
            local.hour <= 6 -> local.toLocalDate()
            else -> null
        }
    }

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
        const val MIN_SLEEP_GAP = 150 * MINUTE
        const val MAX_SLEEP_GAP = 16 * HOUR
        const val MIN_QUICK_USE = 20_000L
        const val QUICK_WINDOW = 15 * MINUTE
        const val MIN_WAKE_CANDIDATE = 45_000L
        const val MEANINGFUL_SESSION = 2 * MINUTE
        const val SUSTAINED_USE = 4 * MINUTE
        const val TENTATIVE_BEDTIME = 90 * MINUTE
        const val ROUTINE_CHAIN_GAP = 75 * MINUTE
        const val SHORT_CHAIN_GAP = 45 * MINUTE
        const val MAX_CANDIDATES = 8
    }
}

fun isValidManualSleep(
    wakeDate: LocalDate,
    bedtime: Instant,
    wakeTime: Instant,
    zone: ZoneId,
    now: Instant,
): Boolean {
    val bedDate = bedtime.atZone(zone).toLocalDate()
    return bedtime < wakeTime && wakeTime <= now &&
        Duration.between(bedtime, wakeTime) < Duration.ofHours(24) &&
        wakeTime.atZone(zone).toLocalDate() == wakeDate &&
        (bedDate == wakeDate || bedDate == wakeDate.minusDays(1))
}
