package io.github.wskeei.swipegap.ui.home

import androidx.compose.runtime.Immutable
import io.github.wskeei.swipegap.a11y.EffectiveFocus
import io.github.wskeei.swipegap.a11y.effectiveFocus
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.FocusSession
import io.github.wskeei.swipegap.data.parseTimeOrNull
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

@Immutable
internal data class HomeFocusSummary(
    val isManual: Boolean,
    val ruleName: String?,
    val endEpochMs: Long?,
    val isLocked: Boolean,
    val whitelistCount: Int,
)

internal object HomeFocusSummaryPolicy {
    fun resolve(
        session: FocusSession?,
        rules: List<FocusRule>,
        localTime: LocalDateTime,
        epochMs: Long,
        zoneId: ZoneId,
    ): HomeFocusSummary? = summarize(
        effectiveFocus(session, rules, localTime, epochMs), localTime, epochMs, zoneId,
    )

    fun summarize(
        focus: EffectiveFocus,
        localTime: LocalDateTime,
        epochMs: Long,
        zoneId: ZoneId,
    ): HomeFocusSummary? {
        focus.session?.let { session ->
            if (!session.isValidAt(epochMs)) return null
            return HomeFocusSummary(
                isManual = session.isManual,
                ruleName = null,
                endEpochMs = session.endTime,
                isLocked = session.isLocked && session.lockEndTime > epochMs,
                whitelistCount = focus.whitelist.size,
            )
        }
        val rule = focus.rule?.takeIf { it.isActiveAt(localTime) } ?: return null
        val start = parseTimeOrNull(rule.startTime) ?: return null
        val end = parseTimeOrNull(rule.endTime) ?: return null
        val today = localTime.toLocalDate()
        // Mirror matchesSchedule's full-day and inclusive last-minute conventions.
        val boundary = when {
            start == end || (start < end && end == LocalTime.of(23, 59)) ->
                today.plusDays(1).atStartOfDay()
            start > end && localTime.toLocalTime() >= start -> today.plusDays(1).atTime(end)
            else -> today.atTime(end)
        }
        val zoneRules = zoneId.rules
        // A missing wall time ends at the jump. For a repeated time use the next occurrence.
        val offsets = zoneRules.getValidOffsets(boundary)
        val endEpochMs = when (offsets.size) {
            0 -> zoneRules.getTransition(boundary)?.instant?.toEpochMilli()
            1 -> boundary.toInstant(offsets.first()).toEpochMilli()
            else -> offsets.map { boundary.toInstant(it).toEpochMilli() }.firstOrNull { it > epochMs }
        }
        return HomeFocusSummary(
            isManual = false,
            ruleName = rule.name,
            endEpochMs = endEpochMs,
            isLocked = rule.isLocked && rule.lockEndTime > epochMs,
            whitelistCount = focus.whitelist.size,
        )
    }

    fun remainingMillis(endEpochMs: Long?, nowEpochMs: Long): Long {
        if (endEpochMs == null || endEpochMs <= nowEpochMs) return 0
        val delta = endEpochMs - nowEpochMs
        return if (delta < 0) Long.MAX_VALUE else delta
    }

    fun formatCountdown(remainingMs: Long): String {
        val seconds = remainingMs.coerceAtLeast(0) / 1000
        val hours = seconds / 3600
        val minutes = (seconds / 60 % 60).toString().padStart(2, '0')
        val tail = (seconds % 60).toString().padStart(2, '0')
        return if (hours > 0) "$hours:$minutes:$tail" else "$minutes:$tail"
    }
}
