package io.github.wskeei.swipegap.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Union measured intervals before assigning elapsed time to local calendar buckets. */
object RecordedIntervalBuckets {
    fun merged(intervals: List<Pair<Long, Long>>, start: Long, end: Long): List<Pair<Long, Long>> {
        val valid = intervals.mapNotNull { (s, e) ->
            val left = maxOf(s, start)
            val right = minOf(e, end)
            (left to right).takeIf { right > left }
        }.sortedBy { it.first }
        val result = mutableListOf<Pair<Long, Long>>()
        for ((s, e) in valid) {
            val last = result.lastOrNull()
            if (last != null && s <= last.second) {
                result[result.lastIndex] = last.first to maxOf(last.second, e)
            } else {
                result.add(s to e)
            }
        }
        return result
    }

    fun uncovered(start: Long, end: Long, covered: List<Pair<Long, Long>>): List<Pair<Long, Long>> {
        if (end <= start) return emptyList()
        var cursor = start
        val result = mutableListOf<Pair<Long, Long>>()
        for ((left, right) in merged(covered, start, end)) {
            if (left > cursor) result.add(cursor to left)
            cursor = maxOf(cursor, right)
        }
        if (cursor < end) result.add(cursor to end)
        return result
    }

    fun byDay(intervals: List<Pair<Long, Long>>, year: Int, zone: ZoneId): Map<LocalDate, Long> {
        val yearStart = LocalDate.of(year, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val yearEnd = LocalDate.of(year + 1, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val result = mutableMapOf<LocalDate, Long>()
        for ((start, end) in merged(intervals, yearStart, yearEnd)) {
            var cursor = start
            while (cursor < end) {
                val date = Instant.ofEpochMilli(cursor).atZone(zone).toLocalDate()
                val next = minOf(end, date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
                result[date] = (result[date] ?: 0L) + next - cursor
                cursor = next
            }
        }
        return result
    }

    fun byHour(intervals: List<Pair<Long, Long>>, zone: ZoneId): Map<Pair<LocalDate, Int>, Long> {
        val result = mutableMapOf<Pair<LocalDate, Int>, Long>()
        for ((start, end) in merged(intervals, Long.MIN_VALUE, Long.MAX_VALUE)) {
            var cursor = start
            while (cursor < end) {
                val instant = Instant.ofEpochMilli(cursor)
                val local = instant.atZone(zone)
                val elapsedInHour = (local.minute * 60L + local.second) * 1_000L + local.nano / 1_000_000L
                val nextHour = cursor + 3_600_000L - elapsedInHour
                val transition = zone.rules.nextTransition(instant)?.instant?.toEpochMilli() ?: Long.MAX_VALUE
                val next = minOf(end, nextHour, transition)
                val key = local.toLocalDate() to local.hour
                result[key] = (result[key] ?: 0L) + next - cursor
                cursor = next
            }
        }
        return result
    }
}
