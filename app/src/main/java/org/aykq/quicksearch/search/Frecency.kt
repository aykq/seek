package org.aykq.quicksearch.search

import kotlinx.serialization.Serializable

@Serializable
data class FrecencyData(val events: List<Long> = emptyList())

object Frecency {

    private const val MAX_EVENTS = 30

    private const val HOUR_MS = 3_600_000L
    private const val DAY_MS = 24 * HOUR_MS
    private const val WEEK_MS = 7 * DAY_MS
    private const val MONTH_MS = 30 * DAY_MS

    fun recordEvent(data: FrecencyData, timestampMillis: Long): FrecencyData =
        FrecencyData((data.events + timestampMillis).takeLast(MAX_EVENTS))

    fun score(data: FrecencyData, nowMillis: Long): Long =
        data.events.sumOf { weightForAge(nowMillis - it) }

    private fun weightForAge(ageMillis: Long): Long = when {
        ageMillis < HOUR_MS -> 100L
        ageMillis < DAY_MS -> 70L
        ageMillis < WEEK_MS -> 50L
        ageMillis < MONTH_MS -> 30L
        else -> 10L
    }
}
