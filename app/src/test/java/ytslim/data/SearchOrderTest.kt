package ytslim.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** O "Newest" da busca, feito no app (1.0.17): o YouTube não ordena mais a busca por data. */
class SearchOrderTest {
    private fun video(id: String, info: String?, live: Boolean = false, upcoming: Boolean = false) = SearchItem.VideoItem(
        Video(
            id = id, title = "Video $id", channelName = "Channel", channelId = null, thumbnailUrl = null, info = info,
            published = null, durationMs = 600_000, isLive = live, isUpcoming = upcoming, isShorts = false,
            percentWatched = 0, playlistId = null, playlistIndex = -1,
        ),
    )

    private fun channel(id: String) = SearchItem.ChannelItem(Channel(id, "Channel $id", null, null))

    private fun ids(items: List<SearchItem>) = items.map { it.key }

    @Test
    fun videosGoNewestFirstAndChannelsStayWhereYouTubePutThem() {
        val items = listOf(
            channel("c"),
            video("old", "3Blue1Brown • 25M views • 9 years ago"),
            video("week", "MLwithAK • 226 views • 1 week ago"),
            video("hours", "CodeWithHarry • 24K views • 7 hours ago"),
            channel("d"),
            video("month", "Manika AI • 35 views • 5 months ago"),
        )
        assertEquals(
            listOf("c:c", "v:hours", "v:week", "v:month", "c:d", "v:old"),
            ids(SearchOrder.ordered(items, SortBy.DATE)),
        )
    }

    @Test
    fun liveIsNewestAndPremieresOrNoDateGoLast() {
        val items = listOf(
            video("nodate", "Someone • 12 views"),
            video("soon", "Premieres in 3 days", upcoming = true),
            video("day", "Someone • 1K views • 1 day ago"),
            video("live", "Someone • 300 watching", live = true),
        )
        assertEquals(listOf("v:live", "v:day", "v:nodate", "v:soon"), ids(SearchOrder.ordered(items, SortBy.DATE)))
    }

    @Test
    fun otherOrdersStayAsYouTubeSentThem() {
        val items = listOf(video("old", "9 years ago"), video("new", "1 hour ago"))
        assertEquals(items, SearchOrder.ordered(items, SortBy.RELEVANCE))
        assertEquals(items, SearchOrder.ordered(items, SortBy.VIEWS))
    }
}
