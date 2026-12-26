package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.util.AppBlockerDecision
import io.github.wskeei.swipegap.util.SelfControlElapsedPolicy

/** Suppress duplicate starts within one observed foreground visit, not across visits. */
internal class AppBlockerCooldown(
    private val elapsedMs: () -> Long,
    private val epochMs: () -> Long,
) {
    // Reference identity distinguishes A → B → A, even when both A visits use the same rule.
    class Visit(val packageName: String, val id: Long, val enteredAt: Long) {
        @Volatile
        var openedWhileAllowed = false
            internal set
    }
    private var nextId = 0L

    private var current: Visit? = null
    private var entryPending = false
    private var acceptedAtMs: Long? = null

    /** Observe even unblocked apps. A same-app rules refresh is not a new visit. */
    @Synchronized
    fun onForeground(packageName: String, eligibleForEntry: Boolean = true): Visit? {
        if (packageName.isBlank()) return null
        if (current?.packageName != packageName) {
            current = Visit(packageName, ++nextId, epochMs())
            entryPending = eligibleForEntry
            acceptedAtMs = null
        }
        val acceptedAt = acceptedAtMs
        if (acceptedAt != null && elapsedMs() - acceptedAt in 0L until COOLDOWN_MS) return null
        return current
    }

    // A rule refresh or a clock tick in the same visit is not another open.
    @Synchronized
    fun takeAllowedEntry(visit: Visit, decision: AppBlockerDecision): SelfControlAttempt? {
        if (current !== visit || !entryPending) return null
        entryPending = false
        if (decision != AppBlockerDecision.OutsideSchedule) return null
        visit.openedWhileAllowed = true
        return SelfControlAttempt(
            eventKey = SelfControlElapsedPolicy.appBlockerEventKey(visit.packageName),
            eventKind = SelfControlAttempt.KIND_APP_BLOCKER,
            lastOccurredAt = visit.enteredAt,
        )
    }

    // Never hold the lock during startService. A transition or mount failure can race its return.
    @Synchronized
    fun onLaunchAccepted(visit: Visit) {
        if (current === visit) acceptedAtMs = elapsedMs()
    }

    @Synchronized
    fun isCurrentVisit(packageName: String, visitId: Long): Boolean {
        val visit = current ?: return false
        return visit.packageName == packageName && visit.id == visitId
    }

    @Synchronized
    fun clearIfCurrent(packageName: String, visitId: Long): Boolean {
        val visit = current ?: return false
        if (visit.packageName != packageName || visit.id != visitId) return false
        clear()
        return true
    }

    @Synchronized
    fun clear() {
        current = null
        acceptedAtMs = null
    }

    private companion object {
        const val COOLDOWN_MS = 2_000L
    }
}
