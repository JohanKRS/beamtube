package ytslim.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** O que entra na tela dos relacionados (o menu do toque longo, 1.0.15). */
class RelatedVideosTest {
    private fun video(
        id: String,
        title: String = "Video $id",
        channel: String = "Other",
        channelId: String? = null,
        watched: Int = 0,
        shorts: Boolean = false,
        live: Boolean = false,
        upcoming: Boolean = false,
        playlistId: String? = null,
    ) = Video(
        id = id, title = title, channelName = channel, channelId = channelId, thumbnailUrl = null, info = null,
        published = null, durationMs = 600_000, isLive = live, isUpcoming = upcoming, isShorts = shorts,
        percentWatched = watched, playlistId = playlistId, playlistIndex = -1,
    )

    @Test
    fun keepsTheOrderOfYouTubeAndTheWatchedOnes() {
        val page = listOf(video("a"), video("b", watched = 100), video("c"))
        assertEquals(listOf("a", "b", "c"), RelatedVideos.keep("now", listOf(page), ContentFilters()).map { it.id })
    }

    @Test
    fun leavesOutTheVideoItselfPlaylistsShortsLivesAndRepeats() {
        // A página do vídeo traz a playlist dele junto (com o próprio vídeo como capa) e mixes.
        val page = listOf(
            video("now"), video("now", playlistId = "PL_SERIES"), video("mix", playlistId = "RDmix"),
            video("short", shorts = true), video("live", live = true), video("soon", upcoming = true),
            video("untitled", title = " "), video("ok"),
        )
        val next = listOf(video("ok"), video("more"))
        assertEquals(listOf("ok", "more"), RelatedVideos.keep("now", listOf(page, next), ContentFilters()).map { it.id })
    }

    @Test
    fun followsBlockedChannelsAndTopicsYouSeeLessOf() {
        val filters = ContentFilters(
            excluded = listOf(Topic("Cars", listOf("lamborghini"))),
            // Os relacionados vêm sem o ID do canal: o nome basta.
            blocked = listOf(BlockedChannel("UC_LOUD", "Loud Channel")),
        )
        val page = listOf(
            video("car", title = "Drive around Earth in a Lamborghini"),
            video("loud", channel = "Loud Channel"),
            video("keep", title = "Backpropagation, intuitively"),
        )
        assertEquals(listOf("keep"), RelatedVideos.keep("now", listOf(page), filters).map { it.id })
    }

    @Test
    fun seeMoreTopicsDoNotJumpAhead() {
        val filters = ContentFilters(preferred = listOf(Topic("Math", listOf("math"))))
        val page = listOf(video("a", title = "Physics"), video("b", title = "Math"))
        assertEquals(listOf("a", "b"), RelatedVideos.keep("now", listOf(page), filters).map { it.id })
    }
}
