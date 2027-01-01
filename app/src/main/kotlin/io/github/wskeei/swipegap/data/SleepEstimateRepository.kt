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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private val historyRevision = MutableStateFlow(0L)
internal val sleepHistoryChanges = historyRevision.asStateFlow()

// Presentation token: two mounts of the same persisted check must not conflate.
internal class MorningWakePrompt(
    val check: MorningCheckIn,
    val autoEstimateEnabled: Boolean,
)

class SleepEstimateRepository(context: Context) {

    private val appContext = context.applicationContext
    private val file by lazy { AtomicFile(File(appContext.noBackupFilesDir, "sleep-estimates.tsv")) }

    private val stateFile by lazy {
        AtomicFile(File(appContext.noBackupFilesDir, "sleep-detector-state.tsv"))
    }

    val supportsAutomatic: Boolean
        get() = appContext.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    suspend fun napSettings() = access { read().napSettings }

    suspend fun setNapSettings(settings: NapSettings) = access {
        require(settings.valid() && (!settings.napTrackingEnabled || supportsAutomatic))
        val current = read()
        val guard = current.napCheck?.let { current.naps[it.date]?.source == NapSource.GUARD } == true
        save(current.copy(
            napSettings = settings,
            napOff = null,
            napCheck = current.napCheck?.takeIf { settings.napTrackingEnabled || guard },
        ))
    }

    suspend fun nap(date: LocalDate) = access { settleMorning().day(date, ZoneId.systemDefault()).nap }

    suspend fun saveManualNap(date: LocalDate, startTime: LocalTime, endTime: LocalTime) = access {
        val current = read()
        val zone = current.naps[date]?.zone ?: ZoneId.systemDefault()
        fun instant(time: LocalTime) = date.atTime(time).atZone(zone).also {
            require(it.toLocalTime() == time)
        }.toInstant().toEpochMilli()
        val row = NapRecord(date, instant(startTime), instant(endTime), NapSource.MANUAL, zone)
        require(row.valid() && row.durationMinutes in 1..180 && row.endAtEpochMs <= System.currentTimeMillis())
        replaceNap(current, row)
    }

    suspend fun deleteNap(date: LocalDate) = access {
        replaceNap(read(), NapRecord(date, 0, 0, NapSource.MANUAL, ZoneId.systemDefault(), isDeleted = true))
    }

    private fun replaceNap(current: SleepEstimateHistory, row: NapRecord) {
        save(current.copy(
            naps = current.naps + (row.date to row),
            napCheck = current.napCheck?.takeUnless { it.date == row.date },
        ))
    }

    internal suspend fun pendingNap() = access { settleMorning().napCheck }

    internal suspend fun observeNap(at: SleepSignalTime, guard: NapRecord? = null) = access {
        val current = read()
        val next = if (guard == null && !supportsAutomatic && current.napOff != null) {
            current.copy(napOff = null)
        } else NapWakeCheckInPolicy.observe(current, at, guard)
        if (current != next) save(next)
        next.napCheck
    }

    internal suspend fun napPrompt() = access {
        val current = settleMorning()
        val check = current.napCheck ?: return@access null
        val row = current.naps[check.date] ?: return@access null
        if (row.protectedRecord || row.source == NapSource.AUTOMATIC &&
            (!current.napSettings.napTrackingEnabled || NapEstimatePolicy.overlapsNight(current, row))
        ) return@access null
        if (check.status != MorningStatus.PENDING || check.awaitingScreenOff ||
            check.zone != ZoneId.systemDefault() || check.date != LocalDate.now() || check.observedAt > Instant.now()
        ) return@access null
        MorningWakePrompt(check, current.napSettings.napTrackingEnabled)
    }

    internal suspend fun morningEnabled() = access { read().morningEnabled }

    internal suspend fun enableMorning(enabled: Boolean) = access {
        val current = read()
        val next = MorningWakeCheckInPolicy.setEnabled(current, enabled)
        if (next != current) save(next)
    }

    private fun settleMorning(): SleepEstimateHistory {
        val current = read()
        val now = Instant.now()
        val settled = NapWakeCheckInPolicy.settle(MorningWakeCheckInPolicy.settle(current, now), now)
        if (settled != current) save(settled)
        return read()
    }

    internal suspend fun pendingMorning() = access { settleMorning().morning }

    internal suspend fun morningPrompt(completedBed: Instant?, unlocked: Boolean, observed: SleepSignalTime) = access {
        ensureObservation()
        val at = now()
        val history = settleMorning()
        val bed = if (history.trackingEnabled && canObserveUnlock()) detector.morningBedtime(at) else null
        if (observed.zone != at.zone || observed.time > at.time ||
            !MorningWakeCheckInPolicy.inWindow(at.time, at.zone)
        ) return@access null
        val check = MorningWakeCheckInPolicy.prompt(history, observed.time, at.zone, bed, completedBed, unlocked)
            ?: return@access null
        if (check != history.morning) save(history.copy(morning = check))
        if (bed != null && detector.exportCheckpoint()?.userPresent == null) {
            updateDetector { detector.observe(SleepScreenSignal.USER_PRESENT, at) }
        }
        MorningWakePrompt(check, history.trackingEnabled)
    }

    internal suspend fun morningScreenOff(at: SleepSignalTime, secure: Boolean) = access {
        val history = settleMorning()
        val next = NapWakeCheckInPolicy.screenOff(history, at, secure && supportsAutomatic).copy(
            morning = MorningWakeCheckInPolicy.screenOff(history.morning),
        )
        if (history != next) save(next)
    }

    internal suspend fun answerMorning(check: MorningCheckIn, status: MorningStatus, wake: Instant?) = access {
        val at = now()
        if (at.zone != check.zone) return@access false
        val next = MorningWakeCheckInPolicy.answer(read(), check, at.time, status, wake)
            ?: return@access false
        save(next)
        if (check.kind == CheckInKind.NIGHT_WAKE && status == MorningStatus.SNOOZED) {
            val before = detector.exportCheckpoint()
            detector.snoozeMorning()
            persistCheckpoint(before)
        }
        true
    }

    suspend fun isTrackingEnabled(): Boolean = access { read().trackingEnabled }

    suspend fun setTrackingEnabled(enabled: Boolean) = access {
        require(!enabled || supportsAutomatic)
        val current = read()
        if (enabled != current.trackingEnabled) {
            val retained = current.morning?.takeIf {
                it.status == MorningStatus.CONFIRMED || it.status == MorningStatus.SKIPPED
            }
            save(current.copy(trackingEnabled = enabled, morning = retained))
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
        val current = settleMorning()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        List(days) { index ->
            val date = today.minusDays(index.toLong())
            current.day(date, zone)
        }
    }

    /**
     * Read-only view of all stored sleep records (automatic within retention + manual corrections)
     * whose wakeDate falls within the specified calendar [year]. Does not alter retention or
     * trigger additional tracking.
     */
    suspend fun loadYear(year: Int): List<SleepEstimateDay> = access {
        val current = MorningWakeCheckInPolicy.settle(read(), Instant.now())
        val zone = ZoneId.systemDefault()
        val start = LocalDate.of(year, 1, 1)
        val end = LocalDate.of(year, 12, 31)
        val dates = (current.manual.keys + current.automatic.keys)
            .filter { !it.isBefore(start) && !it.isAfter(end) }
            .sorted()
        dates.mapNotNull { date ->
            current.day(date, zone).takeIf { it.source != SleepEstimateSource.MISSING }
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

    internal fun observeScreenBroadcast(action: String): SleepScreenSignal? {
        val stamp = trackingGeneration
        if (action != Intent.ACTION_SCREEN_OFF && action != Intent.ACTION_USER_PRESENT &&
            action != Intent.ACTION_SCREEN_ON
        ) return null
        val signal = when {
            !supportsAutomatic -> SleepScreenSignal.LOST_LOCK
            action == Intent.ACTION_SCREEN_OFF &&
                appContext.getSystemService(PowerManager::class.java)?.isInteractive == false ->
                SleepScreenSignal.SCREEN_OFF
            action != Intent.ACTION_SCREEN_OFF && canObserveUnlock() -> SleepScreenSignal.USER_PRESENT
            else -> return null
        }
        if (stamp != null) screenEvents.trySend(ScreenEvent(signal, now(), stamp))
        return signal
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
            naps = history.naps.filter { (date, row) -> date >= threshold || row.isManual && !row.isDeleted },
            automatic = history.automatic.filterKeys { it >= threshold },
            dismissed = history.dismissed.filterTo(mutableSetOf()) { it >= threshold },
        )
        writeAtomic(file, encodeSleepHistory(retained))
        cached = retained
        historyRevision.value++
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
