package app.lawnchair.search.algorithms.engine.provider.apps

import org.junit.Assert.assertEquals
import org.junit.Test

class TypoLearnerTest {

    // Searches queries that plain matching found nothing for.
    private fun TypoLearner.type(vararg queries: String) = queries.forEach { onSearched(it, hadPlainMatches = false) }

    // Searches queries that plain matching found an app for.
    private fun TypoLearner.typeMatching(vararg queries: String) = queries.forEach { onSearched(it, hadPlainMatches = true) }

    @Test
    fun registersFinalQueryThatOnlyMatchedAsTypo() {
        val learner = TypoLearner()
        learner.type("t", "t8", "t8d", "t8da", "t8dal")

        assertEquals(listOf("t8dal"), learner.onAppLaunched("tidal/key", "tidal"))
        assertEquals(listOf("tidal/key"), learner.lookup("T8dal "))
    }

    @Test
    fun registersAbandonedMisspellingOnly() {
        val learner = TypoLearner()
        learner.typeMatching("n", "nf")
        learner.type("nfl", "nflx", "nfl")
        learner.typeMatching("nf", "n", "ne", "net", "netf", "netfl", "netfli", "netflix")

        assertEquals(listOf("nflx"), learner.onAppLaunched("netflix/key", "netflix"))
        assertEquals(listOf("netflix/key"), learner.lookup("nflx"))
        assertEquals(emptyList<String>(), learner.lookup("netflix"))
    }

    @Test
    fun ignoresAbandonedQueryUnrelatedToLaunchedApp() {
        val learner = TypoLearner()
        learner.type("spo", "spot", "spoti", "spotif", "spotify")
        learner.typeMatching("tid", "tida", "tidal")

        assertEquals(emptyList<String>(), learner.onAppLaunched("tidal/key", "tidal"))
    }

    @Test
    fun plainMatchRegistersNothing() {
        val learner = TypoLearner()
        learner.typeMatching("tid", "tida")

        assertEquals(emptyList<String>(), learner.onAppLaunched("tidal/key", "tidal"))
    }

    @Test
    fun ignoresAbandonedQueryThatMatchedAnotherApp() {
        val learner = TypoLearner()
        // "gma" found Gmail, so dropping it for Google Maps isn't a misspelling of Maps.
        learner.typeMatching("gma", "g", "go", "goo", "google", "google maps")

        assertEquals(emptyList<String>(), learner.onAppLaunched("maps/key", "google maps"))
    }

    @Test
    fun ignoresFinalQueryThatIsNotATypoOfLaunchedApp() {
        val learner = TypoLearner()
        learner.type("music")

        assertEquals(emptyList<String>(), learner.onAppLaunched("spotify/key", "spotify"))
    }

    @Test
    fun repeatedSearchOfSameQueryKeepsLatestResult() {
        val learner = TypoLearner()
        learner.type("nflx")
        learner.typeMatching("nflx")
        learner.typeMatching("netflix")

        assertEquals(emptyList<String>(), learner.onAppLaunched("netflix/key", "netflix"))
    }

    @Test
    fun endedSessionRegistersNothing() {
        val learner = TypoLearner()
        learner.type("t8dal")
        learner.endSession()

        assertEquals(emptyList<String>(), learner.onAppLaunched("tidal/key", "tidal"))
    }

    @Test
    fun mostLaunchedAppComesFirst() {
        val learner = TypoLearner()
        learner.type("t8dal")
        learner.onAppLaunched("a", "tidal")
        repeat(2) {
            learner.type("t8dal")
            learner.onAppLaunched("b", "tidal")
        }

        assertEquals(listOf("b", "a"), learner.lookup("t8dal"))
    }

    @Test
    fun evictsLeastRecentlyUsedQuery() {
        val learner = TypoLearner(capacity = 2)
        listOf("t8dal", "tidsl", "tudal").forEach {
            learner.type(it)
            learner.onAppLaunched("tidal/key", "tidal")
        }

        assertEquals(emptyList<String>(), learner.lookup("t8dal"))
        assertEquals(listOf("tidal/key"), learner.lookup("tudal"))
    }

    @Test
    fun jsonRoundTripKeepsEntries() {
        val learner = TypoLearner()
        learner.type("t8dal")
        learner.onAppLaunched("tidal/key", "tidal")

        val restored = TypoLearner().apply { loadJson(learner.toJson()) }

        assertEquals(listOf("tidal/key"), restored.lookup("t8dal"))
    }
}
