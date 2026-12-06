package app.lawnchair.search.algorithms.engine.provider.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TypoMatcherTest {

    @Test
    fun neighbouringKeysAndLookAlikeDigitsAreSlips() {
        assertTrue(TypoMatcher.isSlip('8', 'i'))
        assertTrue(TypoMatcher.isSlip('8', 'u'))
        assertTrue(TypoMatcher.isSlip('s', 'a'))
        assertTrue(TypoMatcher.isSlip('0', 'o'))
        assertFalse(TypoMatcher.isSlip('q', 'p'))
        assertFalse(TypoMatcher.isSlip('a', 'm'))
    }

    @Test
    fun numberRowSlipMatchesTidal() {
        assertEquals(0.5f, TypoMatcher.typoCost("tidal", "t8dal"))
    }

    @Test
    fun partlyTypedTypoMatchesPrefix() {
        assertEquals(0.5f, TypoMatcher.typoCost("tidal", "t8d"))
    }

    @Test
    fun swappedLettersCostOneSlip() {
        assertEquals(0.5f, TypoMatcher.typoCost("tidal", "tdial"))
    }

    @Test
    fun repeatedLetterCostsOneSlip() {
        assertEquals(0.5f, TypoMatcher.typoCost("tidal", "tiddal"))
    }

    @Test
    fun missingLetterCostsOneEdit() {
        assertEquals(1f, TypoMatcher.typoCost("spotify", "spotfy"))
    }

    @Test
    fun matchesLaterWordOfName() {
        assertEquals(0.5f, TypoMatcher.typoCost("google maps", "mpas"))
    }

    @Test
    fun shortQueriesGetNoTolerance() {
        assertNull(TypoMatcher.typoCost("tidal", "tx"))
    }

    @Test
    fun threeLetterQueriesAllowOnlyOneSlip() {
        assertEquals(0.5f, TypoMatcher.typoCost("tidal", "t8d"))
        assertNull(TypoMatcher.typoCost("tiktok", "tid"))
    }

    @Test
    fun unrelatedNamesDoNotMatch() {
        assertNull(TypoMatcher.typoCost("chrome", "t8dal"))
        assertNull(TypoMatcher.typoCost("tidal", "spotify"))
    }

    @Test
    fun abbreviationsMatchInOrderFromWordStart() {
        assertTrue(TypoMatcher.isAbbreviation("netflix", "nflx"))
        assertTrue(TypoMatcher.isAbbreviation("youtube music", "ymsc"))
        assertFalse(TypoMatcher.isAbbreviation("netflix", "xflx"))
        assertFalse(TypoMatcher.isAbbreviation("netflix", "nf"))
    }

    @Test
    fun typosRankBeforeAbbreviations() {
        val typo = TypoMatcher.score("tidal", "t8dal")!!
        val abbreviation = TypoMatcher.score("netflix", "nflx")!!
        assertTrue(typo < abbreviation)
    }
}
