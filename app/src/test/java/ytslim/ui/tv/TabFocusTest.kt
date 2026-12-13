package ytslim.ui.tv

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ytslim.data.Video
import ytslim.ui.HomeTab
import ytslim.ui.VideoListContent

/**
 * Subir com o controle até as abas de cima para na aba da página aberta, e não na aba que estiver
 * mais perto do card (achado do Johan na TV, 2026-11-04: das Inscrições ia para os Ajustes).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TabFocusTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val videos = (1..12).map { i ->
        Video(
            id = "v$i", title = "Video number $i", channelName = "Channel", channelId = "c$i", thumbnailUrl = null,
            info = null, published = "1 day ago", durationMs = 60_000, isLive = false, isUpcoming = false,
            isShorts = false, percentWatched = 0, playlistId = null, playlistIndex = i,
        )
    }

    private fun grid() = VideoListContent(videos, hasMore = false, loadingMore = false)

    /** O foco no primeiro card da grade, como quando a página abre. */
    private fun focusFirstCard() {
        val focusable = SemanticsMatcher.keyIsDefined(SemanticsProperties.Focused) and
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab).not() and
            // A foto do usuário, no fim da linha das abas, não é um card.
            SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Switch user")).not()
        val cards = compose.onAllNodes(focusable).fetchSemanticsNodes()
        val first = cards.indexOf(cards.minWith(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left })))
        compose.onAllNodes(focusable)[first].requestFocus()
        compose.waitForIdle()
    }

    private fun press(keyCode: Int, times: Int = 1) = repeat(times) {
        compose.runOnUiThread {
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
        compose.waitForIdle()
    }

    @Test
    fun goingUpFromTheGridStopsOnTheOpenTab() {
        var tab by mutableStateOf(HomeTab.SUBSCRIPTIONS)
        compose.setContent {
            TvUi.Theme {
                TvUi.Home(tab, onTab = { tab = it }, onReload = {}) {
                    TvUi.VideoGrid(grid(), "", {}, {}, null, takeFocus = true, onFocusTaken = {})
                }
            }
        }
        compose.waitForIdle()
        focusFirstCard()
        // O último card da primeira fileira, embaixo das abas da direita (Playlists, History).
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 3)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_UP, times = 4)
        assertEquals(HomeTab.SUBSCRIPTIONS, tab)
        compose.onNodeWithText("Subscriptions").assertIsFocused()
    }

    @Test
    fun alongTheTabsTheRemoteStillChangesThePage() {
        var tab by mutableStateOf(HomeTab.SUBSCRIPTIONS)
        compose.setContent {
            TvUi.Theme {
                TvUi.Home(tab, onTab = { tab = it }, onReload = {}) {
                    TvUi.VideoGrid(grid(), "", {}, {}, null, takeFocus = true, onFocusTaken = {})
                }
            }
        }
        compose.waitForIdle()
        focusFirstCard()
        press(KeyEvent.KEYCODE_DPAD_UP)
        fun tabCenters() = listOf("Subscriptions", "Recommended", "Explore", "Music", "Playlists", "History")
            .map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.center.x }
        val centers = tabCenters()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(HomeTab.RECOMMENDED, tab)
        assertEquals(centers, tabCenters())
        // E descer e subir de novo volta para a aba nova.
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 3)
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertEquals(HomeTab.RECOMMENDED, tab)
        compose.onNodeWithText("Recommended").assertIsFocused()
    }

    /**
     * Uma seta que o Android repete [repeats] vezes antes da soltura: segurada, ou com a soltura
     * atrasada (o controle logo depois de ligar a TV).
     */
    private fun hold(keyCode: Int, repeats: Int) {
        compose.runOnUiThread {
            val down = android.os.SystemClock.uptimeMillis()
            for (repeat in 0..repeats) compose.activity.dispatchKeyEvent(KeyEvent(down, down + repeat * 50L, KeyEvent.ACTION_DOWN, keyCode, repeat))
            compose.activity.dispatchKeyEvent(KeyEvent(down, down + repeats * 50L, KeyEvent.ACTION_UP, keyCode, 0))
        }
        compose.waitForIdle()
    }

    /**
     * Pedido do Johan na 1.0.11: logo depois de ligar a TV, um toque para o lado pulava duas ou três
     * abas (até a Busca). Nas abas, cada toque anda uma só, mesmo com a seta repetida.
     */
    @Test
    fun aRepeatedArrowMovesOneTab() {
        var tab by mutableStateOf(HomeTab.SUBSCRIPTIONS)
        compose.setContent {
            TvUi.Theme {
                TvUi.Home(tab, onTab = { tab = it }, onReload = {}) {
                    TvUi.VideoGrid(grid(), "", {}, {}, null, takeFocus = true, onFocusTaken = {})
                }
            }
        }
        compose.waitForIdle()
        focusFirstCard()
        press(KeyEvent.KEYCODE_DPAD_UP)
        hold(KeyEvent.KEYCODE_DPAD_RIGHT, repeats = 3)
        assertEquals(HomeTab.RECOMMENDED, tab)
        compose.onNodeWithText("Recommended").assertIsFocused()
        // O próximo toque anda mais uma, e para a esquerda também é uma por vez.
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(HomeTab.EXPLORE, tab)
        hold(KeyEvent.KEYCODE_DPAD_LEFT, repeats = 3)
        assertEquals(HomeTab.RECOMMENDED, tab)
        // Na grade, segurar a seta continua andando pelos cards.
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        hold(KeyEvent.KEYCODE_DPAD_RIGHT, repeats = 2)
        assertEquals(HomeTab.RECOMMENDED, tab)
        val card = compose.onNode(isFocused()).fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithText("Video number 4").fetchSemanticsNode().boundsInRoot
        assertTrue(title.center.x in card.left..card.right)
    }

    /** As abas ficam encostadas à direita: a seta para a direita no fim de uma fileira não pula para elas. */
    @Test
    fun rightAtTheEndOfARowStaysOnTheGrid() {
        var tab by mutableStateOf(HomeTab.SUBSCRIPTIONS)
        compose.setContent {
            TvUi.Theme {
                TvUi.Home(tab, onTab = { tab = it }, onReload = {}) {
                    TvUi.VideoGrid(grid(), "", {}, {}, null, takeFocus = true, onFocusTaken = {})
                }
            }
        }
        compose.waitForIdle()
        focusFirstCard()
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 5)
        assertEquals(HomeTab.SUBSCRIPTIONS, tab)
        compose.onNodeWithText("Subscriptions").assertIsNotFocused()
        // E dali, subir ainda leva à aba aberta.
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertEquals(HomeTab.SUBSCRIPTIONS, tab)
        compose.onNodeWithText("Subscriptions").assertIsFocused()
    }

    /**
     * A foto do usuário no fim da linha das abas (os vários usuários, 2026-11-14): subir do card de
     * baixo dela ainda para na aba aberta; ela fica logo depois de History, o foco nela não troca a
     * página, e a seta para a esquerda volta para a aba aberta.
     */
    @Test
    fun thePhotoAfterTheTabsChangesNothing() {
        var tab by mutableStateOf(HomeTab.SUBSCRIPTIONS)
        compose.setContent {
            TvUi.Theme {
                TvUi.Home(tab, onTab = { tab = it }, onReload = {}) {
                    TvUi.VideoGrid(grid(), "", {}, {}, null, takeFocus = true, onFocusTaken = {})
                }
            }
        }
        compose.waitForIdle()
        focusFirstCard()
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 5)
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertEquals(HomeTab.SUBSCRIPTIONS, tab)
        compose.onNodeWithText("Subscriptions").assertIsFocused()
        // Pela direita, até History e depois a foto (a Busca é a lupa à esquerda das Inscrições, e
        // os Ajustes estão no menu da foto desde a 1.0.23).
        compose.onNodeWithText("Settings").assertDoesNotExist()
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 5)
        assertEquals(HomeTab.HISTORY, tab)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(HomeTab.HISTORY, tab)
        compose.onNodeWithContentDescription("Switch user").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals(HomeTab.HISTORY, tab)
        compose.onNodeWithText("History").assertIsFocused()
    }

    /** OK na aba aberta recarrega a lista dela, sem precisar segurar (1.0.6, pedido do Johan). */
    @Test
    fun okOnTheOpenTabReloadsIt() {
        var tab by mutableStateOf(HomeTab.SUBSCRIPTIONS)
        val reloads = mutableListOf<HomeTab>()
        compose.setContent {
            TvUi.Theme {
                TvUi.Home(tab, onTab = { tab = it }, onReload = { reloads += it }) {
                    TvUi.VideoGrid(grid(), "", {}, {}, null, takeFocus = true, onFocusTaken = {})
                }
            }
        }
        compose.waitForIdle()
        focusFirstCard()
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf(HomeTab.SUBSCRIPTIONS), reloads)
        // Na aba ao lado, o OK recarrega aquela, e o foco continua na aba.
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_ENTER)
        assertEquals(listOf(HomeTab.SUBSCRIPTIONS, HomeTab.RECOMMENDED), reloads)
        compose.onNodeWithText("Recommended").assertIsFocused()
        // OK num card continua abrindo o vídeo, sem recarregar nada.
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(2, reloads.size)
    }

    /**
     * Só a subida do OK, sem a descida na aba (o OK do launcher que abriu o app, por exemplo), não
     * recarrega: senão a lista sumiria logo ao abrir.
     */
    @Test
    fun okReleasedWithoutPressingOnTheTabDoesNothing() {
        val reloads = mutableListOf<HomeTab>()
        compose.setContent {
            TvUi.Theme {
                TvUi.Home(HomeTab.SUBSCRIPTIONS, onTab = {}, onReload = { reloads += it }) {
                    TvUi.VideoGrid(grid(), "", {}, {}, null, takeFocus = true, onFocusTaken = {})
                }
            }
        }
        compose.waitForIdle()
        focusFirstCard()
        press(KeyEvent.KEYCODE_DPAD_UP)
        compose.runOnUiThread { compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER)) }
        compose.waitForIdle()
        assertEquals(emptyList<HomeTab>(), reloads)
    }

    @Test
    fun goingUpFromTheGridStopsOnTheChannelTabThatIsOpen() {
        var tab by mutableStateOf(0)
        compose.setContent {
            TvUi.Theme {
                androidx.compose.foundation.layout.Column {
                    TvUi.ChannelTabs(listOf(0, 1), tab, onTab = { tab = it })
                    TvUi.VideoGrid(grid(), "", {}, {}, null, takeFocus = true, onFocusTaken = {})
                }
            }
        }
        compose.waitForIdle()
        focusFirstCard()
        // O segundo card fica embaixo de "Playlists".
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 2)
        press(KeyEvent.KEYCODE_DPAD_UP, times = 2)
        assertEquals(0, tab)
        compose.onNodeWithText("Videos").assertIsFocused()
    }
}
