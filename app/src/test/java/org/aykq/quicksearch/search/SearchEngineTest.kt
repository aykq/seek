package org.aykq.quicksearch.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchEngineTest {

    private fun app(label: String, frecency: Long = 0L) = SearchableApp(
        packageName = "pkg.$label",
        label = label,
        normalizedLabel = Normalizer.normalize(label),
        frecencyScore = frecency,
    )

    private fun contact(name: String) = SearchableContact(
        id = name.hashCode().toLong(),
        displayName = name,
        normalizedName = Normalizer.normalize(name),
    )

    @Test
    fun `same input always produces the same order`() {
        val apps = listOf(app("Telegram"), app("Telegram Beta"), app("Telefon"))
        val firstRun = SearchEngine.searchApps("tel", apps).map { it.app.label }
        val secondRun = SearchEngine.searchApps("tel", apps).map { it.app.label }
        assertEquals(firstRun, secondRun)
    }

    @Test
    fun `higher frecency wins when match score ties`() {
        val low = app("Telegram", frecency = 10L)
        val high = app("Telegrab", frecency = 1000L)
        val results = SearchEngine.searchApps("telegra", listOf(low, high))
        assertEquals("Telegrab", results.first().app.label)
    }

    @Test
    fun `contact results are sorted by score then name and are not truncated`() {
        val contacts = listOf(
            contact("Deniz Yilmaz"),
            contact("Ahmet Yilmaz"),
            contact("Can Yilmaz"),
            contact("Berk Yilmaz"),
            contact("Efe Yilmaz"),
        )
        val results = SearchEngine.searchContacts("yilmaz", contacts)
        assertEquals(5, results.size)
        assertEquals(
            listOf("ahmet yilmaz", "berk yilmaz", "can yilmaz", "deniz yilmaz", "efe yilmaz"),
            results.map { it.contact.normalizedName },
        )
    }

    @Test
    fun `contact word prefix matches any word not just first or last`() {
        val contacts = listOf(contact("Ahmet Can Yilmaz"))
        val results = SearchEngine.searchContacts("can", contacts)
        assertEquals(1, results.size)
    }

    @Test
    fun `equal contact matches rank by usage`() {
        val contacts = listOf(
            SearchableContact(1, "Ali A", "ali a"),
            SearchableContact(2, "Ali B", "ali b", frecencyScore = 5),
        )
        assertEquals("Ali B", SearchEngine.searchContacts("ali", contacts).first().contact.displayName)
    }

    @Test
    fun `contacts can match via substring`() {
        val contacts = listOf(contact("Whatsapp Business"))
        val results = SearchEngine.searchContacts("sapp", contacts)
        assertEquals(1, results.size)
        assertEquals(MatchType.SUBSTRING.baseScore, results.first().score)
    }

    @Test
    fun `contacts can now match via initials`() {
        val contacts = listOf(contact("Ahmet Yilmaz"))
        val results = SearchEngine.searchContacts("ay", contacts)
        assertEquals(1, results.size)
        assertEquals(MatchType.INITIALS.baseScore, results.first().score)
    }

    @Test
    fun `contacts can match a name typed with a typo via fuzzy`() {
        val contacts = listOf(contact("Ahmet"), contact("Mehmet"))
        val results = SearchEngine.searchContacts("ahmset", contacts)
        assertTrue(results.any { it.contact.normalizedName == "ahmet" })
        val ahmet = results.first { it.contact.normalizedName == "ahmet" }
        assertTrue("fuzzy score should be 1..10, was ${ahmet.score}", ahmet.score in 1..10)
    }

    @Test
    fun `a strong app match outranks a fuzzy-matched contact for the same query`() {
        val appScore = SearchEngine.searchApps("whats", listOf(app("WhatsApp"))).first().score
        val contactResults = SearchEngine.searchContacts("whats", listOf(contact("Whets")))
        val contactScore = contactResults.firstOrNull()?.score ?: 0
        assertTrue("contact should have matched via fuzzy", contactScore in 1..10)
        assertTrue("app $appScore should beat fuzzy contact $contactScore", appScore > contactScore)
    }

    @Test
    fun `fuzzy does not fire when a literal match exists`() {
        val results = SearchEngine.searchApps("tel", listOf(app("Telegram")))
        assertEquals(MatchType.PREFIX.baseScore, results.first().score)
        assertFalse(results.first().score in 1..10)
    }

    @Test
    fun `single query over 1000 apps completes in under 1ms after warmup`() {
        val apps = (1..1000).map { app("Application Number $it", frecency = it.toLong()) }

        repeat(200) { SearchEngine.searchApps("application", apps) }

        val start = System.nanoTime()
        SearchEngine.searchApps("application", apps)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000.0

        assertTrue("expected <1ms, was ${elapsedMs}ms", elapsedMs < 1.0)
    }

    @Test
    fun `worst case fuzzy scan over 1000 non-matching apps stays fast`() {
        val apps = (1..1000).map { app("Zzzqqq Number $it") }
        repeat(100) { SearchEngine.searchApps("application", apps) }
        val start = System.nanoTime()
        SearchEngine.searchApps("application", apps)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000.0
        assertTrue("expected <2ms, was ${elapsedMs}ms", elapsedMs < 2.0)
    }

    @Test
    fun `match kinds rank from exact down to fuzzy`() {
        val expected = listOf("Map", "Mapper", "Google Maps", "My App Place", "Bitmap", "Mop")
        val results = SearchEngine.searchApps("map", expected.reversed().map { app(it) })
        assertEquals(expected, results.map { it.app.label })
    }

    @Test
    fun `fuzzy score drops with each typo and with extra length up to two`() {
        fun score(query: String, label: String) = SearchEngine.searchApps(query, listOf(app(label))).single().score
        assertEquals(7, score("telegrem", "Telegram"))
        assertEquals(4, score("tulegrem", "Telegram"))
        assertEquals(5, score("yotube", "Youtubemusickids"))
        assertEquals(5, score("gmial", "Gmailgolite"))
    }
}
