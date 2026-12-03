package ytslim.ui.tv

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.text.AnnotatedString
import org.junit.After
import org.junit.Assert.assertFalse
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
 * O campo de busca da TV com o controle (1.0.23, o Johan na 1.0.22: "o controle passa por cima do
 * campo da busca, ele para ali, abre o teclado e não desce mais"). Passando, o campo é só uma caixa:
 * baixo vai para a lista. OK abre o campo para digitar; dali, baixo também vai para a lista, e
 * "voltar" devolve o foco à caixa.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvSearchFieldTest {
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

    private fun music() {
        TvLayouts.select(TvLayout.TOP_TABS)
        val tab = mutableStateOf(HomeTab.MUSIC)
        compose.setContent {
            TvUi.Theme {
                TvUi.Home(tab.value, onTab = { tab.value = it }, onReload = {}) {
                    TvUi.Music(MusicViewModel(MusicViewModel.Shelf(fromHistory = clips), null), {}, {})
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Music").requestFocus()
        compose.waitForIdle()
    }

    private fun press(keyCode: Int) {
        compose.runOnUiThread {
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
        compose.waitForIdle()
    }

    private fun focused(): SemanticsNode = compose.onAllNodes(isFocused()).fetchSemanticsNodes().single()

    private fun SemanticsNode.isTextField(): Boolean = config.getOrNull(SemanticsActions.SetText) != null

    /** A miniatura de um clipe: o que recebe o foco no card (com a duração, 3:20, em cima). */
    private fun SemanticsNode.isCard(): Boolean =
        config.getOrNull(SemanticsActions.OnClick) != null &&
            config.getOrNull(SemanticsProperties.Text)?.any { it.text == "3:20" } == true

    @Test
    fun downFromTheFieldGoesToTheClips() {
        music()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        // Na caixa do campo, sem abrir o teclado.
        assertTrue(focused().boundsInRoot.width > 400)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue("o foco desce para um clipe", focused().isCard())
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_UP)
        compose.onNodeWithText("Music").assertIsFocused()
    }

    @Test
    fun afterTypingDownStillGoesToTheClips() {
        music()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        // OK abre o campo para digitar.
        val field = compose.onAllNodes(isFocused()).fetchSemanticsNodes().single()
        assertTrue("OK põe o foco no campo de texto", field.isTextField())
        compose.runOnUiThread { field.config[SemanticsActions.SetText].action!!.invoke(AnnotatedString("djavan")) }
        compose.waitForIdle()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue("depois de digitar, baixo vai para um clipe", focused().isCard())
        // E de volta ao campo, ele é a caixa de novo: baixo desce outra vez.
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertFalse(focused().isTextField())
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue(focused().isCard())
    }

    @Test
    fun backWhileTypingLeavesTheField() {
        music()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(focused().isTextField())
        press(KeyEvent.KEYCODE_BACK)
        assertFalse("voltar sai do campo para a caixa", focused().isTextField())
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue(focused().isCard())
    }

    /** Na Busca, os filtros ficam na linha do campo, à direita (1.0.23, pedido do Johan), e a direita da caixa vai para eles. */
    @Test
    fun theSearchFiltersAreOnTheFieldLine() {
        TvLayouts.select(TvLayout.TOP_TABS)
        compose.setContent {
            TvUi.Theme {
                TvUi.Home(HomeTab.SEARCH, onTab = {}, onReload = {}) { TvUi.Search(SearchViewModel(), {}, {}, {}) }
            }
        }
        compose.waitForIdle()
        // A caixa do campo: o que aceita foco abaixo das abas, sem texto próprio (o texto é do campo de dentro).
        val tabsBottom = compose.onNodeWithContentDescription("Search").fetchSemanticsNode().boundsInRoot.bottom
        val box = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Focused)).fetchSemanticsNodes()
            .single { it.boundsInRoot.top > tabsBottom && it.config.getOrNull(SemanticsProperties.Text) == null }
        compose.onNode(SemanticsMatcher("box") { it.id == box.id }).requestFocus()
        compose.waitForIdle()
        val field = focused().boundsInRoot
        // O campo fica com o resto da linha (pouco mais da metade, com a letra do app).
        assertTrue(field.width > 600)
        val filter = compose.onNodeWithText("Upload date").fetchSemanticsNode().boundsInRoot
        assertTrue(filter.left > field.right)
        assertTrue(filter.center.y in field.top..field.bottom)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        compose.onNodeWithText("Upload date").assertIsFocused()
    }
}
