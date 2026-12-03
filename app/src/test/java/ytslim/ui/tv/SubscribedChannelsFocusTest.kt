package ytslim.ui.tv

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.input.key.Key
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ytslim.data.Channel
import ytslim.data.User
import ytslim.data.Users
import ytslim.data.Video
import ytslim.ui.ChannelViewModel
import ytslim.ui.HomeTab
import ytslim.ui.LocalOpenSettings
import ytslim.ui.LocalOpenSubscribedChannels
import ytslim.ui.Subscription
import ytslim.ui.UiState
import ytslim.ui.VideoListContent

/**
 * A lista dos canais inscritos na TV (pedido do Johan, 2026-11-29): ela abre pela primeira linha do
 * menu da foto, o foco entra no primeiro canal, e a página de um canal tem a aba Channels.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
class SubscribedChannelsFocusTest {
    private companion object {
        /** O nome da foto do usuário para a Acessibilidade (R.string.user_menu). */
        const val PHOTO = "Switch user"
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val channels = listOf("3Blue1Brown", "Ben Eater", "CGP Grey", "Numberphile", "Primer", "Steve Mould", "Tom Scott", "Veritasium")
        .map { Channel("UC$it", it, null, null) }

    private val videos = (1..8).map { i ->
        Video(
            id = "v$i", title = "Video number $i", channelName = "Channel", channelId = "c$i", thumbnailUrl = null,
            info = null, published = "1 day ago", durationMs = 60_000, isLive = false, isUpcoming = false,
            isShorts = false, percentWatched = 0, playlistId = null, playlistIndex = i,
        )
    }

    @After
    fun noUser() = Users.show(null, emptyList())

    private fun press(keyCode: Int, times: Int = 1) = repeat(times) {
        compose.runOnUiThread {
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
        compose.waitForIdle()
    }

    private fun home(onOpenChannels: () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalOpenSubscribedChannels provides onOpenChannels) {
                TvUi.Theme {
                    TvUi.Home(HomeTab.SUBSCRIPTIONS, onTab = {}, onReload = {}) {
                        TvUi.VideoGrid(VideoListContent(videos, hasMore = false, loadingMore = false), "", {}, {}, null, takeFocus = true, onFocusTaken = {})
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun thePhotoMenuOpensWithTheChannelsListFocused() {
        val me = User(Users.LEGACY, name = "Johan")
        Users.show(me, listOf(me, User("1", name = "Maria")))
        var opened = 0
        home { opened++ }
        compose.onNodeWithContentDescription(PHOTO).requestFocus()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        compose.onNodeWithText("Subscribed channels").assertIsFocused()
        // O menu é um diálogo (outra janela): o OK vai direto à linha.
        compose.onNodeWithText("Subscribed channels").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        assertEquals(1, opened)
    }

    @Test
    fun theGuestMenuHasNoChannelsList() {
        Users.show(Users.guestUser, listOf(User(Users.LEGACY, name = "Johan")))
        home {}
        compose.onNodeWithContentDescription(PHOTO).requestFocus()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Subscribed channels")).fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasText("Settings")).fetchSemanticsNodes().isEmpty())
    }

    /** Os Ajustes saíram da fileira de abas para a última linha do menu da foto (1.0.23, pedido do Johan). */
    @Test
    fun theSettingsAreTheLastLineOfThePhotoMenu() {
        val me = User(Users.LEGACY, name = "Johan")
        Users.show(me, listOf(me, User("1", name = "Maria")))
        var opened = 0
        compose.setContent {
            CompositionLocalProvider(LocalOpenSettings provides { opened++ }) {
                TvUi.Theme {
                    TvUi.Home(HomeTab.SUBSCRIPTIONS, onTab = {}, onReload = {}) {
                        TvUi.VideoGrid(VideoListContent(videos, hasMore = false, loadingMore = false), "", {}, {}, null, takeFocus = true, onFocusTaken = {})
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Settings").assertDoesNotExist()
        compose.onNodeWithContentDescription(PHOTO).requestFocus()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        val add = compose.onNodeWithText("+ Add account").fetchSemanticsNode().boundsInRoot
        val settings = compose.onNodeWithText("Settings").fetchSemanticsNode().boundsInRoot
        assertTrue(settings.top >= add.bottom)
        compose.onNodeWithText("Settings").requestFocus()
        compose.onNodeWithText("Settings").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        assertEquals(1, opened)
    }

    @Test
    fun theListPutsTheFocusOnTheFirstChannel() {
        compose.setContent { TvUi.Theme { TvUi.SubscribedChannelsPage(UiState.Ready(channels), onRetry = {}, onOpen = {}) } }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("3Blue1Brown").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        compose.onNodeWithContentDescription("Ben Eater").assertIsFocused()
    }

    @Test
    fun theChannelPageHasAChannelsTabWithTheChannelsItShows() {
        var opened: Channel? = null
        val state = UiState.Ready(ChannelViewModel.Content(VideoListContent(videos, hasMore = false, loadingMore = false), emptyList(), channels.take(3)))
        compose.setContent {
            TvUi.Theme {
                TvUi.ChannelPage("Veritasium", state, false, Subscription.Shown(subscribed = true), {}, {}, {}, {}, {}, {}, onOpenChannel = { opened = it })
            }
        }
        compose.waitForIdle()
        // O foco no primeiro vídeo (o que fica abaixo das abas), como quando a página abre.
        val tabsBottom = compose.onNodeWithText("Videos").fetchSemanticsNode().boundsInRoot.bottom
        val focusable = SemanticsMatcher.keyIsDefined(SemanticsProperties.Focused)
        val cards = compose.onAllNodes(focusable).fetchSemanticsNodes()
        val first = cards.filter { it.boundsInRoot.top > tabsBottom }.minWith(compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }))
        compose.onAllNodes(focusable)[cards.indexOf(first)].requestFocus()
        compose.waitForIdle()
        // Sem playlists, as abas são Videos e Channels: subir da grade para em Videos, e a direita abre Channels.
        press(KeyEvent.KEYCODE_DPAD_UP)
        compose.onNodeWithText("Videos").assertIsFocused()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        compose.onNodeWithText("Channels").assertIsFocused()
        // Descer da aba entra na grade dos canais, e OK abre o canal com o foco.
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(opened in channels.take(3))
    }
}
