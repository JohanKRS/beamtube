package ytslim.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThumbnailWindowTest {
    @Test
    fun aHeaderDoesNotMakePrefetchSkipTheNextCard() {
        val window = thumbnailWindow(100, first = 0, last = 8, headers = 1, backwards = false)
        assertEquals(0..7, window.visible)
        assertEquals((8..31).toList(), window.ahead.toList())
        val headerOnly = thumbnailWindow(3, 0, 0, 1, false)
        assertTrue(headerOnly.visible.isEmpty())
        assertEquals(listOf(0, 1, 2), headerOnly.ahead.toList())
    }

    @Test
    fun reversingPrefersTheNearestItemsAndDoesNotRepeatVisibleOnes() {
        val up = thumbnailWindow(100, 30, 41, 0, true)
        assertEquals(30..41, up.visible)
        assertEquals((29 downTo 6).toList(), up.ahead.toList())
        assertEquals(listOf(1, 0), thumbnailWindow(100, 3, 14, 1, true).ahead.toList())
        assertTrue(thumbnailWindow(100, 0, 7, 0, true).ahead.none())
    }

    @Test
    fun aFooterOrAnOldLayoutAfterRefreshCannotReadPastTheNewList() {
        val last = thumbnailWindow(12, 6, 12, 0, false)
        assertEquals(6..11, last.visible)
        assertTrue(last.ahead.none())
        assertTrue(thumbnailWindow(10, 40, 51, 0, false).visible.isEmpty())
        assertTrue(thumbnailWindow(0, 4, 8, 0, true).ahead.none())
        assertTrue(thumbnailWindow(12, 0, -1, 0, false).ahead.none())
    }
}
