package ytslim.ui.tv

import android.view.InputDevice
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsFocused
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
import ytslim.ui.VideoListContent

/** A marca do controle e a distância entre os eventos na interface são duas coisas distintas. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvGridKeyTimeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun tapZeroInOneFrame() = checkKey(0, 0, "video")
    @Test fun tapNormal() = checkKey(100, 100, "video")
    @Test fun tapTwoHundred() = checkKey(200, 200, "video")
    @Test fun tapQueued() = checkKey(105, 0, "video")
    @Test fun tapZeroLate() = checkKey(0, 2000, "video")
    @Test fun tapLate() = checkKey(100, 480, "video")
    @Test fun tapVeryLate() = checkKey(125, 2250, "video")
    @Test fun tapJustBeforeHold() = checkKey(299, 550, "video")
    @Test fun holdAtLimit() = checkKey(300, 0, "menu")
    @Test fun holdQueued() = checkKey(330, 0, "menu")
    @Test fun holdShortDelivery() = checkKey(450, 150, "menu")
    @Test fun holdOneSecond() = checkKey(1000, 1000, "menu")
    @Test fun holdLate() = checkKey(600, 2000, "menu")
    @Test fun holdWithRepeat() = checkKey(0, 700, "menu", repeated = true)
    @Test fun canceledHold() = checkKey(600, 1200, "none", canceled = true)
    @Test fun canceledLateTap() = checkKey(80, 650, "none", canceled = true)

    private fun checkKey(time: Long, delivery: Long, expected: String, repeated: Boolean = false, canceled: Boolean = false) {
        val actions = mutableListOf<String>()
        val video = Video(
            id = "v1", title = "Video 1", channelName = "Channel", channelId = "c", thumbnailUrl = null,
            info = null, published = null, durationMs = 60_000, isLive = false, isUpcoming = false,
            isShorts = false, percentWatched = 0, playlistId = null, playlistIndex = 1,
        )
        val grid = VideoListContent(listOf(video), hasMore = false, loadingMore = false)
        compose.setContent {
            TvUi.Theme {
                TvUi.VideoGrid(
                    grid, "", {}, { actions += it.id }, null, true, {},
                    showSaved = false, onRemove = { actions += "REMOVE" }, removeLabel = "Remove item",
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Video 1").assertIsFocused()
        val start = 1_000L
        fun send(action: Int, elapsed: Long, repeat: Int, flags: Int) {
            val e = KeyEvent(start, start + elapsed, action, KeyEvent.KEYCODE_DPAD_CENTER, repeat, 0, -1, 0, flags, InputDevice.SOURCE_DPAD)
            compose.activity.dispatchKeyEvent(e)
        }
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnUiThread { send(KeyEvent.ACTION_DOWN, 0, 0, 0) }
            if (delivery > 0) compose.mainClock.advanceTimeBy(delivery)
            compose.runOnUiThread {
                if (repeated) send(KeyEvent.ACTION_DOWN, time, 1, KeyEvent.FLAG_LONG_PRESS)
                send(KeyEvent.ACTION_UP, time, 0, if (canceled) KeyEvent.FLAG_CANCELED else 0)
            }
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.waitForIdle()
        val menu = compose.onNodeWithText("Remove item")
        val outcome = if (actions.isEmpty()) {
            if (canceled) {
                menu.assertDoesNotExist()
                "none"
            } else {
                menu.assertIsFocused()
                "menu"
            }
        } else {
            menu.assertDoesNotExist()
            assertEquals(listOf("v1"), actions)
            "video"
        }
        assertTrue("Nenhuma escolha automática da opção do menu", "REMOVE" !in actions)
        assertEquals(expected, outcome)
    }
}
