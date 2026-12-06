package app.lawnchair.search.algorithms.engine.provider.apps

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Remembers which app the user meant by a query that doesn't spell its name.
 *
 * A search session holds every query searched since the search opened, and whether plain
 * matching found any app for it. When the user launches an app from the results, the learner
 * registers two kinds of query for that app:
 *
 * - the final query, when the app showed up for it only as a typo, an abbreviation, or an
 *   earlier registration
 * - each abandoned query that found nothing by plain matching and looks like a misspelling of
 *   the app's name. A query is abandoned when the user deleted characters from it instead of
 *   extending it, as in typing "nflx", clearing it, and typing "netflix".
 *
 * [lookup] returns the apps registered for a query, most launched first. The learner keeps the
 * [capacity] most recently used queries.
 */
class TypoLearner(private val capacity: Int = DEFAULT_CAPACITY) {
    // Query to (app key to launch count), least recently used first.
    private val entries = LinkedHashMap<String, MutableMap<String, Int>>(16, 0.75f, true)
    private val session = mutableListOf<SessionQuery>()

    private data class SessionQuery(val query: String, val hadPlainMatches: Boolean)

    /** Adds a search to the session. [hadPlainMatches] is true when plain matching found an app. */
    @Synchronized
    fun onSearched(query: String, hadPlainMatches: Boolean) {
        val normalized = normalize(query)
        if (normalized.isEmpty()) return
        if (session.lastOrNull()?.query == normalized) session.removeAt(session.lastIndex)
        session.add(SessionQuery(normalized, hadPlainMatches))
    }

    @Synchronized
    fun endSession() {
        session.clear()
    }

    @Synchronized
    fun lookup(query: String): List<String> = entries[normalize(query)]
        ?.entries
        ?.sortedByDescending { it.value }
        ?.map { it.key }
        .orEmpty()

    /**
     * Registers the session's queries for the launched app and ends the session. [appName] is
     * the app's lowercase title. Returns the queries registered.
     */
    @Synchronized
    fun onAppLaunched(appKey: String, appName: String): List<String> {
        val finalQuery = session.lastOrNull()?.query ?: return emptyList()
        val registered = buildList {
            val learnedBefore = appKey in entries[finalQuery].orEmpty()
            if (!isPlainMatch(appName, finalQuery) && (learnedBefore || TypoMatcher.score(appName, finalQuery) != null)) {
                add(finalQuery)
            }
            abandonedQueries(finalQuery)
                .filterTo(this) { !isPlainMatch(appName, it) && TypoMatcher.score(appName, it) != null }
        }
        registered.forEach { record(it, appKey) }
        session.clear()
        return registered
    }

    @Synchronized
    fun clear() {
        entries.clear()
        session.clear()
    }

    @Synchronized
    fun toJson(): String = Json.encodeToString(SERIALIZER, entries)

    @Synchronized
    fun loadJson(json: String) {
        entries.clear()
        Json.decodeFromString(SERIALIZER, json).forEach { (query, apps) -> entries[query] = apps.toMutableMap() }
        trim()
    }

    // The longest failed queries the user typed and then deleted from: plain matching found
    // nothing for them, no other query in the session extends them, and the final query doesn't
    // start with them. Typing "nflx" and deleting it leaves "nflx", not "nfl" or "nf".
    private fun abandonedQueries(finalQuery: String): List<String> = session
        .filter { (query, hadPlainMatches) ->
            !hadPlainMatches &&
                query.length >= MIN_LEARNED_LENGTH &&
                !finalQuery.startsWith(query) &&
                session.none { it.query.length > query.length && it.query.startsWith(query) }
        }
        .map { it.query }
        .distinct()

    private fun record(query: String, appKey: String) {
        entries.getOrPut(query) { mutableMapOf() }.merge(appKey, 1, Int::plus)
        trim()
    }

    private fun trim() {
        val iterator = entries.keys.iterator()
        while (entries.size > capacity && iterator.hasNext()) {
            iterator.next()
            iterator.remove()
        }
    }

    companion object {
        const val DEFAULT_CAPACITY = 500
        private const val MIN_LEARNED_LENGTH = 3
        private val SERIALIZER = MapSerializer(String.serializer(), MapSerializer(String.serializer(), Int.serializer()))

        fun normalize(query: String): String = query.trim().lowercase()

        /** True when the default matcher finds [query] in [name] without typo tolerance. */
        fun isPlainMatch(name: String, query: String): Boolean = AppMatcher.match(name, query).type.priority < MatchType.FUZZY.priority
    }
}
