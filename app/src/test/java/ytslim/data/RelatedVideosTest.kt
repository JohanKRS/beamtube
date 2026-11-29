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

    // 1.0.16: o Johan achou os relacionados fora do tema. Os casos são de listas reais do YouTube.

    @Test
    fun fromTheListBesideTheVideoOnlyTheSameSubjectStays() {
        val title = "But what is a neural network? | Deep learning chapter 1"
        val beside = listOf(
            video("gd", title = "Gradient descent, how neural networks learn | Deep Learning Chapter 2"),
            video("street", title = "Incredible Street Performances Caught on Camera"),
            video("tf", title = "Transformers, the tech behind LLMs | Deep Learning Chapter 5"),
            video("chess", title = "Subscriber sent me a game. I'm retiring."),
            // Uma palavra só em comum num título longo não basta.
            video("ai", title = "LLMs explained: a network of ideas"),
        )
        val found = listOf(video("ibm", title = "Neural Networks Explained in 5 minutes"), video("sq", title = "The Essential Main Ideas of Neural Networks"))
        assertEquals(listOf("gd", "ibm", "tf", "sq"), RelatedVideos.blend("now", title, beside, found).map { it.id })
    }

    @Test
    fun theSearchFillsInWhenNothingBesideIsOnTheSubject() {
        val title = "I BOUGHT A WRECKED AUDI RS6 THEN REBUILT IT IN 9 DAYS"
        val beside = listOf(video("yacht", title = "I Bought a One-of-a-Kind Yacht"), video("beast", title = "Drive Around Earth In Lamborghini"))
        val found = listOf(video("a", title = "REBUILDING A WRECKED RS6 THEN TAKING IT BACK TO AUDI"), video("b", title = "Rebuilding A COMPLETELY DESTROYED Audi RS3!"))
        assertEquals(listOf("a", "b"), RelatedVideos.blend("now", title, beside, found).map { it.id })
    }

    @Test
    fun copiesOfTheVideoLeave() {
        val title = "But what is a neural network? | Deep learning chapter 1"
        val found = listOf(
            video("dub", title = "[Hindi Dub] But what is a neural network? | Deep learning chapter 1"),
            video("other", title = "Neural Network In 5 Minutes | What Is A Neural Network?"),
        )
        assertEquals(listOf("other"), RelatedVideos.blend("now", title, emptyList(), found).map { it.id })
    }

    @Test
    fun accentsPluralsAndShortTitles() {
        // Sem acento e no plural conta igual; num título curto uma palavra basta.
        val title = "Pão caseiro fácil"
        val beside = listOf(video("a", title = "PAES CASEIROS: o mais facil"), video("b", title = "Pizza de liquidificador"))
        assertEquals(listOf("a"), RelatedVideos.blend("now", title, beside, emptyList()).map { it.id })
        assertEquals(setOf("network", "neural", "deep"), TitleWords.of("The NEURAL networks of a deep video"))
    }

    @Test
    fun aTitleWithoutWordsKeepsTheWholeListBeside() {
        val beside = listOf(video("a", title = "Anything"), video("b", title = "Something else"))
        assertEquals(listOf("a", "b"), RelatedVideos.blend("now", "🔥🔥 2024", beside, emptyList()).map { it.id })
    }
}
