package org.aykq.quicksearch.search

enum class MatchType(val baseScore: Int) {
    EXACT(1000),
    PREFIX(800),
    WORD_PREFIX(600),
    INITIALS(500),
    SUBSTRING(300),

    FUZZY(0),
}

// Inputs must already be normalized by [Normalizer].
object Matcher {

    fun matchExact(query: String, target: String): Int? =
        if (query == target) MatchType.EXACT.baseScore else null

    fun matchPrefix(query: String, target: String): Int? =
        if (query.isNotEmpty() && target.startsWith(query)) MatchType.PREFIX.baseScore else null

    fun matchWordPrefix(query: String, targetWords: List<String>): Int? =
        if (query.isNotEmpty() && targetWords.any { it.startsWith(query) }) {
            MatchType.WORD_PREFIX.baseScore
        } else {
            null
        }

    fun matchInitials(query: String, targetWords: List<String>): Int? {
        if (query.isEmpty() || query.length > targetWords.size) return null
        for (i in query.indices) {
            if (targetWords[i].isEmpty() || targetWords[i][0] != query[i]) return null
        }
        return MatchType.INITIALS.baseScore
    }

    fun matchSubstring(query: String, target: String): Int? =
        if (query.isNotEmpty() && target.contains(query)) MatchType.SUBSTRING.baseScore else null

    fun matchFuzzy(query: String, target: String, targetWords: List<String>): Int? =
        Fuzzy.score(query, target, targetWords)
}
