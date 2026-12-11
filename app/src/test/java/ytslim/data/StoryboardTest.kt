package ytslim.data

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemStoryboard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryboardTest {
    // O tamanho que o motor escolhe na maioria dos vídeos: folhas de 5 x 5 quadros, um a cada 2 s.
    private val board = Storyboard(cols = 5, rows = 5, intervalMs = 2_000) { "https://i.ytimg.com/sb/x/storyboard3_L2/M$it.jpg" }

    @Test
    fun findsTheFrameOfAPosition() {
        assertEquals(Storyboard.Frame(sheet = 0, col = 0, row = 0), board.frameAt(0))
        assertEquals(Storyboard.Frame(sheet = 0, col = 1, row = 0), board.frameAt(2_500))
        assertEquals(Storyboard.Frame(sheet = 0, col = 0, row = 1), board.frameAt(10_000))
        assertEquals(Storyboard.Frame(sheet = 0, col = 4, row = 4), board.frameAt(49_999))
        assertEquals(Storyboard.Frame(sheet = 1, col = 0, row = 0), board.frameAt(50_000))
        assertEquals(Storyboard.Frame(sheet = 0, col = 0, row = 0), board.frameAt(-5))
    }

    @Test
    fun countsTheSheetsOfAVideo() {
        assertEquals(0, board.sheetCount(0))
        assertEquals(1, board.sheetCount(50_000))
        assertEquals(2, board.sheetCount(50_001))
        assertEquals(19, board.sheetCount(917_000))
    }

    // Uma live: folhas de 3 x 3, um quadro por trecho do vídeo (o "sq" do YouTube).
    private val live = Storyboard(cols = 3, rows = 3, intervalMs = 0, live = true, frameWidth = 159, frameHeight = 90) {
        "https://i.ytimg.com/sb/x/storyboard_live_90_3x3_b1/M$it.jpg?rs=abc"
    }

    @Test
    fun findsTheFrameOfALiveSegment() {
        assertEquals(Storyboard.Frame(sheet = 0, col = 0, row = 0), live.frameOfSegment(0))
        assertEquals(Storyboard.Frame(sheet = 0, col = 2, row = 2), live.frameOfSegment(8))
        assertEquals(Storyboard.Frame(sheet = 1, col = 0, row = 0), live.frameOfSegment(9))
        // 2856341 = 317371 x 9 + 2: terceira coluna da primeira linha.
        assertEquals(Storyboard.Frame(sheet = 317_371, col = 2, row = 0), live.frameOfSegment(2_856_341))
        assertEquals("https://i.ytimg.com/sb/x/storyboard_live_90_3x3_b1/M317371.jpg?rs=abc", live.url(317_371))
    }

    @Test
    fun aLiveSheetNearTheLiveEdgeIsStillOpen() {
        // Ao vivo no trecho 100: a folha 11 (99 a 107) e a 10 (90 a 98, a menos de 9 trechos) ainda crescem.
        assertTrue(live.isOpen(11, 100))
        assertTrue(live.isOpen(10, 100))
        assertFalse(live.isOpen(9, 100))
        assertFalse(live.isOpen(0, 100))
    }

    @Test
    fun aLiveBoardNeverDividesByZero() {
        assertEquals(Storyboard.Frame(sheet = 0, col = 0, row = 0), live.frameAt(5_000))
        assertEquals(0, live.sheetCount(60_000))
    }

    @Test
    fun liveSpecsComeWithoutTheTimeOfEachFrame() {
        val spec = FakeStoryboard(cols = 3, rows = 3, width = 159, height = 90, eachMs = 0)
        assertNull(Storyboard.from(spec))
        val board = Storyboard.from(spec, live = true)!!
        assertTrue(board.live)
        assertEquals(159, board.frameWidth)
        assertEquals(90, board.frameHeight)
        assertEquals("M42", board.url(42))
    }

    private class FakeStoryboard(cols: Int, rows: Int, width: Int, height: Int, eachMs: Int) : MediaItemStoryboard {
        private val size = object : MediaItemStoryboard.Size {
            override fun getDurationEachMS() = eachMs
            override fun getStartNum() = 0
            override fun getWidth() = width
            override fun getHeight() = height
            override fun getRowCount() = rows
            override fun getColCount() = cols
        }

        override fun getGroupDurationMS() = size.durationEachMS * size.colCount * size.rowCount
        override fun getGroupSize() = size
        override fun getGroupUrl(imgNum: Int) = "M$imgNum"
    }
}
