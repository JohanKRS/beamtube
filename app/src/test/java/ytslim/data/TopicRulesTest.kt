package ytslim.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TopicRulesTest {
    private fun video(
        id: String,
        title: String = id,
        channel: String = "Some channel",
        channelId: String = "UC$id",
        shorts: Boolean = false,
        live: Boolean = false,
    ) = Video(
        id = id, title = title, channelName = channel, channelId = channelId, thumbnailUrl = null, info = null,
        published = null, durationMs = 600_000, isLive = live, isUpcoming = false, isShorts = shorts,
        percentWatched = 0, playlistId = null, playlistIndex = -1,
    )

    private val sports = Topic("Sports", listOf("futebol", "copa do mundo"))
    private val ai = Topic("AI", listOf("ai", "inteligência artificial"))

    @Test
    fun normalizesCaseAccentsAndPunctuation() {
        assertEquals("inteligencia artificial", TopicRules.normalize("  Inteligência   ARTIFICIAL! "))
        assertEquals("c plus plus em 2026", TopicRules.normalize("C++ em 2026"))
    }

    @Test
    fun matchesWholeWordsOnly() {
        assertTrue(TopicRules.matches("O melhor do FUTEBOL brasileiro", sports))
        assertTrue(TopicRules.matches("Resumo da Copa do Mundo", sports))
        assertTrue(TopicRules.matches("How AI works", ai))
        assertTrue(TopicRules.matches("Inteligencia artificial na prática", ai))
        assertFalse(TopicRules.matches("My aim is true", ai))
        assertFalse(TopicRules.matches("Copa de café", sports))
    }

    @Test
    fun blockedChannelsAndExcludedTopicsAreLeftOut() {
        val filters = ContentFilters(excluded = listOf(sports), preferred = emptyList(), blocked = listOf(BlockedChannel("UCbad", "Bad")))
        assertTrue(TopicRules.isExcluded(video("x", channelId = "UCbad"), filters))
        assertTrue(TopicRules.isExcluded(video("y", channel = "Canal do Futebol"), filters))
        assertFalse(TopicRules.isExcluded(video("z", title = "Kotlin coroutines"), filters))
    }

    @Test
    fun blockedChannelsAreFoundByNameWhenTheIdIsMissing() {
        val filters = ContentFilters(excluded = emptyList(), preferred = emptyList(), blocked = listOf(BlockedChannel("UCbad", "Canal Ruim")))
        val noId = video("a").copy(channelId = null, channelName = "Canal ruim • 2M views • 1 year ago")
        assertTrue(TopicRules.isBlocked(noId, filters))
        assertFalse(TopicRules.isBlocked(noId.copy(channelName = "Outro canal • 1K views"), filters))
    }

    @Test
    fun recommendationsPutPreferredFirstWithinEachPage() {
        val filters = ContentFilters(excluded = listOf(sports), preferred = listOf(ai), blocked = emptyList())
        val page1 = listOf(
            video("1", "Cooking pasta"),
            video("2", "AI news"),
            video("3", "Futebol hoje"),
            video("4", "Short", shorts = true),
            video("5", "Live now", live = true),
            video("6", "AI agents"),
        )
        val page2 = listOf(video("7", "Gardening"), video("2", "AI news"), video("8", "Learning AI"))
        val ids = TopicRules.recommend(listOf(page1, page2), filters).map { it.id }
        assertEquals(listOf("2", "6", "1", "8", "7"), ids)
    }

    @Test
    fun paginationReadsEachPageOnlyOnceEvenWhenCountingAndSaving() {
        val cache = RecommendedVideos()
        val filters = ContentFilters(preferred = listOf(ai))
        var reads = 0
        val pages = List(20) { page ->
            object : AbstractList<Video>() {
                override val size = 30
                override fun get(index: Int): Video {
                    reads++
                    return video("$page-$index")
                }
            }
        }
        for (count in 1..pages.size) {
            val input = pages.take(count)
            val shown = cache.shown(input, filters)
            assertEquals(count * 30, shown.size)
            assertSame(shown, cache.shown(input, filters))
            assertSame(shown, cache.shown(input.toList(), filters.copy()))
        }
        assertEquals(600, reads)
        // Como antes, refazendo a seleção completa a cada página, mesmo sem contar nem salvar.
        reads = 0
        for (count in 1..pages.size) TopicRules.recommend(pages.take(count), filters)
        assertEquals(6_300, reads)
    }

    @Test
    fun paginationDropsOldIdsOnRefreshWhenLeavingTheTabAndWhenChangingFilters() {
        val cache = RecommendedVideos()
        val filters = ContentFilters(excluded = listOf(sports), preferred = listOf(ai))
        val kept = listOf(video("x", "old"), video("y", "futebol"))
        val fresh = listOf(video("z"), video("x", "AI"), video("y", "new"))
        val extra = listOf(video("q"), video("z", "AI"), video("w", "AI"))
        val together = listOf(kept, fresh)
        val afterLeaving = listOf(fresh, extra)
        val edited = filters.copy(blocked = listOf(BlockedChannel("UCz", "blocked")))
        for ((pages, prefs) in listOf(
            listOf(kept) to filters, together to filters, (together + listOf(extra)) to filters,
            afterLeaving to filters, afterLeaving to edited, listOf(kept) to ContentFilters(),
        )) {
            assertEquals(TopicRules.recommend(pages, prefs), cache.shown(pages, prefs))
        }
    }

    @Test
    fun keywordsAreSplitByCommas() {
        assertEquals(listOf("a", "b c", "d"), TopicRules.parseKeywords(" a, b c ,, d, a "))
    }

    @Test
    fun normalizeFastPathMatchesAccentedAndPunctuationEdgeCases() {
        assertEquals("", TopicRules.normalize(""))
        assertEquals("", TopicRules.normalize("   ---!!!   "))
        assertEquals("kotlin 2 3", TopicRules.normalize("Kotlin 2.3"))
        assertEquals("c plus plus e plus plus", TopicRules.normalize("C++ e ++"))
        assertEquals("acao reacao", TopicRules.normalize("Ação & Reação"))
        assertEquals("a plus b", TopicRules.normalize("a+b"))
    }

    @Test
    fun needleIndexHandlesSharedFirstWordAndEmptyFilters() {
        val multi = Topic("Multi", listOf("copa do mundo", "copa libertadores"))
        val filters = ContentFilters(excluded = listOf(multi), preferred = emptyList(), blocked = emptyList())
        assertTrue(TopicRules.isExcluded(video("1", "Final da Copa Libertadores hoje"), filters))
        assertTrue(TopicRules.isExcluded(video("2", "Copa do Mundo 2026"), filters))
        assertFalse(TopicRules.isExcluded(video("3", "Copa do Brasil"), filters))
        assertFalse(TopicRules.isExcluded(video("4", "Copa"), filters))
        val empty = ContentFilters(emptyList(), emptyList(), emptyList())
        assertFalse(TopicRules.isExcluded(video("5", "Copa Libertadores"), empty))
        assertFalse(TopicRules.isPreferred(video("6", "Copa do Mundo"), empty))
    }
}
