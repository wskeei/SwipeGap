package io.github.wskeei.swipegap.service

import android.content.Context
import android.content.Intent
import io.github.wskeei.swipegap.data.parseTimeOrNull

object AppBlockerUsageOverlayContract {
    const val EXTRA_SESSION_TOKEN = "sessionToken"
    const val EXTRA_PACKAGE_NAME = "packageName"
    const val EXTRA_TARGET_TYPE = "targetType"
    const val EXTRA_TARGET_ID = "targetId"
    const val EXTRA_TARGET_LABEL = "targetLabel"
    const val EXTRA_BASE_USED_MS = "baseUsedMs"
    const val EXTRA_SEGMENT_STARTED_ELAPSED_MS = "segmentStartedElapsedMs"
    const val EXTRA_ALLOWED_DURATION_MS = "allowedDurationMs"
    const val EXTRA_WINDOW_START_TIME = "windowStartTime"
    const val EXTRA_WINDOW_END_TIME = "windowEndTime"
    const val EXTRA_WINDOW_END_EPOCH_MS = "windowEndEpochMs"
    const val EXTRA_IS_ALLOW_MODE = "isAllowMode"
    const val EXTRA_GROUP_MEMBER_COUNT = "groupMemberCount"
    const val EXTRA_ACTIVE_RULE_COUNT = "activeRuleCount"
    const val EXTRA_RUNTIME_GENERATION = "runtimeGeneration"

    data class OverlayPayload(
        val sessionToken: Long,
        val packageName: String,
        val targetType: Int,
        val targetId: String,
        val targetLabel: String,
        val baseUsedMs: Long,
        val segmentStartedElapsedMs: Long,
        val allowedDurationMs: Long,
        val windowStartTime: String,
        val windowEndTime: String,
        val windowEndEpochMs: Long,
        val isAllowMode: Boolean,
        val groupMemberCount: Int,
        val activeRuleCount: Int,
        val runtimeGeneration: Long,
    ) {
        fun toIntent(context: Context): Intent =
            Intent(context, AppBlockerUsageOverlayService::class.java).apply {
                putExtra(EXTRA_SESSION_TOKEN, sessionToken)
                putExtra(EXTRA_PACKAGE_NAME, packageName)
                putExtra(EXTRA_TARGET_TYPE, targetType)
                putExtra(EXTRA_TARGET_ID, targetId)
                putExtra(EXTRA_TARGET_LABEL, targetLabel)
                putExtra(EXTRA_BASE_USED_MS, baseUsedMs)
                putExtra(EXTRA_SEGMENT_STARTED_ELAPSED_MS, segmentStartedElapsedMs)
                putExtra(EXTRA_ALLOWED_DURATION_MS, allowedDurationMs)
                putExtra(EXTRA_WINDOW_START_TIME, windowStartTime)
                putExtra(EXTRA_WINDOW_END_TIME, windowEndTime)
                putExtra(EXTRA_WINDOW_END_EPOCH_MS, windowEndEpochMs)
                putExtra(EXTRA_IS_ALLOW_MODE, isAllowMode)
                putExtra(EXTRA_GROUP_MEMBER_COUNT, groupMemberCount)
                putExtra(EXTRA_ACTIVE_RULE_COUNT, activeRuleCount)
                putExtra(EXTRA_RUNTIME_GENERATION, runtimeGeneration)
            }
    }

    @Suppress("DEPRECATION")
    fun fromIntent(intent: Intent?): OverlayPayload? {
        val extras = intent?.extras ?: return null
        return OverlayPayload(
            sessionToken = extras.get(EXTRA_SESSION_TOKEN) as? Long ?: return null,
            packageName = extras.get(EXTRA_PACKAGE_NAME) as? String ?: return null,
            targetType = extras.get(EXTRA_TARGET_TYPE) as? Int ?: return null,
            targetId = extras.get(EXTRA_TARGET_ID) as? String ?: return null,
            targetLabel = extras.get(EXTRA_TARGET_LABEL) as? String ?: return null,
            baseUsedMs = extras.get(EXTRA_BASE_USED_MS) as? Long ?: return null,
            segmentStartedElapsedMs = extras.get(EXTRA_SEGMENT_STARTED_ELAPSED_MS) as? Long ?: return null,
            allowedDurationMs = extras.get(EXTRA_ALLOWED_DURATION_MS) as? Long ?: return null,
            windowStartTime = extras.get(EXTRA_WINDOW_START_TIME) as? String ?: return null,
            windowEndTime = extras.get(EXTRA_WINDOW_END_TIME) as? String ?: return null,
            windowEndEpochMs = extras.get(EXTRA_WINDOW_END_EPOCH_MS) as? Long ?: return null,
            isAllowMode = extras.get(EXTRA_IS_ALLOW_MODE) as? Boolean ?: return null,
            groupMemberCount = extras.get(EXTRA_GROUP_MEMBER_COUNT) as? Int ?: return null,
            activeRuleCount = extras.get(EXTRA_ACTIVE_RULE_COUNT) as? Int ?: return null,
            runtimeGeneration = extras.get(EXTRA_RUNTIME_GENERATION) as? Long ?: return null,
        ).takeIf {
            it.sessionToken > 0 && it.packageName.isNotBlank() && it.targetType in 0..1 &&
                it.targetId.isNotBlank() && it.targetLabel.isNotBlank() && it.baseUsedMs >= 0 &&
                it.segmentStartedElapsedMs >= 0 && it.allowedDurationMs >= 0 &&
                parseTimeOrNull(it.windowStartTime) != null && parseTimeOrNull(it.windowEndTime) != null &&
                it.windowEndEpochMs > 0 && it.groupMemberCount >= 0 && it.activeRuleCount > 0 &&
                it.runtimeGeneration > 0
        }
    }
}
