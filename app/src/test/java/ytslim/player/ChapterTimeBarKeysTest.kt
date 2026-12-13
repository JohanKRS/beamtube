package ytslim.player

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.TimeBar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import ytslim.R
import ytslim.data.SkipRules
import java.time.Duration

/**
 * Na TV, esquerda e direita na barra só escolhem o ponto (com a miniatura); o vídeo vai para lá só
 * com OK, e sair da barra desiste (1.0.4, pedido do Johan). O PlayerControlView pula para o ponto no
 * onScrubStop sem "canceled", então é isso que os testes conferem.
 */
@UnstableApi
@RunWith(RobolectricTestRunner::class)
class ChapterTimeBarKeysTest {
    private lateinit var parent: FrameLayout
    private lateinit var bar: ChapterTimeBar
    private val events = mutableListOf<String>()

    @Before
    fun setUp() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        parent = FrameLayout(activity)
        bar = ChapterTimeBar(activity, null)
        parent.addView(bar, FrameLayout.LayoutParams(800, 40))
        activity.setContentView(parent)
        bar.setDuration(600_000)
        bar.setPosition(100_000)
        bar.setKeyTimeIncrement(10_000)
        bar.addListener(
            object : TimeBar.OnScrubListener {
                override fun onScrubStart(timeBar: TimeBar, position: Long) {
                    events += "start $position"
                }

                override fun onScrubMove(timeBar: TimeBar, position: Long) {
                    events += "move $position"
                }

                override fun onScrubStop(timeBar: TimeBar, position: Long, canceled: Boolean) {
                    events += if (canceled) "cancel" else "seek $position"
                }
            },
        )
        bar.isFocusableInTouchMode = true
        assertTrue(bar.requestFocus())
    }

    private fun press(keyCode: Int): Boolean = bar.onKeyDown(keyCode, KeyEvent(KeyEvent.ACTION_DOWN, keyCode))

    /** O tempo que o DefaultTimeBar mostra (ele põe a posição na descrição). */
    private val shownTime: String get() = bar.contentDescription.toString()

    @Test
    fun theArrowsOnlyMoveThePoint() {
        assertTrue(press(KeyEvent.KEYCODE_DPAD_RIGHT))
        assertTrue(press(KeyEvent.KEYCODE_DPAD_RIGHT))
        assertTrue(press(KeyEvent.KEYCODE_DPAD_LEFT))
        assertTrue(press(KeyEvent.KEYCODE_DPAD_RIGHT))
        // O DefaultTimeBar pulava sozinho 1 s depois da última tecla.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))
        assertEquals(listOf("start 100000", "move 110000", "move 120000", "move 110000", "move 120000"), events)
        assertTrue(bar.keyScrubbing)
        // O vídeo continua andando, mas o círculo fica no ponto escolhido.
        bar.setPosition(103_000)
        assertEquals("02:00", shownTime)
    }

    @Test
    fun okGoesToThePoint() {
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(press(KeyEvent.KEYCODE_DPAD_CENTER))
        assertEquals("seek 120000", events.last())
        assertFalse(bar.keyScrubbing)
    }

    @Test
    fun anOfferNeverChangesASingleStepOrAcceptsARepeat() {
        bar.skipSpans = listOf(SkipRules.Span(95_000, 173_000))
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(173_000L, bar.jumpTargetMs)
        bar.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent(10, 510, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, 1))
        assertEquals("move 120000", events.last())
        assertEquals(null, bar.jumpTargetMs)
        press(KeyEvent.KEYCODE_ENTER)
        assertEquals("seek 120000", events.last())
        assertFalse(bar.jumpSelected)
    }

    @Test
    fun movingLeftAdjustsThePreviewAndClearsTheJump() {
        bar.skipSpans = listOf(SkipRules.Span(95_000, 173_000))
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(bar.jumpSelected)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertFalse(bar.jumpSelected)
        assertEquals(null, bar.jumpTargetMs)
        press(KeyEvent.KEYCODE_NUMPAD_ENTER)
        assertEquals(listOf("start 100000", "move 110000", "move 173000", "move 163000", "seek 163000"), events)
    }

    @Test
    fun replacingMarkersOrLosingFocusCancelsEvenASelectedJump() {
        bar.skipSpans = listOf(SkipRules.Span(95_000, 173_000))
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        bar.skipSpans = emptyList()
        assertEquals("cancel", events.last())
        assertEquals(null, bar.jumpTargetMs)
        bar.skipSpans = listOf(SkipRules.Span(95_000, 190_000))
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        bar.clearFocus()
        assertEquals("cancel", events.last())
        assertFalse(bar.jumpSelected)
        assertFalse(events.any { it.startsWith("seek") })
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun colorsTheIntervalAndDrawsTheDestinationDotOnlyWhileOffered() {
        bar.layout(0, 0, 800, 40)
        bar.skipSpans = listOf(SkipRules.Span(120_000, 240_000))
        bar.setChapters(listOf(0L, 180_000L))
        val bitmap = Bitmap.createBitmap(800, 40, Bitmap.Config.ARGB_8888)
        fun draw() {
            bitmap.eraseColor(Color.TRANSPARENT)
            bar.draw(Canvas(bitmap))
        }
        fun pixel(ms: Long) = bitmap.getPixel(bar.xOf(ms).toInt(), 20)
        val accent = bar.context.getColor(R.color.player_jump)
        draw()
        assertEquals(accent, pixel(140_000))
        assertEquals(accent, pixel(220_000))
        assertFalse(pixel(180_000) == accent)
        assertFalse(pixel(260_000) == accent)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        draw()
        assertEquals(Color.WHITE, pixel(240_000))
        press(KeyEvent.KEYCODE_BACK)
        draw()
        assertFalse(pixel(240_000) == Color.WHITE)
    }

    @Test
    fun leavingTheBarKeepsTheVideoWhereItWas() {
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        bar.setPosition(102_000)
        // Descer para os botões (o foco sai da barra).
        bar.clearFocus()
        assertEquals("cancel", events.last())
        assertEquals("01:42", shownTime)
        assertFalse(events.any { it.startsWith("seek") })
    }

    @Test
    fun hidingTheControlsGivesUpToo() {
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        parent.visibility = View.GONE
        assertEquals("cancel", events.last())
        assertEquals("01:40", shownTime)
    }

    @Test
    fun backGivesUpAndStaysOnTheBar() {
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(press(KeyEvent.KEYCODE_BACK))
        assertEquals("cancel", events.last())
        assertTrue(bar.hasFocus())
        // Sem um ponto escolhido, voltar segue como antes.
        assertFalse(press(KeyEvent.KEYCODE_BACK))
    }

    @Test
    fun atTheEndTheArrowStaysOnTheBarWhileChoosing() {
        bar.setPosition(595_000)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals("move 600000", events.last())
        // Já no fim: a tecla não sai da barra (não desiste sem querer).
        assertTrue(press(KeyEvent.KEYCODE_DPAD_RIGHT))
        assertTrue(bar.keyScrubbing)
    }

    /** 1.0.21: segurada, a seta anda cada vez mais (10 s, 30 s, 1 min e, num vídeo longo, 2 min). */
    @Test
    fun holdingTheArrowSpeedsUp() {
        bar.setDuration(7_200_000)
        fun held(ms: Long, repeat: Int) =
            bar.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent(1_000, 1_000 + ms, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, repeat))
        held(0, 0)
        assertEquals("move 110000", events.last())
        held(500, 1)
        assertEquals("move 120000", events.last())
        held(1_200, 5)
        assertEquals("move 150000", events.last())
        held(3_000, 20)
        assertEquals("move 210000", events.last())
        held(5_000, 40)
        assertEquals("move 330000", events.last())
        // Soltar e apertar de novo volta ao passo curto, para o ajuste fino.
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals("move 320000", events.last())
    }
}
