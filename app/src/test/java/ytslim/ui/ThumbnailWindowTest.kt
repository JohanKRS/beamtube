package ytslim.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ThumbnailWindowTest {
    @Test
    fun continuousScrollingKeepsVisibleRequestsAndDropsDistantOnes() = runTest {
        val items = (0..100).map { "url$it" }
        val visible = MutableStateFlow(ThumbnailViewport(items, 0, 7))
        val active = mutableSetOf<String>()
        val requests = mutableListOf<String>()
        val follow = launch {
            followThumbnails(visible, 0, { it }) { url ->
                requests += url
                active += url
                try { awaitCancellation() } finally { active -= url }
            }
        }
        runCurrent()
        assertEquals(items.subList(8, 32).toSet(), active)
        for (start in 1..6) {
            visible.value = ThumbnailViewport(items, start, start + 7)
            advanceTimeBy(25)
        }
        assertTrue("url8" in active)
        assertEquals(1, requests.count { it == "url8" })
        assertTrue("url35" in active)
        visible.value = ThumbnailViewport(items, 60, 67)
        advanceTimeBy(150)
        assertEquals(items.subList(68, 92).toSet(), active)
        visible.value = ThumbnailViewport(items, 50, 57)
        advanceTimeBy(150)
        assertEquals(items.subList(26, 50).toSet(), active)
        follow.cancelAndJoin()
        assertTrue(active.isEmpty())
    }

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
