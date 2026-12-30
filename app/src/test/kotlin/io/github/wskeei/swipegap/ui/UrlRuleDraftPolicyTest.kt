package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.data.BrowserConfig
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UrlTimeRule
import org.junit.Assert.*
import org.junit.Test

class UrlRuleDraftPolicyTest {
    private val rule = UrlBlockRule(pattern = "a.example.invalid", groupId = 5)
    private val allDay = UrlScheduleDraft("00:00", "23:59", (1..7).toList(), false)

    @Test
    fun noRowAndExplicitAllDayRemainDistinct() {
        assertNull(UrlRuleDraft(rule).ownRow(7, 100))
        assertNull(UrlRuleDraft(rule.copy(groupId = 0)).ownRow(7, 100))
        val row = requireNotNull(UrlRuleDraft(rule, allDay).ownRow(7, 100))
        assertEquals(UrlTimeRule.TARGET_TYPE_RULE, row.targetType)
        assertEquals(7L, row.targetId)
        assertEquals(100L, row.createdAt)
        assertEquals("23:59", row.endTime)
        assertEquals("1,2,3,4,5,6,7", row.daysOfWeek)
        assertNull(allDay.error())
        assertNull(allDay.copy(start = "22:00", end = "08:00").error())
        assertEquals(UrlEditError.INVALID_DAYS, allDay.copy(days = emptyList()).error())
        for (end in listOf("24:00", "23:60", "12", "")) {
            assertEquals(UrlEditError.INVALID_TIME, allDay.copy(end = end).error())
        }
    }

    @Test
    fun switchingModeKeepsTheEntirePathAndBatchReportsOriginalLineNumbers() {
        val path = "https://example.invalid/path"
        assertEquals(UrlEditError.DOMAIN_PATH, urlPatternError(path, UrlBlockRule.MATCH_TYPE_DOMAIN))
        assertNull(urlPatternError(path, UrlBlockRule.MATCH_TYPE_PREFIX))
        assertNull(urlPatternError("example.invalid:8080/path", UrlBlockRule.MATCH_TYPE_PREFIX))
        assertEquals(UrlEditError.INVALID_PATTERN, urlPatternError("example.invalid:65536", UrlBlockRule.MATCH_TYPE_DOMAIN))
        val prefix = rule.copy(pattern = path, matchType = UrlBlockRule.MATCH_TYPE_PREFIX)
        assertTrue(prefix.matches("$path/child"))
        assertFalse(prefix.matches("example.invalid/other"))
        assertNull(urlPatternError("HTTPS://www.example.invalid", UrlBlockRule.MATCH_TYPE_DOMAIN))
        for (input in listOf("", "www.", "ftp://example.invalid", "a..invalid", "bad host", "*.invalid")) {
            assertEquals(UrlEditError.INVALID_PATTERN, urlPatternError(input, UrlBlockRule.MATCH_TYPE_DOMAIN))
        }
        assertEquals(UrlEditError.INVALID_PATTERN, urlPatternError(rule.pattern, 7))
        assertEquals("Test message", UrlBatchDraft("a.invalid").rules(5, "Test message").single().rule.interceptMessage)
        val batch = UrlBatchDraft("a.invalid\n\n$path\r\nbad host\nc.invalid?q")
        assertEquals(listOf(3 to UrlEditError.DOMAIN_PATH, 4 to UrlEditError.INVALID_PATTERN,
            5 to UrlEditError.DOMAIN_PATH), batch.errors)
        assertTrue(runCatching { batch.rules(5, "Test message") }.isFailure)
        assertTrue(UrlBatchDraft(" \n").rules(5, "Test message").isEmpty())
    }

    @Test
    fun browserConflictsHaveDifferentCauses() {
        val browser = BrowserConfig("example.invalid", "Test", "bar")
        assertEquals(UrlEditError.DUPLICATE_PACKAGE, browserSaveError(null, null, browser, true))
        assertEquals(UrlEditError.STALE, browserSaveError(browser, null, null, false))
        assertEquals(UrlEditError.LOCKED, browserSaveError(browser, browser, browser, true))
        assertNull(browserSaveError(null, null, null, true))
        assertNull(browserSaveError(browser, browser, browser, false))
    }

    @Test
    fun inFlightSaveCannotReenterAndRetryIsPossible() {
        val gate = UrlSaveGate()
        assertTrue(gate.begin())
        assertFalse(gate.begin())
        assertTrue(gate.saving)
        gate.finish()
        assertTrue(gate.begin())
    }
}
