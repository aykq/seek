package org.aykq.quicksearch.search

object MatchHighlight {

    fun range(query: String, label: String): IntRange? {
        val q = Normalizer.normalize(query.trim())
        if (q.isEmpty()) return null
        // Index math relies on Normalizer mapping exactly one char to one char.
        val target = Normalizer.normalize(label)
        var start = 0
        while (start <= target.length - q.length) {
            if ((start == 0 || target[start - 1] == ' ') && target.startsWith(q, start)) {
                return start until start + q.length
            }
            start = target.indexOf(' ', start).takeIf { it >= 0 }?.plus(1) ?: return null
        }
        return null
    }
}
