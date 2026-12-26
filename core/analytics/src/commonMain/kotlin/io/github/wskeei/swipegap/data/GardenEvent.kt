package io.github.wskeei.swipegap.data

/** Minimal input to garden generation. No target identifiers or labels. */
interface GardenEvent {
    val id: Long
    val eventType: Int
    val usedDurationMs: Long
    val savedDurationMs: Long
    val localDate: String
    val occurredAt: Long

    companion object {
        const val TYPE_APP_BLOCKER_EARLY_END = 1
        const val TYPE_USAGE_GUARD_APP_EARLY_EXIT = 2
        const val TYPE_USAGE_GUARD_RULE_EARLY_EXIT = 3
        const val TYPE_USAGE_GUARD_REQUEST_RESISTED = 4
        const val TYPE_RULE_REQUEST_RESISTED = 5
        const val TYPE_FOCUS_SESSION_COMPLETED = 6
        const val TYPE_FOCUS_MODE_ENTERED = 7
        const val TYPE_SLEEP_MODE_ENTERED = 8
    }
}
