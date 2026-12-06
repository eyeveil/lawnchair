package app.lawnchair.search.algorithms.engine.provider.apps

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Remembers which app the user meant by a query that doesn't spell its name.
 *
 * A search session holds every query typed since the search opened. When the user launches an
 * app from the results, the learner registers two kinds of query for that app:
 *
 * - the final query, when the app doesn't plainly match it (it showed up as a typo, an
 *   abbreviation, or an earlier registration)
 * - each abandoned query that looks like a misspelling of the app's name. A query is abandoned
 *   when the user deleted characters from it instead of extending it, as in typing "nflx",
 *   clearing it, and typing "netflix".
 *
 * [lookup] returns the apps registered for a query, most launched first. The learner keeps the
 * [capacity] most recently used queries.
 */
class TypoLearner(private val capacity: Int = DEFAULT_CAPACITY) {
    // Query to (app key to launch count), least recently used first.
    private val entries = LinkedHashMap<String, MutableMap<String, Int>>(16, 0.75f, true)
    private val session = mutableListOf<String>()

    @Synchronized
    fun onQueryChanged(query: String) {
        val normalized = normalize(query)
        if (normalized.isNotEmpty() && session.lastOrNull() != normalized) session.add(normalized)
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
        val finalQuery = session.lastOrNull() ?: return emptyList()
        val registered = buildList {
            if (!isPlainMatch(appName, finalQuery)) add(finalQuery)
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

    // The longest queries the user typed and then deleted from: no other query in the session
    // extends them, and the final query doesn't start with them. Typing "nflx" and deleting it
    // leaves "nflx", not "nfl" or "nf".
    private fun abandonedQueries(finalQuery: String): List<String> = session
        .filter { query ->
            query.length >= MIN_LEARNED_LENGTH &&
                !finalQuery.startsWith(query) &&
                session.none { it.length > query.length && it.startsWith(query) }
        }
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
