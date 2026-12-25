package io.github.wskeei.swipegap.data

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock
import android.util.AtomicFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class SleepEstimateRepository(context: Context) {

    private val appContext = context.applicationContext
    private val file by lazy { AtomicFile(File(appContext.noBackupFilesDir, "sleep-estimates.tsv")) }

    private val stateFile by lazy {
        AtomicFile(File(appContext.noBackupFilesDir, "sleep-detector-state.tsv"))
    }

    val supportsAutomatic: Boolean
        get() = appContext.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    suspend fun isTrackingEnabled(): Boolean = access { read().trackingEnabled }

    suspend fun setTrackingEnabled(enabled: Boolean) = access {
        require(!enabled || supportsAutomatic)
        val current = read()
        if (enabled != current.trackingEnabled) {
            save(current.copy(trackingEnabled = enabled))
            detector.reset(enabledFromUi = enabled && canObserveUnlock())
            stateFile.delete()
            generation++
            trackingGeneration = generation.takeIf { enabled }
        }
    }

    /** Returns newest days first. Missing signal means an empty row, not a zero-hour sleep. */
    suspend fun loadRecent(days: Int = 14): List<SleepEstimateDay> = access {
        require(days in 1..MAX_RECENT_DAYS)
        val history = read()
        if (history.trackingEnabled) {
            ensureObservation()
            if (!supportsAutomatic) {
                detector.reset()
                stateFile.delete()
            } else if (canObserveUnlock()) {
                updateDetector { detector.evaluateActive(now()) }
            }
        }
        val current = read()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        List(days) { index ->
            val date = today.minusDays(index.toLong())
            current.day(date, zone)
        }
    }

    suspend fun getGoalConfig(): SleepGoalConfig = access { read().goal }

    suspend fun setGoalConfig(config: SleepGoalConfig) = access {
        require(config.isValid())
        val current = read()
        if (current.goal != config) save(current.copy(goal = config))
    }

    suspend fun deleteRecord(wakeDate: LocalDate) = access {
        val current = read()
        if (wakeDate in current.manual || wakeDate in current.automatic) save(current.deleteRecord(wakeDate))
    }

    suspend fun setCorrection(wakeDate: LocalDate, bedtime: Instant, wakeTime: Instant) = access {
        val current = read()
        // Preserve the local times shown in the row even if the device later changes timezone.
        val zone = current.manual[wakeDate]?.zoneId ?: current.automatic[wakeDate]?.zoneId
        ?: ZoneId.systemDefault()
        require(isValidManualSleep(wakeDate, bedtime, wakeTime, zone, Instant.now()))
        val correction = SleepEstimateDay(wakeDate, bedtime, wakeTime, SleepEstimateSource.MANUAL, zone)
        save(
            current.copy(
                manual = current.manual + (wakeDate to correction),
                dismissed = current.dismissed - wakeDate,
            )
        )
    }

    suspend fun clearCorrection(wakeDate: LocalDate) = access {
        val current = read()
        if (wakeDate in current.manual || wakeDate in current.dismissed) {
            save(current.clearCorrection(wakeDate))
        }
    }

    suspend fun recordSleepModeSession(startEpochMs: Long, endEpochMs: Long, zoneId: ZoneId) = access {
        val record = SleepModePolicy.buildCompletedSleepRecord(startEpochMs, endEpochMs, zoneId)
            ?: return@access
        val current = read()
        save(
            current.copy(
                automatic = current.automatic + (record.wakeDate to record),
                dismissed = current.dismissed - record.wakeDate,
            )
        )
    }

    private fun now() = SleepSignalTime(Instant.now(), SystemClock.elapsedRealtime(), ZoneId.systemDefault())

    private fun ensureObservation() {
        if (trackingGeneration != null || !read().trackingEnabled) return
        trackingGeneration = ++generation
        if (!supportsAutomatic) {
            stateFile.delete()
            return
        }
        val checkpoint = try {
            stateFile.openRead().bufferedReader().use { decodeSleepCheckpoint(it.readLines()) }
        } catch (_: IOException) {
            null
        }
        if (checkpoint != null && checkpoint.lastSignal?.let { now().follows(it) } == true) {
            // A screen-off may have been missed while the process was dead.
            if (checkpoint.userPresent != null && !canObserveUnlock()) {
                detector.restoreCheckpoint(checkpoint.copy(userPresent = null))
                persistCheckpoint(checkpoint)
            } else {
                detector.restoreCheckpoint(checkpoint)
            }
        } else {
            stateFile.delete()
        }
    }

    private fun updateDetector(transition: () -> SleepEstimateDay?) {
        val before = detector.exportCheckpoint()
        val estimate = transition()
        if (estimate != null) {
            val current = read()
            val date = estimate.wakeDate
            if (date !in current.automatic && date !in current.dismissed) {
                try {
                    save(current.copy(automatic = current.automatic + (date to estimate)))
                } catch (failure: IOException) {
                    before?.let(detector::restoreCheckpoint)
                    throw failure
                }
            }
        }
        persistCheckpoint(before)
    }

    private fun persistCheckpoint(before: SleepDetectorCheckpoint?) {
        val after = detector.exportCheckpoint()
        if (before == after) return
        if (after == null || after.lastOff == null) {
            stateFile.delete()
        } else {
            try {
                writeAtomic(stateFile, encodeSleepCheckpoint(after))
            } catch (_: IOException) {
                // Never resume a stale unlock after a failed checkpoint update.
                stateFile.delete()
            }
        }
    }

    /** Reuse the process-wide screen receiver and serialize transitions with UI reads. */
    internal fun startObservation(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            try {
                mutex.withLock {
                    ensureObservation()
                }
            } catch (_: IOException) {
                // Leave tracking disabled until storage can be read.
            }
            for (event in screenEvents) {
                try {
                    mutex.withLock {
                        if (event.generation == trackingGeneration) {
                            updateDetector { detector.observe(event.signal, event.at) }
                            if (event.signal == SleepScreenSignal.LOST_LOCK) stateFile.delete()
                        }
                    }
                } catch (_: IOException) {
                    // A failed write must not promote a partial record.
                }
            }
        }
    }

    internal fun observeScreenBroadcast(action: String) {
        val stamp = trackingGeneration ?: return
        if (action != Intent.ACTION_SCREEN_OFF && action != Intent.ACTION_USER_PRESENT &&
            action != Intent.ACTION_SCREEN_ON
        ) return
        val signal = when {
            !supportsAutomatic -> SleepScreenSignal.LOST_LOCK
            action == Intent.ACTION_SCREEN_OFF &&
                appContext.getSystemService(PowerManager::class.java)?.isInteractive == false ->
                SleepScreenSignal.SCREEN_OFF
            action != Intent.ACTION_SCREEN_OFF && canObserveUnlock() -> SleepScreenSignal.USER_PRESENT
            else -> return
        }
        val at = now()
        screenEvents.trySend(ScreenEvent(signal, at, stamp))
    }

    private fun canObserveUnlock(): Boolean {
        val keyguard = appContext.getSystemService(KeyguardManager::class.java) ?: return false
        val power = appContext.getSystemService(PowerManager::class.java) ?: return false
        return power.isInteractive && keyguard.isDeviceSecure &&
            !keyguard.isDeviceLocked && !keyguard.isKeyguardLocked
    }

    private suspend fun <T> access(block: () -> T): T =
        withContext(Dispatchers.IO) { mutex.withLock { block() } }

    private fun read(): SleepEstimateHistory {
        cached?.let { return it }
        val lines = try {
            file.openRead().bufferedReader().use { it.readLines() }
        } catch (_: FileNotFoundException) {
            emptyList()
        }
        return decodeSleepHistory(lines).also { cached = it }
    }

    private fun save(history: SleepEstimateHistory) {
        val threshold = LocalDate.now().minusDays(MAX_RECENT_DAYS - 1L)
        val retained = history.copy(
            automatic = history.automatic.filterKeys { it >= threshold },
            dismissed = history.dismissed.filterTo(mutableSetOf()) { it >= threshold },
        )
        writeAtomic(file, encodeSleepHistory(retained))
        cached = retained
    }

    private fun writeAtomic(file: AtomicFile, data: String) {
        val stream = file.startWrite()
        try {
            stream.write(data.toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (failure: IOException) {
            file.failWrite(stream)
            throw failure
        }
    }

    private data class ScreenEvent(
        val signal: SleepScreenSignal,
        val at: SleepSignalTime,
        val generation: Long,
    )

    private companion object {
        const val MAX_RECENT_DAYS = 90
        val mutex = Mutex()
        val detector = SleepEstimateDetector()
        val screenEvents = Channel<ScreenEvent>(Channel.UNLIMITED)
        var cached: SleepEstimateHistory? = null
        var generation = 0L
        @Volatile var trackingGeneration: Long? = null
    }
}

internal fun decodeSleepHistory(lines: List<String>): SleepEstimateHistory {
    val enabled = lines.firstOrNull() == "enabled\t1"
    val automatic = mutableMapOf<LocalDate, SleepEstimateDay>()
    val manual = mutableMapOf<LocalDate, SleepEstimateDay>()
    val dismissed = mutableSetOf<LocalDate>()
    var goal = SleepGoalConfig()
    lines.drop(1).forEach { line ->
        val fields = line.split('\t')
        when (fields.first()) {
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
    return SleepEstimateHistory(enabled, automatic, manual, dismissed, goal)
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

internal fun encodeSleepHistory(history: SleepEstimateHistory): String = buildString {
    appendLine("enabled\t" + if (history.trackingEnabled) "1" else "0")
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

internal fun encodeSleepCheckpoint(state: SleepDetectorCheckpoint): String = buildString {
    fun stamp(time: SleepSignalTime?) = time?.let { "${it.time.toEpochMilli()}:${it.elapsedMillis}" } ?: "-"
    appendLine("${state.lastSignal!!.zone.id}\t${state.justEnabled}\t${state.nightWakeCount}")
    appendLine("${stamp(state.lastSignal)}\t${stamp(state.lastOff)}\t${stamp(state.userPresent)}")
    state.morningCandidates.forEach { appendLine("${stamp(it.start)}\t${stamp(it.end)}") }
}

internal fun decodeSleepCheckpoint(lines: List<String>): SleepDetectorCheckpoint? = runCatching {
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
