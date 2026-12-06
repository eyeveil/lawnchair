package app.lawnchair.folder

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderOrderTest {

    private data class Item(val title: String?, val rank: Int)

    @Test
    fun sortsByTitleIgnoringCaseAndAccents() {
        val items = listOf("zoom", "Éclair", "apple", "Banana", "eBay").map { Item(it, 0) }

        val sorted = FolderOrder.sortedByTitle(items, Locale.US) { it.title }

        assertEquals(listOf("apple", "Banana", "eBay", "Éclair", "zoom"), sorted.map { it.title })
    }

    @Test
    fun keepsOrderOfEqualTitlesAndSortsMissingTitlesFirst() {
        val items = listOf(Item("Maps", 0), Item(null, 1), Item("Maps", 2))

        val sorted = FolderOrder.sortedByTitle(items, Locale.US) { it.title }

        assertEquals(listOf(1, 0, 2), sorted.map { it.rank })
    }

    @Test
    fun coverIsLowestRank() {
        val items = listOf(Item("b", 2), Item("a", 0), Item("c", 1))

        assertEquals(Item("a", 0), FolderOrder.coverItem(items) { it.rank })
        assertNull(FolderOrder.coverItem(emptyList<Item>()) { it.rank })
    }
}
