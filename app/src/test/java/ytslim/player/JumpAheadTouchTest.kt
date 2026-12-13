package ytslim.player

import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ApplicationProvider
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ytslim.R
import ytslim.data.SkipRules

/** Gestos no vídeo com um trecho sugerido de 1:36 a 2:53 e o vídeo em 1:40. */
@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
class JumpAheadTouchTest {
    private lateinit var activity: PlayerActivity
    private lateinit var view: PlayerView
    private val video = Video()
    private val button: View get() = activity.findViewById(R.id.player_jump_ahead)
    private val bar: ChapterTimeBar get() = view.findViewById(R.id.exo_progress)
    private val gestures = mutableListOf<String>()
    private val main get() = shadowOf(Looper.getMainLooper())

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, false)
        activity = Robolectric.buildActivity(PlayerActivity::class.java, PlayerActivity.intent(context, "abc", "A video")).setup().get()
        view = activity.findViewById(R.id.player_view)
        view.player = video
        view.hideController()
        main.idle()
        bar.skipSpans = listOf(SkipRules.Span(96_000, 173_000))
    }

    private fun touch(x: Float = 0.8f, holdMs: Long = 40, cancel: Boolean = false) {
        val down = SystemClock.uptimeMillis()
        fun send(action: Int) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, view.width * x, view.height * 0.4f, 0)
            activity.dispatchTouchEvent(event)
            event.recycle()
        }
        send(MotionEvent.ACTION_DOWN)
        main.idleFor(Duration.ofMillis(holdMs))
        send(if (cancel) MotionEvent.ACTION_CANCEL else MotionEvent.ACTION_UP)
        main.idleFor(Duration.ofMillis(70))
        gestures += "x=$x t=$down ${view.width}×${view.height} button=${button.isShown} " +
            "at ${button.x},${button.y} seeks=${video.seeks} speeds=${video.speeds}"
    }

    @Test
    fun doubleTapThenButton() {
        touch()
        touch()
        assertEquals(listOf(110_000L), video.seeks)
        assertTrue(button.isShown)
        button.performClick()
        assertEquals(listOf(110_000L, 173_000L), video.seeks)
        assertFalse(gestures.joinToString(), button.isShown)
    }

    @Test
    fun repeatedTapsKeepTheirNormalStepsAndTheButtonExpires() {
        touch()
        touch()
        touch()
        assertEquals(gestures.joinToString(), listOf(110_000L, 120_000L), video.seeks)
        assertTrue(button.isShown)
        main.idleFor(Duration.ofSeconds(5))
        assertFalse(gestures.joinToString(), button.isShown)
        assertFalse(button.performClick())
        assertEquals(2, video.seeks.size)
    }

    @Test
    fun rewindAndMissingMarkersNeverOfferASkip() {
        touch(x = 0.2f)
        touch(x = 0.2f)
        assertEquals(listOf(90_000L), video.seeks)
        assertFalse(gestures.joinToString(), button.isShown)
        bar.skipSpans = emptyList()
        main.idleFor(Duration.ofSeconds(1))
        touch()
        touch()
        assertEquals(listOf(90_000L, 100_000L), video.seeks)
        assertFalse(gestures.joinToString(), button.isShown)
    }

    @Test
    fun aHoldRestoresSpeedAndOnlyOffersTheJumpOnRelease() {
        touch(holdMs = 800, cancel = true)
        assertEquals(listOf(2f, 1f), video.speeds)
        assertFalse(gestures.joinToString(), button.isShown)
        touch(holdMs = 800)
        assertEquals(listOf(2f, 1f, 2f, 1f), video.speeds)
        assertTrue(button.isShown)
        assertTrue(video.seeks.isEmpty())
        button.performClick()
        assertEquals(listOf(173_000L), video.seeks)
    }

    private class Video : SimpleBasePlayer(Looper.getMainLooper()) {
        val seeks = mutableListOf<Long>()
        val speeds = mutableListOf<Float>()

        override fun getState(): State = State.Builder()
            .setAvailableCommands(Player.Commands.Builder().addAllCommands().remove(Player.COMMAND_SET_VIDEO_SURFACE).build())
            .setPlaylist(listOf(MediaItemData.Builder("video").setDurationUs(600_000_000L).setIsSeekable(true).build()))
            .setContentPositionMs(PositionSupplier { seeks.lastOrNull() ?: 100_000L })
            .setPlaybackParameters(PlaybackParameters(speeds.lastOrNull() ?: 1f))
            .setPlaybackState(Player.STATE_READY)
            .setPlayWhenReady(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .build()

        override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
            seeks += positionMs
            return Futures.immediateVoidFuture()
        }

        override fun handleSetPlaybackParameters(playbackParameters: PlaybackParameters): ListenableFuture<*> {
            speeds += playbackParameters.speed
            return Futures.immediateVoidFuture()
        }
    }
}
