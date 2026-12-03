package ytslim.ui.tv

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ytslim.data.SearchDuration
import ytslim.data.SearchFilters
import ytslim.data.Video
import ytslim.ui.UiState
import ytslim.ui.VideoListContent

/**
 * Os filtros dos relacionados na TV (pedido do Johan, 2026-11-30): a tela abre com o foco no
 * primeiro vídeo, como antes, e mudar um filtro traz a lista nova sem tirar o foco do botão. Desde a
 * 1.0.22 os botões ficam na linha do título, à direita, só com o nome (ou o valor, se mudado).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvRelatedFiltersTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun video(id: String) = Video(
        id = id, title = "Video $id", channelName = "Channel", channelId = "c", thumbnailUrl = null,
        info = "Channel • 1K views • 1 day ago", published = null, durationMs = 30 * 60_000L, isLive = false, isUpcoming = false,
        isShorts = false, percentWatched = 0, playlistId = null, playlistIndex = 0,
    )

    private var state by mutableStateOf<UiState<VideoListContent>>(
        UiState.Ready(VideoListContent((1..8).map { video("a$it") }, hasMore = false, loadingMore = false)),
    )
    private var filters by mutableStateOf(SearchFilters())
    private val picked = mutableListOf<SearchFilters>()

    private fun open() {
        compose.setContent {
            TvUi.Theme {
                TvUi.RelatedPage("Some video", state, filters, onFilters = { picked += it }, {}, {}, {}, {})
            }
        }
        compose.waitForIdle()
    }

    private fun focusedTop(): Float = compose.onNode(isFocused()).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun opensWithTheFocusOnTheFirstVideo() {
        open()
        val buttons = compose.onNodeWithText("Upload date").fetchSemanticsNode().boundsInRoot
        assertTrue("o foco não está num vídeo", focusedTop() > buttons.bottom)
        compose.onNodeWithText("Video a1").assertExists()
    }

    @Test
    fun theButtonsShareTheTitleLineOnTheRight() {
        open()
        val title = compose.onNodeWithText("Related videos").fetchSemanticsNode().boundsInRoot
        val sort = compose.onNodeWithText("Sort by").fetchSemanticsNode().boundsInRoot
        assertTrue("os botões não estão na linha do título", sort.top < title.bottom && sort.bottom > title.top)
        assertTrue("os botões não estão à direita", sort.left > title.right)
    }

    @Test
    fun aNewFilterKeepsTheFocusOnTheButton() {
        open()
        compose.onNodeWithText("Duration").requestFocus()
        compose.waitForIdle()
        // O que o RelatedViewModel faz: cartões vazios e depois a lista nova.
        filters = SearchFilters(duration = SearchDuration.OVER_20)
        state = UiState.Loading
        compose.waitForIdle()
        state = UiState.Ready(VideoListContent((1..8).map { video("b$it") }, hasMore = false, loadingMore = false))
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Video b1").assertExists()
        val button = compose.onNodeWithText("Over 20 minutes").fetchSemanticsNode()
        assertEquals(button.boundsInRoot.top, focusedTop())
    }
}
