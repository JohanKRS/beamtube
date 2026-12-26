package ytslim.player

import android.app.Activity
import android.app.Application
import android.content.pm.PackageManager
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ytslim.R
import java.util.concurrent.TimeUnit

/**
 * O que aparece enquanto o vídeo não começa (pedido do Johan, 2026-11-13: "às vezes a tela fica só
 * preta, sem nenhuma indicação"): a miniatura e o círculo, desde que o player abre.
 */
@RunWith(RobolectricTestRunner::class)
class PlayerLoadingTest {
    @get:Rule val players = PlayerFixture()

    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun later(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(ms, TimeUnit.MILLISECONDS)

    /** Numa tela de verdade: fora de uma, as animações e as esperas da View não rodam. */
    private fun attached(): PlayerLoading {
        val screen = Robolectric.buildActivity(Activity::class.java).setup().get()
        return PlayerLoading(screen, tv = false).also { screen.setContentView(it) }
    }

    @Test
    fun theRingTurnsWhileTheVideoIsAskedForAndWhileItLoads() {
        // O pedido ao YouTube, com o player ainda parado: era aqui que a tela ficava preta.
        assertTrue(LoadingRules.busy(requesting = true, failed = false, playbackState = Player.STATE_IDLE))
        assertTrue(LoadingRules.busy(requesting = false, failed = false, playbackState = Player.STATE_BUFFERING))
        assertFalse(LoadingRules.busy(requesting = false, failed = false, playbackState = Player.STATE_READY))
        assertFalse(LoadingRules.busy(requesting = false, failed = false, playbackState = Player.STATE_ENDED))
        // Com o erro na tela, nada gira.
        assertFalse(LoadingRules.busy(requesting = true, failed = true, playbackState = Player.STATE_BUFFERING))
    }

    @Test
    fun aNewVideoShowsThePosterAndTheRingAtOnce() {
        val loading = attached()
        assertFalse(loading.posterShown)
        assertFalse(loading.ringShown)
        loading.start(null)
        assertTrue(loading.posterShown)
        assertTrue(loading.ringShown)
    }

    @Test
    fun theFirstFrameTakesThePosterAway() {
        val loading = attached()
        loading.start(null)
        loading.firstFrame()
        loading.setBusy(false)
        later(1_000)
        assertFalse(loading.posterShown)
        assertFalse(loading.ringShown)
    }

    @Test
    fun midVideoTheRingOnlyShowsIfTheLoadingLasts() {
        val loading = attached()
        loading.start(null)
        loading.firstFrame()
        loading.setBusy(false)
        later(1_000)

        // Um pulo para um trecho já carregado: o "carregando" passa antes de o círculo aparecer.
        loading.setBusy(true)
        later(LoadingRules.MID_VIDEO_DELAY_MS / 2)
        loading.setBusy(false)
        later(LoadingRules.MID_VIDEO_DELAY_MS)
        assertFalse(loading.ringShown)

        // A rede atrasou de verdade: o círculo aparece, e some quando o vídeo volta.
        loading.setBusy(true)
        later(LoadingRules.MID_VIDEO_DELAY_MS + 1)
        assertTrue(loading.ringShown)
        assertFalse(loading.posterShown)
        loading.setBusy(false)
        assertFalse(loading.ringShown)
    }

    @Test
    fun aVideoThatFailsShowsNeither() {
        val loading = attached()
        loading.start(null)
        loading.stop()
        assertFalse(loading.posterShown)
        assertFalse(loading.ringShown)
    }

    @Test
    fun theNextVideoOfTheSequenceStartsWithItsPosterAgain() {
        val loading = attached()
        loading.start(null)
        loading.firstFrame()
        later(1_000)
        loading.start(null)
        assertTrue(loading.posterShown)
        assertTrue(loading.ringShown)
    }

    private fun openPlayer(tv: Boolean): PlayerActivity {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, tv)
        return players.open(
            PlayerActivity.intent(app, "aqz-KE-bpKQ", "Big Buck Bunny", thumbnail = "https://i.ytimg.com/vi/aqz-KE-bpKQ/hq720.jpg"),
        ).get()
    }

    private fun View.find(match: (View) -> Boolean): View? {
        if (match(this)) return this
        if (this is ViewGroup) for (i in 0 until childCount) getChildAt(i).find(match)?.let { return it }
        return null
    }

    private fun loadingOf(player: PlayerActivity): PlayerLoading =
        player.window.decorView.find { it is PlayerLoading } as PlayerLoading

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun closingEachSimulatedPlayerCancelsItsOwnStream() {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
        val active = mutableSetOf<String>()
        fun open(id: String) = pendingPlayer(PlayerActivity.intent(app, id, "Demo")).apply {
            val pending = get().loadStream
            get().loadStream = { video ->
                active += video
                try {
                    pending(video)
                } finally {
                    active -= video
                }
            }
        }.setup()

        open("first").use {
            open("second").use {
                later(10)
                assertEquals(setOf("first", "second"), active)
            }
            later(10)
            assertEquals(setOf("first"), active)
        }
        later(10)
        assertTrue(active.isEmpty())
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun thePlayerOpensAlreadyShowingThatItIsLoading() {
        val player = openPlayer(tv = false)
        val loading = loadingOf(player)
        assertTrue(loading.posterShown)
        assertTrue(loading.ringShown)
        // O círculo do Media3 (que só aparecia depois do pedido ao YouTube) não é mais usado.
        val media3Ring = player.window.decorView.findViewById<View>(androidx.media3.ui.R.id.exo_buffering)
        assertNotNull(media3Ring)
        assertEquals(View.GONE, media3Ring.visibility)
        player.finish()
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun retryOnTheTvKeepsTheLinkPositionAndHistoryChoice() {
        val player = openPlayer(tv = true)
        val controller = simulatePlaybackFailure(player)
        controller.open("demo", startPositionMs = 123_000, saveHistory = false, title = "Demo", resumeHintMs = 9_000)
        later(20)
        simulatePlaybackFailure(player)
        val retry = player.findViewById<View>(R.id.player_retry)
        assertTrue(retry.isShown && retry.isFocused)
        assertFalse(loadingOf(player).ringShown)
        player.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER))
        player.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER))
        later(40)
        assertFalse(retry.isShown)
        assertTrue(loadingOf(player).ringShown)
        assertEquals(PlaybackController.State.Loading, controller.state.value)
        assertEquals("demo", controller.videoId)
        fun read(name: String) = PlaybackController::class.java.getDeclaredField(name).apply { isAccessible = true }.get(controller)
        assertEquals(123_000L, read("retryPositionMs"))
        assertEquals(9_000L, read("retryResumeHintMs"))
        assertEquals(false, read("saveHistory"))
        player.finish()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun tapRetryStartsLoadingAgainWithoutLeavingThePlayer() {
        val player = openPlayer(tv = false)
        val controller = simulatePlaybackFailure(player)
        val retry = player.findViewById<View>(R.id.player_retry)
        assertTrue(retry.isShown)
        val at = IntArray(2)
        retry.getLocationInWindow(at)
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(down, down + action * 40L, action, at[0] + retry.width / 2f, at[1] + retry.height / 2f, 0)
            player.dispatchTouchEvent(event)
            event.recycle()
        }
        later(40)
        assertEquals(PlaybackController.State.Loading, controller.state.value)
        assertFalse(retry.isShown)
        assertFalse(player.isFinishing)
        player.finish()
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun onTheTvToo() {
        val player = openPlayer(tv = true)
        val loading = loadingOf(player)
        assertTrue(loading.posterShown)
        assertTrue(loading.ringShown)
        // Por baixo dos controles e do escurecer do modo dormir: não pega o foco do D-pad.
        assertFalse(loading.isFocusable)
        player.finish()
    }
}
