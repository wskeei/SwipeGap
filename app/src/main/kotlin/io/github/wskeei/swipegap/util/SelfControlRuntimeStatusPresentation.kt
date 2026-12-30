package io.github.wskeei.swipegap.util

import androidx.annotation.StringRes
import io.github.wskeei.swipegap.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure Kotlin presentation policy for [io.github.wskeei.swipegap.ui.SelfControlRuntimeStatusCard].
 *
 * Translates internal coordinator feature IDs and raw/obfuscated decision tokens into
 * human-readable localized strings and compact tabular timestamps so internal hooks or
 * R8-minified class names (such as `h10`) never leak onto user-facing surfaces.
 */
object SelfControlRuntimeStatusPresentation {

    private val sameDayTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT)
    private val crossDayTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.ROOT)

    enum class FeatureKind {
        APP_BLOCKER,
        URL_BLOCKER,
        USAGE_GUARD,
        FOCUS_MODE,
        SLEEP_MODE,
        UNKNOWN,
    }

    enum class DecisionOutcome {
        BLOCKED,
        REQUEST_CHECK,
        ALLOWED,
        RETRY_NEEDED,
        EVALUATED,
    }

    fun resolveFeatureKind(rawFeature: String): FeatureKind = when (rawFeature.trim().lowercase(Locale.ROOT)) {
        "app-blocker", "app_blocker" -> FeatureKind.APP_BLOCKER
        "url-blocker", "url_blocker" -> FeatureKind.URL_BLOCKER
        "usage-guard", "usage_guard" -> FeatureKind.USAGE_GUARD
        "focus", "focus-mode", "focus_mode" -> FeatureKind.FOCUS_MODE
        "sleep-mode", "sleep_mode", "sleep" -> FeatureKind.SLEEP_MODE
        else -> FeatureKind.UNKNOWN
    }

    @StringRes
    fun featureLabelRes(rawFeature: String): Int = when (resolveFeatureKind(rawFeature)) {
        FeatureKind.APP_BLOCKER -> R.string.i18n_pages_runtime_feature_app_blocker
        FeatureKind.URL_BLOCKER -> R.string.i18n_pages_runtime_feature_url_blocker
        FeatureKind.USAGE_GUARD -> R.string.i18n_pages_runtime_feature_usage_guard
        FeatureKind.FOCUS_MODE -> R.string.i18n_pages_runtime_feature_focus_mode
        FeatureKind.SLEEP_MODE -> R.string.i18n_pages_runtime_feature_sleep_mode
        FeatureKind.UNKNOWN -> R.string.i18n_pages_runtime_feature_engine
    }

    /**
     * Maps known internal decision tokens to calm semantic outcomes.
     * Unrecognized or R8-obfuscated class tokens (e.g. `h10`, `a0`) collapse safely to [DecisionOutcome.EVALUATED].
     */
    fun resolveDecisionOutcome(rawDecision: String): DecisionOutcome {
        val token = rawDecision.trim().lowercase(Locale.ROOT)
        if (token.isEmpty()) return DecisionOutcome.EVALUATED
        return when {
            token.contains("rejected") || token.contains("failed") -> DecisionOutcome.RETRY_NEEDED
            token == "block" ||
                token == "matched" ||
                token == "active" ||
                token.startsWith("overlay_accepted") ||
                token.startsWith("timeout_") -> DecisionOutcome.BLOCKED
            token.startsWith("request_") ||
                token.startsWith("rule_request_") ||
                token == "countdown" -> DecisionOutcome.REQUEST_CHECK
            token == "allow" ||
                token == "whitelisted" ||
                token == "inactive" ||
                token == "outside_schedule" ||
                token == "outside_scope" ||
                token == "nomatchingtarget" ||
                token == "noenabledrule" ||
                token == "groupdisabled" ||
                token == "suspended_for_call" ||
                token.startsWith("ignored_") -> DecisionOutcome.ALLOWED
            else -> DecisionOutcome.EVALUATED
        }
    }

    @StringRes
    fun decisionOutcomeLabelRes(rawDecision: String): Int = when (resolveDecisionOutcome(rawDecision)) {
        DecisionOutcome.BLOCKED -> R.string.i18n_pages_runtime_outcome_blocked
        DecisionOutcome.REQUEST_CHECK -> R.string.i18n_pages_runtime_outcome_request_check
        DecisionOutcome.ALLOWED -> R.string.i18n_pages_runtime_outcome_allowed
        DecisionOutcome.RETRY_NEEDED -> R.string.i18n_pages_runtime_outcome_retry_needed
        DecisionOutcome.EVALUATED -> R.string.i18n_pages_runtime_outcome_evaluated
    }

    /**
     * Formats decision timestamp concisely in tabular numerals:
     * - Same local calendar day -> `HH:mm:ss` (e.g. `11:17:12`)
     * - Other calendar day -> `MM-dd HH:mm` (e.g. `12-29 22:40`)
     */
    fun formatCompactDecisionTime(
        decisionEpochMs: Long,
        nowEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val decisionZoned = Instant.ofEpochMilli(decisionEpochMs).atZone(zoneId)
        val nowZoned = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val formatter = if (decisionZoned.toLocalDate() == nowZoned.toLocalDate()) {
            sameDayTimeFormatter
        } else {
            crossDayTimeFormatter
        }
        return formatter.format(decisionZoned)
    }
}
