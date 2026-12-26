package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.GardenEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/**
 * Pure Kotlin policy for 7.5 Annual Report (年度报告 · 数字生活年鉴).
 *
 * Generates a complete, transparent, 100% on-device digital life yearbook with zero arbitrary
 * composite scores. Covers:
 * - Completed focus sessions, total focus hours, plant species breakdown
 * - Top apps with voluntary early exits & total saved time
 * - Most stable life period (calmest 3-hour window + sleep schedule consistency)
 * - Rule evolution over the year (enabled, temporary disables, auto-reenables, most adjusted rule)
 * - Longest continuous focus session (+ longest calm gap between usage requests)
 * - Quarterly usage-request rhythm shift (Q1..Q4 comparison & biggest quarter shift)
 * - Full-year Digital Garden 2.0 summary
 *
 * Privacy-safe: never accepts or exports request reasons, raw URLs, or node text.
 */
object AnnualReportPolicy {

    data class FocusSessionInput(
        val id: String,
        val startedAt: Long,
        val endedAt: Long,
        val label: String,
        val species: DigitalGardenEngine.PlantSpecies,
        val completed: Boolean,
    ) {
        val durationMs: Long get() = (endedAt - startedAt).coerceAtLeast(0L)
    }

    data class UsageRequestInput(
        val id: Long,
        val targetKey: String,
        val appLabel: String,
        val requestedAt: Long,
        val grantedDurationMs: Long,
        val requestGapMs: Long?,
        val endedEarly: Boolean,
        val savedDurationMs: Long,
    )

    data class EarlyExitInput(
        val targetKey: String,
        val appLabel: String,
        val occurredAt: Long,
        val savedDurationMs: Long,
    )

    data class RuleChangeInput(
        val ruleKey: String,
        val ruleLabel: String,
        val action: Int, // 1=enabled, 2=disabled, 3=auto_reenabled
        val occurredAt: Long,
    )

    data class SleepNightInput(
        val wakeDate: LocalDate,
        val durationMinutes: Long,
        val bedtimeMinutesOfDay: Int?, // normalized relative to midnight, e.g. 23:30 = -30, 00:30 = +30
        val wakeMinutesOfDay: Int?,
    )

    data class EarlyExitAppRank(
        val targetKey: String,
        val appLabel: String,
        val earlyExitCount: Int,
        val totalSavedMs: Long,
    )

    data class StableLifePeriod(
        val startHour: Int,
        val endHourExclusive: Int,
        val focusMinutesInWindow: Long,
        val interruptionCountInWindow: Int,
        val activeDaysInWindow: Int,
        val sleepConsistencyScore: Int?,
        val averageSleepMinutes: Long?,
    )

    data class RuleEvolutionSummary(
        val totalTransitions: Int,
        val enabledCount: Int,
        val tempDisabledCount: Int,
        val autoReenabledCount: Int,
        val distinctRulesAdjusted: Int,
        val mostAdjustedRuleLabel: String?,
        val mostAdjustedRuleChanges: Int,
        val quarterlyChanges: List<Int>, // size 4: Q1..Q4
    )

    data class LongestFocusHighlight(
        val durationMs: Long,
        val startedAt: Long,
        val localDate: LocalDate,
        val label: String,
        val species: DigitalGardenEngine.PlantSpecies,
    )

    data class QuarterRhythmStat(
        val quarter: Int, // 1..4
        val requestCount: Int,
        val medianGapMs: Long?,
        val rapidReopenCount: Int,
        val focusMinutes: Long,
        val shiftMagnitudeScore: Double,
    )

    data class QuarterlyShiftInsight(
        val quarters: List<QuarterRhythmStat>,
        val biggestShiftQuarter: Int?,
        val comparedToQuarter: Int?,
        val requestCountDelta: Int,
        val medianGapDeltaMs: Long?,
    )

    data class AnnualReportSnapshot(
        val year: Int,
        val zoneId: ZoneId,
        val completedFocusCount: Int,
        val totalFocusMs: Long,
        val focusByMonthMinutes: List<Long>, // size 12
        val focusSpeciesCounts: Map<DigitalGardenEngine.PlantSpecies, Int>,
        val longestFocusSession: LongestFocusHighlight?,
        val longestCalmGapMs: Long?,
        val topEarlyExitApps: List<EarlyExitAppRank>,
        val totalEarlyExitCount: Int,
        val totalSavedMs: Long,
        val stableLifePeriod: StableLifePeriod?,
        val ruleEvolution: RuleEvolutionSummary,
        val quarterlyShift: QuarterlyShiftInsight,
        val totalRequests: Int,
        val totalActiveDays: Int,
        val annualGarden: DigitalGardenEngine.AnnualGardenScroll,
    ) {
        val isEmpty: Boolean
            get() = completedFocusCount == 0 && totalRequests == 0 && totalEarlyExitCount == 0 &&
                ruleEvolution.totalTransitions == 0 && annualGarden.isEmpty
    }

    const val ACTION_ENABLED = 1
    const val ACTION_DISABLED = 2
    const val ACTION_AUTO_REENABLED = 3
    private const val RAPID_REOPEN_MS = 15L * 60_000L

    fun buildReport(
        year: Int,
        zoneId: ZoneId,
        focusSessions: List<FocusSessionInput>,
        usageRequests: List<UsageRequestInput>,
        extraEarlyExits: List<EarlyExitInput> = emptyList(),
        interceptionTimestamps: List<Long> = emptyList(),
        ruleChanges: List<RuleChangeInput> = emptyList(),
        sleepNights: List<SleepNightInput> = emptyList(),
        gardenEvents: List<GardenEvent> = emptyList(),
    ): AnnualReportSnapshot {
        val yearStart = LocalDate.of(year, 1, 1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val yearEnd = LocalDate.of(year + 1, 1, 1).atStartOfDay(zoneId).toInstant().toEpochMilli()

        val yearFocus = focusSessions.filter { it.startedAt in yearStart until yearEnd && it.durationMs > 0L }
        val yearRequests = usageRequests.filter { it.requestedAt in yearStart until yearEnd }
        val yearExtraExits = extraEarlyExits.filter { it.occurredAt in yearStart until yearEnd }
        val yearIntercepts = interceptionTimestamps.filter { it in yearStart until yearEnd }
        val yearRuleChanges = ruleChanges.filter { it.occurredAt in yearStart until yearEnd }
        val yearSleep = sleepNights.filter { it.wakeDate.year == year }

        val activeDates = mutableSetOf<LocalDate>()

        // 1. Focus metrics & longest continuous focus
        val completedFocus = yearFocus.filter { it.completed }
        val completedFocusCount = completedFocus.size
        val totalFocusMs = yearFocus.sumOf { it.durationMs }
        val focusByMonth = LongArray(12)
        val speciesCounts = mutableMapOf<DigitalGardenEngine.PlantSpecies, Int>()
        yearFocus.forEach { session ->
            val zdt = Instant.ofEpochMilli(session.startedAt).atZone(zoneId)
            activeDates.add(zdt.toLocalDate())
            focusByMonth[zdt.monthValue - 1] += session.durationMs / 60_000L
            speciesCounts[session.species] = (speciesCounts[session.species] ?: 0) + 1
        }
        val longestSession = yearFocus.maxWithOrNull(
            compareBy<FocusSessionInput> { it.durationMs }.thenBy { it.startedAt },
        )?.let { best ->
            LongestFocusHighlight(
                durationMs = best.durationMs,
                startedAt = best.startedAt,
                localDate = Instant.ofEpochMilli(best.startedAt).atZone(zoneId).toLocalDate(),
                label = best.label,
                species = best.species,
            )
        }

        // 2. Top voluntary early-exit apps
        val earlyExitMap = mutableMapOf<String, MutableList<EarlyExitInput>>()
        yearRequests.forEach { req ->
            activeDates.add(Instant.ofEpochMilli(req.requestedAt).atZone(zoneId).toLocalDate())
            if (req.endedEarly) {
                earlyExitMap.getOrPut(req.targetKey) { mutableListOf() }.add(
                    EarlyExitInput(
                        targetKey = req.targetKey,
                        appLabel = req.appLabel,
                        occurredAt = req.requestedAt,
                        savedDurationMs = req.savedDurationMs.coerceAtLeast(0L),
                    ),
                )
            }
        }
        yearExtraExits.forEach { exit ->
            activeDates.add(Instant.ofEpochMilli(exit.occurredAt).atZone(zoneId).toLocalDate())
            earlyExitMap.getOrPut(exit.targetKey) { mutableListOf() }.add(exit)
        }
        val topEarlyExitApps = earlyExitMap.map { (key, list) ->
            EarlyExitAppRank(
                targetKey = key,
                appLabel = list.first().appLabel.ifBlank { key },
                earlyExitCount = list.size,
                totalSavedMs = list.sumOf { it.savedDurationMs.coerceAtLeast(0L) },
            )
        }.sortedWith(
            compareByDescending<EarlyExitAppRank> { it.earlyExitCount }
                .thenByDescending { it.totalSavedMs }
                .thenBy { it.appLabel },
        )
        val totalEarlyExitCount = topEarlyExitApps.sumOf { it.earlyExitCount }
        val totalSavedMs = topEarlyExitApps.sumOf { it.totalSavedMs }
        val longestCalmGapMs = yearRequests.mapNotNull { it.requestGapMs?.takeIf { g -> g > 0L } }.maxOrNull()

        // 3. Most stable life period (best 3-hour daytime window 06..23 with highest focus-to-interruption calm ratio)
        val stablePeriod = computeMostStablePeriod(
            zoneId = zoneId,
            focusSessions = yearFocus,
            requestTimestamps = yearRequests.map { it.requestedAt },
            interceptionTimestamps = yearIntercepts,
            sleepNights = yearSleep,
        )

        // 4. Rule evolution over the year
        val ruleEvolution = computeRuleEvolution(yearRuleChanges, zoneId)

        // 5. Quarterly usage-request rhythm shift (Q1..Q4)
        val quarterlyShift = computeQuarterlyShift(yearRequests, focusByMonth, zoneId)

        // 6. Full-year Digital Garden 2.0
        val annualGarden = DigitalGardenEngine.buildAnnualScroll(gardenEvents, year, zoneId)
        annualGarden.months.forEach { m ->
            m.daySummaries.values.forEach { day ->
                runCatching { LocalDate.parse(day.localDate) }.getOrNull()?.let { activeDates.add(it) }
            }
        }

        return AnnualReportSnapshot(
            year = year,
            zoneId = zoneId,
            completedFocusCount = completedFocusCount,
            totalFocusMs = totalFocusMs,
            focusByMonthMinutes = focusByMonth.toList(),
            focusSpeciesCounts = speciesCounts.toMap(),
            longestFocusSession = longestSession,
            longestCalmGapMs = longestCalmGapMs,
            topEarlyExitApps = topEarlyExitApps.take(8),
            totalEarlyExitCount = totalEarlyExitCount,
            totalSavedMs = totalSavedMs,
            stableLifePeriod = stablePeriod,
            ruleEvolution = ruleEvolution,
            quarterlyShift = quarterlyShift,
            totalRequests = yearRequests.size,
            totalActiveDays = activeDates.size,
            annualGarden = annualGarden,
        )
    }

    /**
     * Generates a clean, sanitized Markdown summary for user-controlled local export.
     * When [includeAppNames] is false, app names are redacted to anonymous counts only.
     */
    fun toSanitizedMarkdown(
        snapshot: AnnualReportSnapshot,
        includeAppNames: Boolean = false,
        title: String = "SwipeGap ${snapshot.year} Digital Life Yearbook",
    ): String = buildString {
        appendLine("# $title")
        appendLine()
        appendLine("- Year: ${snapshot.year}")
        appendLine("- Active recorded days: ${snapshot.totalActiveDays}")
        appendLine("- Completed focus sessions: ${snapshot.completedFocusCount}")
        appendLine("- Total focus time: ${formatMinutes(snapshot.totalFocusMs / 60_000L)}")
        snapshot.longestFocusSession?.let { best ->
            appendLine("- Longest continuous focus: ${formatMinutes(best.durationMs / 60_000L)} (${best.localDate})")
        }
        appendLine("- Voluntary early exits: ${snapshot.totalEarlyExitCount} (saved ${formatMinutes(snapshot.totalSavedMs / 60_000L)})")
        if (includeAppNames && snapshot.topEarlyExitApps.isNotEmpty()) {
            appendLine()
            appendLine("## Top Voluntary Early-Exit Apps")
            snapshot.topEarlyExitApps.take(5).forEachIndexed { idx, app ->
                appendLine("${idx + 1}. ${app.appLabel}: ${app.earlyExitCount} exits (${formatMinutes(app.totalSavedMs / 60_000L)} saved)")
            }
        }
        snapshot.stableLifePeriod?.let { stable ->
            appendLine()
            appendLine("## Most Stable Period")
            appendLine("- Window: %02d:00–%02d:00".format(stable.startHour, stable.endHourExclusive))
            appendLine("- Focus in window: ${formatMinutes(stable.focusMinutesInWindow)}")
            appendLine("- Interruptions in window: ${stable.interruptionCountInWindow}")
            stable.averageSleepMinutes?.let { avg ->
                appendLine("- Average recorded sleep: ${formatMinutes(avg)}")
            }
        }
        appendLine()
        appendLine("## Rule Evolution")
        appendLine("- Total recorded transitions: ${snapshot.ruleEvolution.totalTransitions}")
        appendLine("- Enabled: ${snapshot.ruleEvolution.enabledCount}, Temporary disables: ${snapshot.ruleEvolution.tempDisabledCount}, Auto-reenables: ${snapshot.ruleEvolution.autoReenabledCount}")
        appendLine()
        appendLine("## Quarterly Request Rhythm")
        snapshot.quarterlyShift.quarters.forEach { q ->
            val gapText = q.medianGapMs?.let { formatMinutes(it / 60_000L) } ?: "—"
            appendLine("- Q${q.quarter}: ${q.requestCount} requests, median gap $gapText, rapid reopens ${q.rapidReopenCount}, focus ${formatMinutes(q.focusMinutes)}")
        }
        snapshot.quarterlyShift.biggestShiftQuarter?.let { q ->
            appendLine("- Largest quarterly rhythm shift: Q$q")
        }
        appendLine()
        appendLine("## Digital Garden ${snapshot.year}")
        appendLine("- Forest tier: ${snapshot.annualGarden.forestTier.name}")
        appendLine("- Total garden moments: ${snapshot.annualGarden.totalMoments}, blooms: ${snapshot.annualGarden.totalBlooms}, active garden days: ${snapshot.annualGarden.activeDayCount}")
        appendLine()
        appendLine("_Generated locally on device by SwipeGap. No request reasons or raw URLs included._")
    }

    private fun computeMostStablePeriod(
        zoneId: ZoneId,
        focusSessions: List<FocusSessionInput>,
        requestTimestamps: List<Long>,
        interceptionTimestamps: List<Long>,
        sleepNights: List<SleepNightInput>,
    ): StableLifePeriod? {
        if (focusSessions.isEmpty() && requestTimestamps.isEmpty() && interceptionTimestamps.isEmpty() && sleepNights.isEmpty()) {
            return null
        }
        val focusByHour = LongArray(24)
        val focusDaysByHour = Array(24) { mutableSetOf<LocalDate>() }
        focusSessions.forEach { s ->
            val zdt = Instant.ofEpochMilli(s.startedAt).atZone(zoneId)
            val h = zdt.hour.coerceIn(0, 23)
            focusByHour[h] += s.durationMs / 60_000L
            focusDaysByHour[h].add(zdt.toLocalDate())
        }
        val interruptsByHour = IntArray(24)
        (requestTimestamps + interceptionTimestamps).forEach { ts ->
            val h = Instant.ofEpochMilli(ts).atZone(zoneId).hour.coerceIn(0, 23)
            interruptsByHour[h]++
        }

        // Evaluate 3-hour windows from 06:00 to 24:00 (06..21 start)
        var bestStart = 9
        var bestScore = Double.NEGATIVE_INFINITY
        var bestFocusMin = 0L
        var bestInterrupts = 0
        var bestDays = 0

        for (start in 6..21) {
            val fMin = focusByHour[start] + focusByHour[start + 1] + focusByHour[start + 2]
            val intr = interruptsByHour[start] + interruptsByHour[start + 1] + interruptsByHour[start + 2]
            val days = (focusDaysByHour[start] + focusDaysByHour[start + 1] + focusDaysByHour[start + 2]).size
            // Prefer windows with real focus presence and low interruption friction
            val score = (fMin * 1.4) + (days * 18.0) - (intr * 14.0)
            if (score > bestScore || (score == bestScore && intr < bestInterrupts)) {
                bestScore = score
                bestStart = start
                bestFocusMin = fMin
                bestInterrupts = intr
                bestDays = days
            }
        }

        val avgSleep = sleepNights.takeIf { it.isNotEmpty() }?.let { nights ->
            nights.sumOf { it.durationMinutes } / nights.size
        }
        val sleepConsistency = computeSleepConsistency(sleepNights)

        return StableLifePeriod(
            startHour = bestStart,
            endHourExclusive = bestStart + 3,
            focusMinutesInWindow = bestFocusMin,
            interruptionCountInWindow = bestInterrupts,
            activeDaysInWindow = bestDays,
            sleepConsistencyScore = sleepConsistency,
            averageSleepMinutes = avgSleep,
        )
    }

    private fun computeSleepConsistency(nights: List<SleepNightInput>): Int? {
        if (nights.size < 3) return null
        val beds = nights.mapNotNull { it.bedtimeMinutesOfDay }.sorted()
        val wakes = nights.mapNotNull { it.wakeMinutesOfDay }.sorted()
        val bedMedian = beds.takeIf { it.isNotEmpty() }?.let { it[it.size / 2] }
        val wakeMedian = wakes.takeIf { it.isNotEmpty() }?.let { it[it.size / 2] }
        val scores = nights.mapNotNull { n ->
            val bedDev = if (n.bedtimeMinutesOfDay != null && bedMedian != null) abs(n.bedtimeMinutesOfDay - bedMedian).toLong() else null
            val wakeDev = if (n.wakeMinutesOfDay != null && wakeMedian != null) abs(n.wakeMinutesOfDay - wakeMedian).toLong() else null
            AnnualLifeMapPolicy.computeSleepRegularityScore(bedDev, wakeDev)
        }
        return scores.takeIf { it.isNotEmpty() }?.average()?.toInt()
    }

    private fun computeRuleEvolution(
        changes: List<RuleChangeInput>,
        zoneId: ZoneId,
    ): RuleEvolutionSummary {
        var enabled = 0
        var disabled = 0
        var autoReenabled = 0
        val quarterly = IntArray(4)
        val byRule = mutableMapOf<String, Pair<String, Int>>()

        changes.forEach { ev ->
            when (ev.action) {
                ACTION_ENABLED -> enabled++
                ACTION_DISABLED -> disabled++
                ACTION_AUTO_REENABLED -> autoReenabled++
            }
            val month = Instant.ofEpochMilli(ev.occurredAt).atZone(zoneId).monthValue
            quarterly[((month - 1) / 3).coerceIn(0, 3)]++
            val prev = byRule[ev.ruleKey]
            byRule[ev.ruleKey] = (prev?.first ?: ev.ruleLabel) to ((prev?.second ?: 0) + 1)
        }

        val topRule = byRule.values.maxWithOrNull(
            compareBy<Pair<String, Int>> { it.second }.thenByDescending { it.first },
        )

        return RuleEvolutionSummary(
            totalTransitions = changes.size,
            enabledCount = enabled,
            tempDisabledCount = disabled,
            autoReenabledCount = autoReenabled,
            distinctRulesAdjusted = byRule.size,
            mostAdjustedRuleLabel = topRule?.first,
            mostAdjustedRuleChanges = topRule?.second ?: 0,
            quarterlyChanges = quarterly.toList(),
        )
    }

    private fun computeQuarterlyShift(
        requests: List<UsageRequestInput>,
        focusByMonthMinutes: LongArray,
        zoneId: ZoneId,
    ): QuarterlyShiftInsight {
        val byQuarter = Array(4) { mutableListOf<UsageRequestInput>() }
        requests.forEach { req ->
            val month = Instant.ofEpochMilli(req.requestedAt).atZone(zoneId).monthValue
            byQuarter[((month - 1) / 3).coerceIn(0, 3)].add(req)
        }

        val rawCounts = IntArray(4) { byQuarter[it].size }
        val rawMedians = arrayOfNulls<Long>(4)
        val rawRapid = IntArray(4)
        val rawFocus = LongArray(4) { q ->
            focusByMonthMinutes[q * 3] + focusByMonthMinutes[q * 3 + 1] + focusByMonthMinutes[q * 3 + 2]
        }

        for (q in 0..3) {
            val gaps = byQuarter[q].mapNotNull { it.requestGapMs?.takeIf { g -> g >= 0L } }.sorted()
            rawMedians[q] = if (gaps.isEmpty()) null else gaps[gaps.size / 2]
            rawRapid[q] = byQuarter[q].count {
                val g = it.requestGapMs
                g != null && g in 0L..RAPID_REOPEN_MS
            }
        }

        val shiftScores = DoubleArray(4)
        var biggestQuarter: Int? = null
        var comparedTo: Int? = null
        var maxScore = 0.0
        var deltaCount = 0
        var deltaGap: Long? = null

        // Compare consecutive active quarters first
        for (q in 1..3) {
            if (rawCounts[q] == 0 && rawCounts[q - 1] == 0) continue
            val countDiff = abs(rawCounts[q] - rawCounts[q - 1]).toDouble()
            val denom = maxOf(1.0, rawCounts[q - 1].toDouble(), rawCounts[q].toDouble())
            val relCountShift = countDiff / denom
            val curMed = rawMedians[q]
            val prevMed = rawMedians[q - 1]
            val gapShift = if (curMed != null && prevMed != null) {
                abs(curMed - prevMed).toDouble() / maxOf(60_000.0, prevMed.toDouble())
            } else {
                0.0
            }
            val score = relCountShift * 60.0 + gapShift.coerceAtMost(2.0) * 40.0 + countDiff * 0.5
            shiftScores[q] = score
            if (score > maxScore) {
                maxScore = score
                biggestQuarter = q + 1
                comparedTo = q
                deltaCount = rawCounts[q] - rawCounts[q - 1]
                deltaGap = if (rawMedians[q] != null && rawMedians[q - 1] != null) {
                    rawMedians[q]!! - rawMedians[q - 1]!!
                } else null
            }
        }

        // If only a single quarter has data, report it only if non-empty with zero comparative delta
        val stats = (0..3).map { q ->
            QuarterRhythmStat(
                quarter = q + 1,
                requestCount = rawCounts[q],
                medianGapMs = rawMedians[q],
                rapidReopenCount = rawRapid[q],
                focusMinutes = rawFocus[q],
                shiftMagnitudeScore = shiftScores[q],
            )
        }

        return QuarterlyShiftInsight(
            quarters = stats,
            biggestShiftQuarter = biggestQuarter,
            comparedToQuarter = comparedTo,
            requestCountDelta = deltaCount,
            medianGapDeltaMs = deltaGap,
        )
    }

    private fun formatMinutes(minutes: Long): String {
        val safe = minutes.coerceAtLeast(0L)
        val h = safe / 60L
        val m = safe % 60L
        return when {
            h > 0L && m > 0L -> "${h}h ${m}m"
            h > 0L -> "${h}h"
            else -> "${m}m"
        }
    }
}
