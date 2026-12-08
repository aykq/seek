package org.aykq.quicksearch.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatcherTest {

    private val googlePlayStore = "google play store"
    private val telegram = "telegram"

    @Test
    fun `gps matches Google Play Store as INITIALS`() {
        val words = googlePlayStore.split(" ")
        assertNull(Matcher.matchExact("gps", googlePlayStore))
        assertNull(Matcher.matchPrefix("gps", googlePlayStore))
        assertNull(Matcher.matchWordPrefix("gps", words))
        assertEquals(MatchType.INITIALS.baseScore, Matcher.matchInitials("gps", words))
    }

    @Test
    fun `egra matches Telegram as SUBSTRING`() {
        assertNull(Matcher.matchPrefix("egra", telegram))
        assertNull(Matcher.matchWordPrefix("egra", listOf(telegram)))
        assertEquals(MatchType.SUBSTRING.baseScore, Matcher.matchSubstring("egra", telegram))
    }

    @Test
    fun `scattered letters do not match as SUBSTRING`() {
        assertNull(Matcher.matchSubstring("tlgm", telegram))
        assertNull(Matcher.matchSubstring("abc", "blablacar"))
    }

    @Test
    fun `play matches Google Play Store as WORD_PREFIX`() {
        val words = googlePlayStore.split(" ")
        assertNull(Matcher.matchExact("play", googlePlayStore))
        assertNull(Matcher.matchPrefix("play", googlePlayStore))
        assertEquals(MatchType.WORD_PREFIX.baseScore, Matcher.matchWordPrefix("play", words))
    }

    @Test
    fun `exact match on full normalized label`() {
        assertEquals(MatchType.EXACT.baseScore, Matcher.matchExact(telegram, telegram))
    }

    @Test
    fun `prefix match on full label start`() {
        assertEquals(MatchType.PREFIX.baseScore, Matcher.matchPrefix("tele", telegram))
    }

    @Test
    fun `initials requires query no longer than word count`() {
        assertNull(Matcher.matchInitials("gpsx", googlePlayStore.split(" ")))
    }

    @Test
    fun `empty query never matches`() {
        assertNull(Matcher.matchPrefix("", telegram))
        assertNull(Matcher.matchWordPrefix("", listOf(telegram)))
        assertNull(Matcher.matchInitials("", listOf(telegram)))
        assertNull(Matcher.matchSubstring("", telegram))
        assertNull(Matcher.matchFuzzy("", listOf(telegram).first(), listOf(telegram)))
    }

    @Test
    fun `fuzzy scores a one-typo query inside the fuzzy range`() {
        val score = Matcher.matchFuzzy("gmial", "gmail", listOf("gmail"))
        assertNotNull(score)
        assertTrue(score!! in Fuzzy.MIN_SCORE..Fuzzy.MAX_SCORE)
    }

    @Test
    fun `fuzzy returns null for an unrelated query`() {
        assertNull(Matcher.matchFuzzy("xyz", "gmail", listOf("gmail")))
    }

    @Test
    fun `fuzzy never matches queries shorter than three characters`() {
        assertNull(Matcher.matchFuzzy("ab", "about", listOf("about")))
    }

    @Test
    fun `fuzzy score stays below every literal match type`() {
        val fuzzy = Matcher.matchFuzzy("gmial", "gmail", listOf("gmail"))!!
        assertTrue(fuzzy < MatchType.SUBSTRING.baseScore)
        assertTrue(Fuzzy.MAX_SCORE < MatchType.SUBSTRING.baseScore)
    }

    @Test
    fun `fuzzy tries each word and takes the best`() {
        val wordScore = Matcher.matchFuzzy(
            "busines", "whatsapp business", listOf("whatsapp", "business"),
        )
        val labelOnly = Matcher.matchFuzzy("busines", "whatsapp business", emptyList())
        assertNotNull(wordScore)
        assertNull(labelOnly)
    }
}
