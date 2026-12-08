package org.aykq.quicksearch.search

data class ResumeEvent(val packageName: String, val timestampMillis: Long)

object UsageScoring {

    private const val IN_APP_WEIGHT = 2L

    fun launches(events: List<ResumeEvent>, excluded: Set<String>): Map<String, FrecencyData> {
        val result = HashMap<String, FrecencyData>()
        var previous: String? = null
        for (event in events.sortedBy { it.timestampMillis }) {
            val pkg = event.packageName
            if (pkg != previous && pkg !in excluded) {
                result[pkg] = Frecency.recordEvent(result[pkg] ?: FrecencyData(), event.timestampMillis)
            }
            previous = pkg
        }
        return result
    }

    fun combined(systemScore: Long, inAppScore: Long): Long = systemScore + IN_APP_WEIGHT * inAppScore
}
