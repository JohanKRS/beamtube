package ytslim.ui.tv

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ytslim.data.Video
import ytslim.player.SleepBrightness
import ytslim.ui.LocalOpenRelated
import ytslim.ui.Look
import ytslim.ui.VideoListContent

/** O menu do OK longo na TV ganhou "Related videos" (1.0.15), depois de salvar e do canal. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvVideoMenuTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun video(i: Int) = Video(
        id = "v$i", title = "Video v$i", channelName = "Channel", channelId = "c", thumbnailUrl = null,
        info = null, published = "1 day ago", durationMs = 60_000, isLive = false, isUpcoming = false,
        isShorts = false, percentWatched = 0, playlistId = null, playlistIndex = i,
    )

    private val played = mutableListOf<String>()
    private val related = mutableListOf<String>()

    private fun open(count: Int = 8) {
        compose.setContent {
            CompositionLocalProvider(LocalOpenRelated provides { related += it.id }) {
                TvUi.Theme {
                    TvUi.VideoGrid(
                        content = VideoListContent((1..count).map(::video), hasMore = false, loadingMore = false),
                        emptyText = "",
                        onNearEnd = {},
                        onPlay = { played += it.id },
                        onOpenChannel = {},
                        takeFocus = true,
                        onFocusTaken = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        // O foco no card do segundo vídeo (o card fica logo acima do título, na mesma coluna).
        val text = compose.onNodeWithText("Video v2").fetchSemanticsNode().boundsInRoot
        val focusable = SemanticsMatcher.keyIsDefined(SemanticsProperties.Focused)
        val cards = compose.onAllNodes(focusable).fetchSemanticsNodes()
        val card = cards.indexOf(
            cards.filter { it.boundsInRoot.bottom <= text.top + 1 && it.boundsInRoot.left in (text.left - 8)..(text.left + 8) }
                .maxBy { it.boundsInRoot.bottom },
        )
        compose.onAllNodes(focusable)[card].requestFocus()
        compose.waitForIdle()
    }

    private fun holdOk() {
        compose.runOnUiThread { compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)) }
        compose.mainClock.advanceTimeBy(OkHold.HOLD_MS + 100)
        compose.runOnUiThread { compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER)) }
        compose.waitForIdle()
    }

    @Test
    fun scrollingDownAndBackPlaysOnlyTheFocusedVideo() {
        open(count = 72)
        fun press(code: Int) {
            compose.runOnUiThread {
                compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
                compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
            }
            compose.waitForIdle()
        }
        // Começa no segundo card. Mantém a coluna ao atravessar várias telas nos dois sentidos.
        fun checkColumn(card: Int) {
            val focused = compose.onNode(isFocused()).fetchSemanticsNode()
            val title = compose.onNodeWithText("Video v$card").fetchSemanticsNode()
            assertEquals("coluna do vídeo $card", title.positionInRoot.x, focused.positionInRoot.x, 8f)
        }
        checkColumn(2)
        repeat(7) {
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            checkColumn(2 + 4 * (it + 1))
        }
        repeat(3) {
            press(KeyEvent.KEYCODE_DPAD_UP)
            checkColumn(30 - 4 * (it + 1))
        }
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("v18"), played)
    }

    @Test
    fun theMenuHasRelatedAfterSaveAndChannel() {
        open()
        holdOk()
        compose.onNodeWithText("Save to Watch later").assertIsFocused()
        compose.onNodeWithText("Go to channel").assertIsDisplayed()
        compose.onNodeWithText("Related videos").assertIsDisplayed()
        assertEquals(emptyList<String>(), played)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun sleepModeDimsTheLongPressMenuOnlyOnce() {
        open()
        val window = compose.activity.window
        fun brightness(level: Int) {
            compose.runOnIdle {
                SleepBrightness.set(level)
                SleepBrightness.applyTo(window, level, tv = true)
            }
            compose.waitForIdle()
        }
        val view = window.decorView
        val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        try {
            brightness(10)
            holdOk()
            // O item sem foco usa a mesma cor do título na grade. Capturar a janela inclui
            // a camada do modo dormir, que uma captura só do conteúdo Compose deixaria de fora.
            val text = compose.onNodeWithText("Go to channel", useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode().boundsInWindow
            for (level in listOf(10, 0, 50, 100)) {
                brightness(level)
                val peak = compose.runOnIdle {
                    view.draw(Canvas(image))
                    var maxRed = 0
                    for (y in text.top.toInt() until text.bottom.toInt()) {
                        for (x in text.left.toInt() until text.right.toInt()) {
                            maxRed = maxOf(maxRed, Color.red(image.getPixel(x, y)))
                        }
                    }
                    maxRed
                }
                val expected = Look.Text.red * 255 * SleepBrightness.screens(level, tv = true) / 100
                assertEquals("brilho do vídeo em $level%", expected, peak.toFloat(), 2f)
            }
        } finally {
            image.recycle()
            brightness(100)
        }
    }

    @Test
    fun downTwiceAndOkOpensTheRelatedVideos() {
        open()
        holdOk()
        // A primeira opção recebe o foco na própria tela.
        val menu = compose.onNodeWithText("Save to Watch later")
        menu.performKeyInput { pressKey(Key.DirectionDown) }
        menu.performKeyInput { pressKey(Key.DirectionDown) }
        compose.waitForIdle()
        compose.onNodeWithText("Related videos").assertIsFocused()
        compose.onNodeWithText("Related videos").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        assertEquals(listOf("v2"), related)
        assertEquals(emptyList<String>(), played)
    }
}
