package io.github.wskeei.swipegap.a11y

import android.app.KeyguardManager
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.CheckInKind
import io.github.wskeei.swipegap.data.NapRecord
import io.github.wskeei.swipegap.data.NapSource
import io.github.wskeei.swipegap.data.NapCompletion
import io.github.wskeei.swipegap.store.sleepModeFlow
import kotlinx.coroutines.flow.update
import io.github.wskeei.swipegap.data.SleepScreenSignal
import io.github.wskeei.swipegap.data.SleepSignalTime
import io.github.wskeei.swipegap.data.MorningCheckIn
import io.github.wskeei.swipegap.data.MorningStatus
import io.github.wskeei.swipegap.data.MorningWakeCheckInPolicy
import io.github.wskeei.swipegap.data.MorningWakePrompt
import io.github.wskeei.swipegap.data.SleepEstimateRepository
import io.github.wskeei.swipegap.notif.MORNING_NOTIFICATION
import io.github.wskeei.swipegap.notif.morningNotification
import io.github.wskeei.swipegap.policy.InterventionVerdict
import io.github.wskeei.swipegap.service.MorningWakeOverlayService
import io.github.wskeei.swipegap.util.localizedCoreText
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** All claims run on the main thread, before starting asynchronous disk I/O. */
internal class MorningWakeAnswerClaim {
    private var claimed: MorningWakePrompt? = null

    fun tryClaim(current: MorningWakePrompt?, source: MorningWakePrompt): Boolean {
        if (current !== source || claimed === source) return false
        claimed = source
        return true
    }

    fun clear() { claimed = null }
}

/** Process-wide, non-blocking prompt. A new screen cycle invalidates in-flight mounts. */
internal object MorningWakeCoordinator {
    private val repository by lazy { SleepEstimateRepository(app) }
    private val serial = Mutex()
    private val visible = MutableStateFlow<MorningWakePrompt?>(null)
    val prompt = visible.asStateFlow()
    private val dialog = MutableStateFlow<MorningWakePrompt?>(null)
    val foregroundPrompt = dialog.asStateFlow()
    private var foreground = false
    private var cycle = 0L
    private var awaitingUnlock = false
    private val answers = MorningWakeAnswerClaim()
    private var timeout: Job? = null
    private var napSettlement: Job? = null
    private var notificationKind: CheckInKind? = null
    private var settlement: Job? = null
    private var activeProbe: Job? = null
    private var overlayRequested = false
    private var notificationDate: LocalDate? = null

    private fun enqueue(reportFailure: Boolean = false, block: suspend () -> Unit) {
        appScope.launch {
            serial.withLock {
                try {
                    block()
                } catch (_: IOException) {
                    // A failed write leaves the prompt retryable.
                    if (reportFailure) toast(localizedCoreText(R.string.morning_error))
                }
            }
        }
    }

    fun init() = enqueue {
        val night = repository.pendingMorning()
        val nap = repository.pendingNap()
        night?.let(::schedule)
        nap?.let(::schedule)
        if (night == null && nap == null) cancelNotification()
    }

    private fun schedule(check: MorningCheckIn) {
        if (check.kind == CheckInKind.NAP_WAKE) {
            napSettlement?.cancel()
            napSettlement = appScope.launch {
                scheduleClock.awaitDeadline(check.deadline.toEpochMilli())
                if (visible.value?.check?.kind == check.kind) close()
                if (notificationKind == check.kind) cancelNotification()
                enqueue { repository.pendingNap() }
            }
            return
        }
        settlement?.cancel()
        settlement = appScope.launch {
            scheduleClock.awaitDeadline(check.deadline.toEpochMilli())
            if (visible.value?.check?.kind == check.kind) close()
            if (notificationKind == check.kind) cancelNotification()
            enqueue { repository.pendingMorning() }
        }
        activeProbe?.cancel()
        activeProbe = appScope.launch {
            delay(241_000)
            enqueue { repository.loadRecent(1) }
        }
    }

    private fun signal() = SleepSignalTime(Instant.now(), SystemClock.elapsedRealtime(), ZoneId.systemDefault())

    fun napEnded(session: NapCompletion) {
        val at = signal()
        val zone = session.zoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: at.zone
        val date = Instant.ofEpochMilli(session.start).atZone(zone).toLocalDate()
        val guard = NapRecord(date, session.start, session.end, NapSource.GUARD, zone)
        enqueue(reportFailure = true) {
            if (sleepModeFlow.value.pendingNap != session) return@enqueue
            repository.observeNap(at, guard)?.let(::schedule)
            sleepModeFlow.update { if (it.pendingNap == session) it.copy(pendingNap = null) else it }
            checkMorning()
        }
    }

    fun screenOff(secure: Boolean) {
        cycle++
        awaitingUnlock = true
        activeProbe?.cancel()
        close()
        if (notificationKind == CheckInKind.NIGHT_WAKE) cancelNotification()
        val at = signal()
        enqueue { repository.morningScreenOff(at, secure) }
    }

    fun onScreenActive(signal: SleepScreenSignal?) {
        // SCREEN_ON may still be behind keyguard, or be the only event without a lock.
        if (unlocked()) checkMorning(newUnlock = true, signal = signal)
    }

    fun setForeground(value: Boolean) {
        foreground = value
        if (value && overlayRequested) close()
        if (value) checkMorning() else if (!overlayRequested) close()
    }

    private fun unlocked(): Boolean {
        val keyguard = app.getSystemService(KeyguardManager::class.java) ?: return false
        return app.getSystemService(PowerManager::class.java)?.isInteractive == true &&
            !keyguard.isKeyguardLocked && !keyguard.isDeviceLocked
    }

    private fun canPresent() = unlocked() && !SleepModeEngine.isActiveNow() &&
        !InterventionExecutor.isOccupiedAtOrAbove(InterventionVerdict.Request)

    fun checkMorning(newUnlock: Boolean = false, signal: SleepScreenSignal? = null) {
        val stamp = cycle
        val at = this.signal()
        val configAtSignal = SleepModeEngine.configFlow.value
        val observe = signal != null && configAtSignal.activeStartEpochMs == 0L && configAtSignal.pendingNap == null
        enqueue {
            if (observe && visible.value == null) repository.observeNap(at)?.let(::schedule)
            val now = Instant.now()
            val zone = ZoneId.systemDefault()
            if (notificationDate != null && notificationDate != now.atZone(zone).toLocalDate()) cancelNotification()
            if (stamp != cycle ||
                !canPresent() || visible.value != null || notificationDate != null && !foreground
            ) return@enqueue
            val config = SleepModeEngine.configFlow.value
            val completed = Instant.ofEpochMilli(config.lastCompletedAtEpochMs)
            val bed = Instant.ofEpochMilli(config.lastCompletedStartEpochMs).takeIf {
                completed <= now && completed.atZone(zone).toLocalDate() == now.atZone(zone).toLocalDate() &&
                    Duration.between(it, completed) >= Duration.ofMinutes(150)
            }
            // Activity resume can precede USER_PRESENT. Consume the cycle only once unlocked.
            val refresh = newUnlock || awaitingUnlock
            awaitingUnlock = false
            val request = repository.napPrompt() ?: if (MorningWakeCheckInPolicy.inWindow(now, zone)) {
                repository.morningPrompt(bed, refresh, at) ?: return@enqueue
            } else return@enqueue
            val check = request.check
            schedule(check)
            if (stamp != cycle || !canPresent()) return@enqueue
            visible.value = request
            if (foreground) {
                dialog.value = request
                cancelNotification()
            } else {
                overlayRequested = true
                val intent = Intent(app, MorningWakeOverlayService::class.java).putExtra("cycle", cycle)
                if (selfControlOverlayLauncher.launch(intent) != OverlayLaunchResult.Accepted) {
                    mountFailed()
                    return@enqueue
                }
            }
            timeout = appScope.launch {
                delay(60_000)
                answer(request, MorningStatus.PENDING)
            }
        }
    }

    fun accepts(stamp: Long) = stamp == cycle && overlayRequested && visible.value != null && canPresent()

    /** A blocking intervention always wins, including after this prompt has mounted. */
    fun yieldToIntervention() {
        appScope.launch {
            if (visible.value != null && !canPresent()) {
                cycle++
                close()
            }
        }
    }

    fun mountRejected(stamp: Long) {
        if (stamp == cycle && overlayRequested && !canPresent()) {
            cycle++
            close()
        }
    }

    fun mountFailed() {
        val check = visible.value?.check ?: return
        close()
        if (canPresent() && notificationDate == null) {
            val posted = runCatching { morningNotification(check.deadline, check.kind == CheckInKind.NAP_WAKE).notifySelf() }.getOrDefault(false)
            if (posted) {
                notificationDate = check.date
                notificationKind = check.kind
            }
        }
    }

    fun answer(shown: MorningWakePrompt, status: MorningStatus, wake: Instant? = null, keepVisibleMs: Long = 0L) {
        if (!answers.tryClaim(visible.value, shown)) return
        val check = shown.check
        timeout?.cancel()
        val closeAt = SystemClock.elapsedRealtime() + keepVisibleMs.coerceIn(0L, 300L)
        // The timeout wins only if it claimed first. Remove its surface immediately, even
        // if the repository write must queue behind an unrelated disk operation.
        if (status == MorningStatus.PENDING && keepVisibleMs == 0L) {
            close()
            cancelNotification()
        }
        // Persist immediately in the application scope; only dismissal may wait for the UI.
        enqueue(reportFailure = status != MorningStatus.PENDING) {
            val saved = try {
                repository.answerMorning(check, status, wake)
            } catch (error: IOException) {
                if (visible.value === shown) {
                    close()
                    if (status != MorningStatus.PENDING) checkMorning()
                }
                throw error
            }
            if (visible.value !== shown) return@enqueue
            if (!saved && status != MorningStatus.PENDING) toast(localizedCoreText(R.string.morning_error))
            appScope.launch {
                delay((closeAt - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
                if (visible.value === shown) {
                    close()
                    cancelNotification()
                }
            }
        }
    }

    fun disable() {
        cycle++
        settlement?.cancel()
        settlement = null
        activeProbe?.cancel()
        activeProbe = null
        if (visible.value?.check?.kind == CheckInKind.NIGHT_WAKE) close()
        if (notificationKind != CheckInKind.NAP_WAKE) cancelNotification()
    }

    private fun cancelNotification() {
        notificationKind = null
        notificationDate = null
        NotificationManagerCompat.from(app).cancel(MORNING_NOTIFICATION)
    }

    private fun close() {
        answers.clear()
        timeout?.cancel()
        dialog.value = null
        visible.value = null
        if (overlayRequested) {
            overlayRequested = false
            selfControlOverlayLauncher.stop(Intent(app, MorningWakeOverlayService::class.java))
        }
    }
}
