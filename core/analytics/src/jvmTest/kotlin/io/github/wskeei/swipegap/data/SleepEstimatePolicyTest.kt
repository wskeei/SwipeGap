package io.github.wskeei.swipegap.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class SleepEstimatePolicyTest {
    @Test
    fun fiveAmScreenOffWithoutUnlockDoesNotEndTheNight() {
        val detector = SleepEstimateDetector()
        detector.reset(enabledFromUi = true)
        assertNull(detector.off("2026-12-18T22:30:00Z"))
        assertNull(detector.off("2026-12-19T05:00:00Z"))
        assertNull(detector.unlock("2026-12-19T07:45:00Z"))
        val day = requireNotNull(detector.off("2026-12-19T08:00:00Z"))
        assertEquals(Instant.parse("2026-12-18T22:30:00Z"), day.bedtime)
        assertEquals(Instant.parse("2026-12-19T07:45:00Z"), day.wakeTime)
    }

    @Test
    fun midnightBedSurvivesBathroomUnlockAndAlarmScreenOff() {
        val d = SleepEstimateDetector()
        d.reset(enabledFromUi = true)
        assertNull(d.off("2026-12-19T00:00:00Z"))
        assertNull(d.unlock("2026-12-19T03:00:00Z"))
        assertNull(d.off("2026-12-19T03:01:00Z"))
        // Alarm/NFC/etc. can turn on or present a window over the lockscreen. No user-present.
        assertNull(d.off("2026-12-19T07:05:00Z"))
        assertNull(d.unlock("2026-12-19T08:05:00Z"))
        val result = d.off("2026-12-19T08:16:00Z")!!
        assertEquals(1, result.nightWakeCount)
        assertEquals(SleepEstimateSource.AUTOMATIC, result.source)
        assertEquals(LocalDate.parse("2026-12-19"), result.wakeDate)
        assertEquals(Instant.parse("2026-12-19T00:00:00Z"), result.bedtime)
        assertEquals(Instant.parse("2026-12-19T08:05:00Z"), result.wakeTime)
    }

    @Test
    fun shortEveningChecksShiftTentativeBedtimeButIsolatedNightCheckDoesNot() {
        val d = SleepEstimateDetector()
        d.reset(enabledFromUi = true)
        d.off("2026-12-18T22:00:00Z")
        d.unlock("2026-12-18T22:30:00Z")
        assertNull(d.off("2026-12-18T22:32:00Z"))
        d.unlock("2026-12-18T23:10:00Z")
        assertNull(d.off("2026-12-18T23:11:00Z"))
        d.unlock("2026-12-19T01:00:00Z")
        assertNull(d.off("2026-12-19T01:02:00Z"))
        d.unlock("2026-12-19T08:00:00Z")
        val night = d.off("2026-12-19T08:12:00Z")!!
        assertEquals(1, night.nightWakeCount)
        assertEquals(Instant.parse("2026-12-18T23:11:00Z"), night.bedtime)
        assertEquals(Instant.parse("2026-12-19T08:00:00Z"), night.wakeTime)
    }

    @Test
    fun dismissingAlarmDoesNotBackdateSustainedSessionEvenWhenClose() {
        val d = SleepEstimateDetector()
        d.unlock("2026-12-18T22:50:00Z")
        d.off("2026-12-18T23:10:00Z")
        d.unlock("2026-12-19T07:58:00Z")
        assertNull(d.off("2026-12-19T07:58:20Z"))
        d.unlock("2026-12-19T08:03:00Z")
        assertEquals(Instant.parse("2026-12-19T08:03:00Z"), d.off("2026-12-19T08:15:00Z")?.wakeTime)
    }

    @Test
    fun clustersSeveralShortSessionsAndDeduplicatesBroadcasts() {
        val d = SleepEstimateDetector()
        d.reset(enabledFromUi = true)
        d.off("2026-12-18T23:10:00Z")
        d.unlock("2026-12-19T06:10:00Z")
        d.unlock("2026-12-19T06:10:00Z")
        assertNull(d.off("2026-12-19T06:12:00Z"))
        assertNull(d.off("2026-12-19T06:12:00Z"))
        d.unlock("2026-12-19T06:15:00Z")
        assertEquals(Instant.parse("2026-12-19T06:10:00Z"), d.off("2026-12-19T06:16:00Z")?.wakeTime)
        assertNull(d.off("2026-12-19T06:16:00Z"))
    }

    @Test
    fun daytimeNapAndTooShortGapDoNotGenerateAnEstimate() {
        val d = SleepEstimateDetector()
        d.reset(enabledFromUi = true)
        d.off("2026-12-18T19:15:00Z")
        d.unlock("2026-12-19T12:15:00Z") // More than the 16-hour maximum.
        assertNull(d.off("2026-12-19T12:30:00Z"))
        d.unlock("2026-12-19T13:05:00Z")
        assertNull(d.off("2026-12-19T13:20:00Z"))
        d.unlock("2026-12-20T03:25:00Z")
        d.off("2026-12-20T03:45:00Z")
        d.unlock("2026-12-20T06:12:00Z")
        assertNull(d.off("2026-12-20T06:40:00Z"))
    }

    @Test
    fun nextNightCanStartAfterDaytimeScreenOff() {
        val d = SleepEstimateDetector()
        d.reset(enabledFromUi = true)
        d.off("2026-12-18T23:10:00Z")
        d.unlock("2026-12-19T06:10:00Z")
        d.off("2026-12-19T06:40:00Z")
        d.unlock("2026-12-19T20:10:00Z")
        d.off("2026-12-19T20:11:00Z")
        d.unlock("2026-12-20T07:00:00Z")
        assertEquals(Instant.parse("2026-12-19T20:11:00Z"), d.off("2026-12-20T07:10:00Z")?.bedtime)
    }

    @Test
    fun missingStartOrLostSecureLockLeavesAnUnknownNight() {
        val d = SleepEstimateDetector()
        d.off("2026-12-18T23:10:00Z")
        d.unlock("2026-12-19T06:10:00Z")
        assertNull(d.off("2026-12-19T06:45:00Z"))
        d.reset(enabledFromUi = true)
        d.off("2026-12-19T23:10:00Z")
        d.observe(SleepScreenSignal.LOST_LOCK, at("2026-12-19T23:15:00Z"))
        d.unlock("2026-12-20T06:10:00Z")
        assertNull(d.off("2026-12-20T06:45:00Z"))
    }

    @Test
    fun aTimeChangeOrTravelDoesNotFabricateAnInterval() {
        val d = SleepEstimateDetector()
        d.reset(enabledFromUi = true)
        val bedtime = "2026-12-18T23:10:00Z"
        d.off(bedtime)
        val unlock = at("2026-12-19T08:10:00Z").copy(
            elapsedMillis = at("2026-12-18T23:20:00Z").elapsedMillis,
        )
        d.observe(SleepScreenSignal.USER_PRESENT, unlock)
        val screenOff = at("2026-12-19T08:30:00Z").copy(
            elapsedMillis = at("2026-12-18T23:40:00Z").elapsedMillis,
        )
        assertNull(d.observe(SleepScreenSignal.SCREEN_OFF, screenOff))
        d.reset(enabledFromUi = true)
        d.off(bedtime)
        val otherZone = ZoneId.of("Europe/Paris")
        d.unlock("2026-12-19T07:15:00Z", otherZone)
        assertNull(d.off("2026-12-19T07:30:00Z", otherZone))
    }

    @Test
    fun daylightSavingChangeUsesElapsedDurationAndLocallyDatedWake() {
        val d = SleepEstimateDetector()
        d.reset(enabledFromUi = true)
        val america = ZoneId.of("America/New_York")
        d.off("2026-03-08T04:30:00Z", america) // March 7 23:30, before DST starts.
        d.unlock("2026-03-08T11:10:00Z", america) // March 8 07:10, after DST starts.
        val result = d.off("2026-03-08T11:20:00Z", america)!!
        assertEquals(america, result.zoneId)
        assertEquals(LocalDate.parse("2026-03-08"), result.wakeDate)
        assertEquals(Instant.parse("2026-03-08T04:30:00Z"), result.bedtime)
    }

    @Test
    fun manualCorrectionAllowsDifferentScheduleButNotInvertedFutureOrMismatchedDate() {
        val now = Instant.parse("2026-12-19T18:00:00Z")
        val morning = Instant.parse("2026-12-19T17:00:00Z")
        val bed = Instant.parse("2026-12-19T09:00:00Z")
        val zone = ZoneId.of("Asia/Shanghai")
        val date = LocalDate.parse("2026-12-20")
        assertTrue(isValidManualSleep(date, bed, morning, zone, now))
        assertFalse(isValidManualSleep(date.minusDays(1), bed, morning, zone, now))
        assertFalse(isValidManualSleep(date, morning, morning, zone, now))
        assertFalse(isValidManualSleep(date, bed, morning, zone, bed))
        assertFalse(isValidManualSleep(date, bed.minusSeconds(100_000), morning, zone, now))
    }

    @Test
    fun manualCorrectionWinsAndClearingRestoresCapturedPair() {
        val day = LocalDate.parse("2026-12-19")
        val bed = Instant.parse("2026-12-18T22:00:00Z")
        val wake = Instant.parse("2026-12-19T06:30:00Z")
        val automatic = SleepEstimateDay(day, bed, wake, SleepEstimateSource.AUTOMATIC, UTC)
        val manual = automatic.copy(bedtime = bed.plusSeconds(3600), source = SleepEstimateSource.MANUAL)
        val history = SleepEstimateHistory(false, mapOf(day to automatic), mapOf(day to manual))
        assertEquals(manual.copy(hasAutomaticBackup = true), history.day(day, UTC))
        assertFalse(history.copy(automatic = emptyMap()).day(day, UTC).hasAutomaticBackup)
        val deleted = history.deleteRecord(day)
        assertEquals(SleepEstimateSource.MISSING, deleted.day(day, UTC).source)
        assertEquals(automatic, deleted.clearCorrection(day).day(day, UTC))
        assertEquals(automatic, history.copy(manual = emptyMap()).day(day, UTC))
        val missing = history.day(day.minusDays(1), UTC)
        assertEquals(SleepEstimateSource.MISSING, missing.source)
        assertNull(missing.bedtime)
        assertNull(missing.wakeTime)
    }

    private fun night() = SleepEstimateDetector().apply {
        reset(enabledFromUi = true)
        off("2026-12-18T23:30:00Z")
    }

    private fun morning(time: String) = "2026-12-19T${time}Z"

    @Test
    fun routineAndShortChecksKeepTheFirstWakeAcrossBreakfast() {
        for ((end, next, finish) in listOf(
            Triple("07:47:00", "08:40:00", "08:50:00"),
            Triple("07:46:00", "08:15:00", "08:20:00"),
            Triple("07:47:00", "09:02:00", "09:06:00"),
            Triple("07:46:00", "08:31:00", "08:35:00"),
        )) {
            val d = night()
            d.unlock(morning("07:45:00"))
            assertNull(d.off(morning(end)))
            d.unlock(morning(next))
            val result = d.off(morning(finish))!!
            assertEquals(Instant.parse(morning("07:45:00")), result.wakeTime)
            assertEquals(0, result.nightWakeCount)
        }
    }

    @Test
    fun isolatedGlancesAndExpiredChecksDoNotBackdateWake() {
        for ((start, end, count) in listOf(
            Triple("07:00:00", "07:00:20", 0),
            Triple("06:00:00", "06:01:00", 1),
            Triple("03:00:00", "03:01:00", 1),
            Triple("06:27:59", "06:29:59", 1),
        )) {
            val d = night()
            d.unlock(morning(start))
            assertNull(d.off(morning(end)))
            d.unlock(morning("07:45:00"))
            val result = d.off(morning("07:50:00"))!!
            assertEquals(Instant.parse("2026-12-18T23:30:00Z"), result.bedtime)
            assertEquals(Instant.parse(morning("07:45:00")), result.wakeTime)
            assertEquals(count, result.nightWakeCount)
        }
    }

    @Test
    fun denseQuickChecksCanConfirmButSparseGlancesCannot() {
        val d = night()
        for (minute in listOf("00", "21", "23")) {
            d.unlock(morning("07:$minute:00"))
            assertNull(d.off(morning("07:$minute:40")))
        }
        d.unlock(morning("07:25:00"))
        assertEquals(Instant.parse(morning("07:21:00")), d.off(morning("07:25:40"))?.wakeTime)
    }

    @Test
    fun mixedQuickChecksReachTwoMinutesWithoutCountingRepeatedReads() {
        val d = night()
        d.unlock(morning("07:00:00"))
        d.off(morning("07:00:20"))
        d.unlock(morning("07:04:00"))
        d.off(morning("07:04:40"))
        d.unlock(morning("07:07:00"))
        repeat(2) { assertNull(d.evaluateActive(at(morning("07:07:59")))) }
        assertEquals(Instant.parse(morning("07:00:00")), d.off(morning("07:08:00"))?.wakeTime)
    }

    @Test
    fun restoredActiveUnlockCanConfirmAndLostLockClearsCheckpoint() {
        val d = night()
        d.unlock(morning("07:45:00"))
        val restored = SleepEstimateDetector()
        val lines = encodeSleepCheckpoint(d.exportCheckpoint()!!).trimEnd().lines()
        restored.restoreCheckpoint(decodeSleepCheckpoint(lines)!!)
        assertEquals(Instant.parse(morning("07:45:00")), restored.evaluateActive(at(morning("07:49:00")))?.wakeTime)
        d.observe(SleepScreenSignal.LOST_LOCK, at(morning("07:46:00")))
        assertNull(d.exportCheckpoint())
    }

    @Test
    fun liveConfirmationIsIdempotentAndNextNightStillWorks() {
        val d = night()
        d.unlock(morning("07:45:00"))
        repeat(3) { assertNull(d.evaluateActive(at(morning("07:48:59")))) }
        val result = d.evaluateActive(at(morning("07:50:00")))!!
        assertEquals(Instant.parse(morning("07:45:00")), result.wakeTime)
        assertNull(d.exportCheckpoint())
        assertNull(d.off(morning("08:10:00")))
        d.unlock(morning("23:00:00"))
        d.off(morning("23:30:00"))
        d.unlock("2026-12-20T09:00:00Z")
        assertEquals(Instant.parse(morning("23:30:00")), d.off("2026-12-20T09:04:00Z")?.bedtime)
    }

    @Test
    fun checkpointRoundTripPreservesRoutineButRebootResetsIt() {
        val d = night()
        d.unlock(morning("03:00:00"))
        d.off(morning("03:01:00"))
        d.unlock(morning("07:45:00"))
        d.off(morning("07:47:00"))
        val state = d.exportCheckpoint()!!
        val restored = decodeSleepCheckpoint(encodeSleepCheckpoint(state).trimEnd().lines())!!
        assertEquals(state, restored)
        val resumed = SleepEstimateDetector()
        resumed.restoreCheckpoint(restored)
        resumed.unlock(morning("08:40:00"))
        val result = resumed.evaluateActive(at(morning("08:41:00")))!!
        assertEquals(Instant.parse(morning("07:45:00")), result.wakeTime)
        assertEquals(Instant.parse("2026-12-18T23:30:00Z"), result.bedtime)
        assertEquals(1, result.nightWakeCount)
        resumed.restoreCheckpoint(state)
        resumed.observe(SleepScreenSignal.USER_PRESENT, at(morning("08:40:00")).copy(elapsedMillis = 1))
        assertNull(resumed.exportCheckpoint())
        assertNull(resumed.evaluateActive(at(morning("08:45:00")).copy(elapsedMillis = 300001)))
        assertNull(decodeSleepCheckpoint(listOf("invalid")))
    }

    @Test
    fun lateBedAndAfternoonWakeAndExactMinimumGapAreEligible() {
        for (hour in listOf("09", "15")) {
            val d = SleepEstimateDetector()
            d.reset(enabledFromUi = true)
            d.off(morning("06:30:00"))
            d.unlock(morning("$hour:00:00"))
            assertEquals(Instant.parse(morning("$hour:00:00")), d.off(morning("$hour:04:00"))?.wakeTime)
        }
    }

    private fun row(index: Int, minutes: Long?, wakeMinute: Long = 480): SleepEstimateDay {
        val date = LocalDate.parse("2026-12-20").minusDays(index.toLong())
        if (minutes == null) return SleepEstimateDay(date, null, null, SleepEstimateSource.MISSING, UTC)
        val wake = date.atStartOfDay(UTC).plusMinutes(wakeMinute).toInstant()
        return SleepEstimateDay(date, wake.minusSeconds(minutes * 60), wake, SleepEstimateSource.AUTOMATIC, UTC)
    }

    @Test
    fun circularStatisticsWrapMidnightAndRejectOppositeTimes() {
        fun summary(a: Long, b: Long) = summarizeSleepEstimates(
            listOf(row(0, 480, a), row(1, 480, b)), SleepEstimateRange.WEEK,
        )
        val wrapped = summary(450, 510)
        assertEquals(0, wrapped.avgBedtimeMinuteOfDay)
        assertEquals(480, wrapped.avgWakeMinuteOfDay)
        assertEquals(30, wrapped.bedtimeSpreadMinutes)
        assertEquals(30, wrapped.wakeSpreadMinutes)
        assertEquals(0, summary(1410, 30).avgWakeMinuteOfDay)
        val opposite = summary(120, 840)
        assertNull(opposite.avgBedtimeMinuteOfDay)
        assertNull(opposite.avgWakeMinuteOfDay)
        assertNull(opposite.bedtimeSpreadMinutes)
        assertNull(opposite.wakeSpreadMinutes)
    }

    @Test
    fun rangesCompareAdjacentPeriodsAndExcludeMissingRows() {
        for (range in SleepEstimateRange.entries) {
            val rows = List(90) { row(it, when (it) {
                1 -> 465L
                2 -> 495L
                range.days -> 420L
                else -> null
            }) }.toMutableList()
            rows[1] = rows[1].copy(nightWakeCount = 2)
            rows[2] = rows[2].copy(source = SleepEstimateSource.MANUAL)
            val summary = summarizeSleepEstimates(rows, range, SleepGoalConfig(enabled = true))
            assertEquals(range.days, summary.totalDays)
            assertEquals(rows.take(range.days).reversed(), summary.daysOldestFirst)
            assertEquals(2, summary.completeCount)
            assertEquals(480L, summary.avgDurationMinutes)
            assertEquals(465L, summary.minDurationMinutes)
            assertEquals(495L, summary.maxDurationMinutes)
            assertEquals(465L, summary.weekendAvgDurationMinutes)
            assertEquals(495L, summary.weekdayAvgDurationMinutes)
            assertEquals(if (range.days < 90) 420L else null, summary.previousAvgDurationMinutes)
            assertEquals(if (range.days < 90) 60L else null, summary.durationDeltaMinutes)
            assertEquals(2, summary.goalMetDays)
            assertEquals(2, summary.currentGoalStreak)
            assertEquals(2, summary.totalNightWakes)
            assertEquals(2.0, summary.avgNightWakes!!, 0.0)
        }
    }

    @Test
    fun streakSkipsOnlyOneMissingTodayAndHonorsGrace() {
        val goal = SleepGoalConfig(enabled = true)
        assertEquals(480, goal.targetDurationMinutes)
        assertFalse(goal.copy(targetWakeMinutes = 0).isValid())
        assertFalse(goal.copy(targetBedtimeMinutes = -1).isValid())
        fun summary(vararg values: Long?) = summarizeSleepEstimates(
            values.mapIndexed { index, value -> row(index, value) }, SleepEstimateRange.WEEK, goal,
        )
        assertEquals(0, summary(464, 480).currentGoalStreak)
        assertEquals(0, summary(null, null, 480).currentGoalStreak)
        assertEquals(1, summary(465, null, 480).currentGoalStreak)
        assertEquals(8, summary(*Array<Long?>(8) { 480 }).currentGoalStreak)
        assertNull(summary(null).avgDurationMinutes)
        assertNull(summary(null).avgNightWakes)
        val disabled = summarizeSleepEstimates(listOf(row(0, 480)), SleepEstimateRange.WEEK)
        assertEquals(0, disabled.goalMetDays)
        assertEquals(0, disabled.currentGoalStreak)
        assertNull(disabled.wakeSpreadMinutes)
    }

    @Test
    fun legacyAndExtendedHistoryRoundTrip() {
        val auto = row(0, 480)
        val date = auto.wakeDate
        val fields = "$date\t${auto.bedtime!!.toEpochMilli()}\t${auto.wakeTime!!.toEpochMilli()}\tUTC"
        val history = decodeSleepHistory(listOf("enabled\t1", "A\t$fields", "M\t$fields\t0", "D\tbad"))
        assertEquals(auto, history.automatic[date])
        assertTrue(history.day(date, UTC).hasAutomaticBackup)
        val updated = history.copy(
            goal = SleepGoalConfig(true, 1320, 360),
            automatic = mapOf(date to auto.copy(nightWakeCount = 3)),
        )
        for (version in listOf(updated, updated.deleteRecord(date))) {
            assertEquals(version, decodeSleepHistory(encodeSleepHistory(version).lines()))
        }
    }

    private fun SleepEstimateDetector.off(utc: String, zone: ZoneId = UTC) =
        observe(SleepScreenSignal.SCREEN_OFF, at(utc, zone))

    private fun SleepEstimateDetector.unlock(utc: String, zone: ZoneId = UTC) =
        observe(SleepScreenSignal.USER_PRESENT, at(utc, zone))

    private fun at(utc: String, zone: ZoneId = UTC): SleepSignalTime {
        val instant = Instant.parse(utc)
        return SleepSignalTime(instant, instant.toEpochMilli(), zone)
    }

    private companion object {
        val UTC: ZoneId = ZoneId.of("UTC")
    }
}
