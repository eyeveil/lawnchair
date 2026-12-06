package app.lawnchair.allapps

import org.junit.Assert.assertEquals
import org.junit.Test

class DrawerSortOrderTest {

    private val byName = Comparator<String> { a, b -> a.compareTo(b, ignoreCase = true) }

    private fun sort(items: List<String>, scores: Map<String, Double>) = sortByUsage(items, { scores[it] }, byName)

    @Test
    fun higherScoreComesFirst() {
        val result = sort(listOf("Camera", "Maps", "Zoom"), mapOf("Zoom" to 9.0, "Maps" to 3.0, "Camera" to 1.0))
        assertEquals(listOf("Zoom", "Maps", "Camera"), result)
    }

    @Test
    fun tiesKeepAlphabeticalOrder() {
        val result = sort(listOf("zoom", "Camera", "Maps"), mapOf("zoom" to 2.0, "Camera" to 2.0, "Maps" to 2.0))
        assertEquals(listOf("Camera", "Maps", "zoom"), result)
    }

    @Test
    fun appsWithoutUsageFollowUsedAppsAlphabetically() {
        val result = sort(listOf("Zoom", "Clock", "Maps", "Atlas"), mapOf("Maps" to 0.5))
        assertEquals(listOf("Maps", "Atlas", "Clock", "Zoom"), result)
    }

    @Test
    fun zeroAndNegativeScoresCountAsNoUsage() {
        val result = sort(listOf("Beta", "Alpha", "Gamma"), mapOf("Gamma" to -4.0, "Beta" to 0.0, "Alpha" to 1.0))
        assertEquals(listOf("Alpha", "Beta", "Gamma"), result)
    }

    @Test
    fun noScoresGivesAlphabeticalOrder() {
        assertEquals(listOf("a", "B", "c"), sort(listOf("c", "a", "B"), emptyMap()))
    }

    @Test
    fun emptyListStaysEmpty() {
        assertEquals(emptyList<String>(), sort(emptyList(), mapOf("x" to 1.0)))
    }

    @Test
    fun fromStringParsesKeysAndDefaultsToAlphabetical() {
        assertEquals(DrawerSortOrder.MostUsed, DrawerSortOrder.fromString("most_used"))
        assertEquals(DrawerSortOrder.Alphabetical, DrawerSortOrder.fromString("alphabetical"))
        assertEquals(DrawerSortOrder.Alphabetical, DrawerSortOrder.fromString("garbage"))
        DrawerSortOrder.entries.forEach { assertEquals(it, DrawerSortOrder.fromString(it.key)) }
    }
}
