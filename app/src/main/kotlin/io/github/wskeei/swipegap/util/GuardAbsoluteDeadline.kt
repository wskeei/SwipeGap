package io.github.wskeei.swipegap.util

import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** The preview and the eventual write share one instant, even if the device zone changes. */
internal object GuardAbsoluteDeadline {
    enum class Problem { INVALID, GAP, AMBIGUOUS, NOT_FUTURE, NOT_LATER }
    data class Choice(val offset: ZoneOffset, val instant: Long)
    data class Result(val deadline: Long? = null, val problem: Problem? = null, val choices: List<Choice> = emptyList())
    private val datePattern = Regex("""([0-9]{4,9})-([0-9]{2})-([0-9]{2})""")
    private val timePattern = Regex("""([0-9]{2}):([0-9]{2})""")

    fun resolve(date: String, time: String, zone: ZoneId, offset: ZoneOffset?, now: Long, currentEnd: Long): Result {
        val d = datePattern.matchEntire(date) ?: return Result(problem = Problem.INVALID)
        val t = timePattern.matchEntire(time) ?: return Result(problem = Problem.INVALID)
        val local = try {
            LocalDateTime.of(d.groupValues[1].toInt(), d.groupValues[2].toInt(), d.groupValues[3].toInt(),
                t.groupValues[1].toInt(), t.groupValues[2].toInt())
        } catch (_: DateTimeException) {
            return Result(problem = Problem.INVALID)
        }
        val offsets = zone.rules.getValidOffsets(local)
        if (offsets.isEmpty()) return Result(problem = Problem.GAP)
        val choices = try {
            offsets.map { Choice(it, local.toInstant(it).toEpochMilli()) }
        } catch (_: ArithmeticException) {
            return Result(problem = Problem.INVALID)
        }
        val selected = choices.singleOrNull() ?: choices.find { it.offset == offset }
            ?: return Result(problem = Problem.AMBIGUOUS, choices = choices)
        val error = validate(selected.instant, now, currentEnd)
        return Result(if (error == null) selected.instant else null, error, choices)
    }

    fun validate(instant: Long, now: Long, currentEnd: Long): Problem? = when {
        instant <= now -> Problem.NOT_FUTURE
        instant <= currentEnd -> Problem.NOT_LATER
        else -> null
    }
}
