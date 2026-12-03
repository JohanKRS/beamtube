package ytslim.data

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentSearchesTest {
    @Test
    fun theNewestComesFirstWithoutRepeats() {
        val list = RecentSearches.added(listOf("lofi", "Bike chain", "tides"), "bike CHAIN ")
        assertEquals(listOf("bike CHAIN", "lofi", "tides"), list)
    }

    @Test
    fun keepsOnlyTheLastEight() {
        val list = (1..10).fold(emptyList<String>()) { acc, n -> RecentSearches.added(acc, "search $n") }
        assertEquals(RecentSearches.MAX, list.size)
        assertEquals("search 10", list.first())
        assertEquals("search 3", list.last())
    }

    @Test
    fun blankAndMultilineQueries() {
        assertEquals(listOf("a"), RecentSearches.added(listOf("a"), "   "))
        assertEquals(listOf("two lines", "a"), RecentSearches.added(listOf("a"), "two\nlines"))
    }
}
