package org.aykq.quicksearch.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzyTest {

    private fun words(label: String) = label.split(" ")

    private fun score(query: String, label: String): Int? = Fuzzy.score(query, label, words(label))

    @Test
    fun `distance counts each textbook edit as one`() {
        assertEquals(0, Fuzzy.distance("gmail", "gmail"))
        assertEquals(1, Fuzzy.distance("gmial", "gmail"))
        assertEquals(1, Fuzzy.distance("yotube", "youtube"))
        assertEquals(1, Fuzzy.distance("whatsappp", "whatsapp"))
        assertEquals(1, Fuzzy.distance("calculater", "calculator"))
        assertEquals(3, Fuzzy.distance("kitten", "sitting"))
    }

    @Test
    fun `distance is restricted Damerau, not unrestricted`() {
        assertEquals(3, Fuzzy.distance("ca", "abc"))
    }

    @Test
    fun `distance handles empty strings`() {
        assertEquals(0, Fuzzy.distance("", ""))
        assertEquals(5, Fuzzy.distance("", "gmail"))
        assertEquals(5, Fuzzy.distance("gmail", ""))
    }

    @Test
    fun `prefix distance compares against candidate prefixes of similar length`() {
        assertEquals(1, Fuzzy.prefixDistance("yotube", "youtube music", 2))
        assertEquals(0, Fuzzy.prefixDistance("tele", "telegram", 1))
    }

    @Test
    fun `prefix distance reports limit plus one when over budget`() {
        assertEquals(2, Fuzzy.prefixDistance("zzzz", "youtube", 1))
    }

    @Test
    fun `error budget grows with query length`() {
        assertEquals(0, Fuzzy.maxErrors(0))
        assertEquals(0, Fuzzy.maxErrors(2))
        assertEquals(1, Fuzzy.maxErrors(3))
        assertEquals(1, Fuzzy.maxErrors(4))
        assertEquals(2, Fuzzy.maxErrors(5))
        assertEquals(2, Fuzzy.maxErrors(8))
        assertEquals(3, Fuzzy.maxErrors(9))
    }

    @Test
    fun `typos match their labels`() {
        val cases = listOf(
            "gmial" to "gmail",
            "whatsap" to "whatsapp",
            "whtasapp" to "whatsapp",
            "yotube" to "youtube",
            "telgram" to "telegram",
            "spotfy" to "spotify",
            "instgram" to "instagram",
            "calculater" to "calculator",
            "setings" to "settings",
            "gogle maps" to "google maps",
            "mpas" to "google maps",
            "ahmte" to "ahmet yilmaz",
        )
        for ((query, label) in cases) {
            val s = score(query, label)
            assertNotNull("$query should match $label", s)
            assertTrue("$query -> $label score $s out of range", s!! in Fuzzy.MIN_SCORE..Fuzzy.MAX_SCORE)
        }
    }

    @Test
    fun `unrelated or too short queries do not match`() {
        val cases = listOf(
            "xyz" to "gmail",
            "ab" to "about",
            "zzzz" to "youtube",
            "mail" to "telegram",
            "qqqqqq" to "whatsapp",
        )
        for ((query, label) in cases) {
            assertNull("$query should not match $label", score(query, label))
        }
    }

    @Test
    fun `empty inputs never match`() {
        assertNull(Fuzzy.score("", "gmail", listOf("gmail")))
        assertNull(Fuzzy.score("gmial", "", emptyList()))
        assertNull(Fuzzy.score("gmial", "", listOf("")))
    }

    @Test
    fun `equal strings get the top score`() {
        assertEquals(Fuzzy.MAX_SCORE, score("gmail", "gmail"))
    }

    @Test
    fun `fewer errors score higher`() {
        val oneError = score("telgram", "telegram")!!
        val twoErrors = score("tlgram", "telegram")!!
        assertTrue("$oneError should beat $twoErrors", oneError > twoErrors)
    }

    @Test
    fun `closer length wins at equal errors`() {
        val alone = score("yotube", "youtube")!!
        val longerLabel = Fuzzy.score("yotube", "youtube music", emptyList())!!
        assertTrue("$alone should beat $longerLabel", alone > longerLabel)
    }

    @Test
    fun `ranking examples hold`() {
        assertTrue(score("gmial", "gmail")!! >= score("gmial", "gmail go")!!)
        assertTrue(score("yotube", "youtube")!! >= score("yotube", "youtube music")!!)
    }

    @Test
    fun `turkish folded input matches`() {
        val label = Normalizer.normalize("Çiçeksepeti")
        val query = Normalizer.normalize("ÇİÇEKSPETİ")
        assertNotNull(score(query, label))
        assertNotNull(score(Normalizer.normalize("şükrü"), Normalizer.normalize("Şükrü Öztürk")))
    }

    @Test
    fun `score never reaches literal match range`() {
        assertTrue(Fuzzy.MAX_SCORE < MatchType.SUBSTRING.baseScore)
    }
}
