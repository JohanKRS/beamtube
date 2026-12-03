package ytslim.ui.tv

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ytslim.data.Video
import ytslim.data.Users
import ytslim.ui.HomeTab
import ytslim.ui.SearchViewModel
import ytslim.ui.VideoListContent

/**
 * A tecla voltar da TV (pedido do Johan, 2026-11-29): fora das Inscrições, voltar nunca fecha o
 * app. Do conteúdo vai para as abas (ou o menu lateral); numa aba que não é a das Inscrições, volta
 * para elas; só nelas fecha. E a Busca virou uma lupa à esquerda das Inscrições (acima delas no
 * menu lateral), com o app abrindo nas Inscrições como antes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvBackTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val videos = (1..12).map { i ->
        Video(
            id = "v$i", title = "Video number $i", channelName = "Channel", channelId = "c$i", thumbnailUrl = null,
            info = null, published = "1 day ago", durationMs = 60_000, isLive = false, isUpcoming = false,
            isShorts = false, percentWatched = 0, playlistId = null, playlistIndex = i,
        )
    }

    private fun grid() = VideoListContent(videos, hasMore = false, loadingMore = false)

    /** Quantas vezes o voltar passou pela moldura do início: no app, é o que fecha o app. */
    private var exits = 0

    @After
    fun reset() {
        TvLayouts.select(TvLayout.TOP_TABS)
        Users.show(null, emptyList())
    }

    /**
     * O início na aba [start], com a Busca de verdade na aba dela e a grade nas outras. O voltar que a
     * moldura deixa passar chega num BackHandler registrado antes dela, que conta em [exits]. A grade
     * não pega o foco sozinha: no app, isso só acontece na abertura.
     */
    private fun home(start: HomeTab, side: Boolean = false): MutableState<HomeTab> {
        TvLayouts.select(if (side) TvLayout.SIDE_MENU else TvLayout.TOP_TABS)
        val tab = mutableStateOf(start)
        compose.setContent {
            BackHandler { exits++ }
            TvUi.Theme {
                TvUi.Home(tab.value, onTab = { tab.value = it }, onReload = {}) { shown ->
                    if (shown == HomeTab.SEARCH) {
                        TvUi.Search(SearchViewModel(), {}, {}, {})
                    } else {
                        TvUi.VideoGrid(grid(), "", {}, {}, null, takeFocus = false, onFocusTaken = {})
                    }
                }
            }
        }
        compose.waitForIdle()
        return tab
    }

    /** O foco no primeiro card da grade, como quando a página abre. */
    private fun focusFirstCard() {
        val menuEdge = with(compose.density) { 88.dp.toPx() }
        val focusable = SemanticsMatcher.keyIsDefined(SemanticsProperties.Focused) and
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab).not()
        val cards = compose.onAllNodes(focusable).fetchSemanticsNodes().filter {
            it.boundsInRoot.left > menuEdge && it.config.getOrNull(SemanticsProperties.ContentDescription) == null
        }
        val first = cards.minWith(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
        compose.onNode(SemanticsMatcher("first card") { it.id == first.id }).requestFocus()
        compose.waitForIdle()
    }

    private fun press(keyCode: Int, times: Int = 1) = repeat(times) {
        compose.runOnUiThread {
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
        compose.waitForIdle()
    }

    private fun back() = press(KeyEvent.KEYCODE_BACK)

    @Test
    fun theSearchIsAnIconLeftOfSubscriptions() {
        home(HomeTab.SUBSCRIPTIONS)
        compose.onNodeWithText("Search").assertDoesNotExist()
        val search = compose.onNodeWithContentDescription("Search").fetchSemanticsNode().boundsInRoot
        val subscriptions = compose.onNodeWithText("Subscriptions").fetchSemanticsNode().boundsInRoot
        assertTrue(search.right <= subscriptions.left)
        assertTrue(search.center.y in subscriptions.top..subscriptions.bottom)
    }

    @Test
    fun leftOfSubscriptionsOpensTheSearch() {
        val tab = home(HomeTab.SUBSCRIPTIONS)
        focusFirstCard()
        press(KeyEvent.KEYCODE_DPAD_UP)
        compose.onNodeWithText("Subscriptions").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals(HomeTab.SEARCH, tab.value)
        compose.onNodeWithContentDescription("Search").assertIsFocused()
        // E dali, para a direita, volta para as Inscrições.
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(HomeTab.SUBSCRIPTIONS, tab.value)
    }

    @Test
    fun backFromAnotherTabGoesToSubscriptionsBeforeClosing() {
        val tab = home(HomeTab.RECOMMENDED)
        focusFirstCard()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        // Do conteúdo, vai para a aba aberta, como antes.
        back()
        assertEquals(HomeTab.RECOMMENDED, tab.value)
        compose.onNodeWithText("Recommended").assertIsFocused()
        // Da aba, volta para as Inscrições, com o foco nelas.
        back()
        assertEquals(HomeTab.SUBSCRIPTIONS, tab.value)
        compose.onNodeWithText("Subscriptions").assertIsFocused()
        assertEquals(0, exits)
        // E só nas Inscrições o voltar fecha o app.
        back()
        assertEquals(1, exits)
    }

    /** Todas as abas, até os Ajustes, voltam para as Inscrições. */
    @Test
    fun everyTabGoesBackToSubscriptions() {
        val tab = home(HomeTab.SUBSCRIPTIONS)
        focusFirstCard()
        press(KeyEvent.KEYCODE_DPAD_UP)
        val others = listOf(HomeTab.RECOMMENDED, HomeTab.EXPLORE, HomeTab.MUSIC, HomeTab.PLAYLISTS, HomeTab.HISTORY, HomeTab.SETTINGS)
        others.forEachIndexed { index, other ->
            press(KeyEvent.KEYCODE_DPAD_RIGHT, times = index + 1)
            assertEquals(other, tab.value)
            back()
            assertEquals(HomeTab.SUBSCRIPTIONS, tab.value)
            compose.onNodeWithText("Subscriptions").assertIsFocused()
        }
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals(HomeTab.SEARCH, tab.value)
        back()
        assertEquals(HomeTab.SUBSCRIPTIONS, tab.value)
        compose.onNodeWithText("Subscriptions").assertIsFocused()
        assertEquals(0, exits)
    }

    /** Nas Inscrições, nada mudou: do conteúdo vai para a aba, e de novo fecha o app. */
    @Test
    fun onSubscriptionsBackStillClosesFromTheTab() {
        val tab = home(HomeTab.SUBSCRIPTIONS)
        focusFirstCard()
        back()
        compose.onNodeWithText("Subscriptions").assertIsFocused()
        assertEquals(0, exits)
        back()
        assertEquals(HomeTab.SUBSCRIPTIONS, tab.value)
        assertEquals(1, exits)
    }

    /** Do campo da busca: primeiro a lupa, depois as Inscrições, e só então fecha. */
    @Test
    fun backFromTheSearchFieldGoesToSubscriptions() {
        val tab = home(HomeTab.SUBSCRIPTIONS)
        focusFirstCard()
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals(HomeTab.SEARCH, tab.value)
        compose.onNodeWithContentDescription("Search").fetchSemanticsNode().let { lupa ->
            assertTrue(compose.onAllNodes(isFocused()).fetchSemanticsNodes().none { it.id == lupa.id })
        }
        back()
        compose.onNodeWithContentDescription("Search").assertIsFocused()
        back()
        assertEquals(HomeTab.SUBSCRIPTIONS, tab.value)
        compose.onNodeWithText("Subscriptions").assertIsFocused()
        back()
        assertEquals(1, exits)
    }

    @Test
    fun sideMenuBackGoesToSubscriptionsBeforeClosing() {
        val tab = home(HomeTab.HISTORY, side = true)
        focusFirstCard()
        back()
        assertEquals(HomeTab.HISTORY, tab.value)
        compose.onNodeWithContentDescription("History").assertIsFocused()
        back()
        assertEquals(HomeTab.SUBSCRIPTIONS, tab.value)
        compose.onNodeWithContentDescription("Subscriptions").assertIsFocused()
        assertEquals(0, exits)
        back()
        assertEquals(1, exits)
    }

    /** No menu lateral, a lupa fica acima das Inscrições. */
    @Test
    fun sideMenuSearchIsAboveSubscriptions() {
        val tab = home(HomeTab.SUBSCRIPTIONS, side = true)
        val search = compose.onNodeWithContentDescription("Search").fetchSemanticsNode().boundsInRoot
        val subscriptions = compose.onNodeWithContentDescription("Subscriptions").fetchSemanticsNode().boundsInRoot
        assertTrue(search.bottom <= subscriptions.top)
        focusFirstCard()
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertEquals(HomeTab.SEARCH, tab.value)
        back()
        assertEquals(HomeTab.SUBSCRIPTIONS, tab.value)
        assertEquals(0, exits)
    }

    /** O convidado só tem a busca: ela é o início dele, e voltar da lupa fecha o app. */
    @Test
    fun theGuestClosesFromTheSearch() {
        Users.show(Users.guestUser, emptyList())
        val tab = home(HomeTab.SEARCH)
        compose.onNodeWithContentDescription("Search").requestFocus()
        compose.waitForIdle()
        back()
        assertEquals(HomeTab.SEARCH, tab.value)
        assertEquals(1, exits)
    }
}
