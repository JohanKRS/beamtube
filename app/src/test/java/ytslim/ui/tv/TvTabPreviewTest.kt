package ytslim.ui.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ytslim.ui.HomeTab

class TvTabPreviewTest {
    @Test
    fun onlyOneNeighborWithDownloadedThumbnailsIsPrepared() {
        assertEquals(HomeTab.RECOMMENDED, nextToPrepare(HomeTab.SUBSCRIPTIONS))
        assertEquals(HomeTab.EXPLORE, nextToPrepare(HomeTab.RECOMMENDED))
        assertEquals(HomeTab.RECOMMENDED, nextToPrepare(HomeTab.EXPLORE))
        assertEquals(HomeTab.EXPLORE, nextToPrepare(HomeTab.MUSIC))
        assertEquals(HomeTab.HISTORY, nextToPrepare(HomeTab.PLAYLISTS))
        assertNull(nextToPrepare(HomeTab.SEARCH))
        assertNull(nextToPrepare(HomeTab.HISTORY))
    }

    @Test
    fun largerThumbnailsAndLowMemoryReduceSpeculativeWork() {
        assertEquals(4, previewCount(402, lowRam = false))
        assertEquals(2, previewCount(402, lowRam = true))
        assertEquals(1, previewCount(804, lowRam = false))
        assertEquals(0, previewCount(804, lowRam = true))
        assertEquals(0, previewCount(0, lowRam = false))
        assertEquals(0, previewCount(Int.MAX_VALUE, lowRam = false))
    }
}
