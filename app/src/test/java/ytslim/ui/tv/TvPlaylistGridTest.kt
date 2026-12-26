package ytslim.ui.tv

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.KeyEvent
import android.view.KeyEvent.KEYCODE_BACK
import android.view.KeyEvent.KEYCODE_DPAD_CENTER
import android.view.KeyEvent.KEYCODE_DPAD_DOWN
import android.view.KeyEvent.KEYCODE_DPAD_LEFT
import android.view.KeyEvent.KEYCODE_DPAD_RIGHT
import android.view.KeyEvent.KEYCODE_DPAD_UP
import android.view.KeyEvent.KEYCODE_ENTER
import android.view.KeyEvent.KEYCODE_NUMPAD_ENTER
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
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
import org.robolectric.annotation.GraphicsMode
import ytslim.data.Video
import ytslim.ui.ListEdits
import ytslim.ui.Look
import ytslim.ui.Subscription
import ytslim.ui.UiState
import ytslim.ui.VideoListContent

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvPlaylistGridTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val source = (1..151).map {
        Video("id$it", "Video $it", "Channel", "ch", null, null, null, 120_000, false, false, false, 0, "p", it)
    }
    private var content by mutableStateOf(VideoListContent(source, false, false))
    private val moves = mutableListOf<TvPlaylistMove>()
    private val opened = mutableListOf<String>()
    private var pages = 0

    private fun show(editable: Boolean = true) {
        compose.setContent {
            TvUi.Theme {
                TvUi.PlaylistContent(
                    "Playlist", UiState.Ready(content), editable, Subscription.Hidden, false,
                    {}, {}, { pages++ }, { opened += it.id }, { error("abriu o canal") }, { error("removeu") },
                ) { move ->
                    assertTrue(move.matches(content.videos))
                    moves += move
                    content = content.copy(videos = ListEdits.moved(content.videos, move.from, move.to))
                }
            }
        }
        compose.waitForIdle()
    }

    private fun keys(vararg codes: Int) {
        compose.runOnUiThread {
            for (code in codes) {
                compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
                compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
            }
        }
        compose.waitForIdle()
    }

    private fun card(id: Int) = compose.onNodeWithContentDescription("Video $id")

    private fun openMenu(id: Int) {
        card(id).assertIsFocused()
        compose.runOnUiThread {
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KEYCODE_DPAD_CENTER))
        }
        compose.mainClock.advanceTimeBy(OkHold.HOLD_MS + 120)
        card(id).assertIsFocused()
        compose.onNodeWithText("Go to channel").assertIsDisplayed().assertIsNotFocused()
        compose.runOnUiThread {
            compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KEYCODE_DPAD_CENTER))
        }
        compose.waitForIdle()
    }

    private fun pickUp(id: Int) {
        openMenu(id)
        compose.onNodeWithText("Reorder").assertIsFocused()
        keys(KEYCODE_DPAD_CENTER)
        card(id).assertIsFocused().assertIsSelected()
    }

    private fun start(id: Int = 1) {
        show()
        card(1).assertIsFocused()
        compose.onNodeWithText("Reorder").assertDoesNotExist()
        repeat(id - 1) { keys(KEYCODE_DPAD_RIGHT) }
        pickUp(id)
    }

    @Test
    fun closingTheLongPressMenuDoesNotStartReorderingOrPlayTheVideo() {
        show()
        openMenu(1)
        compose.onNodeWithText("Reorder").assertIsFocused()
        keys(KEYCODE_DPAD_DOWN)
        compose.onNodeWithText("Go to channel").assertIsFocused()
        keys(KEYCODE_DPAD_DOWN)
        compose.onNodeWithText("Remove from this playlist").assertIsFocused()
        keys(KEYCODE_BACK)
        card(1).assertIsFocused().assert(SemanticsMatcher.keyNotDefined(androidx.compose.ui.semantics.SemanticsProperties.Selected))
        compose.onNodeWithText("Reorder").assertDoesNotExist()
        assertTrue(moves.isEmpty())
        assertTrue(opened.isEmpty())
        keys(KEYCODE_DPAD_CENTER)
        assertEquals(listOf("id1"), opened)
    }

    // O Android pode informar o foco correto mesmo quando a miniatura perdeu o contorno.
    // Conferir a cor nas duas laterais, aceitando o cartão com ou sem a ampliação do foco.
    private fun assertOutlined(id: Int) {
        val bounds = card(id).assertIsDisplayed().assertIsFocused().fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(image))
                val y = bounds.center.y.toInt()
                val color = Look.GlowSoft.toArgb()
                val range = (bounds.width * 0.08f).toInt()
                fun edge(x: Int) = (maxOf(0, x - range)..minOf(image.width - 1, x + range))
                    .any { image.getPixel(it, y) == color }
                assertTrue("Contorno à esquerda do vídeo $id", edge(bounds.left.toInt()))
                assertTrue("Contorno à direita do vídeo $id", edge(bounds.right.toInt()))
            } finally {
                image.recycle()
            }
        }
    }

    @Test
    fun leavingGridEditingKeepsTheOutlineOnTheConfirmedVideo() {
        start(2)
        keys(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER)
        assertOutlined(2)
        keys(KEYCODE_BACK)
        assertOutlined(2)
        keys(KEYCODE_DPAD_CENTER)
        assertEquals(listOf("id2"), opened)
        assertEquals(1, moves.size)
    }

    @Test
    fun leavingGridEditingAfterACancelKeepsTheOutlineOnTheOriginalVideo() {
        start(2)
        keys(*IntArray(22) { KEYCODE_DPAD_DOWN })
        keys(KEYCODE_BACK)
        assertOutlined(2)
        keys(KEYCODE_BACK)
        assertOutlined(2)
        assertTrue(moves.isEmpty())
        assertTrue(opened.isEmpty())
    }

    @Test
    fun fourArrowsMoveOneVideoAndOnlyTheSecondOkCommits() {
        start(2)
        card(2).assertIsSelected().assertIsFocused().assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick))
        keys(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_DOWN, KEYCODE_DPAD_UP, KEYCODE_DPAD_LEFT)
        compose.onNodeWithText("Position 2 → 6").assertIsDisplayed()
        card(2).assertIsSelected().assertIsFocused()
        assertTrue(moves.isEmpty())
        keys(KEYCODE_ENTER)
        assertEquals(1 to 5, moves.single().let { it.from to it.to })
        assertEquals(ListEdits.moved(source, 1, 5), content.videos)
        card(2).assertIsNotSelected().assertIsFocused()
        keys(KEYCODE_BACK)
        card(2).assertIsFocused().assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick))
        assertTrue(opened.isEmpty())
        keys(KEYCODE_DPAD_CENTER)
        assertEquals(listOf("id2"), opened)
    }

    @Test
    fun movingToTheLastIncompleteRowClampsAndTheTopEdgeNeverEscapesWithAVideo() {
        content = content.copy(videos = source.take(6))
        start(4)
        keys(KEYCODE_DPAD_UP, KEYCODE_DPAD_RIGHT)
        compose.onNodeWithText("Position 4 → 4").assertIsDisplayed()
        keys(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_DOWN, KEYCODE_DPAD_RIGHT)
        compose.onNodeWithText("Position 4 → 6").assertIsDisplayed()
        card(4).assertIsSelected().assertIsFocused()
        keys(KEYCODE_DPAD_CENTER)
        assertEquals("id4", content.videos.last().id)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun backRestoresTheStartingRowAfterALongMoveAndAnotherBackEndsEditing() {
        start(2)
        keys(*IntArray(22) { KEYCODE_DPAD_DOWN })
        compose.onNodeWithText("Position 2 → 90").assertIsDisplayed()
        card(2).assertIsSelected().assertIsDisplayed().assertIsFocused()
        keys(KEYCODE_BACK)
        card(2).assertIsNotSelected().assertIsDisplayed().assertIsFocused()
        assertEquals(source, content.videos)
        assertTrue(moves.isEmpty())
        keys(KEYCODE_BACK)
        compose.onNodeWithText("Reorder").assertDoesNotExist()
        card(2).assertIsDisplayed().assertIsFocused()
        assertTrue(opened.isEmpty())
    }

    @Test
    fun moveAndSaveBeforeTheNextFrame() {
        start()
        keys(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_DOWN, KEYCODE_DPAD_CENTER)
        assertEquals(ListEdits.moved(source, 0, 5), content.videos)
        assertEquals(1, moves.size)
        card(1).assertIsFocused().assertIsNotSelected()
        assertTrue(opened.isEmpty())
    }

    @Test
    fun rapidTravelThenPickThenConfirmOffscreenIsOneEdit() {
        show()
        keys(KEYCODE_DPAD_RIGHT)
        keys(*IntArray(12) { KEYCODE_DPAD_DOWN })
        pickUp(50)
        card(50).assertIsSelected().assertIsDisplayed().assertIsFocused()
        keys(*IntArray(8) { KEYCODE_DPAD_UP }, KEYCODE_DPAD_LEFT, KEYCODE_DPAD_CENTER)
        assertEquals(ListEdits.moved(source, 49, 16), content.videos)
        card(50).assertIsDisplayed().assertIsFocused().assertIsNotSelected()
        keys(KEYCODE_BACK)
        card(50).assertIsDisplayed().assertIsFocused()
        assertEquals(1, moves.size)
    }

    @Test
    fun extendingThePlaylistWhileLiftingAVideoKeepsTheSelectionAndAllowsAnotherRow() {
        content = content.copy(videos = source.take(6), hasMore = true)
        start()
        keys(KEYCODE_DPAD_DOWN)
        assertEquals(1, pages)
        compose.runOnIdle { content = content.copy(videos = source.take(20), hasMore = false) }
        compose.waitForIdle()
        keys(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_CENTER)
        assertEquals(8, moves.single().to)
        card(1).assertIsFocused().assertIsDisplayed()
        assertEquals(ListEdits.moved(source.take(20), 0, 8), content.videos)
    }

    @Test
    fun longJumpsThroughTwoMorePagesCancelAndConfirmOnTheSameCard() {
        val playlist = source.take(150)
        content = content.copy(videos = playlist.take(60), hasMore = true)
        start(2)
        keys(KEYCODE_DPAD_DOWN, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER)
        card(2).assertIsFocused().assertIsNotSelected()
        val firstEdit = ListEdits.moved(playlist, 1, 6)
        assertEquals(firstEdit.take(60), content.videos)

        fun extend(to: Int) {
            compose.runOnIdle {
                content = content.copy(videos = firstEdit.take(to), hasMore = to < playlist.size)
            }
            card(2).assertIsSelected().assertIsFocused().assertIsDisplayed()
        }
        fun down(count: Int, destination: Int) {
            keys(*IntArray(count) { KEYCODE_DPAD_DOWN })
            compose.onNodeWithText("Position 7 → $destination").assertIsDisplayed()
            card(2).assertIsSelected().assertIsFocused().assertIsDisplayed()
        }

        keys(KEYCODE_DPAD_CENTER)
        down(12, 55)
        assertEquals(1, pages)
        extend(120)
        down(12, 103)
        down(12, 119)
        assertEquals(2, pages)
        extend(150)
        down(40, 150)
        keys(KEYCODE_BACK)
        card(2).assertIsNotSelected().assertIsFocused().assertIsDisplayed()
        assertEquals(firstEdit, content.videos)
        assertEquals(1, moves.size)

        keys(KEYCODE_DPAD_CENTER)
        down(40, 150)
        keys(KEYCODE_DPAD_CENTER)
        assertEquals(ListEdits.moved(firstEdit, 6, 149), content.videos)
        assertEquals(listOf(1 to 6, 6 to 149), moves.map { it.from to it.to })
        card(2).assertIsNotSelected().assertIsFocused().assertIsDisplayed()
        keys(KEYCODE_BACK)
        keys(KEYCODE_DPAD_CENTER)
        assertEquals(listOf("id2"), opened)
    }

    @Test
    fun anotherPageAfterLeavingTheDropRowDoesNotTakeFocusBackToIt() {
        content = content.copy(videos = source.take(60), hasMore = true)
        start(2)
        keys(*IntArray(12) { KEYCODE_DPAD_DOWN }, KEYCODE_DPAD_CENTER)
        card(2).assertIsNotSelected().assertIsDisplayed().assertIsFocused()
        keys(*IntArray(10) { KEYCODE_DPAD_UP })
        card(11).assertIsDisplayed().assertIsFocused()
        compose.runOnIdle {
            content = content.copy(videos = content.videos + source.drop(60), hasMore = false)
        }
        card(11).assertIsDisplayed().assertIsFocused()
        keys(KEYCODE_DPAD_CENTER)
        compose.onNodeWithText("Position 10 → 10").assertIsDisplayed()
        card(11).assertIsSelected().assertIsFocused()
        assertEquals(1, moves.size)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun aChangedPlaylistCancelsThePreviewWithoutSubmittingAnotherVideo() {
        start()
        keys(KEYCODE_DPAD_DOWN)
        compose.runOnIdle { content = content.copy(videos = source.drop(1)) }
        compose.waitForIdle()
        compose.onNodeWithText("Done").assertIsDisplayed()
        card(2).assertIsFocused().assertIsNotSelected()
        assertTrue(moves.isEmpty())
        assertTrue(opened.isEmpty())
    }

    @Test
    fun aNewEditStartsAtTheCurrentCardInsteadOfThePreviousDrop() {
        start()
        keys(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_CENTER)
        card(1).assertIsFocused().assertIsNotSelected()
        keys(KEYCODE_BACK)
        keys(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT)
        card(4).assertIsFocused()
        pickUp(4)
        compose.onNodeWithText("Position 4 → 4").assertIsDisplayed()
        assertEquals(1, moves.size)
    }

    @Test
    fun changingTheOriginalRowKeepsFocusOnTheVideoThatMovedOutsideTheApp() {
        start()
        keys(KEYCODE_DPAD_DOWN)
        compose.runOnIdle { content = content.copy(videos = ListEdits.moved(source, 0, 44)) }
        compose.waitForIdle()
        card(1).assertIsFocused().assertIsDisplayed().assertIsNotSelected()
        assertTrue(moves.isEmpty())
        assertTrue(opened.isEmpty())
    }

    @Test
    fun aCanceledReleaseDoesNotConfirmAPendingEdit() {
        start()
        keys(KEYCODE_DPAD_DOWN)
        card(1).assertIsSelected()
        compose.runOnUiThread {
            val down = KeyEvent(KeyEvent.ACTION_DOWN, KEYCODE_DPAD_CENTER)
            compose.activity.dispatchKeyEvent(down)
            compose.activity.dispatchKeyEvent(
                KeyEvent.changeFlags(KeyEvent.changeAction(down, KeyEvent.ACTION_UP), KeyEvent.FLAG_CANCELED),
            )
        }
        compose.waitForIdle()
        assertTrue(moves.isEmpty())
        card(1).assertIsSelected()
        keys(KEYCODE_NUMPAD_ENTER)
        assertEquals(4, moves.single().to)
        card(1).assertIsFocused().assertIsNotSelected()
        assertTrue(opened.isEmpty())
    }

    @Test
    fun repeatingOkNeverOpensTheMenuOrConfirmsTwiceWhileEditing() {
        start()
        keys(KEYCODE_DPAD_DOWN)
        compose.runOnUiThread {
            val down = KeyEvent(KeyEvent.ACTION_DOWN, KEYCODE_DPAD_CENTER)
            compose.activity.dispatchKeyEvent(down)
            for (repeat in 1..6) {
                compose.activity.dispatchKeyEvent(KeyEvent.changeTimeRepeat(down, down.eventTime + 200L * repeat, repeat))
            }
        }
        compose.mainClock.advanceTimeBy(1200L)
        card(1).assertIsSelected()
        assertTrue(moves.isEmpty())
        compose.runOnUiThread { compose.activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KEYCODE_DPAD_CENTER)) }
        compose.waitForIdle()
        assertEquals(4, moves.single().to)
        card(1).assertIsFocused().assertIsNotSelected()
        assertTrue(opened.isEmpty())
    }

    @Test
    fun leaveViaDoneThenReopenWithoutResettingTheGrid() {
        start(3)
        keys(KEYCODE_BACK)
        card(3).assertIsFocused()
        keys(KEYCODE_DPAD_UP)
        compose.onNodeWithText("Done").assertIsFocused()
        keys(KEYCODE_DPAD_CENTER)
        card(3).assertIsFocused()
        compose.onNodeWithText("Reorder").assertDoesNotExist()
        pickUp(3)
        assertTrue(moves.isEmpty())
    }

    @Test
    fun onlyTheOwnerCanEnterReorder() {
        show(editable = false)
        openMenu(1)
        compose.onNodeWithText("Reorder").assertDoesNotExist()
        compose.onNodeWithText("Go to channel").assertIsFocused()
        keys(KEYCODE_BACK)
        keys(KEYCODE_DPAD_CENTER)
        assertEquals(listOf("id1"), opened)
    }

    @Test
    fun savedCopyAndEmptyPlaylistDoNotAcceptAnEdit() {
        content = content.copy(cached = true)
        show()
        openMenu(1)
        compose.onNodeWithText("Reorder").assertDoesNotExist()
        compose.onNodeWithText("Go to channel").assertIsFocused()
        keys(KEYCODE_BACK)
        compose.runOnIdle { content = content.copy(videos = emptyList(), cached = false) }
        compose.onNodeWithText("Reorder").assertDoesNotExist()
        assertTrue(moves.isEmpty())
    }
}
