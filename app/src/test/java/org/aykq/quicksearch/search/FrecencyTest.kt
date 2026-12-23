package org.aykq.quicksearch.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrecencyTest {

    private val hourMs = 3_600_000L
    private val dayMs = 24 * hourMs
    private val monthMs = 30 * dayMs

    @Test
    fun `single recent open outscores five month-old opens`() {
        val now = 1_000_000_000_000L

        val recent = FrecencyData(listOf(now - hourMs / 2))
        val old = FrecencyData(List(5) { now - monthMs - dayMs })

        assertTrue(Frecency.score(recent, now) > Frecency.score(old, now))
    }

    @Test
    fun `recordEvent keeps only the last 30 events`() {
        var data = FrecencyData()
        repeat(40) { i -> data = Frecency.recordEvent(data, i.toLong()) }
        assertEquals(30, data.events.size)
        assertEquals(39L, data.events.last())
        assertEquals(10L, data.events.first())
    }

    @Test
    fun `age weight buckets match spec table`() {
        val now = 1_000_000_000_000L
        assertEquals(100L, Frecency.score(FrecencyData(listOf(now - hourMs / 2)), now))
        assertEquals(70L, Frecency.score(FrecencyData(listOf(now - hourMs - 1)), now))
        assertEquals(50L, Frecency.score(FrecencyData(listOf(now - dayMs - 1)), now))
        assertEquals(30L, Frecency.score(FrecencyData(listOf(now - 7 * dayMs - 1)), now))
        assertEquals(10L, Frecency.score(FrecencyData(listOf(now - monthMs - 1)), now))
    }

    @Test
    fun `an open exactly on a bucket boundary counts as the older bucket`() {
        val now = 1_000_000_000_000L
        val scores = listOf(hourMs, dayMs, 7 * dayMs, monthMs).map { Frecency.score(FrecencyData(listOf(now - it)), now) }
        assertEquals(listOf(70L, 50L, 30L, 10L), scores)
    }
}
