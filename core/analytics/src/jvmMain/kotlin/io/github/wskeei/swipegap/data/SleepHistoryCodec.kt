package io.github.wskeei.swipegap.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

fun decodeSleepHistory(lines: List<String>): SleepEstimateHistory {
    val enabled = lines.firstOrNull() == "enabled\t1"
    val automatic = mutableMapOf<LocalDate, SleepEstimateDay>()
    val manual = mutableMapOf<LocalDate, SleepEstimateDay>()
    val dismissed = mutableSetOf<LocalDate>()
    var morningEnabled = true
    var morning: MorningCheckIn? = null
    var goal = SleepGoalConfig()
    lines.drop(1).forEach { line ->
        val fields = line.split('\t')
        when (fields.first()) {
            "morning" -> morningEnabled = fields.getOrNull(1) == "1"
            "check" -> morning = runCatching {
                require(fields.size == 8)
                val date = LocalDate.parse(fields[1])
                val zone = ZoneId.of(fields[2])
                val bed = Instant.ofEpochMilli(fields[3].toLong())
                val observed = Instant.ofEpochMilli(fields[4].toLong())
                require(isValidManualSleep(date, bed, observed, zone, observed))
                val status = MorningStatus.valueOf(fields[5])
                val action = fields[6].takeUnless { it == "-" }?.toLong()?.let(Instant::ofEpochMilli)
                require((status == MorningStatus.PENDING) == (action == null))
                MorningCheckIn(date, zone, bed, observed, status, action, fields[7].toBooleanStrict())
            }.getOrNull()
            "goal" -> if (fields.size == 4 && fields[1] in listOf("0", "1")) {
                val bed = fields[2].toIntOrNull() ?: return@forEach
                val wake = fields[3].toIntOrNull() ?: return@forEach
                val config = SleepGoalConfig(fields[1] == "1", bed, wake)
                if (config.isValid()) goal = config
            }
            "D" -> if (fields.size == 2) {
                runCatching { LocalDate.parse(fields[1]) }.getOrNull()?.let { dismissed.add(it) }
            }
            else -> decodeDay(fields)?.let { day ->
                val map = if (day.source == SleepEstimateSource.MANUAL) manual else automatic
                map[day.wakeDate] = day
            }
        }
    }
    return SleepEstimateHistory(enabled, automatic, manual, dismissed, goal, morningEnabled, morning)
}

private fun decodeDay(fields: List<String>): SleepEstimateDay? {
    if (fields.size !in 5..6) return null
    val source = when (fields[0]) {
        "A" -> SleepEstimateSource.AUTOMATIC
        "M" -> SleepEstimateSource.MANUAL
        else -> return null
    }
    return runCatching {
        val date = LocalDate.parse(fields[1])
        val bed = Instant.ofEpochMilli(fields[2].toLong())
        val wake = Instant.ofEpochMilli(fields[3].toLong())
        val zone = ZoneId.of(fields[4])
        val count = if (source == SleepEstimateSource.AUTOMATIC && fields.size == 6) {
            fields[5].toInt().also { require(it >= 0) }
        } else 0
        SleepEstimateDay(date, bed, wake, source, zone, count)
            .takeIf { isValidManualSleep(date, bed, wake, zone, now = wake) }
    }.getOrNull()
}

fun encodeSleepHistory(history: SleepEstimateHistory): String = buildString {
    appendLine("enabled\t" + if (history.trackingEnabled) "1" else "0")
    appendLine("morning\t" + if (history.morningEnabled) "1" else "0")
    history.morning?.run {
        append("check\t$date\t${zone.id}\t${bedtimeAt.toEpochMilli()}\t${observedAt.toEpochMilli()}")
        appendLine("\t$status\t${actionAt?.toEpochMilli() ?: "-"}\t$awaitingScreenOff")
    }
    with(history.goal) {
        appendLine("goal\t${if (enabled) 1 else 0}\t$targetBedtimeMinutes\t$targetWakeMinutes")
    }
    history.dismissed.sorted().forEach { appendLine("D\t$it") }
    listOf("A" to history.automatic, "M" to history.manual).forEach { (kind, records) ->
        records.toSortedMap().values.forEach { day ->
            append("$kind\t${day.wakeDate}\t${day.bedtime!!.toEpochMilli()}\t")
            append("${day.wakeTime!!.toEpochMilli()}\t${day.zoneId.id}")
            if (kind == "A") append("\t${day.nightWakeCount}")
            appendLine()
        }
    }
}

fun encodeSleepCheckpoint(state: SleepDetectorCheckpoint): String = buildString {
    fun stamp(time: SleepSignalTime?) = time?.let { "${it.time.toEpochMilli()}:${it.elapsedMillis}" } ?: "-"
    appendLine("${state.lastSignal!!.zone.id}\t${state.justEnabled}\t${state.nightWakeCount}")
    appendLine("${stamp(state.lastSignal)}\t${stamp(state.lastOff)}\t${stamp(state.userPresent)}")
    state.morningCandidates.forEach { appendLine("${stamp(it.start)}\t${stamp(it.end)}") }
}

fun decodeSleepCheckpoint(lines: List<String>): SleepDetectorCheckpoint? = runCatching {
    require(lines.size in 2..10)
    val (id, enabled, count) = lines.first().split('\t')
    val zone = ZoneId.of(id)
    fun stamp(value: String): SleepSignalTime {
        val (wall, elapsed) = value.split(':')
        return SleepSignalTime(Instant.ofEpochMilli(wall.toLong()), elapsed.toLong(), zone)
    }
    val (signal, off, present) = lines[1].split('\t')
    val bed = stamp(off)
    val last = stamp(signal)
    val use = present.takeUnless { it == "-" }?.let(::stamp)
    require(last.follows(bed) && (use == null || use == last))
    var cursor = bed
    val candidates = lines.drop(2).map {
        val (start, end) = it.split('\t').map(::stamp)
        require(start.follows(cursor) && end.follows(start) && last.follows(end))
        cursor = end
        MorningCandidate(start, end)
    }
    val interruptions = count.toInt()
    require(interruptions >= 0)
    SleepDetectorCheckpoint(last, bed, use, enabled.toBooleanStrict(), interruptions, candidates)
}.getOrNull()
