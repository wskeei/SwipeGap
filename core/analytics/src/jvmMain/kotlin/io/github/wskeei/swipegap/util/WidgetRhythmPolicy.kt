package io.github.wskeei.swipegap.util

object WidgetRhythmPolicy {
    enum class RhythmBarKind { EMPTY, FOCUS, USAGE, INTERCEPT, PROTECTED_MIX }

    data class HourlyRhythmInput(
        val hour: Int,
        val focusMinutes: Int,
        val usageMinutes: Int,
        val interruptionCount: Int,
        val resistCount: Int,
    )

    data class RhythmBarSlot(val hour: Int, val kind: RhythmBarKind, val intensity: Float)

    enum class RhythmHighlightKind { SAVED_TIME, USAGE_RATIO, VOLUNTARY_WINS, FOCUS_TIME, QUIET_DAY }

    data class DailyRhythmMetrics(
        val voluntaryWins: Int,
        val savedDurationMs: Long,
        val averageUsageRatio: Double?,
        val formattedUsageRatio: String?,
        val focusMinutes: Int,
        val usageMinutes: Int,
        val interruptionCount: Int,
        val highlightKind: RhythmHighlightKind,
        val slots: List<RhythmBarSlot>,
    )

    fun buildHourlySlots(buckets: List<HourlyRhythmInput>): List<RhythmBarSlot> {
        val byHour = buckets.groupBy { it.hour }
        return List(24) { hour ->
            val rows = byHour[hour].orEmpty()
            fun total(field: (HourlyRhythmInput) -> Int) =
                rows.sumOf { field(it).coerceAtLeast(0).toLong() }

            val focus = total { it.focusMinutes }
            val usage = total { it.usageMinutes }
            val interrupts = total { it.interruptionCount }
            val wins = total { it.resistCount }
            val kind = when {
                wins > 0 || (focus > 0 && (usage > 0 || interrupts > 0)) -> RhythmBarKind.PROTECTED_MIX
                focus > 0 -> RhythmBarKind.FOCUS
                interrupts > 0 -> RhythmBarKind.INTERCEPT
                usage > 0 -> RhythmBarKind.USAGE
                else -> RhythmBarKind.EMPTY
            }
            // Time fills a bar in one hour, discrete events in six occurrences.
            val intensity = maxOf((focus + usage) / 60f, (interrupts + wins) / 6f)
            RhythmBarSlot(hour, kind, intensity.coerceIn(0f, 1f))
        }
    }

    fun summarize(
        buckets: List<HourlyRhythmInput>,
        usageSamples: List<UsageRequestRhythmPolicy.Sample>,
        voluntaryWins: Int,
        savedDurationMs: Long,
        totalFocusMs: Long,
        totalUsageMs: Long,
        totalInterruptions: Int,
    ): DailyRhythmMetrics {
        fun minutes(ms: Long) = (ms / 60_000L).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
        val ratio = UsageRequestRhythmPolicy.averageRatio(usageSamples)
        val highlight = when {
            savedDurationMs > 0 -> RhythmHighlightKind.SAVED_TIME
            ratio != null -> RhythmHighlightKind.USAGE_RATIO
            voluntaryWins > 0 -> RhythmHighlightKind.VOLUNTARY_WINS
            totalFocusMs >= 60_000 -> RhythmHighlightKind.FOCUS_TIME
            else -> RhythmHighlightKind.QUIET_DAY
        }
        return DailyRhythmMetrics(
            voluntaryWins.coerceAtLeast(0), savedDurationMs.coerceAtLeast(0), ratio,
            UsageRequestRhythmPolicy.formatRatio(ratio), minutes(totalFocusMs), minutes(totalUsageMs),
            totalInterruptions.coerceAtLeast(0), highlight, buildHourlySlots(buckets),
        )
    }
}
