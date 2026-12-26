package ytslim.player

import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import java.time.Duration

/**
 * As setas do controle remoto com os controles do player na tela. Desde a 1.0.21 elas não escondem
 * mais os controles (pedido do Johan, 2026-12-02, no lugar do de 2026-11-04): eles somem pelo tempo
 * ou pelo "voltar". O que as teclas fazem com os controles escondidos, a barra sozinha e a fileira
 * "Up next" está no [PlayerRemoteTest].
 */
@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
class PlayerKeysTest {
    @get:Rule val stream = pendingStream()

    private lateinit var activity: PlayerActivity
    private lateinit var playerView: PlayerView

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // O qualificador "television" não chega ao UiModeManager do Robolectric.
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
        activity = Robolectric.buildActivity(PlayerActivity::class.java, PlayerActivity.intent(context, "abc", "A video")).setup().get()
        playerView = activity.findViewById(R.id.player_view)
        // A linha de cima com o nome do canal, como quando a página do vídeo chega.
        playerView.findViewById<View>(R.id.player_channel).visibility = View.VISIBLE
        playerView.showController()
        // O Robolectric fica no modo de toque, onde só o foco "de toque" pega: como o controle na TV.
        focusablesIn(playerView).forEach { it.isFocusableInTouchMode = true; it.isEnabled = true }
        settle()
    }

    private fun focusablesIn(view: View): List<View> = when (view) {
        is ViewGroup -> (0 until view.childCount).flatMap { focusablesIn(view.getChildAt(it)) } + listOfNotNull(view.takeIf { it.isFocusable })
        else -> listOfNotNull(view.takeIf { it.isFocusable })
    }

    private fun settle() = shadowOf(Looper.getMainLooper()).idle()

    private fun focus(id: Int) {
        assertTrue(playerView.findViewById<View>(id).requestFocus())
        settle()
    }

    /**
     * Uma seta como o Android a trata: o app pode ficar com ela ([PlayerActivity.dispatchKeyEvent]);
     * senão, o foco vai para o vizinho nessa direção (o que a janela faz, fora da Activity).
     */
    private fun arrow(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        val handled = activity.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        if (!handled) {
            val direction = if (keyCode == KeyEvent.KEYCODE_DPAD_UP) View.FOCUS_UP else View.FOCUS_DOWN
            playerView.findFocus()?.focusSearch(direction)?.requestFocus()
        }
        settle()
        activity.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        settle()
    }

    private fun focusedName(): String? = playerView.findFocus()?.let { view ->
        view.id.takeIf { it != View.NO_ID }?.let { activity.resources.getResourceEntryName(it) } ?: view.javaClass.simpleName
    }

    /** Aperta e solta [keyCode]; [repeats] repetições de segurar a tecla no meio. */
    private fun press(keyCode: Int, repeats: Int = 0) {
        val down = SystemClock.uptimeMillis()
        for (repeat in 0..repeats) activity.dispatchKeyEvent(KeyEvent(down, down, KeyEvent.ACTION_DOWN, keyCode, repeat))
        settle()
        activity.dispatchKeyEvent(KeyEvent(down, down, KeyEvent.ACTION_UP, keyCode, 0))
        settle()
    }

    @Test
    fun downFromTheLastRowKeepsTheControls() {
        focus(R.id.exo_play_pause)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue(playerView.isControllerFullyVisible)
        assertEquals("exo_play_pause", focusedName())
    }

    @Test
    fun upFromTheFirstRowKeepsTheControls() {
        focus(R.id.player_channel)
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertTrue(playerView.isControllerFullyVisible)
        assertEquals("player_channel", focusedName())
    }

    @Test
    fun betweenTheRowsTheArrowsStillMoveAround() {
        focus(R.id.exo_progress)
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertTrue(playerView.isControllerFullyVisible)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue(playerView.isControllerFullyVisible)
    }

    @Test
    fun holdingTheArrowThatOpenedThemKeepsThemOpen() {
        playerView.hideController()
        settle()
        val down = SystemClock.uptimeMillis()
        activity.dispatchKeyEvent(KeyEvent(down, down, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, 0))
        settle()
        assertTrue(playerView.isControllerFullyVisible)
        // Abertos, o foco vai para o tocar/pausar, na linha de baixo (aqui, sem vídeo, à mão).
        focusablesIn(playerView).forEach { it.isEnabled = true }
        focus(R.id.exo_play_pause)
        for (repeat in 1..5) activity.dispatchKeyEvent(KeyEvent(down, down, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, repeat))
        activity.dispatchKeyEvent(KeyEvent(down, down, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_DOWN, 0))
        settle()
        assertTrue(playerView.isControllerFullyVisible)
    }

    @Test
    fun withAPanelOpenTheArrowsStayWithIt() {
        focus(R.id.player_sleep)
        playerView.findViewById<View>(R.id.player_sleep).performClick()
        settle()
        focusablesIn(playerView).forEach { it.isFocusableInTouchMode = true; it.isEnabled = true }
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue(playerView.isControllerFullyVisible)
        assertTrue(playerView.findViewById<View>(R.id.player_sleep_panel).isShown)
    }

    /** 1.0.23, pedido do Johan: o foco sair da lua para outro botão fecha a caixa dela. */
    @Test
    fun leavingTheMoonClosesItsBox() {
        val panel = playerView.findViewById<View>(R.id.player_sleep_panel)
        focus(R.id.player_sleep)
        playerView.findViewById<View>(R.id.player_sleep).performClick()
        settle()
        assertEquals(View.VISIBLE, panel.visibility)
        focus(R.id.exo_play_pause)
        assertEquals(View.GONE, panel.visibility)
    }

    /**
     * 1.0.23, pedidos do Johan: na caixa da resolução, baixo volta direto para o botão de resolução
     * (cima, dali, entra de novo na opção marcada), os lados não saem da linha, e o foco sair do
     * botão para outro lugar fecha a caixa.
     */
    @Test
    fun theQualityBoxComesBackDownToItsButtonAndClosesWhenLeft() {
        val button = playerView.findViewById<View>(R.id.player_quality_button)
        val panel = playerView.findViewById<View>(R.id.player_quality_panel)
        val row = playerView.findViewById<ViewGroup>(R.id.player_quality_options)
        button.visibility = View.VISIBLE
        val chips = listOf(0, 720, 1080).map { height ->
            android.widget.TextView(activity).apply {
                text = if (height == 0) "Auto" else "${height}p"
                tag = height
                isFocusable = true
                isFocusableInTouchMode = true
                row.addView(this)
            }
        }
        settle()
        focus(R.id.player_quality_button)
        button.performClick()
        settle()
        assertEquals(View.VISIBLE, panel.visibility)
        assertTrue(chips[0].isFocused)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertTrue(chips[0].isFocused)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(chips[2].isFocused)
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertTrue(chips[2].isFocused)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue(button.isFocused)
        assertEquals(View.VISIBLE, panel.visibility)
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertTrue(chips[0].isFocused)
        focus(R.id.exo_play_pause)
        assertEquals(View.GONE, panel.visibility)
    }

    /** 1.0.23, pedido do Johan: OK na barra de tempo, sem um ponto escolhido, pausa e continua. */
    @Test
    fun okOnTheTimelinePausesAndPlays() {
        val video = PausableVideo()
        playerView.player = video
        settle()
        playerView.showController()
        focusablesIn(playerView).forEach { it.isFocusableInTouchMode = true; it.isEnabled = true }
        focus(R.id.exo_progress)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertFalse(video.playWhenReady)
        assertEquals("exo_progress", focusedName())
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue(video.playWhenReady)
        assertEquals("exo_progress", focusedName())
        assertTrue(playerView.isControllerFullyVisible)
    }

    /** Um vídeo que toca e pausa. */
    private class PausableVideo : SimpleBasePlayer(Looper.getMainLooper()) {
        private var playing = true

        override fun getState(): State = State.Builder()
            .setAvailableCommands(Player.Commands.Builder().addAllCommands().remove(Player.COMMAND_SET_VIDEO_SURFACE).build())
            .setPlaylist(listOf(MediaItemData.Builder("video").setDurationUs(600_000_000).setIsSeekable(true).build()))
            .setContentPositionMs(100_000)
            .setPlaybackState(Player.STATE_READY)
            .setPlayWhenReady(playing, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .build()

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): com.google.common.util.concurrent.ListenableFuture<*> {
            playing = playWhenReady
            return com.google.common.util.concurrent.Futures.immediateVoidFuture()
        }
    }

    @Test
    fun thePanelsBuildOptionsOnlyOnFirstOpenAndUseTheLatestSelection() {
        val sleep = playerView.findViewById<View>(R.id.player_sleep)
        val panel = playerView.findViewById<ViewGroup>(R.id.player_sleep_panel)
        val initialRows = panel.childCount
        val options = playerView.findViewById<ViewGroup>(R.id.player_quality_options)
        val render = PlayerActivity::class.java.getDeclaredMethod("renderQuality", PlaybackController.Quality::class.java)
            .apply { isAccessible = true }
        render.invoke(activity, PlaybackController.Quality(listOf(1080, 720), playing = 720))
        render.invoke(activity, PlaybackController.Quality(listOf(1080, 720), playing = 1080, manual = 1080))
        assertEquals(0, options.childCount)
        val quality = playerView.findViewById<View>(R.id.player_quality_button)
        quality.performClick()
        assertEquals(3, options.childCount)
        assertTrue(options.findViewWithTag<View>(1080).isActivated)
        quality.performClick()
        focus(R.id.player_sleep)
        sleep.performClick()
        assertEquals(initialRows + 3, panel.childCount)
        sleep.performClick()
        sleep.performClick()
        assertEquals(initialRows + 3, panel.childCount)
    }

    /** 1.0.8, pedido do Johan: OK na lua só abre e fecha a caixa; o foco fica nela. */
    @Test
    fun okOnTheMoonOnlyOpensAndClosesTheBox() {
        val sleep = playerView.findViewById<View>(R.id.player_sleep)
        val panel = playerView.findViewById<View>(R.id.player_sleep_panel)
        focus(R.id.player_sleep)
        sleep.performClick()
        settle()
        assertEquals(View.VISIBLE, panel.visibility)
        assertTrue(sleep.isFocused)
        sleep.performClick()
        settle()
        assertEquals(View.GONE, panel.visibility)
        assertTrue(sleep.isFocused)
    }

    /** Cima na lua entra na linha de baixo da caixa (o brilho); baixo dali volta para a lua. */
    @Test
    fun upFromTheMoonEntersTheBoxAndDownComesBack() {
        val sleep = playerView.findViewById<View>(R.id.player_sleep)
        val panel = playerView.findViewById<ViewGroup>(R.id.player_sleep_panel)
        focus(R.id.player_sleep)
        sleep.performClick()
        settle()
        focusablesIn(playerView).forEach { it.isFocusableInTouchMode = true; it.isEnabled = true }
        press(KeyEvent.KEYCODE_DPAD_UP)
        val row = playerView.findFocus()
        assertEquals(panel, row.parent)
        assertEquals(panel.childCount - 1, panel.indexOfChild(row))
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue(sleep.isFocused)
        assertEquals(View.VISIBLE, panel.visibility)
    }

    /**
     * 1.0.21: na TV o painel de dormir são linhas. Esquerda e direita mudam o valor na hora, sem OK:
     * o brilho desce de 10 em 10, de 100% para 90% e 80%, e volta.
     */
    @Test
    fun sidewaysOnABrightnessRowChangesItAtOnce() {
        val sleep = playerView.findViewById<View>(R.id.player_sleep)
        focus(R.id.player_sleep)
        sleep.performClick()
        settle()
        focusablesIn(playerView).forEach { it.isFocusableInTouchMode = true; it.isEnabled = true }
        press(KeyEvent.KEYCODE_DPAD_UP)
        try {
            // Desde a 1.0.23 (pedido do Johan), a direita escurece e a esquerda clareia.
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            assertEquals(90, SleepBrightness.level.value)
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            assertEquals(80, SleepBrightness.level.value)
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            assertEquals(90, SleepBrightness.level.value)
            // O foco continua na linha, e o painel aberto.
            assertEquals(playerView.findViewById<View>(R.id.player_sleep_panel), playerView.findFocus().parent)
        } finally {
            SleepBrightness.set(100)
        }
    }

    /** 1.0.8, pedido do Johan: a linha dos botões dá a volta nas pontas. */
    @Test
    fun leftOnPlayGoesToTheMoonAndRightOnTheMoonBackToPlay() {
        focus(R.id.exo_play_pause)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertTrue(playerView.findViewById<View>(R.id.player_sleep).isFocused)
        assertTrue(playerView.isControllerFullyVisible)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(playerView.findViewById<View>(R.id.exo_play_pause).isFocused)
    }

    @Test
    fun inTheMiddleOfTheRowTheArrowsAreNotWrapped() {
        // Com mais um botão na linha, esquerda na lua acha outro botão dela: nada de dar a volta.
        playerView.findViewById<View>(R.id.player_quality_button).visibility = View.VISIBLE
        settle()
        val island = PlayerIsland(playerView, tv = true)
        val sleep = playerView.findViewById<View>(R.id.player_sleep)
        assertTrue(sleep.requestFocus())
        assertFalse(island.wrapFocus(sleep, View.FOCUS_LEFT))
        assertTrue(sleep.isFocused)
    }

    /**
     * Pedido do Johan depois da 1.0.9: subir da linha dos botões para a barra de tempo (ou até o
     * canal) e descer de novo volta para o mesmo botão, em vez do mais perto do meio da barra.
     */
    @Test
    fun downFromTheTimelineComesBackToTheSameButton() {
        playerView.findViewById<View>(R.id.player_actions).visibility = View.VISIBLE
        settle()
        focusablesIn(playerView).forEach { it.isFocusableInTouchMode = true; it.isEnabled = true }
        for (id in listOf(R.id.player_sleep, R.id.player_like, R.id.exo_play_pause, R.id.player_dislike)) {
            focus(id)
            arrow(KeyEvent.KEYCODE_DPAD_UP)
            assertEquals("exo_progress", focusedName())
            arrow(KeyEvent.KEYCODE_DPAD_DOWN)
            assertEquals(activity.resources.getResourceEntryName(id), focusedName())
            assertTrue(playerView.isControllerFullyVisible)
        }
    }

    @Test
    fun downFromTheChannelComesBackToTheSameButton() {
        focus(R.id.player_sleep)
        arrow(KeyEvent.KEYCODE_DPAD_UP)
        arrow(KeyEvent.KEYCODE_DPAD_UP)
        assertEquals("player_channel", focusedName())
        arrow(KeyEvent.KEYCODE_DPAD_DOWN)
        arrow(KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals("player_sleep", focusedName())
    }

    /**
     * Pedido do Johan na 1.0.11: com os controles escondidos, os lados mexem direto na barra de
     * tempo, cima abre no canal e baixo no tocar/pausar (antes, tudo abria no tocar/pausar).
     */
    @Test
    fun sidewaysWithTheControlsHiddenMovesTheTimeline() {
        val timeBar = hideWithAVideo()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(controlsShowing())
        assertEquals("exo_progress", focusedName())
        assertTrue(timeBar.keyScrubbing)
        // O ponto anda 10 s a partir de 1:40, e a próxima seta continua andando.
        assertEquals("01:50", timeBar.contentDescription.toString())
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals("02:00", timeBar.contentDescription.toString())
    }

    @Test
    fun leftWithTheControlsHiddenGoesBack() {
        val timeBar = hideWithAVideo()
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals("exo_progress", focusedName())
        assertTrue(timeBar.keyScrubbing)
        assertEquals("01:30", timeBar.contentDescription.toString())
    }

    @Test
    fun upWithTheControlsHiddenGoesToTheChannel() {
        hideWithAVideo()
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertTrue(controlsShowing())
        assertEquals("player_channel", focusedName())
    }

    @Test
    fun downWithTheControlsHiddenGoesToPlayPause() {
        val timeBar = hideWithAVideo()
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue(controlsShowing())
        assertEquals("exo_play_pause", focusedName())
        assertFalse(timeBar.keyScrubbing)
    }

    @Test
    fun withoutAChannelUpOpensOnPlayPause() {
        playerView.findViewById<View>(R.id.player_channel).visibility = View.GONE
        hideWithAVideo()
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertEquals("exo_play_pause", focusedName())
    }

    /**
     * 1.0.12, achado do Johan: a primeira seta com os controles escondidos abria o preview fora do
     * lugar, porque ele era posto antes do layout dos controles, com as medidas de antes. Depois de
     * desenhar, o cartão fica centrado no ponto da barra, logo acima da ilha.
     */
    @Test
    fun theFirstPreviewWithTheControlsHiddenOpensInPlace() {
        hideWithAVideo()
        // Com os controles escondidos, a ilha muda (como quando chegam os botões da página do vídeo):
        // ela só mede de novo quando os controles voltam.
        val island = playerView.findViewById<View>(R.id.player_island)
        island.setPadding(island.paddingLeft, island.paddingTop + 60, island.paddingRight, island.paddingBottom)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        val preview = playerView.findViewById<View>(R.id.player_preview)
        assertTrue(preview.isShown)
        assertEquals(expectedPreviewSpot(preview, positionMs = 110_000), preview.translationX to preview.translationY)
    }

    /** O lugar do preview do ponto [positionMs] com as medidas de agora (a conta do PlayerActivity.placePreview). */
    private fun expectedPreviewSpot(preview: View, positionMs: Long): Pair<Float, Float> {
        val root = preview.parent as View
        val timeBar = playerView.findViewById<ChapterTimeBar>(R.id.exo_progress)
        val island = playerView.findViewById<View>(R.id.player_island)
        fun View.windowX() = IntArray(2).also { getLocationInWindow(it) }[0]
        fun View.windowY() = IntArray(2).also { getLocationInWindow(it) }[1]
        val center = timeBar.windowX() - root.windowX() + timeBar.xOf(positionMs)
        val width = preview.layoutParams.width.toFloat()
        val edge = activity.resources.getDimension(R.dimen.player_edge)
        val left = (center - width / 2).coerceIn(edge, (root.width - edge - width).coerceAtLeast(edge))
        val dp10 = (10 * activity.resources.displayMetrics.density).toInt()
        return left to (island.windowY() - root.windowY() - dp10 - root.height).toFloat()
    }

    /**
     * Um vídeo de 10 min parado em 1:40 (o player do teste não tem vídeo, e sem ele a barra e o
     * tocar/pausar ficam desligados), o foco num botão e os controles escondidos, já sem animação.
     */
    private fun hideWithAVideo(): ChapterTimeBar {
        playerView.player = OneVideo()
        settle()
        focus(R.id.player_sleep)
        playerView.hideController()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        assertFalse(controlsShowing())
        return playerView.findViewById(R.id.exo_progress)
    }

    private fun controlsShowing() = playerView.findViewById<View>(androidx.media3.ui.R.id.exo_controller).isShown

    private class OneVideo(private val durationMs: Long = 600_000) : SimpleBasePlayer(Looper.getMainLooper()) {
        override fun getState(): State = State.Builder()
            .setAvailableCommands(Player.Commands.Builder().addAllCommands().remove(Player.COMMAND_SET_VIDEO_SURFACE).build())
            .setPlaylist(listOf(MediaItemData.Builder("video").setDurationUs(durationMs * 1000).setIsSeekable(true).build()))
            .setContentPositionMs(100_000)
            .setPlaybackState(Player.STATE_READY)
            .build()
    }

    /** 1.0.8, pedido do Johan: "voltar" com os controles na tela só esconde os controles. */
    @Test
    fun backHidesTheControlsFirstAndThenLeaves() {
        focus(R.id.exo_play_pause)
        activity.onBackPressedDispatcher.onBackPressed()
        settle()
        assertFalse(playerView.isControllerFullyVisible)
        assertFalse(activity.isFinishing)
        activity.onBackPressedDispatcher.onBackPressed()
        settle()
        assertTrue(activity.isFinishing)
    }
}
