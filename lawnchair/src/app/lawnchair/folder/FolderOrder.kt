package app.lawnchair.folder

import java.text.Collator
import java.util.Locale

/** Ordering rules for folder contents, kept free of views so they can be unit tested. */
object FolderOrder {

    /**
     * Returns [items] sorted by title the way people read them in [locale]: case and accents
     * don't decide the order unless the titles are otherwise equal. Equal titles keep their order.
     */
    fun <T> sortedByTitle(items: List<T>, locale: Locale, title: (T) -> CharSequence?): List<T> {
        val collator = Collator.getInstance(locale).apply { strength = Collator.TERTIARY }
        return items.sortedWith(compareBy(collator) { title(it)?.toString()?.trim().orEmpty() })
    }

    /** The item a cover folder opens on tap: the one at the lowest rank, or null for an empty folder. */
    fun <T> coverItem(items: List<T>, rank: (T) -> Int): T? = items.minByOrNull(rank)
}
