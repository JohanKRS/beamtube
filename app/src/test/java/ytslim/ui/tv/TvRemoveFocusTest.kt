package ytslim.ui.tv

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.toSize
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ytslim.data.Video
import ytslim.ui.VideoListContent

/**
 * Na TV, tirar um vídeo de uma playlist (ou do Histórico) pelo menu do OK longo: o foco fica no
 * vídeo que veio para o lugar dele, sem a lista voltar para o começo (pedido do Johan, 2026-11-29).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvRemoveFocusTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun video(i: Int) = Video(
        id = "v$i", title = "Video v$i", channelName = "Channel", channelId = "c", thumbnailUrl = null,
        info = null, published = "1 day ago", durationMs = 60_000, isLive = false, isUpcoming = false,
        isShorts = false, percentWatched = 0, playlistId = "PL", playlistIndex = i,
    )

    // Como no app: a lista chega do ViewModel por um StateFlow.
    private val content = MutableStateFlow(VideoListContent((1..32).map(::video), hasMore = false, loadingMore = false))
    private val played = mutableListOf<String>()
    private var removes = true

    /** A página de uma playlist: o título e o botão de mover em cima, a grade embaixo. */
    private fun open(count: Int = 32) {
        content.value = VideoListContent((1..count).map(::video), hasMore = false, loadingMore = false)
        compose.setContent {
            val shown by content.collectAsState()
            TvUi.Theme {
                Column {
                    Text("Watch later")
                    OutlinedButton(onClick = {}) { Text("Reorder") }
                    TvUi.VideoGrid(
                        content = shown,
                        emptyText = "",
                        onNearEnd = {},
                        onPlay = { played += it.id },
                        onOpenChannel = null,
                        takeFocus = true,
                        onFocusTaken = {},
                        showSaved = false,
                        onRemove = { gone ->
                            if (removes) content.value = content.value.copy(videos = content.value.videos.filterNot { it.id == gone.id })
                        },
                        removeLabel = REMOVE,
                    )
                }
            }
        }
        compose.waitForIdle()
        focusCardOf("Video v1")
    }

    /** O foco no card do vídeo [title], como quando a página abre. */
    private fun focusCardOf(title: String) {
        val text = compose.onNodeWithText(title).fetchSemanticsNode().boundsInRoot
        val focusable = SemanticsMatcher.keyIsDefined(SemanticsProperties.Focused)
        val cards = compose.onAllNodes(focusable).fetchSemanticsNodes()
        val card = cards.indexOf(
            cards.filter { it.boundsInRoot.bottom <= text.top + 1 && it.boundsInRoot.left in (text.left - 8)..(text.left + 8) }
                .maxBy { it.boundsInRoot.bottom },
        )
        compose.onAllNodes(focusable)[card].requestFocus()
        compose.waitForIdle()
    }

    private fun press(keyCode: Int, times: Int = 1) = repeat(times) {
        compose.runOnUiThread {
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
        compose.waitForIdle()
    }

    /** Segura o OK no card focado (abre o menu) e escolhe "tirar" nele. */
    private fun removeFocused() {
        compose.runOnUiThread { compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)) }
        compose.mainClock.advanceTimeBy(OkHold.HOLD_MS + 100)
        compose.runOnUiThread { compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER)) }
        compose.waitForIdle()
        compose.onNodeWithText(REMOVE).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    /** Onde o nó está, mesmo cortado pela borda da grade (o texto do card de baixo fica fora da tela). */
    private fun SemanticsNode.place() = Rect(positionInRoot, size.toSize())

    /** O card focado é o do vídeo [title]: o texto fica logo abaixo dele, na mesma coluna. */
    private fun assertFocusedCardIs(title: String) {
        val focused = compose.onNode(isFocused()).fetchSemanticsNode().place()
        val text = compose.onNodeWithText(title).fetchSemanticsNode().place()
        check(text.top >= focused.bottom - 1 && text.top <= focused.bottom + 40 && text.left in (focused.left - 8)..(focused.left + 8)) {
            "the focused card ($focused) isn't the one above \"$title\" ($text)"
        }
    }

    private fun topOf(title: String) = compose.onNodeWithText(title).fetchSemanticsNode().place().top

    @Test
    fun theNextVideoTakesThePlaceAndTheFocus() {
        open()
        assertFocusedCardIs("Video v1")
        // Fileira 4, segunda coluna: o vídeo 14.
        press(KeyEvent.KEYCODE_DPAD_DOWN, times = 3)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertFocusedCardIs("Video v14")
        val top = topOf("Video v14")
        removeFocused()
        assertEquals(emptyList<String>(), played)
        assertTrue(content.value.videos.none { it.id == "v14" })
        assertFocusedCardIs("Video v15")
        assertEquals(top, topOf("Video v15"), 2f)
        // O D-pad segue dali: a direita é o vídeo 16, logo depois.
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertFocusedCardIs("Video v16")
    }

    @Test
    fun removingTwoInARowStaysInPlace() {
        open()
        press(KeyEvent.KEYCODE_DPAD_DOWN, times = 4)
        assertFocusedCardIs("Video v17")
        val top = topOf("Video v17")
        removeFocused()
        assertFocusedCardIs("Video v18")
        removeFocused()
        assertFocusedCardIs("Video v19")
        assertEquals(top, topOf("Video v19"), 2f)
    }

    @Test
    fun removingTheLastVideoFocusesTheOneBefore() {
        open(count = 6)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertFocusedCardIs("Video v6")
        removeFocused()
        assertFocusedCardIs("Video v5")
    }

    @Test
    fun removingTheFirstVideoFocusesTheNewFirst() {
        open()
        removeFocused()
        assertFocusedCardIs("Video v2")
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertFocusedCardIs("Video v6")
    }

    /** Se a lista não mudar (a playlist não é do usuário, por exemplo), o foco não sai do card. */
    @Test
    fun whenNothingIsRemovedTheFocusStays() {
        open()
        press(KeyEvent.KEYCODE_DPAD_DOWN, times = 2)
        assertFocusedCardIs("Video v9")
        removes = false
        removeFocused()
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        assertFocusedCardIs("Video v9")
    }

    private companion object {
        const val REMOVE = "Remove from this playlist"
    }
}
