package app.lawnchair.search.algorithms.engine.provider.apps

import kotlin.math.hypot
import kotlin.math.min

/**
 * Matches a query against an app name while tolerating the mistakes people make on a phone
 * keyboard. Likely slips cost [SLIP_COST], and any other edit costs 1:
 *
 * - typing a key next to the intended one on a QWERTY layout, number row included ("t8dal" for
 *   "tidal", since 8 sits above i), or a look-alike digit ("sp0tify")
 * - swapping two neighbouring letters ("tdial")
 * - an extra copy of a letter, or an extra key next to a neighbouring letter ("tiddal", "tidsal")
 *
 * The query only has to match a prefix of the name or of one of its words, so a half-typed
 * name still matches. Callers pass lowercase text.
 */
object TypoMatcher {
    const val SLIP_COST = 0.5f
    private const val EDIT_COST = 1f

    // Key centres in key widths. Phone keyboards align the number row with the q row and shift
    // the next two rows right by half a key and one and a half keys.
    private val KEY_ROWS = listOf("1234567890", "qwertyuiop", "asdfghjkl", "zxcvbnm")
    private val ROW_OFFSETS = floatArrayOf(0f, 0f, 0.5f, 1.5f)
    private const val NEIGHBOUR_DISTANCE = 1.5f
    private val keyCentres: Map<Char, Pair<Float, Float>> = buildMap {
        KEY_ROWS.forEachIndexed { row, keys ->
            keys.forEachIndexed { col, key -> put(key, (col + ROW_OFFSETS[row]) to row.toFloat()) }
        }
    }
    private val LOOK_ALIKES = mapOf(
        '0' to "o",
        '1' to "il",
        '3' to "e",
        '4' to "a",
        '5' to "s",
        '7' to "t",
        '8' to "b",
        '9' to "g",
    )

    /** True when typing [typed] for [intended] is a slip of the finger or a look-alike digit. */
    fun isSlip(typed: Char, intended: Char): Boolean {
        if (LOOK_ALIKES[typed]?.contains(intended) == true) return true
        val a = keyCentres[typed] ?: return false
        val b = keyCentres[intended] ?: return false
        return hypot(a.first - b.first, a.second - b.second) <= NEIGHBOUR_DISTANCE
    }

    /**
     * The total cost a query of [length] characters may have. Queries under 3 characters get none,
     * and 3-character queries allow only one slip.
     */
    fun budget(length: Int): Float = when {
        length < 3 -> 0f
        length < 4 -> SLIP_COST
        length < 5 -> 1f
        length < 8 -> 1.5f
        else -> 2f
    }

    /** The lowest cost of typing [query] when the user meant some prefix of [target]. */
    fun prefixCost(query: String, target: String): Float {
        val m = query.length
        val n = target.length
        if (m == 0) return 0f
        // d[i][j] is the cost of typing query[0, i) for target[0, j).
        val d = Array(m + 1) { FloatArray(n + 1) }
        for (i in 1..m) d[i][0] = d[i - 1][0] + extraKeyCost(query, i - 1)
        for (j in 1..n) d[0][j] = d[0][j - 1] + EDIT_COST
        for (i in 1..m) {
            for (j in 1..n) {
                val typed = query[i - 1]
                val intended = target[j - 1]
                val substitution = when {
                    typed == intended -> 0f
                    isSlip(typed, intended) -> SLIP_COST
                    else -> EDIT_COST
                }
                var best = d[i - 1][j - 1] + substitution
                best = min(best, d[i - 1][j] + extraKeyCost(query, i - 1))
                best = min(best, d[i][j - 1] + EDIT_COST)
                if (i > 1 && j > 1 && typed == target[j - 2] && query[i - 2] == intended) {
                    best = min(best, d[i - 2][j - 2] + SLIP_COST)
                }
                d[i][j] = best
            }
        }
        return d[m].min()
    }

    /**
     * The cost of [query] as a typo of [name] or of any word in it, or null when the cost is over
     * [budget] for the query's length.
     */
    fun typoCost(name: String, query: String): Float? {
        val compactQuery = query.filterNot(Char::isWhitespace)
        val budget = budget(compactQuery.length)
        if (budget == 0f) return null
        val cost = wordSuffixes(name).minOf { prefixCost(compactQuery, it) }
        return cost.takeIf { it <= budget }
    }

    /**
     * True when [query] is an abbreviation of [name]: at least 3 characters that start a word of
     * the name and then appear in it in order, such as "nflx" for "netflix".
     */
    fun isAbbreviation(name: String, query: String): Boolean {
        val compactQuery = query.filterNot(Char::isWhitespace)
        if (compactQuery.length < 3) return false
        return wordSuffixes(name).any { it.first() == compactQuery.first() && isSubsequence(compactQuery, it) }
    }

    /**
     * The rank of [query] as a misspelling of [name], lower first, or null when it isn't one.
     * Typos rank by cost, and abbreviations rank after every typo.
     */
    fun score(name: String, query: String): Float? {
        typoCost(name, query)?.let { return it }
        val compactLength = query.count { !it.isWhitespace() }
        return if (isAbbreviation(name, query)) budget(compactLength) + SLIP_COST else null
    }

    // The name without spaces, then the same starting at each later word: "google maps" gives
    // "googlemaps" and "maps".
    private fun wordSuffixes(name: String): List<String> {
        val words = name.split(' ', '\t', '\n').filter { it.isNotEmpty() }
        return words.indices.map { words.subList(it, words.size).joinToString("") }
            .ifEmpty { listOf("") }
    }

    private fun isSubsequence(needle: String, haystack: String): Boolean {
        var i = 0
        for (c in haystack) {
            if (i < needle.length && needle[i] == c) i++
        }
        return i == needle.length
    }

    // The cost of the query holding a key the user didn't mean to press: cheap when it repeats
    // the previous key or sits next to a neighbouring one.
    private fun extraKeyCost(query: String, index: Int): Float {
        val key = query[index]
        val previous = query.getOrNull(index - 1)
        val next = query.getOrNull(index + 1)
        val slip = (previous != null && (previous == key || isSlip(key, previous))) ||
            (next != null && isSlip(key, next))
        return if (slip) SLIP_COST else EDIT_COST
    }
}
