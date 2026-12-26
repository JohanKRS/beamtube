package ytslim.ui.tv

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.requestFocus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ytslim.data.Video
import ytslim.ui.LocalOpenRelated
import ytslim.ui.VideoListContent

/** O menu do vídeo não deve depender de transferir o foco entre janelas do Android. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvInlineMenuTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val actions = mutableListOf<String>()
    private var shown by mutableStateOf(true)
    private val items = (1..64).map { i ->
        Video(
            id = "v$i", title = "Video $i", channelName = "Channel $i", channelId = "c$i", thumbnailUrl = null,
            info = null, published = null, durationMs = i * 60_000L, isLive = false, isUpcoming = false,
            isShorts = false, percentWatched = 0, playlistId = null, playlistIndex = i,
        )
    }
    private val grid = VideoListContent(items, hasMore = false, loadingMore = false)

    private fun show(full: Boolean = false) {
        compose.setContent {
            TvUi.Theme {
                BackHandler { actions += "back" }
                if (shown) {
                    val related: ((Video) -> Unit)? = if (full) {
                        { video -> actions += "related " + video.id }
                    } else null
                    CompositionLocalProvider(LocalOpenRelated provides related) {
                        TvUi.VideoGrid(
                            grid, "", {}, { actions += "play " + it.id }, if (full) { _ -> } else null,
                            takeFocus = true, onFocusTaken = {}, showSaved = full,
                            onRemove = { actions += "remove " + it.id }, removeLabel = "Remove",
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        card(1).assertIsFocused()
    }

    private fun card(i: Int) = compose.onNodeWithContentDescription("Video $i")
    private fun row(name: String = "Remove") = compose.onNodeWithText(name)
    private fun down(code: Int = KeyEvent.KEYCODE_DPAD_CENTER) {
        compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
    }
    private fun up(code: Int = KeyEvent.KEYCODE_DPAD_CENTER) {
        compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }
    private fun tap(code: Int, count: Int = 1) {
        compose.runOnUiThread { repeat(count) { down(code); up(code) } }
        compose.waitForIdle()
    }
    private fun release() {
        compose.runOnUiThread { up() }
        compose.waitForIdle()
    }
    private fun hold() {
        compose.runOnUiThread { down() }
        compose.mainClock.advanceTimeBy(OkHold.HOLD_MS + 120)
        compose.waitForIdle()
    }
    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun releaseOpensTheMenuAndBackReturnsToTheSameCard() {
        show()
        tap(KeyEvent.KEYCODE_DPAD_RIGHT)
        tap(KeyEvent.KEYCODE_DPAD_DOWN, 12)
        card(50).assertIsFocused()
        hold()
        card(50).assertIsFocused()
        row().assertIsDisplayed().assertIsNotFocused()
        compose.onAllNodes(isRoot()).assertCountEquals(1)
        release()
        row().assertIsFocused()
        compose.onAllNodes(isRoot()).assertCountEquals(1)
        back()
        row().assertDoesNotExist()
        card(50).assertIsFocused()
        tap(KeyEvent.KEYCODE_DPAD_UP, 6)
        card(26).assertIsFocused()
        tap(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("play v26"), actions)
    }

    @Test
    fun waitingForReleaseBlocksEvenAnExplicitAccessibilityAction() {
        show()
        hold()
        row().assertIsDisplayed().assertIsNotFocused()
        row().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertTrue(actions.isEmpty())
        card(1).assertIsFocused()
        release()
        row().assertIsFocused().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        assertEquals(listOf("remove v1"), actions)
        card(1).assertIsFocused()
    }

    @Test
    fun thePointerCanSelectOnlyAfterRelease() {
        show()
        hold()
        row().assertIsNotFocused().performClick()
        compose.waitForIdle()
        assertTrue(actions.isEmpty())
        row().assertIsDisplayed()
        release()
        row().assertIsFocused().performClick()
        compose.waitForIdle()
        assertEquals(listOf("remove v1"), actions)
        card(1).assertIsFocused()
    }

    @Test
    fun backingOutOfThePreviewAlsoConsumesTheRelease() {
        show()
        hold()
        back()
        release()
        row().assertDoesNotExist()
        card(1).assertIsFocused()
        assertTrue(actions.isEmpty())
        tap(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("play v1"), actions)
    }

    @Test
    fun twoActivationAttemptsBeforeTheNextFrameMakeOneChange() {
        show()
        hold()
        release()
        row().assertIsFocused()
        val click = row().fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.runOnUiThread { click(); click() }
        compose.waitForIdle()
        assertEquals(listOf("remove v1"), actions)
        card(1).assertIsFocused()
    }

    @Test
    fun theOnlyItemKeepsFocusAndCannotSendArrowsToTheGrid() {
        show()
        tap(KeyEvent.KEYCODE_DPAD_RIGHT, 2)
        hold()
        release()
        row().assertIsFocused()
        for (d in listOf(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN)) {
            tap(d, 2)
            row().assertIsFocused()
        }
        back()
        card(3).assertIsFocused()
        assertTrue(actions.isEmpty())
        back()
        assertEquals(listOf("back"), actions)
    }

    @Test
    fun pressingBackAndTheNextOkWithinAFramePlaysOnlyTheOriginalCard() {
        show()
        tap(KeyEvent.KEYCODE_DPAD_RIGHT)
        hold()
        release()
        row().assertIsFocused()
        compose.runOnUiThread {
            compose.activity.onBackPressedDispatcher.onBackPressed()
            down()
            up()
        }
        compose.waitForIdle()
        row().assertDoesNotExist()
        card(2).assertIsFocused()
        assertEquals(listOf("play v2"), actions)
    }

    @Test
    fun movingThroughAllOptionsDoesNotChangeTheAnchor() {
        show(full = true)
        tap(KeyEvent.KEYCODE_DPAD_RIGHT, 3)
        hold()
        release()
        val labels = listOf("Save to Watch later", "Go to channel", "Related videos", "Remove")
        for (label in labels) {
            row(label).assertIsFocused()
            tap(KeyEvent.KEYCODE_DPAD_DOWN)
        }
        row().assertIsFocused()
        tap(KeyEvent.KEYCODE_DPAD_UP)
        tap(KeyEvent.KEYCODE_DPAD_CENTER)
        row().assertDoesNotExist()
        assertEquals(listOf("related v4"), actions)
    }

    @Test
    fun repeatedBackAndLongPressKeepTheSameTarget() {
        show()
        tap(KeyEvent.KEYCODE_DPAD_RIGHT)
        repeat(7) {
            hold()
            release()
            row().assertIsFocused()
            back()
            card(2).assertIsFocused()
        }
        assertTrue(actions.isEmpty())
    }

    @Test
    fun aPageThatLeavesTheCompositionTakesItsMenuWithIt() {
        show()
        card(1).performSemanticsAction(SemanticsActions.OnLongClick)
        row().assertIsFocused()
        compose.runOnIdle { shown = false }
        row().assertDoesNotExist()
        compose.runOnIdle { shown = true }
        card(1).assertIsFocused()
        tap(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("play v1"), actions)
    }

    private fun checkBounds() {
        show(full = true)
        val root = compose.onAllNodes(isRoot())[0].fetchSemanticsNode().boundsInRoot
        for (i in listOf(1, 2, 3, 4, 8)) {
            card(i).requestFocus()
            val bounds = card(i).fetchSemanticsNode().boundsInRoot
            hold()
            release()
            val first = row("Save to Watch later").assertIsFocused().fetchSemanticsNode().boundsInRoot
            val last = row().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue("card $i $bounds, menu $first", first.left > bounds.right || first.right < bounds.left)
            assertTrue(first.top >= 0 && first.left >= 0 && last.bottom <= root.bottom && last.right <= root.right)
            back()
            card(i).assertIsFocused()
        }
    }

    @Test fun bothSidesOfTheGrid() = checkBounds()

    @Test
    @Config(qualifiers = "w854dp-h480dp-land-television-hdpi")
    fun bothSidesOfAShortTv() = checkBounds()

    @Test
    @Config(qualifiers = "w1280dp-h720dp-land-television-mdpi")
    fun bothSidesOfAWideTv() = checkBounds()
}
