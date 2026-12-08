package org.aykq.quicksearch.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MatchHighlightTest {

    @Test
    fun `prefix of the label`() = assertEquals(0..1, MatchHighlight.range("me", "Melike Clio"))

    @Test
    fun `prefix of a later word`() = assertEquals(7..8, MatchHighlight.range("cl", "Melike Clio"))

    @Test
    fun `case and turkish letters map one to one`() {
        assertEquals(0..1, MatchHighlight.range("ME", "MEGA"))
        assertEquals(0..3, MatchHighlight.range("ozge", "Özge Çelik"))
        assertEquals(5..7, MatchHighlight.range("cel", "Özge Çelik"))
    }

    @Test
    fun `surrounding spaces in the query are ignored`() =
        assertEquals(0..1, MatchHighlight.range(" me ", "Messages"))

    @Test
    fun `whole label`() = assertEquals(0..4, MatchHighlight.range("brave", "Brave"))

    @Test
    fun `initials and fuzzy matches are not highlighted`() {
        assertNull(MatchHighlight.range("gps", "Google Play Store"))
        assertNull(MatchHighlight.range("gmial", "Gmail"))
    }

    @Test
    fun `mid-word substring is not highlighted`() = assertNull(MatchHighlight.range("ssa", "Messages"))

    @Test
    fun `blank query`() = assertNull(MatchHighlight.range("  ", "Gmail"))
}
