package ytslim.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** A ordem da fileira "Up next" do player da TV ([ShelfVideos.mix]). */
class ShelfVideosTest {
    private fun video(
        id: String,
        title: String = "Video $id",
        channel: String = "Other",
        channelId: String = "UC_OTHER",
        watched: Int = 0,
        shorts: Boolean = false,
        live: Boolean = false,
        playlist: String? = null,
    ) = Video(
        id = id, title = title, channelName = channel, channelId = channelId, thumbnailUrl = null, info = null,
        published = null, durationMs = 600_000, isLive = live, isUpcoming = false, isShorts = shorts,
        percentWatched = watched, playlistId = playlist, playlistIndex = -1,
    )

    private fun ids(prefix: String, count: Int) = (1..count).map { video("$prefix$it") }

    @Test
    fun theNextFromTheOriginThenTwoRelatedForEachRecommended() {
        val mixed = ShelfVideos.mix("now", ids("r", 6), ids("m", 3), listOf(video("a1"), video("a2")), ContentFilters())
        assertEquals(listOf("a1", "r1", "r2", "m1", "r3", "r4", "m2", "r5", "r6", "m3"), mixed.map { it.id })
    }

    @Test
    fun whenOneListEndsTheOtherGoesOn() {
        val fewRelated = ShelfVideos.mix("now", ids("r", 1), ids("m", 4), emptyList(), ContentFilters())
        assertEquals(listOf("r1", "m1", "m2", "m3", "m4"), fewRelated.map { it.id })
        val noAccount = ShelfVideos.mix("now", ids("r", 5), emptyList(), emptyList(), ContentFilters())
        assertEquals(listOf("r1", "r2", "r3", "r4", "r5"), noAccount.map { it.id })
    }

    @Test
    fun stopsAtTheMaximum() {
        val mixed = ShelfVideos.mix("now", ids("r", 100), ids("m", 100), emptyList(), ContentFilters())
        assertEquals(ShelfVideos.MAX, mixed.size)
        assertEquals(listOf("r1", "r2", "m1", "r3"), mixed.take(4).map { it.id })
    }

    @Test
    fun leavesOutTheVideoItselfRepeatsShortsLivesWatchedAndLists() {
        val related = listOf(
            video("now"), video("short", shorts = true), video("live", live = true), video("seen", watched = 95),
            video("mix", playlist = "RDabc"), video("a1"), video("r1"), video("both"),
        )
        val mine = listOf(video("both"), video("now"), video("m1"), video("r1"))
        val mixed = ShelfVideos.mix("now", related, mine, listOf(video("a1")), ContentFilters())
        assertEquals(listOf("a1", "r1", "both", "m1"), mixed.map { it.id })
    }

    @Test
    fun followsTheBlockedChannelsAndTopics() {
        val filters = ContentFilters(
            excluded = listOf(Topic("Politics", listOf("election"))),
            blocked = listOf(BlockedChannel("UC_BAD", "Bad")),
        )
        val related = listOf(video("e", title = "Election night"), video("b", channel = "Bad", channelId = "UC_BAD"), video("ok"))
        val mine = listOf(video("b2", channel = "Bad", channelId = "UC_BAD"), video("fine"))
        assertEquals(listOf("ok", "fine"), ShelfVideos.mix("now", related, mine, emptyList(), filters).map { it.id })
    }
}
