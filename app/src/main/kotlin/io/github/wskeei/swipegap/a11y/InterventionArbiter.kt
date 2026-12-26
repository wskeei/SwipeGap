package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.policy.ExecutionOutcome
import io.github.wskeei.swipegap.policy.InterventionVerdict
import io.github.wskeei.swipegap.policy.blockingPriority

internal data class InterventionSlot(
    val launchToken: Long,
    val verdict: InterventionVerdict,
    val packageName: String?,
    val ownerGeneration: Long?,
    val visitToken: Long?,
)

internal data class ArbiterLaunchResult(
    val launchResult: OverlayLaunchResult,
    val outcome: ExecutionOutcome,
    val launchToken: Long? = null,
)

/**
 * Process-wide arbitration gate for blocking self-control overlays.
 *
 * Enforces priority ordering, single active blocking slot, owner-generation fencing,
 * foreground-package fencing, and visit-token fencing without holding locks across
 * Android service start/stop calls.
 */
internal class InterventionArbiter(
    private val currentOwnerGeneration: () -> Long?,
    private val currentForegroundPackage: () -> String,
    private val onPreempt: (InterventionSlot) -> Unit = {},
    private val onAbortStaleLaunch: (InterventionSlot) -> Unit = {},
) {
    private val lock = Any()
    private var nextLaunchToken = 0L
    private var activeSlot: InterventionSlot? = null

    fun currentSlot(): InterventionSlot? = synchronized(lock) { activeSlot }

    fun isOccupiedAtOrAbove(verdict: InterventionVerdict): Boolean = synchronized(lock) {
        val current = activeSlotOrEvictStaleLocked() ?: return false
        val incomingPriority = verdict.blockingPriority()
        incomingPriority > 0 && current.verdict.blockingPriority() >= incomingPriority
    }

    fun tryLaunch(
        verdict: InterventionVerdict,
        expected: InterventionVerdict,
        ownerGeneration: Long? = null,
        expectedPackage: String? = null,
        visitToken: Long? = null,
        isVisitValid: (Long) -> Boolean = { true },
        launch: (launchToken: Long) -> OverlayLaunchResult,
    ): ArbiterLaunchResult {
        val incomingPriority = verdict.blockingPriority()
        if (verdict != expected || incomingPriority <= 0) {
            return ArbiterLaunchResult(
                OverlayLaunchResult.RuntimeUnavailable,
                ExecutionOutcome.RejectedUnavailable,
            )
        }

        val reservation: Pair<InterventionSlot, InterventionSlot?> = synchronized(lock) {
            if (!isFenceValidLocked(ownerGeneration, expectedPackage, visitToken, isVisitValid)) {
                return ArbiterLaunchResult(
                    OverlayLaunchResult.RuntimeUnavailable,
                    ExecutionOutcome.RejectedUnavailable,
                )
            }
            val existing = activeSlotOrEvictStaleLocked()
            val preempted = if (existing != null) {
                if (incomingPriority <= existing.verdict.blockingPriority()) {
                    return ArbiterLaunchResult(
                        OverlayLaunchResult.RuntimeUnavailable,
                        ExecutionOutcome.SuppressedOccupied,
                    )
                }
                existing
            } else null

            val token = ++nextLaunchToken
            val candidate = InterventionSlot(
                launchToken = token,
                verdict = verdict,
                packageName = expectedPackage,
                ownerGeneration = ownerGeneration,
                visitToken = visitToken,
            )
            activeSlot = candidate
            candidate to preempted
        }

        val (candidate, preempted) = reservation
        if (preempted != null) {
            runCatching { onPreempt(preempted) }
        }

        val result = try {
            launch(candidate.launchToken)
        } catch (_: Throwable) {
            synchronized(lock) {
                if (activeSlot?.launchToken == candidate.launchToken) activeSlot = null
            }
            return ArbiterLaunchResult(
                OverlayLaunchResult.Rejected(OverlayFailureCategory.UNKNOWN),
                ExecutionOutcome.RejectedError,
            )
        }

        if (result != OverlayLaunchResult.Accepted) {
            synchronized(lock) {
                if (activeSlot?.launchToken == candidate.launchToken) activeSlot = null
            }
            val outcome = when (result) {
                OverlayLaunchResult.MissingPermission -> ExecutionOutcome.RejectedPermission
                OverlayLaunchResult.RuntimeUnavailable -> ExecutionOutcome.RejectedUnavailable
                is OverlayLaunchResult.Rejected -> ExecutionOutcome.RejectedError
                OverlayLaunchResult.Accepted -> ExecutionOutcome.Accepted
            }
            return ArbiterLaunchResult(result, outcome)
        }

        val stillValid = synchronized(lock) {
            val valid = activeSlot?.launchToken == candidate.launchToken &&
                isFenceValidLocked(ownerGeneration, expectedPackage, visitToken, isVisitValid)
            if (!valid && activeSlot?.launchToken == candidate.launchToken) {
                activeSlot = null
            }
            valid
        }
        if (!stillValid) {
            runCatching { onAbortStaleLaunch(candidate) }
            return ArbiterLaunchResult(
                OverlayLaunchResult.RuntimeUnavailable,
                ExecutionOutcome.RejectedUnavailable,
            )
        }

        return ArbiterLaunchResult(
            launchResult = OverlayLaunchResult.Accepted,
            outcome = if (preempted != null) ExecutionOutcome.Preempted else ExecutionOutcome.Accepted,
            launchToken = candidate.launchToken,
        )
    }

    fun release(verdict: InterventionVerdict, launchToken: Long? = null): Boolean = synchronized(lock) {
        val current = activeSlot ?: return false
        if (current.verdict != verdict) return false
        if (launchToken != null && current.launchToken != launchToken) return false
        activeSlot = null
        true
    }

    fun onOwnerDetached(ownerGeneration: Long): Boolean = synchronized(lock) {
        val current = activeSlot ?: return false
        if (current.ownerGeneration == ownerGeneration && current.verdict != InterventionVerdict.Sleep) {
            activeSlot = null
            true
        } else {
            false
        }
    }

    fun reset() = synchronized(lock) {
        activeSlot = null
    }

    private fun activeSlotOrEvictStaleLocked(): InterventionSlot? {
        val current = activeSlot ?: return null
        val ownerGen = current.ownerGeneration
        if (ownerGen != null &&
            current.verdict != InterventionVerdict.Sleep &&
            currentOwnerGeneration() != ownerGen
        ) {
            activeSlot = null
            return null
        }
        return current
    }

    private fun isFenceValidLocked(
        ownerGeneration: Long?,
        expectedPackage: String?,
        visitToken: Long?,
        isVisitValid: (Long) -> Boolean,
    ): Boolean {
        if (ownerGeneration != null && currentOwnerGeneration() != ownerGeneration) return false
        if (expectedPackage != null && currentForegroundPackage() != expectedPackage) return false
        if (visitToken != null && !isVisitValid(visitToken)) return false
        return true
    }
}
