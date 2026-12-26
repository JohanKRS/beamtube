package ytslim.ui.tv

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ytslim.data.Video
import ytslim.ui.HomeTab
import ytslim.ui.MusicViewModel
import ytslim.ui.SearchViewModel

/**
 * O teclado do app na Busca e na Music da TV (pedido do Johan, 2026-12-11: "eu tento só com o cursor
 * no controle remoto navegar para cima para selecionar o vídeo, mas eu não consigo sair do teclado").
 * Descer da aba entra no teclado, OK numa tecla escreve, e a seta que sai pela direita do teclado vai
 * direto para os vídeos, sem confirmar nada antes. Até a 1.0.27 era o teclado do sistema, que
 * segurava as setas.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvSearchKeyboardTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val clips = (1..8).map { i ->
        Video(
            id = "v$i", title = "Artist $i - Song $i (Official Video)", channelName = "Artist $i", channelId = "c$i",
            thumbnailUrl = null, info = null, published = null, durationMs = 200_000, isLive = false,
            isUpcoming = false, isShorts = false, percentWatched = 0, playlistId = null, playlistIndex = 0,
        )
    }

    @After
    fun reset() = TvLayouts.select(TvLayout.TOP_TABS)

    @Test
    fun spaceAndDeleteHandleEmptyTextAndSupplementaryCharacters() {
        val space = TvKeyboard.Cap(action = TvKeyboard.Action.SPACE)
        val delete = TvKeyboard.Cap(action = TvKeyboard.Action.DELETE)
        assertEquals("", TvKeyboard.apply("", space))
        assertEquals("show ", TvKeyboard.apply("show ", space))
        assertEquals("show ", TvKeyboard.apply("show 🎸", delete))
        assertEquals("", TvKeyboard.apply("", delete))
    }

    private fun music(): MusicViewModel {
        TvLayouts.select(TvLayout.TOP_TABS)
        val vm = MusicViewModel(MusicViewModel.Shelf(fromHistory = clips), null)
        compose.setContent {
            TvUi.Theme {
                TvUi.Home(HomeTab.MUSIC, onTab = {}, onReload = {}) { TvUi.Music(vm, {}, {}) }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Music").requestFocus()
        compose.waitForIdle()
        return vm
    }

    private fun press(keyCode: Int) {
        compose.runOnUiThread {
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
        compose.waitForIdle()
    }

    private fun focused(): SemanticsNode = compose.onAllNodes(isFocused()).fetchSemanticsNodes().single()

    private fun SemanticsNode.text(): String? = config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }

    /** A miniatura de um clipe: o que recebe o foco no card (com a duração, 3:20, em cima). */
    private fun SemanticsNode.isCard(): Boolean =
        config.getOrNull(SemanticsActions.OnClick) != null &&
            config.getOrNull(SemanticsProperties.Text)?.any { it.text == "3:20" } == true

    @Test
    fun downFromTheTabGoesToTheKeys() {
        music()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals("a", focused().text())
        press(KeyEvent.KEYCODE_DPAD_UP)
        compose.onNodeWithText("Music").assertIsFocused()
    }

    @Test
    fun theKeysWriteTheText() {
        val vm = music()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("ab", vm.query.value)
        compose.onNodeWithText("ab").assertExists()
        compose.onNodeWithContentDescription("Space").requestFocus()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("ab ", vm.query.value)
        compose.onNodeWithContentDescription("Delete").requestFocus()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("a", vm.query.value)
        compose.onNodeWithContentDescription("Clear").requestFocus()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("", vm.query.value)
    }

    @Test
    fun rightFromTheKeysGoesStraightToTheClips() {
        val vm = music()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        repeat(5) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
        assertEquals("f", focused().text())
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        // Digitando, a seta para a direita na borda do teclado já vai para um clipe.
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue("a direita do teclado vai para um clipe", focused().isCard())
        assertEquals("f", vm.query.value)
        // E a esquerda do clipe volta para a última tecla.
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals("f", focused().text())
    }

    @Test
    fun theSearchAlsoStartsOnTheKeys() {
        TvLayouts.select(TvLayout.TOP_TABS)
        compose.setContent {
            TvUi.Theme {
                TvUi.Home(HomeTab.SEARCH, onTab = {}, onReload = {}) { TvUi.Search(viewModel<SearchViewModel>(), {}, {}, {}) }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Search").requestFocus()
        compose.waitForIdle()
        // Da lupa, os filtros ficam mais perto, mas o foco desce para o teclado.
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals("a", focused().text())
        // Os filtros ficam em cima dos resultados, à direita do teclado.
        repeat(5) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        compose.onNodeWithText("Upload date").assertIsFocused()
    }
}
