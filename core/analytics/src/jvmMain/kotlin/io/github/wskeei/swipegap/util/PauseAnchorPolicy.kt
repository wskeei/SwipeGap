package io.github.wskeei.swipegap.util

import java.math.BigInteger

object PauseAnchorPolicy {
    enum class IntervalComparison { NO_BASELINE, ABOVE_AVERAGE, NEAR_AVERAGE, BELOW_AVERAGE }

    data class AnchorQuotaSnapshot(
        val usedRequests: Int,
        val maxRequests: Int?,
        val usedMinutes: Int,
        val maxMinutes: Int?,
        val remainingRequests: Int?,
        val remainingMinutes: Int?,
        val remainingFraction: Float?,
        val isExhausted: Boolean,
    )

    data class PauseAnchorEvaluation(
        val elapsedMs: Long?,
        val lastActivityEpochMs: Long?,
        val sevenDayAverageGapMs: Long?,
        val sampleCount: Int,
        val comparison: IntervalComparison,
        val quota: AnchorQuotaSnapshot?,
    )

    fun evaluate(
        nowEpochMs: Long,
        lastActivityEpochMs: Long?,
        sevenDayGapSamplesMs: List<Long>,
        quota: AnchorQuotaSnapshot?,
    ): PauseAnchorEvaluation {
        val elapsed = lastActivityEpochMs?.let {
            if (nowEpochMs <= it) 0L else (nowEpochMs - it).takeIf { delta -> delta >= 0 } ?: Long.MAX_VALUE
        }
        val samples = sevenDayGapSamplesMs.filter { it > 0 }
        val average = if (samples.isEmpty()) null else
            (samples.sumOf { BigInteger.valueOf(it) } / BigInteger.valueOf(samples.size.toLong())).toLong()
        val comparison = if (elapsed == null || average == null) {
            IntervalComparison.NO_BASELINE
        } else {
            val scaled = BigInteger.valueOf(elapsed) * BigInteger.valueOf(100)
            val baseline = BigInteger.valueOf(average)
            when {
                scaled >= baseline * BigInteger.valueOf(110) -> IntervalComparison.ABOVE_AVERAGE
                scaled >= baseline * BigInteger.valueOf(85) -> IntervalComparison.NEAR_AVERAGE
                else -> IntervalComparison.BELOW_AVERAGE
            }
        }
        return PauseAnchorEvaluation(elapsed, lastActivityEpochMs, average, samples.size, comparison, quota)
    }

    // A negative base is valid when the interval began before the last boot.
    fun chronometerBase(elapsedRealtimeNowMs: Long, elapsedMs: Long): Long =
        elapsedRealtimeNowMs.coerceAtLeast(0) - elapsedMs.coerceAtLeast(0)

    fun countdownChronometerBase(elapsedRealtimeNowMs: Long, remainingMs: Long): Long {
        val now = elapsedRealtimeNowMs.coerceAtLeast(0)
        return now + remainingMs.coerceIn(0, Long.MAX_VALUE - now)
    }

    fun computeRemainingFraction(
        remainingRequests: Int?,
        maxRequests: Int?,
        remainingMinutes: Int?,
        maxMinutes: Int?,
    ): Float? {
        fun ratio(left: Int?, limit: Int?) = if (left == null || limit == null || limit <= 0) null
            else (left.toFloat() / limit).coerceIn(0f, 1f)
        return listOfNotNull(ratio(remainingRequests, maxRequests), ratio(remainingMinutes, maxMinutes)).minOrNull()
    }
}
