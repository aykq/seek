package org.aykq.quicksearch.search

data class SearchableApp(
    val packageName: String,
    val label: String,
    val normalizedLabel: String,
    val frecencyScore: Long,
)

data class SearchableContact(
    val id: Long,
    val displayName: String,
    val normalizedName: String,
    val frecencyScore: Long = 0L,
)

data class ScoredApp(val app: SearchableApp, val score: Int)
data class ScoredContact(val contact: SearchableContact, val score: Int)

object SearchEngine {

    private const val FRECENCY_BOOST_MAX = 200.0

    fun searchApps(query: String, apps: List<SearchableApp>): List<ScoredApp> {
        val normalizedQuery = Normalizer.normalize(query.trim())
        val maxFrecency = apps.maxOfOrNull { it.frecencyScore } ?: 0L
        return apps.mapNotNull { app ->
            val matchScore = matchScore(normalizedQuery, app.normalizedLabel) ?: return@mapNotNull null
            val boost = if (maxFrecency > 0L) {
                ((app.frecencyScore.toDouble() / maxFrecency) * FRECENCY_BOOST_MAX).toInt()
            } else {
                0
            }
            ScoredApp(app, matchScore + boost)
        }.sortedWith(compareByDescending<ScoredApp> { it.score }.thenBy { it.app.normalizedLabel })
    }

    fun searchContacts(query: String, contacts: List<SearchableContact>): List<ScoredContact> {
        val normalizedQuery = Normalizer.normalize(query.trim())
        return contacts.mapNotNull { contact ->
            val score = matchScore(normalizedQuery, contact.normalizedName) ?: return@mapNotNull null
            ScoredContact(contact, score)
        }.sortedWith(
            compareByDescending<ScoredContact> { it.score }
                .thenByDescending { it.contact.frecencyScore }
                .thenBy { it.contact.normalizedName },
        )
    }

    private fun matchScore(query: String, normalizedTarget: String): Int? {
        val words = normalizedTarget.split(" ")
        return Matcher.matchExact(query, normalizedTarget)
            ?: Matcher.matchPrefix(query, normalizedTarget)
            ?: Matcher.matchWordPrefix(query, words)
            ?: Matcher.matchInitials(query, words)
            ?: Matcher.matchSubstring(query, normalizedTarget)
            ?: Matcher.matchFuzzy(query, normalizedTarget, words)
    }
}
