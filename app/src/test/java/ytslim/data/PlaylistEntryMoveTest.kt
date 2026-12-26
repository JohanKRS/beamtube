package ytslim.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistEntryMoveTest {
    private fun videos(ids: String) = ids.mapIndexed { i, id ->
        Video(id.toString(), "Title", null, null, null, null, null, 0, false, false, false, 0, "list", i)
    }

    private fun positions(ids: String) = ids.indices.associate { "k$it" to ids[it].toString() }

    @Test
    fun keepsEachCopyButIgnoresAnExtraRendererForTheSameEntry() {
        val json = """
            {"items":[
                {"tileRenderer":{"contentId":"a","menu":{"setVideoId":"k0"}}},
                {"playlistPanelVideoRenderer":{"videoId":"a","setVideoId":"k0"}},
                {"playlistVideoRenderer":{"videoId":"b","setVideoId":"k1"}},
                {"lockupViewModel":{"contentId":"a","setVideoId":"k2"}}
            ]}
        """
        val page = PlaylistItemIds.parse(Json.parseToJsonElement(json))
        assertFalse(page.missingPosition)
        assertEquals(mapOf("a" to "k0", "b" to "k1"), page.setVideoIds)
        assertEquals(positions("aba").toList(), page.entries.toList())
        val move = PlaylistEntryMove.ifRepeated(videos("aba"), 2, 0, false)!!
        assertEquals(PlaylistEntryMove.Keys("k2", "k0"), move.resolve(page.entries, false))
    }

    @Test
    fun anUnidentifiedCopyCannotBeSilentlySkipped() {
        val json = """
            [{"tileRenderer":{"contentId":"a"}},
             {"tileRenderer":{"contentId":"a","setVideoId":"k1"}}]
        """
        val page = PlaylistItemIds.parse(Json.parseToJsonElement(json))
        assertTrue(page.missingPosition)
        assertEquals(mapOf("a" to "k1"), page.setVideoIds)
    }

    @Test
    fun movingAnotherVideoBeforeTheSecondCopyUsesThatCopy() {
        val order = PlaylistEntryMove.ifRepeated(videos("xaba"), 0, 2, false)!!
        assertEquals(PlaylistEntryMove.Keys("k0", "k3"), order.resolve(positions("xaba"), false))
    }

    @Test
    fun theEndOfALoadedPageIsNotTheEndOfThePlaylist() {
        val order = PlaylistEntryMove.ifRepeated(videos("abad"), 2, 3, true)!!
        assertEquals(5, order.required)
        assertNull(order.resolve(positions("abad"), true))
        assertNull(order.resolve(positions("abad"), false))
        assertEquals(PlaylistEntryMove.Keys("k2", "k4"), order.resolve(positions("abadc"), false))
        assertEquals(PlaylistEntryMove.Keys("k2", "k4"), order.resolve(positions("abada"), true))
    }

    @Test
    fun doNotInventAnEndOrUsePositionsFromAnotherOrder() {
        val order = PlaylistEntryMove.ifRepeated(videos("aabc"), 1, 3, false)!!
        assertNull(order.resolve(positions("aabc"), true))
        assertNull(order.resolve(positions("aacb"), false))
        assertNull(order.resolve(positions("abc"), false))
        assertNull(order.resolve(positions("aabcd"), false))
        assertEquals(PlaylistEntryMove.Keys("k1", null), order.resolve(positions("aabc"), false))
    }

    @Test
    fun uniqueEntriesKeepTheOriginalPathEvenWhenAnotherVideoIsRepeated() {
        assertNull(PlaylistEntryMove.ifRepeated(videos("abcd"), 0, 1, false))
        assertNull(PlaylistEntryMove.ifRepeated(videos("aabc"), 3, 2, false))
        assertNull(PlaylistEntryMove.ifRepeated(videos("aabc"), 0, 0, false))
        assertNull(PlaylistEntryMove.ifRepeated(videos("aabc"), 2, 4, false))
    }

    @Test
    fun everyDestinationInAListOfCopiesKeepsTheRightNeighbour() {
        for (n in 2..23) {
            val ids = "a".repeat(n)
            val list = videos(ids)
            val server = positions(ids)
            for (from in list.indices) for (to in list.indices) {
                if (from == to) continue
                val order = PlaylistEntryMove.ifRepeated(list, from, to, false)!!
                val moved = server.keys.toMutableList().apply { add(to, removeAt(from)) }
                val expected = PlaylistEntryMove.Keys("k$from", moved.getOrNull(to + 1))
                assertEquals(expected, order.resolve(server, false))
            }
        }
    }
}
