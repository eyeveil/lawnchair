package app.lawnchair.allapps

/** Order of apps in the app drawer. */
enum class DrawerSortOrder(val key: String) {
    Alphabetical("alphabetical"),
    MostUsed("most_used"),
    ;

    companion object {
        fun fromString(value: String): DrawerSortOrder = entries.firstOrNull { it.key == value } ?: Alphabetical
    }
}

/**
 * Sorts [items] by descending usage score. Items with equal scores, and items
 * that [score] returns `null` or a non-positive value for, keep the [alphabetical] order.
 */
fun <T> sortByUsage(
    items: List<T>,
    score: (T) -> Double?,
    alphabetical: Comparator<in T>,
): List<T> = items.sortedWith(
    compareByDescending<T> { score(it)?.coerceAtLeast(0.0) ?: 0.0 }.thenComparing(alphabetical),
)
