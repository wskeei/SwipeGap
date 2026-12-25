package io.github.wskeei.swipegap.service

import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.HapticTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PositiveReinforcementOverlayContractTest {
    private val extras = mapOf<String, Any>(
        "eventType" to 1,
        "targetKey" to "group",
        "targetLabel" to "Example",
        "isGroupTarget" to true,
        "usedDurationMs" to 2L,
        "savedDurationMs" to 3L,
        "plannedDurationMs" to 5L,
        "totalSuccessCount" to 10,
        "todaySuccessCount" to 2,
        "typeSuccessCount" to 4,
        "streakDays" to 1,
        "totalSavedDurationMs" to 100L,
        "isMilestone" to true,
        "hapticTier" to "MILESTONE_FANFARE",
        "occurredAt" to 123L,
    )

    private fun decode(values: Map<String, Any>) = PositiveReinforcementOverlayContract.decode(values::get)

    @Test
    fun acceptsSupportedEventsAndTiers() {
        for (type in 1..8) {
            for (tier in HapticTier.entries) {
                val snapshot = decode(extras + mapOf("eventType" to type, "hapticTier" to tier.name))
                assertEquals(tier, snapshot?.hapticTier)
                assertEquals(type, snapshot?.eventType)
                assertEquals(true, snapshot?.isGroupTarget)
                val encoded = mutableMapOf<String, Any>()
                PositiveReinforcementOverlayContract.encode(
                    requireNotNull(snapshot), encoded::set, encoded::set, encoded::set, encoded::set,
                )
                assertEquals(type, encoded["eventType"])
                assertEquals(tier.name, encoded["hapticTier"])
                assertEquals(snapshot, decode(encoded))
            }
        }
    }

    @Test
    fun rejectsIncompleteAndMalformedPayloads() {
        assertNull(PositiveReinforcementOverlayContract.fromIntent(null))
        for (key in extras.keys) assertNull(key, decode(extras - key))
        for (type in listOf(0, 9, "1")) assertNull(decode(extras + ("eventType" to type)))
        assertNull(decode(extras + ("targetLabel" to "  ")))
        assertNull(decode(extras + ("hapticTier" to "INVALID")))
        for (key in listOf("usedDurationMs", "savedDurationMs", "plannedDurationMs", "totalSavedDurationMs")) {
            assertNull(key, decode(extras + (key to -1L)))
        }
        for (key in listOf("totalSuccessCount", "todaySuccessCount", "typeSuccessCount", "streakDays")) {
            assertNull(key, decode(extras + (key to 0)))
        }
    }
}
