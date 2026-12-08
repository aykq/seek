package org.aykq.quicksearch.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageScoringTest {

    private fun e(pkg: String, t: Long) = ResumeEvent(pkg, t)

    @Test
    fun `consecutive resumes of the same package count once`() {
        val launches = UsageScoring.launches(listOf(e("a", 1), e("a", 2), e("a", 3)), emptySet())
        assertEquals(listOf(1L), launches.getValue("a").events)
    }

    @Test
    fun `going home and back counts a new open`() {
        val events = listOf(e("a", 1), e("home", 2), e("a", 3))
        val launches = UsageScoring.launches(events, setOf("home"))
        assertEquals(listOf(1L, 3L), launches.getValue("a").events)
        assertFalse("home" in launches)
    }

    @Test
    fun `events are ordered by time before counting`() {
        val launches = UsageScoring.launches(listOf(e("a", 3), e("b", 2), e("a", 1)), emptySet())
        assertEquals(listOf(1L, 3L), launches.getValue("a").events)
        assertEquals(listOf(2L), launches.getValue("b").events)
    }

    @Test
    fun `launch history keeps the last 30 like in-app frecency`() {
        val events = (0 until 50).flatMap { i -> listOf(e("a", i * 2L), e("home", i * 2L + 1)) }
        val launches = UsageScoring.launches(events, setOf("home"))
        assertEquals(30, launches.getValue("a").events.size)
        assertEquals(98L, launches.getValue("a").events.last())
    }

    @Test
    fun `without system data the order follows in-app frecency`() {
        assertTrue(UsageScoring.combined(0, 100) > UsageScoring.combined(0, 70))
    }

    @Test
    fun `an open from Seek weighs twice a system open`() {
        assertEquals(100 + 2 * 70L, UsageScoring.combined(100, 70))
    }
}
