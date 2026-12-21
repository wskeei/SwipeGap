package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy
import io.github.wskeei.swipegap.data.UsageGuardRecordRepository.SubmitRequestResult
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy.QuotaLimit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.lang.reflect.Proxy
import java.time.ZoneOffset

class UsageGuardRecordRepositoryTest {
    private val record = UsageGuardRecord(
        appId = "example", appName = "Chat", reasonText = "", tagNames = emptyList(),
        requestedAt = 1000, grantedAt = 1000, expiresAt = 301000, requestedDurationMinutes = 5,
        targetKey = "rule:1:example:2",
    )
    private val calls = mutableListOf<String>()
    private var inserted: UsageGuardRecord? = null

    @Test
    fun windowRejectionPrecedesQuotaAndLeavesActiveGrantUntouched() {
        val app = record.copy(targetKey = record.appId)
        val blocked = UsageGuardRequestWindowPolicy.evaluate(
            UsageGuardRequestWindowPolicy.WINDOW_MODE_ALWAYS_BLOCK, emptyList(), emptyList(), 1000, ZoneOffset.UTC,
        )
        assertEquals(SubmitRequestResult.OutsideAllowedWindow(blocked), submit(QuotaLimit(1), true, app, blocked))
        assertTrue(calls.isEmpty())
        assertNull(inserted)
        val allowed = UsageGuardRequestWindowPolicy.evaluate(
            UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT, emptyList(), emptyList(), 1000, ZoneOffset.UTC,
        )
        assertTrue(submit(QuotaLimit(1), true, app, allowed) is SubmitRequestResult.QuotaExceeded)
        assertEquals(SubmitRequestResult.Accepted(8), submit(QuotaLimit(2), true, app, allowed))
        assertEquals(app.appId, inserted!!.targetKey)
    }

    private fun submit(
        limit: QuotaLimit,
        active: Boolean,
        request: UsageGuardRecord = record,
        windowStatus: UsageGuardRequestWindowPolicy.WindowStatus? = null,
    ) = runBlocking {
        val type = UsageGuardRecord.UsageGuardRecordDao::class.java
        val dao = Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, args ->
            calls += method.name
            when (method.name) {
                "countRequestsForTarget", "sumRequestedMinutesForTarget" -> {
                    assertEquals(listOf(request.effectiveTargetKey, 0L, 86400000L), args.take(3))
                    if (method.name.startsWith("count")) 1 else 5
                }
                "getActiveRecord" -> {
                    assertEquals(request.effectiveTargetKey, args[0])
                    if (active) request.copy(id = 7) else null
                }
                "getLatestRecord" -> {
                    assertEquals(request.effectiveTargetKey, args[0])
                    request.copy(endedAt = 500, lastUsageEndedAt = 500)
                }
                "closeRecord" -> {
                    assertEquals(listOf(7L, 1000L, UsageGuardRecord.END_REASON_REPLACED), args.take(3))
                    1
                }
                "insert" -> {
                    inserted = args[0] as UsageGuardRecord
                    8L
                }
                else -> error(method.name)
            }
        } as UsageGuardRecord.UsageGuardRecordDao
        UsageGuardRecordRepository.submitInTransaction(dao, request, 1000, limit, 1000, ZoneOffset.UTC, windowStatus)
    }

    @Test
    fun quotaFailureDoesNotReplaceOrInsert() {
        for (limit in listOf(QuotaLimit(1), QuotaLimit(null, 9))) {
            calls.clear()
            assertTrue(submit(limit, true) is SubmitRequestResult.QuotaExceeded)
            assertEquals(listOf("countRequestsForTarget", "sumRequestedMinutesForTarget"), calls)
            assertNull(inserted)
        }
    }

    @Test
    fun exactRemainingMinutesReplaceOnlyMatchingTargetWithoutGap() {
        assertEquals(SubmitRequestResult.Accepted(8), submit(QuotaLimit(2, 10), true))
        assertEquals(listOf("getActiveRecord", "closeRecord", "insert"), calls.takeLast(3))
        assertEquals(record.targetKey, inserted!!.targetKey)
        assertNull(inserted!!.requestGapMs)
    }

    @Test
    fun legacyRecordPersistsPackageAsKeyAndFreezesPreviousGap() {
        submit(QuotaLimit(), false, record.copy(targetKey = ""))
        assertEquals("example", inserted!!.targetKey)
        assertEquals(500L, inserted!!.requestGapMs)
    }
}
