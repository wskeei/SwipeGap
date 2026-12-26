package io.github.wskeei.swipegap.a11y

/** Text only affects eligibility between the two cache deadlines. */
internal inline fun nodeExpired(ageMs: Long, hasText: () -> Boolean) =
    ageMs > 2000L || (ageMs > 1000L && hasText())

/** Callers serialize access. Mixed event kinds require root even when the tail agrees. */
internal class QueryEventBatch<T : Any>(private val sameAs: (T, T) -> Boolean) {
    private var previous: T? = null
    private var latest: T? = null
    private var mixed = false

    fun isEmpty() = !mixed && latest == null

    fun add(event: T) {
        if (mixed) return
        val last = latest
        if (last != null && !sameAs(last, event)) {
            mixed = true
            previous = null
            latest = null
            return
        }
        previous = last
        latest = event
    }

    fun drain(): List<T>? {
        val result = latest?.let { listOfNotNull(previous, it) }
        previous = null
        latest = null
        mixed = false
        return result
    }
}
