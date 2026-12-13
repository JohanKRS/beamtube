package ytslim.data

import kotlinx.coroutines.runBlocking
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
        minutes: Int = 10,
        info: String? = null,
    ) = Video(
        id = id, title = title, channelName = channel, channelId = channelId, thumbnailUrl = null, info = info,
        published = null, durationMs = minutes * 60_000L, isLive = live, isUpcoming = upcoming, isShorts = shorts,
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

    // 1.0.17: filtros de data, duração e ordem, como na Explore (pedido do Johan, 2026-11-30). As
    // linhas são como o YouTube manda, nas duas fontes: "canal • visualizações • quando".

    private val neural = "But what is a neural network? | Deep learning chapter 1"
    private val now = 1_800_000_000_000L

    @Test
    fun durationAndDateFilterBothSources() {
        val beside = listOf(
            video("gd", title = "Gradient descent, how neural networks learn | Deep Learning Chapter 2", minutes = 20, info = "3Blue1Brown • 9.8M views • 9 years ago"),
            video("tf", title = "Transformers, the tech behind LLMs | Deep Learning Chapter 5", minutes = 27, info = "3Blue1Brown • 11M views • 2 years ago"),
        )
        val found = listOf(
            video("ibm", title = "Neural Networks Explained in 5 minutes", minutes = 4, info = "IBM Technology • 846K views • 4 years ago"),
            video("mit", title = "Introduction to Neural Networks and Deep Learning", minutes = 57, info = "MIT OpenCourseWare • 504K views • 10 months ago"),
            // Sem o "quando", não dá para saber a data: fica de fora quando ela é filtrada.
            video("nodate", title = "Neural networks, deep learning", minutes = 30, info = "Someone • 12 views"),
        )
        val long = SearchFilters(duration = SearchDuration.OVER_20)
        assertEquals(listOf("tf", "mit", "nodate"), RelatedVideos.firstPage("now", neural, beside, found, long, now).map { it.id })
        val longThisYear = long.copy(date = UploadDate.YEAR)
        assertEquals(listOf("mit"), RelatedVideos.firstPage("now", neural, beside, found, longThisYear, now).map { it.id })
        // "30 minutos ou mais" o YouTube não sabe: o app corta.
        val hour = SearchFilters(duration = SearchDuration.AT_LEAST_45)
        assertEquals(listOf("mit"), RelatedVideos.firstPage("now", neural, beside, found, hour, now).map { it.id })
    }

    @Test
    fun withoutFiltersNothingChanges() {
        val beside = listOf(video("gd", title = "Gradient descent, how neural networks learn | Deep Learning Chapter 2"))
        val found = listOf(video("ibm", title = "Neural Networks Explained in 5 minutes"))
        assertEquals(
            RelatedVideos.blend("now", neural, beside, found),
            RelatedVideos.firstPage("now", neural, beside, found, SearchFilters(), now),
        )
    }

    @Test
    fun newestAndMostViewedOrderTheWholeFirstPage() {
        val beside = listOf(
            video("gd", title = "Gradient descent, how neural networks learn | Deep Learning Chapter 2", info = "3Blue1Brown • 9.8M views • 9 years ago"),
            video("bp", title = "Backpropagation, intuitively | Deep Learning Chapter 3", info = "3Blue1Brown • 6.4M views • 3 days ago"),
        )
        val found = listOf(
            video("ibm", title = "Neural Networks Explained in 5 minutes", info = "IBM Technology • 846K views • 4 years ago"),
            video("new", title = "What is a neural network?", info = "Manika AI • 35 views • 5 hours ago"),
        )
        assertEquals(
            listOf("new", "bp", "ibm", "gd"),
            RelatedVideos.firstPage("now", neural, beside, found, SearchFilters(sort = SortBy.DATE), now).map { it.id },
        )
        assertEquals(
            listOf("gd", "bp", "ibm", "new"),
            RelatedVideos.firstPage("now", neural, beside, found, SearchFilters(sort = SortBy.VIEWS), now).map { it.id },
        )
    }

    @Test
    fun beforeAYearKeepsOnlyWhatIsSurelyOlder() {
        val year = java.util.Calendar.getInstance().apply { timeInMillis = now }.get(java.util.Calendar.YEAR)
        val found = listOf(
            video("old", title = "Neural networks", info = "Someone • 1M views • 9 years ago"),
            video("recent", title = "Neural networks again", info = "Someone • 1K views • 1 month ago"),
        )
        val before = SearchFilters(beforeYear = year - 2)
        assertEquals(listOf("old"), RelatedVideos.firstPage("now", neural, emptyList(), found, before, now).map { it.id })
    }

    private fun page(vararg videos: Video) = SearchPage(videos.map { SearchItem.VideoItem(it) }, null)

    private fun shown(result: RelatedVideos.Page, filters: ContentFilters = ContentFilters()) =
        RelatedVideos.keep("now", listOf(result.videos), filters).map { it.id }

    @Test
    fun chapterAndDescriptionBeatTheHeadlineAndUnrelatedHistory() {
        val title = "Você não vai acreditar no que aconteceu!"
        val near = listOf(
            video("chess", "Jogo de xadrez que você não vai acreditar"),
            video("space", "Buracos negros supermassivos"),
            video("light", "As lentes gravitacionais de Einstein"),
        )
        val description = """
            Aproveite o desconto com o cupom XADREZ
            https://xadrez.com/xadrez
            Buracos negros e lentes gravitacionais
            Inscreva-se no canal de xadrez
        """.trimIndent()
        val topic = requireNotNull(RelatedTopic.from(title, description, listOf("Intro", "Buracos negros", "Lentes gravitacionais"), near))
        assertEquals("buracos negros lentes gravitacionais", topic.query)
        val found = listOf(video("vague", "Como funciona a gravidade"), near[1])
        val ranked = RelatedVideos.firstPage("now", title, near, found, SearchFilters(), now, topic)
        // Nas duas fontes primeiro, outro capítulo mesmo sem palavras do título, depois a busca.
        assertEquals(listOf("space", "light", "vague"), ranked.map { it.id })
    }

    @Test
    fun searchNeedsNeitherWatchNextNorWordsFromTheTitle() {
        val title = "Você não vai acreditar!"
        val topic = requireNotNull(RelatedTopic.from(title, "Impressão 3D", emptyList(), emptyList()))
        assertEquals("impressao 3d", topic.query)
        assertEquals(null, RelatedTopic.broaderQuery(title, topic))
        assertEquals(null, RelatedTopic.from(title, "Patrocínio da loja\nhttps://youtube.com/a", listOf("Início", "Encerramento"), emptyList()))
        assertEquals(null, RelatedTopic.from("Saturno", "Muito obrigado por assistir", emptyList(), emptyList()))
        assertEquals(null, RelatedTopic.broaderQuery("Audi RS6", null))
        assertEquals(null, RelatedTopic.broaderQuery("🔥 2026", null))
    }

    @Test
    fun chapterIndexInDescriptionDoesNotTurnTheScreenResolutionIntoTheSubject() {
        // Caso de next_chapters.json do motor. A descrição repete os capítulos no fim.
        val title = "GTX 1050 Ti | Spider-Man Miles Morales"
        val chapters = listOf("1080p Very Low", "1080p Very Low / FSR 2.1 Quality", "1080p Low", "1080p Medium")
        val description = """
            Spider-Man Miles Morales tested on the GTX 1050Ti
            Timestamps
            1080p Very Low - 0:50
            01:20 1080p Very Low / FSR 2.1 Quality
            1080p Low - 2:00
            1080p Medium - 3:00
        """.trimIndent()
        val topic = requireNotNull(RelatedTopic.from(title, description, chapters, emptyList()))
        assertEquals("spider man miles morales", topic.query)
        val results = listOf(video("other", "Another game in 1080p Low"), video("game", "Spider-Man Miles Morales on PC"))
        assertEquals("game", topic.rank(emptyList(), results).first().id)
    }

    @Test
    fun keepTheNumberThatIdentifiesTheGameButNotTheEpisodeNumberOrDate() {
        val title = "Persona 3 Reload | Episódio 12 | 13/12/2026"
        val topic = requireNotNull(RelatedTopic.from(title, "Persona 3 Reload Gameplay", emptyList(), emptyList()))
        assertEquals("persona 3 reload", topic.query)
        val found = listOf(video("wrong", "Persona 5"), video("right", "Persona 3"))
        assertEquals("right", topic.rank(emptyList(), found).first().id)
        assertEquals("gtx 1050", RelatedTopic.broaderQuery("GTX 1050 hoje 2026-12-13", null))
    }

    @Test
    fun freshUploadWithoutDescriptionOrNeighborsCanUseAnotherChapter() = runBlocking {
        val title = "Uma despedida inesperada"
        val chapters = listOf("Introdução", "Sonda Cassini", "Patrocínio do canal", "Anéis de Saturno")
        val topic = requireNotNull(RelatedTopic.from(title, null, chapters, emptyList()))
        val source = RelatedVideos.Source("now", title, emptyList(), topic)
        val calls = mutableListOf<String>()
        val results = RelatedVideos.collect(source, SearchFilters(), ContentFilters(), now) { request ->
            calls += request.title
            if (calls.size == 1) page() else page(video("saturn", "A origem dos anéis de Saturno"))
        }
        assertEquals(listOf("sonda cassini", "aneis saturno"), calls)
        assertEquals(listOf("saturn"), shown(results))
    }

    @Test
    fun freshUploadWithOnlyItselfAndCopiesGetsOlderResultsAboutItsSubject() = runBlocking {
        val title = "URGENTE! SpaceX Starship hoje | 13/12/2026"
        val calls = mutableListOf<String>()
        val source = RelatedVideos.Source("now", title, emptyList(), null)
        val result = RelatedVideos.collect(source, SearchFilters(), ContentFilters(), now) { request ->
            calls += request.title
            if (request.title == title) page(
                video("now", title, info = "1 hour ago"), video("dub", "[Dub] $title"), video("short", shorts = true),
                video("live", live = true), video("mix", playlistId = "RDmix"),
            ) else page(video("older", "Construção da Starship", info = "2 years ago"))
        }
        assertEquals(listOf(title, "spacex starship"), calls)
        assertEquals(listOf("older"), shown(result))
    }

    @Test
    fun sparseResultsBroadenTheSubjectOnceWithoutDroppingFiltersOrGoodMatches() = runBlocking {
        val title = "Episódio 42"
        val topic = requireNotNull(RelatedTopic.from(
            title, "Redes neurais e aprendizado profundo", listOf("Redes neurais", "Aprendizado profundo"), emptyList(),
        ))
        val source = RelatedVideos.Source("now", title, emptyList(), topic)
        val filters = SearchFilters(duration = SearchDuration.AT_LEAST_30, date = UploadDate.TODAY, sort = SortBy.DATE)
        val content = ContentFilters(blocked = listOf(BlockedChannel("UC_spam", "Spam")))
        val calls = mutableListOf<TitleSearch>()
        val keeper = video("one", "Redes neurais", minutes = 40, info = "8 hours ago")
        val result = RelatedVideos.collect(source, filters, content, now) { request ->
            calls += request
            if (calls.size == 1) page(
                keeper, keeper, video("shorter", minutes = 25, info = "4 hours ago"),
                video("promoted", channel = "Spam", minutes = 55, info = "5 hours ago"),
                video("old", minutes = 66, info = "3 days ago"),
            ) else page(
                keeper, video("other", "Aprendizado profundo", minutes = 30, info = "2 hours ago"),
                video("old2", minutes = 30, info = "4 days ago"), video("missing", minutes = 50),
            )
        }
        assertEquals(listOf(TitleSearch("redes neurais aprendizado profundo", filters), TitleSearch("redes neurais", filters)), calls)
        assertEquals(listOf("other", "one"), shown(result, content))
    }

    @Test
    fun enoughUsableResultsSkipTheSecondSearch() = runBlocking {
        val title = "Novas baterias de estado sólido em 2026"
        var calls = 0
        val result = RelatedVideos.collect(RelatedVideos.Source("now", title, emptyList(), null), SearchFilters(), ContentFilters(), now) {
            calls++
            page(video("a"), video("b"), video("c"), video("d"))
        }
        assertEquals(1, calls)
        assertEquals(listOf("a", "b", "c", "d"), shown(result))
    }

    @Test
    fun missingSearchDoesNotEraseTheOtherSourceOrTriggerEndlessRetries() = runBlocking {
        val title = "Como fazer pão caseiro hoje"
        val near = listOf(video("b", "Pão caseiro integral"))
        val source = RelatedVideos.Source("now", title, near, null)
        var calls = 0
        val result = RelatedVideos.collect(source, SearchFilters(), ContentFilters(), now) {
            calls++
            throw java.io.IOException("offline")
        }
        assertEquals(2, calls)
        assertEquals(listOf("b"), shown(result))
    }
}
