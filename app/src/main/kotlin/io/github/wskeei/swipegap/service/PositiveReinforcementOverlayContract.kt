package io.github.wskeei.swipegap.service

import android.content.Context
import android.content.Intent
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.HapticTier
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.Snapshot

object PositiveReinforcementOverlayContract {
    fun toIntent(context: Context, snapshot: Snapshot): Intent =
        Intent(context, PositiveReinforcementOverlayService::class.java).apply {
            encode(snapshot, ::putExtra, ::putExtra, ::putExtra, ::putExtra)
        }

    internal inline fun encode(
        snapshot: Snapshot,
        putInt: (String, Int) -> Unit,
        putLong: (String, Long) -> Unit,
        putBoolean: (String, Boolean) -> Unit,
        putString: (String, String) -> Unit,
    ) {
        putInt("eventType", snapshot.eventType)
        putString("targetKey", snapshot.targetKey)
        putString("targetLabel", snapshot.targetLabel)
        putBoolean("isGroupTarget", snapshot.isGroupTarget)
        putLong("usedDurationMs", snapshot.usedDurationMs)
        putLong("savedDurationMs", snapshot.savedDurationMs)
        putLong("plannedDurationMs", snapshot.plannedDurationMs)
        putInt("totalSuccessCount", snapshot.totalSuccessCount)
        putInt("todaySuccessCount", snapshot.todaySuccessCount)
        putInt("typeSuccessCount", snapshot.typeSuccessCount)
        putInt("streakDays", snapshot.streakDays)
        putLong("totalSavedDurationMs", snapshot.totalSavedDurationMs)
        putBoolean("isMilestone", snapshot.isMilestone)
        putString("hapticTier", snapshot.hapticTier.name)
        putLong("occurredAt", snapshot.occurredAt)
    }

    @Suppress("DEPRECATION")
    fun fromIntent(intent: Intent?): Snapshot? {
        val extras = intent?.extras ?: return null
        return decode { extras.get(it) }
    }

    internal fun decode(extra: (String) -> Any?): Snapshot? {
        val tier = extra("hapticTier") as? String ?: return null
        return Snapshot(
            eventType = extra("eventType") as? Int ?: return null,
            targetKey = extra("targetKey") as? String ?: return null,
            targetLabel = extra("targetLabel") as? String ?: return null,
            isGroupTarget = extra("isGroupTarget") as? Boolean ?: return null,
            usedDurationMs = extra("usedDurationMs") as? Long ?: return null,
            savedDurationMs = extra("savedDurationMs") as? Long ?: return null,
            plannedDurationMs = extra("plannedDurationMs") as? Long ?: return null,
            totalSuccessCount = extra("totalSuccessCount") as? Int ?: return null,
            todaySuccessCount = extra("todaySuccessCount") as? Int ?: return null,
            typeSuccessCount = extra("typeSuccessCount") as? Int ?: return null,
            streakDays = extra("streakDays") as? Int ?: return null,
            totalSavedDurationMs = extra("totalSavedDurationMs") as? Long ?: return null,
            isMilestone = extra("isMilestone") as? Boolean ?: return null,
            hapticTier = HapticTier.entries.firstOrNull { it.name == tier } ?: return null,
            occurredAt = extra("occurredAt") as? Long ?: return null,
        ).takeIf {
            it.eventType in 1..8 && it.targetLabel.isNotBlank() &&
                it.usedDurationMs >= 0 && it.savedDurationMs >= 0 && it.plannedDurationMs >= 0 &&
                it.totalSavedDurationMs >= 0 && it.totalSuccessCount >= 1 && it.todaySuccessCount >= 1 &&
                it.typeSuccessCount >= 1 && it.streakDays >= 1
        }
    }
}
