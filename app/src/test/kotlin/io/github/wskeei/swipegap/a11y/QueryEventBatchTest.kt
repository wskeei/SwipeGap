package io.github.wskeei.swipegap.a11y

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class QueryEventBatchTest {
    private fun List<Event>.querySourceCandidates(sameAs: (Event, Event) -> Boolean): List<Event>? {
        val batch = QueryEventBatch(sameAs)
        forEach(batch::add)
        return batch.drain()
    }

    @Test
    fun mixedBurstStaysPendingUntilDrainedAndNextRoundStartsClean() {
        val batch = QueryEventBatch(Event::sameAs)
        batch.add(Event(0))
        repeat(100_000) { batch.add(Event(1)) }
        assertEquals(false, batch.isEmpty())
        assertNull(batch.drain())
        assertEquals(true, batch.isEmpty())
        val next = Event(1)
        batch.add(next)
        assertSame(next, batch.drain()!!.single())
    }

    @Test
    fun onlyReadTextBetweenDeadlines() {
        for (age in listOf(-1L, 0L, 1000L, 1001L, 2000L, 2001L)) {
            for (text in listOf(false, true)) {
                var reads = 0
                val expired = nodeExpired(age) { reads++; text }
                assertEquals(age > (if (text) 1000L else 2000L), expired)
                assertEquals(if (age in 1001L..2000L) 1 else 0, reads)
            }
        }
    }

    private class Event(val kind: Int) {
        fun sameAs(other: Event) = kind == other.kind
    }

    @Test
    fun preservesTheOriginalEventsForNodeChecks() {
        assertNull(emptyList<Event>().querySourceCandidates(Event::sameAs))
        val events = List(4) { Event(0) }
        assertSame(events[0], events.take(1).querySourceCandidates(Event::sameAs)!!.single())
        val pair = events.querySourceCandidates(Event::sameAs)!!
        assertEquals(2, pair.size)
        assertSame(events[2], pair[0])
        assertSame(events[3], pair[1])
    }

    @Test
    fun anyMismatchForcesRootEvenWithAMatchingTail() {
        for (position in 0..4) {
            val events = List(5) { Event(if (it == position) 1 else 0) }
            assertNull(events.querySourceCandidates(Event::sameAs))
        }
    }

    @Test
    fun comparesOncePerRemainingEventAndStopsAtFirstMismatch() {
        val events = List(100) { Event(0) }
        var comparisons = 0
        fun compare(first: Event, other: Event): Boolean {
            comparisons++
            return first.sameAs(other)
        }

        events.querySourceCandidates(::compare)
        assertEquals(99, comparisons)
        comparisons = 0
        assertNull((listOf(Event(1)) + events).querySourceCandidates(::compare))
        assertEquals(1, comparisons)
    }
}
