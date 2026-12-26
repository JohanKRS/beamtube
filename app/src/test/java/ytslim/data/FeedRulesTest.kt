package ytslim.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedRulesTest {
    private fun video(
        id: String,
        published: String? = null,
        live: Boolean = false,
        upcoming: Boolean = false,
        shorts: Boolean = false,
    ) = Video(
        id = id, title = id, channelName = "c", channelId = "UC$id", thumbnailUrl = null, info = null,
        published = published, durationMs = 600_000, isLive = live, isUpcoming = upcoming, isShorts = shorts,
        percentWatched = 0, playlistId = null, playlistIndex = -1,
    )

    @Test
    fun shortsNeverShowAndLivesFollowTheToggle() {
        assertFalse(FeedRules.keep(video("a", shorts = true), showLives = true))
        assertFalse(FeedRules.keep(video("b", live = true), showLives = false))
        assertFalse(FeedRules.keep(video("c", upcoming = true), showLives = false))
        assertTrue(FeedRules.keep(video("d", live = true), showLives = true))
        assertTrue(FeedRules.keep(video("e"), showLives = false))
    }

    @Test
    fun readsRelativeTimesInEnglishPortugueseAndSpanish() {
        val hour = 3_600_000L
        assertEquals(3 * hour, RelativeTime.agoMs("3 hours ago"))
        assertEquals(3 * hour, RelativeTime.agoMs("há 3 horas"))
        assertEquals(2 * 24 * hour, RelativeTime.agoMs("Streamed 2 days ago"))
        assertEquals(24 * hour, RelativeTime.agoMs("1 dia atrás"))
        assertEquals(2 * 30 * 24 * hour, RelativeTime.agoMs("há 2 meses"))
        assertEquals(5 * 60_000L, RelativeTime.agoMs("5 minutes ago"))
        assertEquals(3 * 24 * hour, RelativeTime.agoMs("hace 3 días"))
        assertEquals(2 * 365 * 24 * hour, RelativeTime.agoMs("Canal • 1,2 M de visualizaciones • hace 2 años"))
        assertEquals(7 * 24 * hour, RelativeTime.agoMs("hace 1 semana"))
        // Visualizações não são tempo.
        assertEquals(4 * 7 * 24 * hour, RelativeTime.agoMs("Canal • 12 mil visualizações • há 4 semanas"))
        assertEquals(hour, RelativeTime.agoMs("Channel • 1.2M views • 1 hour ago"))
        assertNull(RelativeTime.agoMs("Channel • 12K views"))
        // A forma curta da TV em inglês (dezembro de 2026); "1.2M" não é tempo.
        assertEquals(4 * 24 * hour, RelativeTime.agoMs("4d ago"))
        assertEquals(30 * 24 * hour, RelativeTime.agoMs("1mo ago"))
        assertEquals(3 * 7 * 24 * hour, RelativeTime.agoMs("Siraj Raval • 118K • 3w ago"))
        assertEquals(4 * 365 * 24 * hour, RelativeTime.agoMs("Fireship • 1.2M • 4y ago"))
        assertEquals(2 * hour, RelativeTime.agoMs("Channel • 1.2M • 2h ago"))
        assertEquals(5 * 60_000L, RelativeTime.agoMs("5m ago"))
        assertNull(RelativeTime.agoMs("Channel • 1.2M"))
        assertNull(RelativeTime.agoMs(null))
    }

    @Test
    fun estimateKeepsYouTubeOrder() {
        val now = 1_000_000_000L
        val timed = FeedMerge.estimate(
            listOf(video("a", "1 hour ago"), video("b", null), video("c", "30 minutes ago"), video("d", "2 days ago")),
            now,
        )
        assertEquals(now - 3_600_000, timed[0].atMs)
        assertEquals(timed[0].atMs, timed[1].atMs) // sem data: herda a anterior
        assertEquals(timed[1].atMs, timed[2].atMs) // "30 min" depois de "1 h" não sobe na lista
        assertTrue(timed[3].atMs < timed[2].atMs)
    }

    @Test
    fun incrementalSubscriptionsMatchTheFullMergeAsPagesAndFiltersChange() {
        val selection = SubscriptionVideos()
        val channels = (0..99).map { n ->
            Timed(video("v$n", live = n % 5 == 0, shorts = n % 13 == 0), 500L - n / 2)
        }
        val extras = listOf(
            Timed(video("late"), 200L), Timed(video("first"), 600L), Timed(video("v2"), 590L),
            Timed(video("tie"), 499L), Timed(video("tie2"), 499L), Timed(video("live", live = true), 540L),
            Timed(video("tie"), 525L), Timed(video("blocked"), 580L), Timed(video("short", shorts = true), 550L),
        )
        val selected = ContentFilters(
            excluded = listOf(Topic("topic", listOf("tie2", "v3"))),
            blocked = listOf(BlockedChannel("UCblocked", "Blocked channel"), BlockedChannel("UCv5", "Five")),
        )
        val pages = listOf(emptyList(), channels.take(20), channels.take(40), channels, channels.drop(55))
        for (filters in listOf(ContentFilters(), selected)) for (lives in listOf(false, true)) {
            for (feed in pages) for (additional in listOf(emptyList(), extras)) for (complete in listOf(false, true)) {
                val kept = feed.filter { FeedRules.keep(it.video, lives) && !TopicRules.isBlocked(it.video, filters) }
                val ids = kept.mapTo(hashSetOf()) { it.video.id }
                val minimum = if (complete) Long.MIN_VALUE else kept.lastOrNull()?.atMs ?: Long.MIN_VALUE
                val shown = additional.filter {
                    FeedRules.keep(it.video, lives) && !TopicRules.isExcluded(it.video, filters) && it.atMs >= minimum && ids.add(it.video.id)
                }
                val expected = (kept + shown).sortedByDescending { it.atMs }.map { it.video }
                val actual = selection.shown(feed, additional, lives, filters, complete)
                assertEquals(expected, actual)
                assertSame(actual, selection.shown(feed, additional, lives, filters, complete))
            }
        }
    }

    @Test
    fun playlistVideosWaitForTheirPageAndNeverDuplicate() {
        val now = 10_000_000_000L
        val feed = FeedMerge.estimate(listOf(video("a", "1 hour ago"), video("b", "1 day ago")), now)
        val fresh = Timed(video("p1"), now - 2 * 3_600_000) // entre a e b
        val old = Timed(video("p2"), now - 5L * 24 * 3_600_000) // mais antigo que a página
        val dup = Timed(video("a"), now)

        val partial = FeedMerge.merge(feed, listOf(fresh, old, dup), feedComplete = false)
        assertEquals(listOf("a", "p1", "b"), partial.map { it.id })

        val complete = FeedMerge.merge(feed, listOf(fresh, old, dup), feedComplete = true)
        assertEquals(listOf("a", "p1", "b", "p2"), complete.map { it.id })
    }
}
