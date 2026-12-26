package ytslim.ui.tv

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ytslim.data.Video
import ytslim.ui.ListEdits

class TvPlaylistOrderTest {
    private val videos = (1..125).map {
        Video("v$it", "Title $it", null, null, null, null, null, 0, false, false, false, 0, "p", it)
    }

    @Test
    fun visibleOrderMatchesAnInsertionAtEveryPairOfPositions() {
        for (size in 1..33) {
            val indices = (0 until size).toList()
            for (from in indices) for (to in indices) {
                val move = TvPlaylistMove("a", from, to, "b")
                assertEquals(ListEdits.moved(indices, from, to), indices.map(move::source))
            }
        }
    }

    @Test
    fun noDirectionEscapesOrWrapsHorizontallyEvenOnAnIncompleteRow() {
        for (size in 1..42) for (to in 0 until size) {
            val move = TvPlaylistMove("a", 0, to, "b")
            for (rtl in listOf(false, true)) {
                val prev = move.next(if (rtl) Key.DirectionRight else Key.DirectionLeft, size, rtl)
                val next = move.next(if (rtl) Key.DirectionLeft else Key.DirectionRight, size, rtl)
                assertEquals(if (to % 4 == 0) to else to - 1, prev)
                assertEquals(if (to % 4 == 3 || to == size - 1) to else to + 1, next)
                assertEquals(if (to < 4) to else to - 4, move.next(Key.DirectionUp, size, rtl))
                val down = when {
                    to + 4 < size -> to + 4
                    to / 4 == (size - 1) / 4 -> to
                    else -> size - 1
                }
                assertEquals(down, move.next(Key.DirectionDown, size, rtl))
            }
        }
    }

    @Test
    fun appendingAPagePreservesTheEntryEvenIfTwoVideosHaveTheSameId() {
        val list = videos.toMutableList()
        list[2] = list[2].copy(id = list[0].id)
        val sent = mutableListOf<TvPlaylistMove>()
        val order = TvPlaylistOrder { sent.add(it) }
        order.select(list[2].rowKey, 2, list.take(5))
        order.arrow(Key.DirectionDown, list.take(5), false)
        assertEquals(4, order.held?.to)
        order.arrow(Key.DirectionDown, list, false)
        assertTrue(order.held!!.matches(list))
        order.select(list[2].rowKey, 8, list)
        assertEquals(TvPlaylistMove(list[2].rowKey, 2, 8, list[8].rowKey), sent.single())
        assertNull(order.held)
    }

    @Test
    fun replacingSourceOrDestinationNeverMovesAnotherEntry() {
        for (index in listOf(1, 5)) {
            val order = TvPlaylistOrder { error("enviou a posição de outro vídeo") }
            val key = videos[1].rowKey
            order.select(key, 1, videos)
            order.arrow(Key.DirectionDown, videos, false)
            val replacement = videos.toMutableList().apply { removeAt(index) }
            assertFalse(order.held!!.matches(replacement))
            order.select(key, 5, replacement)
            assertNull(order.held)
        }
    }

    @Test
    fun backAndReturningToTheOriginDoNotWriteToTheAccount() {
        val order = TvPlaylistOrder { error("enviou sem mudança confirmada") }
        val key = videos[5].rowKey
        order.select(key, 5, videos)
        order.arrow(Key.DirectionLeft, videos, false)
        order.arrow(Key.DirectionRight, videos, false)
        order.select(key, 5, videos)
        assertNull(order.held)
        order.select(key, 5, videos)
        repeat(18) { order.arrow(Key.DirectionDown, videos, false) }
        order.cancel()
        assertNull(order.held)
    }
}
