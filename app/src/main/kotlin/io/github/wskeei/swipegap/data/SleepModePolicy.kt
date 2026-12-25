package io.github.wskeei.swipegap.data

import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@Serializable
data class SleepModeConfig(
    val reminderEnabled: Boolean = false,
    val reminderMinuteOfDay: Int = 22 * 60 + 30,
    val autoExitMinuteOfDay: Int = 5 * 60,
    val allowPhoneCalls: Boolean = true,
    val lockEndTime: Long = 0L,
    val lastReminderDate: String? = null,
    val activeStartEpochMs: Long = 0L,
    val activeEndEpochMs: Long = 0L,
    val activeZoneId: String? = null,
) {
    fun isValid(): Boolean =
        reminderMinuteOfDay in 0..1439 && autoExitMinuteOfDay in 0..1439
}

object SleepModePolicy {
    const val REMINDER_WINDOW_MINUTES = 30
    const val MIN_RECORDABLE_SESSION_MINUTES = 15L

    private val KNOWN_PHONE_CALL_PACKAGES = setOf(
        "com.android.incallui",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.server.telecom",
        "com.android.phone",
        "com.samsung.android.incallui",
        "com.samsung.android.dialer",
        "com.miui.phone",
        "com.android.contacts",
        "com.huawei.contacts",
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
        !isLockedAt(config, nowEpochMs)

    fun isSessionActiveAt(config: SleepModeConfig, nowEpochMs: Long): Boolean =
        config.activeStartEpochMs > 0L &&
            config.activeEndEpochMs > config.activeStartEpochMs &&
            nowEpochMs < config.activeEndEpochMs

    fun hasExpiredSession(config: SleepModeConfig, nowEpochMs: Long): Boolean =
        config.activeStartEpochMs > 0L &&
            config.activeEndEpochMs > config.activeStartEpochMs &&
            nowEpochMs >= config.activeEndEpochMs

    /**
     * Computes the next wall-clock occurrence of [autoExitMinuteOfDay] strictly after [now].
     * Always falls within (now, now + 24h].
     */
    fun computeAutoExitEpochMs(now: ZonedDateTime, autoExitMinuteOfDay: Int): Long {
        val clamped = Math.floorMod(autoExitMinuteOfDay, 1440)
        val targetTime = LocalTime.of(clamped / 60, clamped % 60)
        val todayTarget = ZonedDateTime.of(now.toLocalDate(), targetTime, now.zone)
        val resolved = if (todayTarget.isAfter(now)) {
            todayTarget
        } else {
            ZonedDateTime.of(now.toLocalDate().plusDays(1), targetTime, now.zone)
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
        return base + addDurationMillis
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
        val todayKey = now.toLocalDate().toString()
        if (config.lastReminderDate == todayKey) return false
        val nowMinutes = now.hour * 60 + now.minute
        val delta = nowMinutes - config.reminderMinuteOfDay
        return delta in 0..REMINDER_WINDOW_MINUTES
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
    ): Boolean {
        if (!allowPhoneCalls) return false
        if (isInCallAudioMode) return true
        return isPhoneCallPackage(foregroundPackage, defaultDialerPackage)
    }

    fun buildCompletedSleepRecord(
        startEpochMs: Long,
        endEpochMs: Long,
        zoneId: ZoneId,
    ): SleepEstimateDay? {
        if (startEpochMs <= 0L || endEpochMs <= startEpochMs) return null
        val start = Instant.ofEpochMilli(startEpochMs)
        val end = Instant.ofEpochMilli(endEpochMs)
        val duration = Duration.between(start, end)
        if (duration.toMinutes() < MIN_RECORDABLE_SESSION_MINUTES) return null
        if (duration >= Duration.ofHours(24)) return null
        val wakeDate = end.atZone(zoneId).toLocalDate()
        val bedDate = start.atZone(zoneId).toLocalDate()
        if (bedDate != wakeDate && bedDate != wakeDate.minusDays(1)) return null
        return SleepEstimateDay(
            wakeDate = wakeDate,
            bedtime = start,
            wakeTime = end,
            source = SleepEstimateSource.AUTOMATIC,
            zoneId = zoneId,
            nightWakeCount = 0,
        )
    }

    fun startSession(
        config: SleepModeConfig,
        now: ZonedDateTime,
    ): SleepModeConfig {
        val startMs = now.toInstant().toEpochMilli()
        val endMs = computeAutoExitEpochMs(now, config.autoExitMinuteOfDay)
        return config.copy(
            activeStartEpochMs = startMs,
            activeEndEpochMs = endMs,
            activeZoneId = now.zone.id,
        )
    }

    fun clearSession(config: SleepModeConfig): SleepModeConfig = config.copy(
        activeStartEpochMs = 0L,
        activeEndEpochMs = 0L,
        activeZoneId = null,
    )

    fun markReminderSent(config: SleepModeConfig, date: LocalDate): SleepModeConfig =
        config.copy(lastReminderDate = date.toString())
}
