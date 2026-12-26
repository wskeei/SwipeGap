package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R

object UsageGuardPolicy {
    const val SCOPE_SELECTED_ONLY = 0
    const val SCOPE_GLOBAL_EXCEPT_WHITELIST = 1

    const val GRANT_MODE_STRICT = 0
    const val GRANT_MODE_RESUMABLE = 1

    const val GRANT_MODE_FOLLOW_DEFAULT = -1
    const val REQUEST_SOURCE_APP = 0
    const val REQUEST_SOURCE_RULE = 1
    const val RULE_TARGET_PREFIX = "rule:"

    data class RuleTargetKey(
        val subsId: Long,
        val appId: String,
        val groupKey: Int,
    )

    fun ruleTargetKey(subsId: Long, appId: String?, groupKey: Int) =
        "$RULE_TARGET_PREFIX$subsId:${appId.orEmpty()}:$groupKey"

    fun isRuleTargetKey(targetKey: String) = targetKey.startsWith(RULE_TARGET_PREFIX)

    fun parseRuleTargetKey(targetKey: String): RuleTargetKey? {
        if (!isRuleTargetKey(targetKey)) return null
        val body = targetKey.removePrefix(RULE_TARGET_PREFIX)
        val firstColon = body.indexOf(':')
        val lastColon = body.lastIndexOf(':')
        if (firstColon <= 0 || lastColon <= firstColon) return null
        val subsId = body.substring(0, firstColon).toLongOrNull() ?: return null
        val appId = body.substring(firstColon + 1, lastColon)
        val groupKey = body.substring(lastColon + 1).toIntOrNull() ?: return null
        return RuleTargetKey(subsId = subsId, appId = appId, groupKey = groupKey)
    }

    fun resolveGrantMode(mode: Int, defaultGrantMode: Int) = when (mode) {
        GRANT_MODE_STRICT, GRANT_MODE_RESUMABLE -> mode
        else -> defaultGrantMode
    }

    fun formatRuleDisplayName(appName: String?, groupName: String): String = when {
        groupName.isBlank() -> appName.orEmpty()
        !appName.isNullOrBlank() && !groupName.startsWith(appName) -> "$appName · $groupName"
        else -> groupName
    }

    data class AppProfileSnapshot(
        val appId: String,
        val selectedTarget: Boolean,
        val globalWhitelist: Boolean,
        val grantMode: Int,
        val dailyMaxRequests: Int? = null,
        val dailyMaxMinutes: Int? = null,
        val lockEndTime: Long = 0L,
        val requestWindowMode: Int = UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT,
        val allowedRequestWindowsJson: String = "",
    )

    data class RequestValidationResult(
        val accepted: Boolean,
        val reasonError: String? = null,
        val durationError: String? = null,
        val tagsError: String? = null,
    )

    fun shouldProtectApp(
        enabled: Boolean,
        scopeMode: Int,
        appProfile: AppProfileSnapshot?,
    ): Boolean {
        if (!enabled) return false
        return when (scopeMode) {
            SCOPE_SELECTED_ONLY -> appProfile?.selectedTarget == true
            SCOPE_GLOBAL_EXCEPT_WHITELIST -> appProfile?.globalWhitelist != true
            else -> false
        }
    }

    fun validateRequest(
        selectedTags: List<String>,
        reason: String,
        minReasonLength: Int,
        requestedDurationMinutes: Int,
    ): RequestValidationResult {
        if (selectedTags.isEmpty()) {
            return RequestValidationResult(
                accepted = false,
                tagsError = localizedCoreText(R.string.i18n_core_select_at_least_one_tag),
            )
        }
        if (reason.trim().length < minReasonLength) {
            return RequestValidationResult(
                accepted = false,
                reasonError = localizedCoreText(R.string.i18n_core_reason_is_too_short),
            )
        }
        if (requestedDurationMinutes <= 0) {
            return RequestValidationResult(
                accepted = false,
                durationError = localizedCoreText(R.string.i18n_core_duration_must_be_greater_than_zero),
            )
        }
        return RequestValidationResult(accepted = true)
    }
}
