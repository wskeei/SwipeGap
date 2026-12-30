package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.util.SelfControlRuntimeStatusPresentation.DecisionOutcome
import io.github.wskeei.swipegap.util.SelfControlRuntimeStatusPresentation.FeatureKind
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class SelfControlRuntimeStatusPresentationTest {
    private val presentation = SelfControlRuntimeStatusPresentation

    @Test
    fun coordinatorIdsAndAliasesResolveToLocalizedFeatures() {
        fun check(id: String, kind: FeatureKind, label: Int) {
            for (token in listOf(id, " ${id.uppercase().replace('-', '_')} ")) {
                assertEquals(kind, presentation.resolveFeatureKind(token))
                assertEquals(label, presentation.featureLabelRes(token))
            }
        }
        check("app-blocker", FeatureKind.APP_BLOCKER, R.string.i18n_pages_runtime_feature_app_blocker)
        check("url-blocker", FeatureKind.URL_BLOCKER, R.string.i18n_pages_runtime_feature_url_blocker)
        check("usage-guard", FeatureKind.USAGE_GUARD, R.string.i18n_pages_runtime_feature_usage_guard)
        check("focus-mode", FeatureKind.FOCUS_MODE, R.string.i18n_pages_runtime_feature_focus_mode)
        check("sleep-mode", FeatureKind.SLEEP_MODE, R.string.i18n_pages_runtime_feature_sleep_mode)
        check("focus", FeatureKind.FOCUS_MODE, R.string.i18n_pages_runtime_feature_focus_mode)
        check("sleep", FeatureKind.SLEEP_MODE, R.string.i18n_pages_runtime_feature_sleep_mode)
    }

    @Test
    fun obfuscatedOrUnknownTokensUseOnlyGenericLabels() {
        for (token in listOf("h10", " A0 ", "", "  ", "unknown.feature")) {
            assertEquals(FeatureKind.UNKNOWN, presentation.resolveFeatureKind(token))
            assertEquals(DecisionOutcome.EVALUATED, presentation.resolveDecisionOutcome(token))
            assertEquals(R.string.i18n_pages_runtime_feature_engine, presentation.featureLabelRes(token))
            assertEquals(R.string.i18n_pages_runtime_outcome_evaluated, presentation.decisionOutcomeLabelRes(token))
        }
    }

    @Test
    fun failuresTakePriorityOverOtherwiseRecognizedPrefixes() {
        fun check(outcome: DecisionOutcome, label: Int, vararg tokens: String) {
            for (token in tokens) {
                assertEquals(token, outcome, presentation.resolveDecisionOutcome(token))
                assertEquals(token, label, presentation.decisionOutcomeLabelRes(token))
            }
        }
        check(
            DecisionOutcome.BLOCKED, R.string.i18n_pages_runtime_outcome_blocked,
            " BLOCK ", "matched", "active", "overlay_accepted", "timeout_expired",
        )
        check(
            DecisionOutcome.REQUEST_CHECK, R.string.i18n_pages_runtime_outcome_request_check,
            "request_pending", "rule_request_pending", "countdown",
        )
        check(
            DecisionOutcome.ALLOWED, R.string.i18n_pages_runtime_outcome_allowed,
            "allow", "NoMatchingTarget", "inactive", "outside_schedule", "ignored_event",
        )
        check(
            DecisionOutcome.RETRY_NEEDED, R.string.i18n_pages_runtime_outcome_retry_needed,
            "request_rejected", "timeout_failed", "overlay_accepted_failed",
        )
    }

    @Test
    fun compactTimeUsesLocalCalendarDayIncludingYear() {
        val now = Instant.parse("2026-01-01T16:00:01Z").toEpochMilli()
        val east = ZoneOffset.ofHours(8)
        fun format(value: String, zone: ZoneOffset = east) =
            presentation.formatCompactDecisionTime(Instant.parse(value).toEpochMilli(), now, zone)

        assertEquals("00:00:00", format("2026-01-01T16:00:00Z"))
        assertEquals("01-01 23:59", format("2026-01-01T15:59:59.999Z"))
        assertEquals("15:59:59", format("2026-01-01T15:59:59.999Z", ZoneOffset.UTC))
        assertEquals("01-02 03:04", format("2025-01-01T19:04:05Z"))
    }
}
