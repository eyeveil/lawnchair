package app.lawnchair.search.algorithms.engine.provider.apps

import android.content.Context
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import app.lawnchair.search.algorithms.engine.SearchResult
import app.lawnchair.search.algorithms.filterHiddenApps
import com.android.launcher3.model.AllAppsList
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.search.StringMatcherUtility
import java.text.Normalizer
import java.util.Locale

object AppSearchProvider {

    private val DIACRITICS_REMOVE_PATTERN = "\\p{M}+".toRegex()

    fun search(context: Context, query: String, allApps: AllAppsList): List<SearchResult.App> = searchApps(context, query, allApps.data).map { SearchResult.App(data = it) }

    /**
     * The apps matching [query], best first. With typo tolerance on, apps the user picked for this
     * query before come first, and typo matches fill the slots plain matching leaves free.
     */
    fun searchApps(context: Context, query: String, apps: List<AppInfo>): List<AppInfo> {
        val prefs = PreferenceManager2.getInstance(context)
        val hiddenApps = prefs.hiddenApps.firstCached()
        val hiddenAppsInSearch = prefs.hiddenAppsInSearch.firstCached()
        val maxAppResults = prefs.maxAppSearchResultCount.firstCached()
        val enableFuzzySearch = prefs.enableFuzzySearch.firstCached()
        val enableTypoTolerance = prefs.enableTypoTolerance.firstCached()

        val queryNormalized = normalizeQuery(query)
        // Hidden apps compare their raw lowercase title against the query, so keep its accents.
        val visibleApps = apps.asSequence()
            .filterHiddenApps(query.lowercase(Locale.getDefault()), hiddenApps, hiddenAppsInSearch)
            .toList()

        val matches = if (enableFuzzySearch) {
            fuzzySearch(visibleApps, queryNormalized)
        } else {
            normalSearch(visibleApps, queryNormalized)
        }
        if (!enableTypoTolerance) return matches.take(maxAppResults)
        LearnedTypos.onSearched(context, queryNormalized, matches.isNotEmpty())

        // Apps whose name starts with the query stay ahead of learned apps, so a learned typo
        // never takes the Enter key from an app the user spelled.
        val learned = LearnedTypos.lookup(context, queryNormalized).mapNotNull { key ->
            visibleApps.find { it.toComponentKey().toString() == key }
        }
        val (prefixMatches, otherMatches) = matches.partition {
            normalizeQuery(it.title.toString()).startsWith(queryNormalized.trim())
        }
        // Typo matches only fill in when plain matching found nothing, so they never crowd a
        // short query that already matches.
        val typos = if (matches.isEmpty()) typoSearch(visibleApps, queryNormalized) else emptyList()
        return (prefixMatches + learned + otherMatches + typos).distinct().take(maxAppResults)
    }

    /** Lowercases [query] and strips its diacritics, the form every app search compares. */
    fun normalizeQuery(query: String): String = stripDiacritics(query).lowercase(Locale.getDefault())

    private fun normalSearch(apps: List<AppInfo>, query: String): List<AppInfo> {
        // Do an intersection of the words in the query and each title, and filter out all the
        // apps that don't match all of the words in the query.
        val matcher = StringMatcherUtility.StringMatcher.getInstance()
        return apps.filter { StringMatcherUtility.matches(query, stripDiacritics(it.title.toString()), matcher) }
    }

    private fun typoSearch(apps: List<AppInfo>, query: String): List<AppInfo> = apps
        .mapNotNull { app ->
            val name = normalizeQuery(app.title.toString())
            TypoMatcher.score(name, query)?.let { Triple(app, it, name.length) }
        }
        .sortedWith(compareBy({ it.second }, { it.third }))
        .map { it.first }

    private fun fuzzySearch(apps: List<AppInfo>, query: String): List<AppInfo> {
        return apps
            .mapNotNull { app ->
                val matchResult = AppMatcher.match(stripDiacritics(app.title.toString()), query)
                if (matchResult.type == MatchType.NO_MATCH) null else Pair(app, matchResult)
            }
            .sortedWith(
                compareBy(
                    { it.second.type.priority },
                    { -it.second.score },
                ),
            )
            .map { it.first }
    }

    private fun stripDiacritics(input: String): String {
        return Normalizer.normalize(input, Normalizer.Form.NFKD)
            .replace(DIACRITICS_REMOVE_PATTERN, "")
    }
}
