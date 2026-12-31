package io.github.wskeei.swipegap.data

import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime

@Serializable
enum class SessionKind { NIGHT, NAP }

// Acknowledged only after the no-backup sleep history has committed the interval.
// A process restart during Shizuku recovery must not lose the completed nap.
@Serializable
data class NapCompletion(val start: Long, val end: Long, val zoneId: String?)

@Serializable
data class SleepModeConfig(
    val reminderEnabled: Boolean = false,
    val reminderMinuteOfDay: Int = 22 * 60 + 30,
    val autoExitMinuteOfDay: Int = 5 * 60,
    val allowPhoneCalls: Boolean = true,
    val nativeZenEnabled: Boolean = true,
    val shizukuFreezeEnabled: Boolean = false,
    val lockEndTime: Long = 0L,
    val lastReminderDate: String? = null,
    val activeStartEpochMs: Long = 0L,
    val activeEndEpochMs: Long = 0L,
    val sessionCount: Long = 0L,
    val activeZoneId: String? = null,
    val lastCompletedAtEpochMs: Long = 0L,
    val lastCompletedStartEpochMs: Long = 0L,
    val sessionKind: SessionKind = SessionKind.NIGHT,
    val pendingNap: NapCompletion? = null,
) {
    fun isValid(): Boolean =
        reminderMinuteOfDay in 0..1439 && autoExitMinuteOfDay in 0..1439
}

object SleepModePolicy {
    const val REMINDER_WINDOW_MINUTES = 30
    const val COMPLETION_BANNER_WINDOW_MS = 12L * 60L * 60L * 1_000L

    private val KNOWN_PHONE_CALL_PACKAGES = setOf(
        "com.android.incallui",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.server.telecom",
        "com.android.phone",
        "com.android.emergency",
        "com.samsung.android.incallui",
        "com.samsung.android.dialer",
        "com.miui.phone",
        "com.oplus.incallui",
        "com.coloros.incallui",
        "com.vivo.incallui",
        "com.oneplus.dialer",
        "com.asus.dialer",
        "com.sonymobile.android.dialer",
    )

    fun isLockedAt(config: SleepModeConfig, nowEpochMs: Long): Boolean =
        config.lockEndTime > nowEpochMs

    fun canModifySchedule(config: SleepModeConfig, nowEpochMs: Long): Boolean =
        !isLockedAt(config, nowEpochMs) && !isSessionActiveAt(config, nowEpochMs)

    fun isSessionActiveAt(config: SleepModeConfig, nowEpochMs: Long): Boolean =
        config.activeStartEpochMs > 0L &&
            config.activeEndEpochMs > config.activeStartEpochMs &&
            nowEpochMs < config.activeEndEpochMs

    fun canEndManually(config: SleepModeConfig, expectedStart: Long, expectedEnd: Long, now: Long): Boolean =
        config.activeStartEpochMs == expectedStart && config.activeEndEpochMs == expectedEnd &&
            (config.sessionKind == SessionKind.NAP || !isLockedAt(config, now)) && isSessionActiveAt(config, now)

    fun hasExpiredSession(config: SleepModeConfig, nowEpochMs: Long): Boolean =
        config.activeStartEpochMs > 0L &&
            config.activeEndEpochMs > config.activeStartEpochMs &&
            nowEpochMs >= config.activeEndEpochMs

    /**
     * Computes the next wall-clock occurrence of [autoExitMinuteOfDay] strictly after [now].
     * A repeated local time can still occur later today after a DST rollback.
     */
    fun computeAutoExitEpochMs(now: ZonedDateTime, autoExitMinuteOfDay: Int): Long {
        val clamped = Math.floorMod(autoExitMinuteOfDay, 1440)
        val targetTime = LocalTime.of(clamped / 60, clamped % 60)
        val today = now.toLocalDate().atTime(targetTime)
        val first = today.atZone(now.zone)
        val second = first.withLaterOffsetAtOverlap()
        val resolved = when {
            first.isAfter(now) -> first
            second.isAfter(now) -> second
            else -> today.plusDays(1).atZone(now.zone)
        }
        return resolved.toInstant().toEpochMilli()
    }

    /**
     * Extends an active lock monotonically or starts a fresh lock from [nowEpochMs].
     */
    fun computeLockEndTime(
        currentLockEndTime: Long,
        addDurationMillis: Long,
        nowEpochMs: Long,
    ): Long {
        require(addDurationMillis > 0L) { "Lock duration must be positive" }
        val base = if (currentLockEndTime > nowEpochMs) currentLockEndTime else nowEpochMs
        return if (base > Long.MAX_VALUE - addDurationMillis) Long.MAX_VALUE else base + addDurationMillis
    }

    /**
     * Triggers bedtime reminder once per calendar day within [REMINDER_WINDOW_MINUTES]
     * of the configured [SleepModeConfig.reminderMinuteOfDay], unless already sleeping.
     */
    fun shouldTriggerReminder(
        config: SleepModeConfig,
        now: LocalDateTime,
        nowEpochMs: Long,
    ): Boolean {
        if (!config.reminderEnabled || !config.isValid()) return false
        if (isSessionActiveAt(config, nowEpochMs)) return false
        val scheduled = reminderDate(config, now)
        if (config.lastReminderDate == scheduled.toString()) return false
        val time = scheduled.atStartOfDay().plusMinutes(config.reminderMinuteOfDay.toLong())
        return Duration.between(time, now).toMinutes() in 0L..REMINDER_WINDOW_MINUTES.toLong()
    }

    fun reminderDate(config: SleepModeConfig, now: LocalDateTime): LocalDate =
        if (now.hour * 60 + now.minute < config.reminderMinuteOfDay) now.toLocalDate().minusDays(1)
        else now.toLocalDate()

    fun matchesLaunch(config: SleepModeConfig, startMs: Long, endMs: Long, nowMs: Long): Boolean =
        config.activeStartEpochMs == startMs && config.activeEndEpochMs == endMs &&
            isSessionActiveAt(config, nowMs)

    internal enum class MountDecision { FIRST_MOUNT, RESTORE, REJECT }

    internal fun classifyMount(current: SleepModeConfig, requested: SleepModeConfig, nowMs: Long): MountDecision =
        when {
            !isSessionActiveAt(requested, nowMs) -> MountDecision.REJECT
            current.activeStartEpochMs == 0L -> MountDecision.FIRST_MOUNT
            matchesLaunch(current, requested.activeStartEpochMs, requested.activeEndEpochMs, nowMs) -> MountDecision.RESTORE
            else -> MountDecision.REJECT
        }

    fun isPhoneCallPackage(
        packageName: String,
        defaultDialerPackage: String? = null,
    ): Boolean {
        if (packageName.isBlank()) return false
        if (!defaultDialerPackage.isNullOrBlank() && packageName == defaultDialerPackage) {
            return true
        }
        return packageName in KNOWN_PHONE_CALL_PACKAGES
    }

    fun shouldSuspendOverlayForCall(
        allowPhoneCalls: Boolean,
        foregroundPackage: String,
        defaultDialerPackage: String? = null,
        isInCallAudioMode: Boolean = false,
        ringing: Boolean = false,
        hasForegroundOwner: Boolean = false,
    ): Boolean {
        if (!allowPhoneCalls) return false
        // Incoming calls may start before the dialer reaches the foreground.
        if (ringing) return true
        if (isInCallAudioMode && (!hasForegroundOwner || foregroundPackage.isBlank())) return true
        return isPhoneCallPackage(foregroundPackage, defaultDialerPackage)
    }

    // Called only for FIRST_MOUNT. A restore keeps the original session number.
    fun commitFirstMount(current: SleepModeConfig, session: SleepModeConfig) = current.copy(
        activeStartEpochMs = session.activeStartEpochMs,
        activeEndEpochMs = session.activeEndEpochMs,
        activeZoneId = session.activeZoneId,
        sessionKind = session.sessionKind,
        sessionCount = current.sessionCount + if (session.sessionKind == SessionKind.NIGHT) 1L else 0L,
    )

    fun startNap(config: SleepModeConfig, now: ZonedDateTime, minutes: Int): SleepModeConfig {
        require(config.pendingNap == null) { "Previous nap completion is not acknowledged" }
        require(minutes in 15..180 && now.plusMinutes(minutes.toLong()).toLocalDate() == now.toLocalDate())
        val start = now.toInstant().toEpochMilli()
        return config.copy(
            sessionKind = SessionKind.NAP,
            activeStartEpochMs = start,
            activeEndEpochMs = Math.addExact(start, minutes * 60_000L),
            activeZoneId = now.zone.id,
        )
    }

    fun startSession(
        config: SleepModeConfig,
        now: ZonedDateTime,
    ): SleepModeConfig {
        val startMs = now.toInstant().toEpochMilli()
        val endMs = computeAutoExitEpochMs(now, config.autoExitMinuteOfDay)
        return config.copy(
            sessionKind = SessionKind.NIGHT,
            activeStartEpochMs = startMs,
            activeEndEpochMs = endMs,
            activeZoneId = now.zone.id,
        )
    }

    fun clearSession(config: SleepModeConfig): SleepModeConfig = config.copy(
        activeStartEpochMs = 0L,
        activeEndEpochMs = 0L,
        activeZoneId = null,
        sessionKind = SessionKind.NIGHT,
        pendingNap = if (config.sessionKind == SessionKind.NAP) {
            NapCompletion(config.activeStartEpochMs, config.activeEndEpochMs, config.activeZoneId)
        } else config.pendingNap,
        lastCompletedStartEpochMs = if (config.sessionKind == SessionKind.NAP) config.lastCompletedStartEpochMs
            else config.activeStartEpochMs,
        lastCompletedAtEpochMs = config.activeEndEpochMs.takeIf { config.sessionKind == SessionKind.NIGHT && it > 0L }
            ?: config.lastCompletedAtEpochMs,
    )

    fun shouldShowCompletionEncouragement(
        config: SleepModeConfig,
        nowEpochMs: Long,
    ): Boolean {
        if (config.activeStartEpochMs != 0L || config.sessionCount <= 0L) return false
        val completedAt = config.lastCompletedAtEpochMs
        if (completedAt <= 0L) return false
        val elapsed = nowEpochMs - completedAt
        return elapsed in 0L..COMPLETION_BANNER_WINDOW_MS
    }

    fun markReminderSent(config: SleepModeConfig, date: LocalDate): SleepModeConfig =
        config.copy(lastReminderDate = date.toString())
}
