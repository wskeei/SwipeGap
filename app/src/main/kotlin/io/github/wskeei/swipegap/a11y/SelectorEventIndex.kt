package io.github.wskeei.swipegap.a11y

/** One entry per published ActivityRule. Global and preset rules are already resolved there. */
internal class SelectorEventIndex(
    private val foreground: TopActivity,
    hasCandidates: Boolean,
) {
    private val types = STATE_CHANGED or if (hasCandidates) CONTENT_CHANGED else 0

    inline fun canSkip(
        eventType: Int,
        packageName: String,
        current: TopActivity,
        sameRules: Boolean,
        matchingEnabled: Boolean,
        pendingEvents: Int,
        hasAliveRules: () -> Boolean = { true },
    ): Boolean = eventType == CONTENT_CHANGED && pendingEvents == 0 &&
        sameRules && current == foreground && packageName == foreground.appId &&
        (!matchingEnabled || types and eventType == 0 || !hasAliveRules())
}
