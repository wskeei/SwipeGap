package io.github.wskeei.swipegap.data

import org.junit.Assert.*
import org.junit.Test

class NapHistoryCodecTest {
    @Test fun legacyNightAndMalformedNapRowsAreIndependent() {
        val bed = signalAt(-60).time.toEpochMilli()
        val wake = signalAt(420).time.toEpochMilli()
        val history = decodeSleepHistory(listOf("enabled\t1", "A\t$napDate\t$bed\t$wake\t$napZone\t2",
            "napSettings\ttrue\t999\t400\t0", "nap\tbad", "napCheck\tbad", "napOff\tbad"))
        assertTrue(history.trackingEnabled)
        assertEquals(2, history.day(napDate, napZone).nightWakeCount)
        assertEquals(NapSettings(), history.napSettings)
        assertTrue(history.naps.isEmpty())
        assertEquals(history, decodeSleepHistory(encodeSleepHistory(history).lines()))
    }

    @Test fun bothPromptsAndTombstoneRoundTrip() {
        val morning = MorningCheckIn(napDate, napZone, signalAt(-60).time, signalAt(420).time)
        val state = NapWakeCheckInPolicy.observe(tracking.copy(morning = morning), signalAt(820))
        val past = napDate.minusDays(1)
        val deleted = NapRecord(past, 0, 0, NapSource.MANUAL, napZone, true)
        val history = state.copy(naps = state.naps + (past to deleted), napOff = signalAt(830))
        val decoded = decodeSleepHistory(encodeSleepHistory(history).lines())
        assertEquals(history, decoded)
        assertNull(decoded.day(past, napZone).nap)
    }
}
