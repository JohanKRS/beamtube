package ytslim.player

import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ApplicationProvider
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ytslim.R
import ytslim.data.SkipRules
import ytslim.data.Video
import java.time.Duration

/**
 * O controle remoto no player da TV (1.0.21, propostas aceitas pelo Johan em 2026-12-02): com os
 * controles escondidos, OK pausa na hora e os lados mostram só a barra de tempo; um ponto escolhido
 * espera 15 s pelo OK; e descer da linha dos botões abre a fileira "Up next".
 */
@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
class PlayerRemoteTest {
    @get:Rule val stream = pendingStream()

    private lateinit var screen: org.robolectric.android.controller.ActivityController<PlayerActivity>
    private lateinit var activity: PlayerActivity
    private lateinit var playerView: PlayerView
    private val video = OneVideo()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // O qualificador "television" não chega ao UiModeManager do Robolectric.
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
        screen = Robolectric.buildActivity(PlayerActivity::class.java, PlayerActivity.intent(context, "abc", "A video")).setup()
        activity = screen.get()
        playerView = activity.findViewById(R.id.player_view)
        playerView.findViewById<View>(R.id.player_channel).visibility = View.VISIBLE
        // Um vídeo de 10 min tocando em 1:40 (sem vídeo, a barra e o tocar/pausar ficam desligados).
        playerView.player = video
        playerView.showController()
        settle()
        touchFocus()
        focus(R.id.player_sleep)
    }

    /** O Robolectric fica no modo de toque, onde só o foco "de toque" pega: como o controle na TV. */
    private fun touchFocus() = focusablesIn(playerView).forEach { it.isFocusableInTouchMode = true }

    private fun focusablesIn(view: View): List<View> = when (view) {
        is ViewGroup -> (0 until view.childCount).flatMap { focusablesIn(view.getChildAt(it)) } + listOfNotNull(view.takeIf { it.isFocusable })
        else -> listOfNotNull(view.takeIf { it.isFocusable })
    }

    private fun settle() = shadowOf(Looper.getMainLooper()).idle()

    private fun pass(seconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))

    private fun focus(id: Int) {
        assertTrue(playerView.findViewById<View>(id).requestFocus())
        settle()
    }

    /** Aperta e solta [keyCode]; [repeats] repetições de segurar a tecla no meio. */
    private fun press(keyCode: Int, repeats: Int = 0) {
        val down = SystemClock.uptimeMillis()
        for (repeat in 0..repeats) activity.dispatchKeyEvent(KeyEvent(down, down, KeyEvent.ACTION_DOWN, keyCode, repeat))
        settle()
        activity.dispatchKeyEvent(KeyEvent(down, down, KeyEvent.ACTION_UP, keyCode, 0))
        settle()
    }

    private fun hide() {
        playerView.hideController()
        pass(1)
        assertFalse(controlsShowing())
    }

    private fun controlsShowing() = playerView.findViewById<View>(androidx.media3.ui.R.id.exo_controller).isShown

    private fun view(id: Int): View = playerView.findViewById(id)

    private fun focusedName(): String? = playerView.findFocus()?.let { view ->
        view.id.takeIf { it != View.NO_ID }?.let { activity.resources.getResourceEntryName(it) } ?: view.javaClass.simpleName
    }

    private val timeBar: ChapterTimeBar get() = playerView.findViewById(R.id.exo_progress)

    @Test
    fun jumpAheadShowsTheTargetThenPreviewsItAndSeeksOnceOnOk() {
        hide()
        timeBar.skipSpans = listOf(SkipRules.Span(96_000, 173_000))
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        val hint = view(R.id.player_preview_jump) as TextView
        assertTrue(hint.isShown)
        assertEquals(activity.getString(R.string.player_jump_to, "02:53"), hint.text.toString())
        assertEquals("01:50", timeBar.contentDescription.toString())
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals("02:53", (view(R.id.player_preview_time) as TextView).text.toString())
        assertEquals(activity.getString(R.string.player_jump_confirm), hint.text.toString())
        assertEquals(0, video.seekCount)
        press(KeyEvent.KEYCODE_DPAD_CENTER, repeats = 3)
        assertEquals(173_000L, video.seekedTo)
        assertEquals(1, video.seekCount)
        assertTrue(video.playing)
        assertFalse(hint.isShown)
    }

    @Test
    fun okOnFirstArrowConfirmsOnlyTenSecondsEvenInsideASponsor() {
        timeBar.skipSpans = listOf(SkipRules.Span(96_000, 173_000))
        focus(R.id.exo_progress)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(view(R.id.player_preview_jump).isShown)
        press(KeyEvent.KEYCODE_ENTER)
        assertEquals(110_000L, video.seekedTo)
        assertEquals(1, video.seekCount)
    }

    @Test
    fun theDedicatedForwardKeyAlsoWaitsForOkAndBackCancels() {
        hide()
        timeBar.skipSpans = listOf(SkipRules.Span(96_000, 173_000))
        press(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
        assertEquals(173_000L, timeBar.jumpTargetMs)
        press(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
        assertTrue(timeBar.jumpSelected)
        press(KeyEvent.KEYCODE_BACK)
        assertFalse(timeBar.jumpSelected)
        assertFalse(controlsShowing())
        assertEquals(0, video.seekCount)
    }

    @Test
    fun anUnconfirmedJumpExpiresWithThePreview() {
        hide()
        timeBar.skipSpans = listOf(SkipRules.Span(96_000, 173_000))
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        pass(16)
        assertFalse(timeBar.keyScrubbing)
        assertFalse(timeBar.jumpSelected)
        assertFalse(controlsShowing())
        assertEquals(0, video.seekCount)
    }

    @Test
    fun okWithTheControlsHiddenPausesAtOnce() {
        hide()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertFalse(video.playing)
        assertTrue(controlsShowing())
        assertEquals("exo_play_pause", focusedName())
        // Outro OK, agora no botão, continua o vídeo.
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(video.playing)
    }

    @Test
    fun holdingOkPausesOnlyOnce() {
        hide()
        press(KeyEvent.KEYCODE_DPAD_CENTER, repeats = 6)
        assertFalse(video.playing)
    }

    @Test
    fun thePlayPauseKeyOnlyShowsTheIcon() {
        hide()
        press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        assertFalse(video.playing)
        assertFalse(controlsShowing())
        press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        assertTrue(video.playing)
        assertFalse(controlsShowing())
        // "Pause" parado e "play" tocando não mudam nada.
        press(KeyEvent.KEYCODE_MEDIA_PLAY)
        assertTrue(video.playing)
    }

    @Test
    fun sidewaysWithTheControlsHiddenShowsOnlyTheBar() {
        hide()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(controlsShowing())
        assertEquals("exo_progress", focusedName())
        assertTrue(timeBar.keyScrubbing)
        assertEquals("01:50", timeBar.contentDescription.toString())
        // Sem o título e sem os botões; no lugar deles, o lembrete do OK e do voltar.
        assertFalse(view(R.id.player_top).isShown)
        assertFalse(view(R.id.player_button_row).isShown)
        assertTrue(view(R.id.player_scrub_hint).isShown)
        assertTrue(view(R.id.player_scrub_hint).let { (it as TextView).text.startsWith("OK") })
        // As próximas setas continuam andando, e segurar também.
        press(KeyEvent.KEYCODE_DPAD_RIGHT, repeats = 2)
        assertEquals("02:20", timeBar.contentDescription.toString())
    }

    @Test
    fun okOnTheBarAloneJumpsThere() {
        hide()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(120_000L, video.seekedTo)
        assertFalse(timeBar.keyScrubbing)
        assertTrue(video.playing)
        // Sem ponto escolhido, o lembrete sai, e a barra some sozinha no tempo de sempre.
        assertFalse(view(R.id.player_scrub_hint).isShown)
        pass(5)
        assertFalse(controlsShowing())
    }

    @Test
    fun aChosenPointWaitsFifteenSecondsForTheOk() {
        hide()
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        pass(12)
        assertTrue(controlsShowing())
        assertTrue(timeBar.keyScrubbing)
        pass(4)
        assertFalse(controlsShowing())
        assertFalse(timeBar.keyScrubbing)
        assertEquals(-1L, video.seekedTo)
        // Da próxima vez, os controles voltam inteiros.
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue(view(R.id.player_top).isShown)
        assertTrue(view(R.id.player_button_row).isShown)
        assertFalse(view(R.id.player_scrub_hint).isShown)
    }

    @Test
    fun withTheWholeControlsAChosenPointWaitsTheSame() {
        focus(R.id.exo_progress)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(timeBar.keyScrubbing)
        assertTrue(view(R.id.player_button_row).isShown)
        pass(12)
        assertTrue(controlsShowing())
        pass(4)
        assertFalse(controlsShowing())
    }

    @Test
    fun downFromTheBarAloneGivesUpAndOpensTheButtons() {
        hide()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertFalse(timeBar.keyScrubbing)
        assertEquals(-1L, video.seekedTo)
        assertTrue(view(R.id.player_button_row).isShown)
        assertTrue(view(R.id.player_top).isShown)
        assertEquals("exo_play_pause", focusedName())
    }

    @Test
    fun upFromTheBarAloneOpensOnTheChannel() {
        hide()
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertFalse(timeBar.keyScrubbing)
        assertEquals("player_channel", focusedName())
        assertTrue(view(R.id.player_button_row).isShown)
    }

    @Test
    fun physicalNavigationPreparesTheShelfButMediaAndVolumeKeysDoNot() {
        fun asks(key: Int, repeat: Int = 0) = KeyEvent(0, 0, KeyEvent.ACTION_DOWN, key, repeat).requestsShelf()
        assertTrue(asks(KeyEvent.KEYCODE_DPAD_DOWN))
        assertTrue(asks(KeyEvent.KEYCODE_DPAD_CENTER))
        assertTrue(asks(KeyEvent.KEYCODE_ENTER))
        assertFalse(asks(KeyEvent.KEYCODE_DPAD_DOWN, repeat = 6))
        assertFalse(asks(KeyEvent.KEYCODE_VOLUME_UP))
        assertFalse(asks(KeyEvent.KEYCODE_VOLUME_MUTE))
        assertFalse(asks(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
        assertFalse(asks(KeyEvent.KEYCODE_BACK))
    }

    @Test
    fun systemBackCancelsAPreviewOnTheSlimBarWithoutSeeking() {
        hide()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(timeBar.keyScrubbing)
        activity.onBackPressedDispatcher.onBackPressed()
        settle()
        assertFalse(timeBar.keyScrubbing)
        assertFalse(controlsShowing())
        assertFalse(activity.isFinishing)
        assertEquals(0, video.seekCount)
    }

    @Test
    fun systemBackOnFullControlsFirstCancelsThePointThenHidesTheControls() {
        focus(R.id.exo_progress)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(timeBar.keyScrubbing)
        activity.onBackPressedDispatcher.onBackPressed()
        settle()
        assertFalse(timeBar.keyScrubbing)
        assertTrue(controlsShowing())
        activity.onBackPressedDispatcher.onBackPressed()
        settle()
        assertFalse(controlsShowing())
        assertFalse(activity.isFinishing)
        assertEquals(0, video.seekCount)
    }

    @Test
    @Config(sdk = [23, 30, 34, 35])
    fun physicalBackOnTvCancelsBothKindsOfPreviewWithoutClosingTheActivity() {
        focus(R.id.exo_progress)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(timeBar.keyScrubbing)
        press(KeyEvent.KEYCODE_BACK)
        assertFalse(timeBar.keyScrubbing)
        assertTrue(controlsShowing())
        assertEquals(0, video.seekCount)
        press(KeyEvent.KEYCODE_BACK)
        assertFalse(controlsShowing())
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(timeBar.keyScrubbing)
        press(KeyEvent.KEYCODE_BACK)
        assertFalse(timeBar.keyScrubbing)
        assertFalse(controlsShowing())
        assertFalse(activity.isFinishing)
        assertEquals(0, video.seekCount)
    }

    @Test
    fun backOnTheBarAloneGivesUpAndHidesIt() {
        hide()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_BACK)
        assertFalse(controlsShowing())
        assertEquals(-1L, video.seekedTo)
        assertFalse(activity.isFinishing)
    }

    private fun videos(count: Int) = (1..count).map {
        Video(
            id = "v$it", title = "Next video $it", channelName = "Channel $it", channelId = "UC$it", thumbnailUrl = null, info = null,
            published = null, durationMs = 600_000, isLive = false, isUpcoming = false, isShorts = false,
            percentWatched = 0, playlistId = null, playlistIndex = -1,
        )
    }

    private val shelf: PlayerShelf get() = activity.shelf!!

    /** A fileira com [count] vídeos; os cards pegam o foco como com o controle (ver [touchFocus]). */
    private fun showShelf(count: Int = 8) {
        shelf.show(videos(count))
        settle()
    }

    private fun openShelf(count: Int = 8) {
        showShelf(count)
        focus(R.id.exo_play_pause)
        // Os cards só pegam o foco com a fileira aberta: no modo de toque do Robolectric, à mão.
        shelf.focusInTouchMode = true
        press(KeyEvent.KEYCODE_DPAD_DOWN)
    }

    @Test
    fun withTheControlsOpenOnlyTheStartOfUpNextShows() {
        assertNotNull(activity.shelf)
        showShelf()
        assertFalse(shelf.open)
        assertEquals(shelf.peek, shelf.view.height)
        // Embaixo dos botões, até a borda da tela.
        assertEquals(view(R.id.player_button_row).bottom, shelf.view.top)
        val spot = IntArray(2).also { shelf.view.getLocationInWindow(it) }
        assertEquals(activity.window.decorView.height, spot[1] + shelf.view.height)
    }

    @Test
    fun downFromTheButtonsOpensUpNext() {
        openShelf()
        assertTrue(shelf.open)
        assertEquals(0, shelf.index)
        assertEquals("Next video 1", playerView.findFocus()?.contentDescription)
        assertEquals(shelf.full, shelf.view.height)
        // Os botões e o título saem; a barra de tempo fica, logo acima da fileira.
        assertFalse(view(R.id.player_button_row).isShown)
        assertFalse(view(R.id.player_top).isShown)
        assertTrue(timeBar.isShown)
        assertTrue(controlsShowing())
    }

    @Test
    fun closedShelfMountsOnlyVisibleCardsAndReusesThemOnTheNextVideo() {
        assertFalse(shelf.move(1))
        showShelf(count = 120)
        assertEquals(6, shelf.mounted)
        assertEquals(6, shelf.createdCards)
        showShelf(count = 60)
        assertEquals(6, shelf.createdCards)
        shelf.clear()
        assertFalse(shelf.move(-1))
        assertEquals(0, shelf.mounted)
    }

    /**
     * A lista é longa, mas só existem os cards em volta do foco: andando 40 para a direita, os da
     * frente foram montados (o foco está num deles) e os de trás saíram. Voltando, os do começo voltam.
     */
    @Test
    fun aLongRowOnlyKeepsTheCardsAroundTheFocus() {
        openShelf(count = 100)
        val atFirst = shelf.mounted
        assertEquals(8, atFirst)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, repeats = 39)
        assertEquals(40, shelf.index)
        assertEquals("v41", shelf.current?.id)
        assertEquals("Next video 41", playerView.findFocus()?.contentDescription)
        assertTrue("${shelf.mounted} cards after walking", shelf.mounted <= 13)
        val created = shelf.createdCards
        press(KeyEvent.KEYCODE_DPAD_LEFT, repeats = 39)
        assertEquals(0, shelf.index)
        assertEquals("Next video 1", playerView.findFocus()?.contentDescription)
        assertTrue("${shelf.mounted} cards back at the start", shelf.mounted <= 10)
        assertEquals(created, shelf.createdCards)
        assertTrue("$created cards created", created <= 13)
    }

    @Test
    fun sidewaysWalksTheCardsAndStopsAtTheEnds() {
        openShelf()
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals(0, shelf.index)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(2, shelf.index)
        assertEquals("Next video 3", playerView.findFocus()?.contentDescription)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, repeats = 20)
        assertEquals(7, shelf.index)
        // Descer não tem para onde ir.
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue(shelf.open)
        assertEquals(7, shelf.index)
    }

    @Test
    fun upFromUpNextGoesBackToTheSameButton() {
        openShelf()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertFalse(shelf.open)
        assertEquals("exo_play_pause", focusedName())
        assertTrue(view(R.id.player_button_row).isShown)
        assertTrue(view(R.id.player_top).isShown)
        assertEquals(shelf.peek, shelf.view.height)
        // De volta à fileira, o card de antes.
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals(1, shelf.index)
        assertEquals("Next video 2", playerView.findFocus()?.contentDescription)
    }

    @Test
    fun okOnACardPlaysItHere() {
        openShelf()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        // O vídeo que a tela guarda para voltar é o do card.
        assertEquals("v2", android.os.Bundle().also { screen.saveInstanceState(it) }.getString("video"))
        assertFalse(activity.isFinishing)
        assertFalse(controlsShowing())
        // A fileira era do vídeo anterior.
        assertFalse(shelf.available)
        assertFalse(shelf.open)
    }

    @Test
    fun backClosesUpNextWithTheControls() {
        openShelf()
        activity.onBackPressedDispatcher.onBackPressed()
        settle()
        assertFalse(controlsShowing())
        assertFalse(activity.isFinishing)
        assertFalse(shelf.open)
        // Da próxima vez, os controles inteiros, com o começo da fileira embaixo.
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue(view(R.id.player_button_row).isShown)
        assertEquals("exo_play_pause", focusedName())
        assertFalse(shelf.open)
    }

    @Test
    fun upNextWaitsTenSecondsWithoutAKey() {
        openShelf()
        pass(8)
        assertTrue(controlsShowing())
        assertTrue(shelf.open)
        pass(3)
        assertFalse(controlsShowing())
        assertFalse(shelf.open)
    }

    @Test
    fun theArrowThatOpenedTheControlsDoesNotFallIntoUpNext() {
        showShelf()
        hide()
        shelf.focusInTouchMode = true
        press(KeyEvent.KEYCODE_DPAD_DOWN, repeats = 8)
        assertTrue(controlsShowing())
        assertEquals("exo_play_pause", focusedName())
        assertFalse(shelf.open)
    }

    @Test
    fun withoutVideosDownFromTheButtonsDoesNothing() {
        focus(R.id.exo_play_pause)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertFalse(shelf.open)
        assertEquals("exo_play_pause", focusedName())
        assertTrue(controlsShowing())
    }

    @Test
    fun theBarAloneHasNoUpNext() {
        showShelf()
        hide()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertFalse(shelf.view.isShown)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue(shelf.view.isShown)
    }

    /** Um vídeo de 10 min em 1:40, que toca, pausa e anota para onde pulou. */
    private class OneVideo(private val durationMs: Long = 600_000) : SimpleBasePlayer(Looper.getMainLooper()) {
        var playing = true
        var seekedTo = -1L
        var seekCount = 0

        override fun getState(): State = State.Builder()
            .setAvailableCommands(Player.Commands.Builder().addAllCommands().remove(Player.COMMAND_SET_VIDEO_SURFACE).build())
            .setPlaylist(listOf(MediaItemData.Builder("video").setDurationUs(durationMs * 1000).setIsSeekable(true).build()))
            // Parado em 1:40 mesmo "tocando": o relógio do teste anda.
            .setContentPositionMs(PositionSupplier { 100_000L })
            .setPlaybackState(Player.STATE_READY)
            .setPlayWhenReady(playing, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .build()

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
            playing = playWhenReady
            return Futures.immediateVoidFuture()
        }

        override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
            seekedTo = positionMs
            seekCount++
            return Futures.immediateVoidFuture()
        }
    }
}
