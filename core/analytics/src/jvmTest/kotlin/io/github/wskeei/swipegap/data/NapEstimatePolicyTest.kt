package io.github.wskeei.swipegap.data

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

internal val napDate = LocalDate.of(2026, 8, 2)
internal val napZone = ZoneId.of("Asia/Shanghai")
internal fun signalAt(minute: Int) = SleepSignalTime(
    napDate.atStartOfDay(napZone).plusMinutes(minute.toLong()).toInstant(), minute * 60_000L, napZone,
)
internal val tracking = SleepEstimateHistory(false, emptyMap(), emptyMap(),
    napSettings = NapSettings(napTrackingEnabled = true), napOff = signalAt(780))

class NapEstimatePolicyTest {
    private fun estimate(start: Int, end: Int, state: SleepEstimateHistory = tracking) =
        NapEstimatePolicy.estimate(state, signalAt(start), signalAt(end))

    @Test fun boundariesAndOverlap() {
        assertTrue(NapSettings().valid())
        assertFalse(NapSettings().napTrackingEnabled)
        assertFalse(NapSettings(true, 870, 750).valid())
        assertFalse(NapSettings(true, 420, 540).valid())
        assertFalse(NapSettings(napDefaultDurationMinutes = 181).valid())
        assertNull(estimate(780, 794))
        assertEquals(15, estimate(780, 795)!!.durationMinutes)
        assertEquals(180, estimate(720, 900)!!.durationMinutes)
        assertNull(estimate(719, 800))
        assertNull(estimate(720, 750))
        assertNull(estimate(780, 901))
        assertNull(estimate(780, 820, tracking.copy(napSettings = NapSettings())))
        assertNull(estimate(720, 901, tracking.copy(napSettings = NapSettings(true, 720, 960))))
    }

    @Test fun rejectClockChangesAndNightOverlap() {
        val at = signalAt(820)
        assertNull(NapEstimatePolicy.estimate(tracking, signalAt(780), at.copy(elapsedMillis = 5)))
        assertNull(NapEstimatePolicy.estimate(tracking, signalAt(780), at.copy(zone = ZoneId.of("UTC"))))
        val night = SleepEstimateDay(napDate, signalAt(-60).time, signalAt(781).time, SleepEstimateSource.MANUAL, napZone)
        val history = tracking.copy(manual = mapOf(napDate to night))
        assertNull(estimate(780, 820, history))
        assertNotNull(estimate(781, 820, history))
        assertNull(history.copy(naps = mapOf(napDate to estimate(780, 820)!!)).day(napDate, napZone).nap)
    }

    @Test fun onlyBetterOverlapCanReplaceAnAutomaticEstimate() {
        val row = estimate(780, 820)!!
        fun existing(value: NapRecord) = tracking.copy(naps = mapOf(napDate to value))
        assertNull(estimate(735, 780, existing(row)))
        assertNotNull(estimate(750, 820, existing(row)))
        for (source in listOf(NapSource.MANUAL, NapSource.CONFIRMED, NapSource.GUARD)) {
            assertNull(estimate(750, 820, existing(row.copy(source = source))))
        }
        assertNull(estimate(750, 820, existing(row.copy(isDeleted = true))))
    }

    @Test fun napOnlyDaysNeverEnterOvernightAverages() {
        val day = tracking.copy(naps = mapOf(napDate to estimate(780, 820)!!)).day(napDate, napZone)
        assertNotNull(day.nap)
        assertNull(day.durationMinutes)
        val summary = summarizeSleepEstimates(listOf(day), SleepEstimateRange.WEEK)
        assertEquals(0, summary.completeCount)
        assertNull(summary.avgBedtimeMinuteOfDay)
        assertNull(summary.avgWakeMinuteOfDay)
        assertNull(summary.bedtimeSpreadMinutes)
    }
}
